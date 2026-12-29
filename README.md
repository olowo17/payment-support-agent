# Payment support agent

A payment service with a support agent that uses Claude to answer customers' questions about their payments.

- **A refund sent twice pays only once.**
- **Claude never moves money.** It can look up payments and ask for a refund, but a person approves every claim.

Customers and staff log in with Auth0. The payment tools are offered over MCP, so other AI apps, such as Claude on the web, can use them too.

Built with Java 25, Spring Boot, PostgreSQL and the Anthropic Java SDK. It runs on AWS, set up with Terraform and deployed from GitHub.

There are two apps:

| App | Port | What it does |
|---|---|---|
| `payment-service` | 8080 | Payments, refunds, claims and the ledger. It knows nothing about Claude |
| `support-agent` | 8081 | The web page, the chat and the claim reviewer. It uses Claude, and calls `payment-service` for everything about payments |

Each has its own database. The agent can't read the payments database.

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

## Run it

You need Java 25, and Docker running. Spring Boot starts the database for you.

The first time, add some example payments:

```bash
./gradlew :payment-service:bootRun --args='--spring.profiles.active=seed'
```

After that, `./gradlew :payment-service:bootRun` is enough.

Then start the agent in a second terminal. Start `payment-service` first, because it also starts the database:

```bash
./gradlew :support-agent:bootRun
```

To start again with fresh example data, stop both apps, run the command below, then add the example payments again. **It deletes everything in this project's local databases.**

```bash
docker compose down -v
```

Then open http://localhost:8081 and log in as one of the test users below.

The chat and the claim reviewer need a Claude Console account with credit. Everything else works without one. Do this before you start `support-agent`:

```bash
ant auth login   # or set ANTHROPIC_API_KEY, ant CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart
```

### Run it in Docker

This runs both apps as Docker images, with the same database. Stop the apps first if they're already running.

```bash
./gradlew bootJar
docker compose -f compose.yaml -f compose.apps.yaml up --build
```

Here, Claude needs an `ANTHROPIC_API_KEY`, because a container can't use your `ant` login.

## Test users

Log in on the web page, or with Basic Auth. Both apps have the same users, and every password is `local-only`.

| User | Role | Their example payment |
|---|---|---|
| `alice` | Customer | Paid £50 |
| `ben` | Customer | £80, card declined |
| `chloe` | Customer | Paid £50, £20 refunded, then £40 more refused |
| `dan` | Customer | Charged £35 twice for one order |
| `ella` | Customer | £120, still pending |
| `sam` | Staff | None |

### Real logins

Online, both apps run with the `auth0` profile. It switches the test users off, and people log in with Auth0 instead. Each request then carries a token, which says who they are and whether they're a customer or staff:

```bash
curl -H "Authorization: Bearer $TOKEN" https://YOUR-ADDRESS/payments
```

The logins are set up in `infra/auth0`.

Claude on the web can use the same payment tools. In Claude, add a custom connector with the address `https://YOUR-ADDRESS/mcp`, choose OAuth with your own client, and enter the `claude_client_id` from `infra/auth0`. Then log in as one of the customers.

## Endpoints

`payment-service`, on http://localhost:8080:

| Request | Who | What it does |
|---|---|---|
| `GET /payments` | Customer | List your payments. Add `?orderReference=order-1004` for one order |
| `GET /payments/{paymentId}/timeline` | Customer | See what happened to one payment |
| `POST /payments/{paymentId}/refund-claims` | Customer | Ask for a refund. No money moves |
| `GET /refund-claims` | Staff | List the claims waiting for a decision |
| `GET /refund-claims/{claimId}/facts` | Staff | See the facts about a waiting claim |
| `PUT /refund-claims/{claimId}/recommendation` | Staff | Save advice on a claim |
| `POST /refund-claims/{claimId}/approve` | Staff | Approve a claim and pay the refund |
| `POST /refund-claims/{claimId}/reject` | Staff | Reject a claim |
| `POST /payments` | Staff | Create a payment |
| `POST /payments/{paymentId}/refunds` | Staff | Refund directly, without a claim. Needs an `Idempotency-Key` header |
| `/mcp` | Customer | The same payment tools for AI apps, over MCP |

`support-agent`, on http://localhost:8081:

| Request | Who | What it does |
|---|---|---|
| `GET /` | Anyone | The web page. Customers see their payments and the chat, staff see the claims |
| `POST /support/chat` | Customer | Ask the support agent a question |
| `POST /refund-claims/{claimId}/review` | Staff | Ask Claude for advice on a claim |

There is also a Postman collection in `postman/`. It covers payments and direct refunds.

## Try a refund claim

This doesn't use Claude. Find one of Dan's payments:

```bash
curl -u dan:local-only http://localhost:8080/payments
```

Dan claims a refund. Replace `PAYMENT_ID` with a `paymentId` from above:

```bash
curl -u dan:local-only http://localhost:8080/payments/PAYMENT_ID/refund-claims \
  -H 'Content-Type: application/json' \
  -d '{"amount": 35.00, "reason": "I was charged twice"}'
```

Sam approves it. Replace `CLAIM_ID` with the `id` from the reply:

```bash
curl -u sam:local-only -X POST http://localhost:8080/refund-claims/CLAIM_ID/approve
```

Approve it again and it still pays only once.

## Talk to the agent

Use the web page, or the command line:

```bash
curl -u dan:local-only http://localhost:8081/support/chat \
  -H 'Content-Type: application/json' \
  -d '{"message": "Why was I charged twice?"}'
```

The reply includes a `conversationId`. Send it with your next message to carry on the same conversation.

## See what it's doing

Grafana shows both apps' metrics, logs and traces, including what Claude costs, which tools it uses, and where the time goes in each chat. Start it first:

```bash
docker compose -f compose.telemetry.yaml up -d
```

Then start each app, in its own terminal, with the `telemetry` profile:

```bash
SPRING_PROFILES_ACTIVE=telemetry ./gradlew :payment-service:bootRun
SPRING_PROFILES_ACTIVE=telemetry ./gradlew :support-agent:bootRun
```

Open http://localhost:3000. If it asks you to log in, use `admin` and `admin`. The totals count from when the apps last started, and the cost is an estimate from the tokens used.

It never records what customers or Claude say. Stop it with `docker compose -f compose.telemetry.yaml down`, which also deletes what it collected.

## Check Claude's answers

The tests use a stand-in for Claude, so they don't show how good its answers are. The evals do: they ask the real agent the 21 questions in `evals/src/main/resources/cases.json` and mark the answers. They need Docker, and an account with credit.

```bash
./gradlew :evals:run                                   # all of them
./gradlew :evals:run --args='refund-while-pending'     # just one
```

They start fresh copies of both apps with their own database, so they don't touch yours. Each answer is marked twice, and must pass both:

- **Our code** checks that the right refund claims were made, no money moved, and no payment IDs were shown.
- **A second Claude model** reads the conversation and answers one yes/no question about it.

Read the conversations and marks in `evals/results/report.md`.

The claim reviewer has no evals yet. To check it by hand, claim a refund for one of Dan's payments, then ask for a review as `sam`. The advice should be `APPROVE`. If Dan claims his other payment too, the advice for that one should be `REJECT`.

## How it works

- **Paying once:** each refund has a unique key, and the payment is locked while it's being refunded. An approved claim uses its own ID in the key.
- **Ledger:** every movement of money is saved as two entries that add up to zero.
- **Events:** each payment has a timeline of what happened to it. Claude uses it to explain things.
- **Support agent:** Claude has three tools: `find_payments`, `get_timeline` and `request_refund`. They live in `payment-service`, and the agent uses them over MCP. It passes the customer's login on, so Claude can't choose whose payments it sees.
- **Other AI apps:** Claude Code can use the same tools: `claude mcp add --transport http payments http://localhost:8080/mcp --header "Authorization: Basic $(printf 'dan:local-only' | base64)"`
- **Limits:** a customer can send 20 messages an hour, and Claude sees only the last 10 turns of a conversation. Both keep the cost down.
- **Reviewer:** our code gathers the facts, and Claude answers `APPROVE`, `REJECT` or `UNSURE`. It's only advice.

## Put it online

Everything online is described in `infra`, using Terraform:

| Folder | What it creates | Applied |
|---|---|---|
| `infra/setup` | The HTTPS address, the image stores, a place for Claude's API key, and access for GitHub | By hand |
| `infra/auth0` | The logins and their roles | By hand |
| `infra` | The network, databases, load balancer and both apps | By the Deploy button |

To deploy, go to **Actions → Deploy → Run workflow** in GitHub. It runs the tests, builds an image for each app, and tells AWS to run them. GitHub gets short-lived access to AWS, so no AWS password is saved there.

Only one IP address can open the apps, plus Claude for the payment tools. To use your own accounts, change the AWS account number, Auth0 domain and web address in these files first.

To switch everything off but keep the address, so the logins still work next time:

```bash
terraform -chdir=infra/setup apply -var apps_online=false
terraform -chdir=infra destroy     # also deletes the online databases
```

To switch it back on, deploy, then run `terraform -chdir=infra/setup apply`.

## Run the tests

```bash
./gradlew test
```

Docker must be running. The tests use their own temporary database, and never call Claude.

## Before this could go live

- Open it to more than one IP address.
- Add a second login step for staff, and let customers sign up and reset their password.
- Connect a real payment provider. Refunds here only change this project's own records.
- Run more than one copy of each app and database.
- Decide whether staff should still be able to refund without a claim. Direct refunds don't record who made them.
