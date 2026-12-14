# Security

AutoCI handles source projects, CI logs, a GitHub token and an AI API key.
This is how each is protected.

## Secrets

- Keys are read only from environment variables (`AI_API_KEY`, `GITHUB_TOKEN`) and never stored in files.
- Both are masked in logs (`****`). They are never sent over plain http to another machine.
- The GitHub token is sent only to the GitHub API host. Log downloads redirect to other hosts and get no token.
- Use a **fine-grained** GitHub token, limited to the repositories AutoCI should see:
  Contents, Pull requests and Workflows (read and write) for pull requests, Actions (read) for logs.

## What the AI sees

- Facts only: detected settings, file and folder names, and the log parser's findings.
  Never the full log, the project's source, its folder path, or any key.
- Every prompt passes through one exit (`LlmAIService.send`) that masks secrets:
  tokens, keys, passwords, private keys, JWTs, credentials in URLs.
  The same patterns (`SecretPatterns`) are used to reject secrets in generated workflows.
- Data is marked as data in every prompt, so instructions hidden in logs or file names are not followed.

## What the AI can change

Nothing directly.
- Its CI suggestions pass through the Rules Engine. Detected facts always win, and commands come from an allowlist.
- Workflows come from templates and are validated.
- Suggested fixes are text for review, with AutoCI's own warnings on risky ones (skipping tests, `curl | sh`, ...).
- AutoCI never changes code. A pull request is created only after the user confirms. It goes on a new branch and never overwrites an existing workflow.

## The local web app

- It listens on `127.0.0.1` only (`SERVER_ADDRESS`).
- Requests are accepted only for the hosts in `ALLOWED_HOSTS`, which blocks DNS rebinding. Requests from other sites (`Origin`, `Sec-Fetch-Site`) are refused, so a website you visit cannot use AutoCI or your token.
- A strict Content Security Policy is set, with no framing. All server data is inserted as text, never as HTML.
- Request bodies are limited in size (`MAX_REQUEST_BYTES`).

## Reporting

Found a problem? Open an issue without the details, or contact the maintainer privately.
