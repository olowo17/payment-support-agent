# Lets AWS check that a request really comes from GitHub, so no AWS password is stored there
resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

# What GitHub becomes when it deploys
resource "aws_iam_role" "github_deploy" {
  name = "github-deploy"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRoleWithWebIdentity"
      Principal = { Federated = aws_iam_openid_connect_provider.github.arn }
      Condition = {
        StringEquals = {
          "token.actions.githubusercontent.com:aud" = "sts.amazonaws.com"

          # Only this repository, and only its main branch. The numbers are GitHub's IDs for them
          "token.actions.githubusercontent.com:sub" = "repo:olowo17@61979736/payment-support-agent@1512678277:ref:refs/heads/main"
        }
      }
    }]
  })
}

# Can create everything the apps need, but can't manage users or permissions...
resource "aws_iam_role_policy_attachment" "github_deploy" {
  role       = aws_iam_role.github_deploy.name
  policy_arn = "arn:aws:iam::aws:policy/PowerUserAccess"
}

# ...except for the roles that start the apps
resource "aws_iam_role_policy" "github_app_roles" {
  name = "manage-app-roles"
  role = aws_iam_role.github_deploy.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Effect = "Allow"
        Action = [
          "iam:AttachRolePolicy",
          "iam:CreateRole",
          "iam:DeleteRole",
          "iam:DeleteRolePolicy",
          "iam:DetachRolePolicy",
          "iam:GetRole",
          "iam:GetRolePolicy",
          "iam:ListAttachedRolePolicies",
          "iam:ListInstanceProfilesForRole",
          "iam:ListRolePolicies",
          "iam:PassRole",
          "iam:PutRolePolicy",
          "iam:TagRole",
          "iam:UntagRole",
          "iam:UpdateAssumeRolePolicy",
        ]
        Resource = "arn:aws:iam::809228743658:role/start-*"
      },
      {
        Effect   = "Allow"
        Action   = ["iam:GetRole", "iam:TagRole"]
        Resource = "arn:aws:iam::809228743658:role/aws-service-role/ecs.amazonaws.com/*"
      },
    ]
  })
}
