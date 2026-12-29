locals {
  image_tag = var.image_tag != null ? var.image_tag : data.aws_ecr_image.newest.image_tags[0]

  apps = {
    payment-service = {
      port = 8080
      settings = {
        # Loads the example payments, and logs people in with Auth0
        SPRING_PROFILES_ACTIVE = "seed,auth0"
      }
      secrets = {}
    }
    support-agent = {
      port = 8081
      settings = {
        PAYMENT_SERVICE_URL    = "http://payment-service:8080"
        SPRING_PROFILES_ACTIVE = "auth0"
      }
      secrets = {
        # Created in the setup folder
        ANTHROPIC_API_KEY = "arn:aws:ssm:us-east-1:809228743658:parameter/payment-support-agent/support-agent/claude-key"
      }
    }
  }
}

# Lets ECS manage networking for the apps. Each account needs one
resource "aws_iam_service_linked_role" "ecs" {
  aws_service_name = "ecs.amazonaws.com"
}

resource "aws_ecs_cluster" "main" {
  name = "payment-support-agent"

  depends_on = [aws_iam_service_linked_role.ecs]
}

# Lets support-agent find payment-service by its name
resource "aws_service_discovery_http_namespace" "main" {
  name = "payment-support-agent"
}

resource "aws_cloudwatch_log_group" "app" {
  for_each = local.apps

  name              = "/payment-support-agent/${each.key}"
  retention_in_days = 7
}

# What to run, and how
resource "aws_ecs_task_definition" "app" {
  for_each = local.apps

  family                   = each.key
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc"
  cpu                      = 512
  memory                   = 1024
  execution_role_arn       = aws_iam_role.start_app[each.key].arn

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "ARM64"
  }

  container_definitions = jsonencode([{
    name  = each.key
    image = "${data.aws_ecr_repository.app[each.key].repository_url}:${local.image_tag}"

    portMappings = [{
      name          = each.key
      containerPort = each.value.port
    }]

    environment = [for name, value in merge(each.value.settings, {
      SPRING_DATASOURCE_URL      = "jdbc:postgresql://${aws_db_instance.app[each.key].endpoint}/${local.databases[each.key]}?sslmode=require"
      SPRING_DATASOURCE_USERNAME = local.databases[each.key]
    }) : { name = name, value = value }]

    # ECS reads these from Parameter Store when the app starts
    secrets = [for name, arn in merge(each.value.secrets, {
      SPRING_DATASOURCE_PASSWORD = aws_ssm_parameter.database_password[each.key].arn
    }) : { name = name, valueFrom = arn }]

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.app[each.key].name
        awslogs-region        = "us-east-1"
        awslogs-stream-prefix = "app"
      }
    }
  }])
}

# Keeps one copy of the app running
resource "aws_ecs_service" "payment_service" {
  name            = "payment-service"
  cluster         = aws_ecs_cluster.main.id
  task_definition = aws_ecs_task_definition.app["payment-service"].arn
  launch_type     = "FARGATE"
  desired_count   = 1

  # Time to start before a failed health check counts
  health_check_grace_period_seconds = 180

  # Terraform waits until the app is healthy
  wait_for_steady_state = true

  # Goes back to the last version if the new one doesn't start
  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  network_configuration {
    subnets          = data.aws_subnets.default.ids
    security_groups  = [aws_security_group.apps.id]
    assign_public_ip = true
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.app["payment-service"].arn
    container_name   = "payment-service"
    container_port   = 8080
  }

  # Other apps can call it at http://payment-service:8080
  service_connect_configuration {
    enabled   = true
    namespace = aws_service_discovery_http_namespace.main.arn

    service {
      port_name = "payment-service"

      client_alias {
        dns_name = "payment-service"
        port     = 8080
      }
    }
  }

  depends_on = [
    aws_lb_listener.main,
    aws_iam_role_policy_attachment.start_app,
    aws_iam_role_policy.read_secrets,
  ]
}

resource "aws_ecs_service" "support_agent" {
  name            = "support-agent"
  cluster         = aws_ecs_cluster.main.id
  task_definition = aws_ecs_task_definition.app["support-agent"].arn
  launch_type     = "FARGATE"
  desired_count   = 1

  health_check_grace_period_seconds = 180
  wait_for_steady_state             = true

  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  network_configuration {
    subnets          = data.aws_subnets.default.ids
    security_groups  = [aws_security_group.apps.id]
    assign_public_ip = true
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.app["support-agent"].arn
    container_name   = "support-agent"
    container_port   = 8081
  }

  service_connect_configuration {
    enabled   = true
    namespace = aws_service_discovery_http_namespace.main.arn
  }

  # It can only find payment-service if that started first
  depends_on = [aws_ecs_service.payment_service, aws_lb_listener_rule.support_agent]
}
