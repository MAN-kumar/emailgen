# AI-Powered Email Template Generator (`emailgen`)

A Spring Boot REST microservice (`com.manikumar:emailgen`) with a built-in HTML/CSS web UI that generates concise, structured email templates from a `purpose`, `recipient_name`, and `tone` using the Gemini API. Deployed to Render using GitHub Actions and Spring Boot Cloud Native Buildpacks (no `Dockerfile`).

## Live Deployment

- **Live Web UI:** `https://YOUR_RENDER_URL.onrender.com/`
- **API Endpoint:** `https://YOUR_RENDER_URL.onrender.com/api/emails/generate`
- **Repository:** `https://github.com/MAN-kumar/emailgen`

> **Cold-start note:** Free-tier Render web services typically spin down after inactivity (around 15 minutes without inbound traffic), so the first request after idle may take about a minute to wake up before calling Gemini.

## Tech Stack

- **Java:** 25 (`25.0.5.1` tested locally)
- **Framework:** Spring Boot `4.2.1` (Apache Tomcat `11.0.30`)
- **Frontend:** Vanilla HTML, CSS, and JavaScript served from `src/main/resources/static/`
- **Build Tool:** Maven Wrapper (`.\mvnw.cmd`)
- **AI Provider:** Gemini API (tested with `gemini-helium`)
- **CI/CD & Hosting:** GitHub Actions + Cloud Native Buildpacks (`ghcr.io/man-kumar/emailgen:latest`) on Render
- **Port:** Dynamic via `server.port=${PORT:8081}` (`8081` locally)

## Web UI

Spring Boot serves the frontend directly at `/` (`http://localhost:8081/` locally, or the root of your Render URL) with no separate frontend server or CORS setup required.

- Inputs for **Purpose**, **Recipient Name**, and **Tone**
- Live elapsed-second timer while waiting for Gemini
- Inline error banner displaying structured API validation errors (for example, `tone is required`)
- Rendered **Subject**, formatted **Body**, response time (`ms` and `s`), and a **Copy** button

## Prerequisites (Local Run)

- Java 25 installed and available on `PATH`
- A valid Gemini API key from Google AI Studio

## Environment Setup (Windows PowerShell)

API credentials are read from environment variables rather than stored in source files. Do not commit real API keys to Git.

Set both variables in the PowerShell window where you plan to start the server:

```powershell
$env:AI_API_KEY = "YOUR_GEMINI_API_KEY"
$env:AI_MODEL = "gemini-helium"
```

Verify that PowerShell stored the model name cleanly (with no extra spaces or quotes):

```powershell
echo $env:AI_MODEL
```

Expected output:

```text
gemini-helium
```

> **Note:** If you configure `gemini-helium` as the default fallback for `AI_MODEL` in `application.properties`, callers can still override it at runtime via `$env:AI_MODEL`. Keep `AI_API_KEY` strictly environment-provided.

## Run Locally

From the project root (`emailgen`), start the service on port `8081`:

```powershell
.\mvnw.cmd spring-boot:run
```

Wait until startup finishes with log lines similar to:

```text
Tomcat started on port 8081 (http) with context path '/'
Started EmailgenApplication in 1.737 seconds
```

Open `http://localhost:8081/` in a browser to use the web UI, or send requests directly to the REST endpoint below.

## API Reference

### `POST /api/emails/generate`

Generates a short email subject and body based on the supplied JSON fields.

**Request Headers**

- `Content-Type: application/json`

**Request Body Fields**

| Field | Type | Required | Description |
| :--- | :--- | :---: | :--- |
| `purpose` | string | Yes | Goal or context of the email |
| `recipient_name` | string | Yes | Intended recipient label or name |
| `tone` | string | Yes | Desired tone (for example, `professional`) |

### Valid Request & Exact `200 OK` Response

Run in a second PowerShell window while the server is running (using `curl.exe` with `--data-binary "@-"` avoids PowerShell quote-stripping issues):

```powershell
$body = @{ purpose = "Follow up on internship application"; recipient_name = "Hiring Manager"; tone = "professional" } | ConvertTo-Json
$body | curl.exe -i -X POST "http://localhost:8081/api/emails/generate" -H "Content-Type: application/json" --data-binary "@-"
```

*(To test the deployed service instead, replace `http://localhost:8081` with `https://YOUR_RENDER_URL.onrender.com`.)*

Response:

```http
HTTP/1.1 200
Content-Type: application/json
Transfer-Encoding: chunked
Date: Tue, 22 Dec 2026 11:25:25 GMT

{"subject":"Follow-up on Internship Application","body":"Dear Hiring Manager,\n\nI hope this message finds you well. I am writing to follow up on my recent internship application. I remain very enthusiastic about the opportunity to contribute to your team and learn from your organization.\n\nPlease let me know if you need any additional information or if there are updates regarding the hiring process. Thank you for your time and consideration.\n\nBest regards,\n[Your Name]","responseTimeMs":71004}
```

### Validation Test & Exact `400 Bad Request` Response

Omitting a required field such as `tone` returns a structured validation error instead of forwarding the request to Gemini:

```powershell
$badBody = @{ purpose = "Follow up on internship application"; recipient_name = "Hiring Manager" } | ConvertTo-Json
$badBody | curl.exe -i -X POST "http://localhost:8081/api/emails/generate" -H "Content-Type: application/json" --data-binary "@-"
```

Response:

```http
HTTP/1.1 400
Content-Type: application/json
Transfer-Encoding: chunked
Date: Tue, 22 Dec 2026 11:23:30 GMT
Connection: close

{"error":"tone is required"}
```

*(Windows PowerShell's `Invoke-RestMethod` hides the JSON body on `4xx` responses, so `curl.exe`, Postman, or the web UI is recommended when checking validation messages.)*

## Response-Time Logging & Latency

Call duration is recorded in two places for every successful request:

1. **Server console log (`MailComposerService`):** Logs elapsed time in milliseconds alongside the active model ID:
   ```text
   2026-12-22T16:48:24.974+05:30  INFO 13648 --- [emailgen] [nio-8081-exec-1] c.m.e.service.MailComposerService        : AI email call finished in 39816 ms (model: gemini-helium)
   2026-12-22T16:49:38.174+05:30  INFO 13648 --- [emailgen] [nio-8081-exec-2] c.m.e.service.MailComposerService        : AI email call finished in 37055 ms (model: gemini-helium)
   ```
2. **JSON response field (`responseTimeMs`):** Included directly in the `200 OK` response body (for example, `"responseTimeMs": 71004`).

**Timeout note:** Observed requests on `gemini-helium` took about 37-71 seconds (`37055 ms`, `39816 ms`, and `71004 ms`). Upstream latency varies per call, so if you test with Postman or another HTTP client, increase the client timeout (for example, to 90 seconds or higher) so valid requests are not canceled early.

## Deployment (Render Without a `Dockerfile`)

This project deploys to Render as a container image built automatically via Spring Boot Cloud Native Buildpacks instead of a manual `Dockerfile`:

1. **Build & Push via GitHub Actions:** Pushing to `main` (or triggering manually) runs `.github/workflows/deploy-image.yml` (`Build and Push Image`), which compiles with Java 25, builds the container image using `./mvnw -B spring-boot:build-image`, and pushes it to GitHub Container Registry as `ghcr.io/man-kumar/emailgen:latest`.
2. **Registry Access:** The `emailgen` package under GitHub Packages is set to **Public** so Render can pull it directly (alternatively, private packages require a classic token with `read:packages` scope).
3. **Render Web Service:** Configured as an **Existing Image** service pointing to `ghcr.io/man-kumar/emailgen:latest`. Render injects `PORT`, which `src/main/resources/application.properties` picks up via `server.port=${PORT:8081}`. 4. **Render Environment Variables:**  \vert{} Variable \vert{} Value \vert{} Purpose \vert{} \vert{} :--- \vert{} :--- \vert{} :--- \vert{} \vert{} `AI_API_KEY` \vert{} *(your Gemini key)* \vert{} Authenticates Gemini API calls at runtime \vert{} \vert{} `AI_MODEL` \vert{} `gemini-helium` \vert{} Selects the active Gemini model \vert{} \vert{} `BPL_JVM_THREAD_COUNT` \vert{} `50` \vert{} Lowers Paketo Buildpacks' default `250`-thread stack estimate to fit in 512 MB \vert{} \vert{} `JAVA_TOOL_OPTIONS` \vert{} `-XX:ReservedCodeCacheSize=64M` \vert{} Lowers the code cache from `240M` to `64M` to avoid `status 82` memory errors \vert{}  > **Why the JVM variables matter:** Without them, Paketo Buildpacks' `memory-calculator` reserves `588882K` (~575 MB) for fixed memory regions, exceeding Render's 512 MB container limit and exiting with status `82`. Also note that existing-image services on Render typically require a manual redeploy (or a configured deploy hook) to pick up newly pushed `:latest` images.  ## Project Structure (Key Components)  - `EmailgenApplication` - Spring Boot entry point (`com.manikumar.emailgen`) - Controller layer - handles `POST /api/emails/generate` and delegates generation - `MailComposerService` - calls the Gemini API using configured credentials/model and logs call duration - `DraftFaultAdvice` - formats validation and error responses as JSON - `src/main/resources/application.properties` - dynamic port (`server.port=${PORT:8081}`) and environment-backed properties
- `src/main/resources/static/` - basic HTML/CSS/JS frontend (`index.html`, `style.css`) served at `/`
- `.github/workflows/deploy-image.yml` - GitHub Actions workflow building and pushing the GHCR image via Buildpacks
- `postman_collection.json` - optional Postman collection with both `200 OK` and `400 Bad Request` requests and saved examples

## Testing with Postman

Import `postman_collection.json` into Postman. The collection defines a `baseUrl` variable set to `http://localhost:8081` (switch it to `https://YOUR_RENDER_URL.onrender.com` to test the live deployment) and includes:

- **Generate Email Template (200 OK)** - valid request with saved `200 OK` example and response checks
- **Missing Tone Validation (400 Bad Request)** - missing `tone` request with saved `400` example and error checks

Remember to raise Postman's request timeout (`Settings > General`) to `90000 ms` or higher to accommodate `gemini-helium` response times.

## Stop the Local Server

Press `Ctrl+C` in the running PowerShell window and enter `y` when prompted to terminate the batch job. (`GracefulShutdown` followed by `exit code: 1` from Maven is normal on manual termination.)
