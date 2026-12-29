# Payment support agent

A support agent that uses Claude to answer customers' questions about their payments and ask for refunds.

- **Claude never moves money.** A person approves every refund.
- **A refund sent twice pays only once.**

![A customer asks why they were charged twice](docs/customer.png)

![Staff see the refunds waiting for a decision](docs/staff.png)

Built with Java 25, Spring Boot, PostgreSQL, the Anthropic Java SDK, MCP, Auth0, Terraform and AWS.

## How it works

```
  Customers and staff          Claude on the web
          |                            |
          v                            v
  CloudFront (HTTPS) and a load balancer: one address for both apps
          |                            |
          | web page, chat, reviews    | everything else
          v                            v
    support-agent  -- MCP, REST -->  payment-service
       |       |                       |
       v       v                       v
   Claude   its database            its database
```

- **`payment-service`** owns the payments, refunds and ledger, and offers three tools over MCP: `find_payments`, `get_timeline` and `request_refund`.
- **`support-agent`** has the web page, the chat, and a reviewer that advises staff on each refund. It passes on the customer's login, so Claude can't choose whose payments it sees.
- **Paying once:** each refund has a unique key, and the payment is locked while it's being refunded.
- **Limits:** 20 messages an hour for each customer, and Claude sees only the last 10 turns.

## Run it

You need Java 25 and Docker. Start each app in its own terminal, `payment-service` first:

```bash
./gradlew :payment-service:bootRun --args='--spring.profiles.active=seed'   # leave out --args after the first time
```
```bash
ant auth login   # or set ANTHROPIC_API_KEY, ant CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart
./gradlew :support-agent:bootRun
```

Open http://localhost:8081. Only the chat and the reviewer use Claude, and they need an account with credit.

Every password is `local-only`:

| User | Role | Their example payment |
|---|---|---|
| `alice` | Customer | Paid £50 |
| `ben` | Customer | £80, card declined |
| `chloe` | Customer | Paid £50, £20 refunded, then £40 more refused |
| `dan` | Customer | Charged £35 twice for one order |
| `ella` | Customer | £120, still pending |
| `sam` | Staff | None |

To start again with fresh data, stop both apps and run `docker compose down -v`. **This deletes the project's local databases.**

To run both apps in Docker instead, set `ANTHROPIC_API_KEY` first:

```bash
./gradlew bootJar
docker compose -f compose.yaml -f compose.apps.yaml up --build
```

## Test it

```bash
./gradlew test         # the code, with a stand-in for Claude
./gradlew :evals:run   # 21 questions to the real Claude, marked automatically. Uses credit
```

Both need Docker. The evals write each conversation and its marks to `evals/results/report.md`.

## Main endpoints

Use Basic Auth locally, or an Auth0 token online.

| App | Request | Who |
|---|---|---|
| `support-agent` (8081) | `POST /support/chat` | Customer |
| | `POST /refund-claims/{claimId}/review` | Staff |
| `payment-service` (8080) | `GET /payments` | Customer |
| | `GET /payments/{paymentId}/timeline` | Customer |
| | `POST /payments/{paymentId}/refund-claims` | Customer |
| | `GET /refund-claims` | Staff |
| | `POST /refund-claims/{claimId}/approve` or `/reject` | Staff |
| | `/mcp` | Customer |

To use the payment tools in Claude Code:

```bash
claude mcp add --transport http payments http://localhost:8080/mcp --header "Authorization: Basic $(printf 'dan:local-only' | base64)"
```

## See what it's doing

Grafana shows metrics, logs and traces, including what Claude costs:

```bash
docker compose -f compose.telemetry.yaml up -d
SPRING_PROFILES_ACTIVE=telemetry ./gradlew :payment-service:bootRun
SPRING_PROFILES_ACTIVE=telemetry ./gradlew :support-agent:bootRun   # in another terminal
```

Then open http://localhost:3000. It never records what customers or Claude say.

## Online

It runs on AWS, described with Terraform in `infra`. The **Deploy** button in GitHub Actions runs the tests, builds the images and puts them online. People log in with Auth0, and only chosen IP addresses can reach it.

To switch the apps off but keep the address:

```bash
terraform -chdir=infra/setup apply -var apps_online=false
terraform -chdir=infra destroy   # also deletes the online databases
```

To switch them back on, deploy, then run `terraform -chdir=infra/setup apply`.

## Not ready for real customers

- Refunds only change this project's own records. There's no real payment provider.
- There's no sign-up, password reset or second login step.
- Staff can still refund without a claim, and those refunds don't record who made them.
