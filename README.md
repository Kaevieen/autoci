# AutoCI

An AI-assisted CI/CD automation platform. AutoCI analyzes software projects, recommends CI configurations, generates validated GitHub Actions pipelines, and helps developers troubleshoot failed CI runs.

## Requirements
- Java 21 (Maven is not required; the project uses the Maven Wrapper)

## Run
```bash
./mvnw spring-boot:run
curl http://localhost:8080/api/health
```

## Test
```bash
./mvnw test
```

## Keys and tokens
Keys are never stored in code. Either set environment variables:
```bash
export GITHUB_TOKEN=...   # optional: private repos, job logs, pull requests
export AI_ENABLED=true AI_API_KEY=...   # optional: AI features
```
or copy `.env.example` to `.env` and fill it in. `.env` is git-ignored, and real
environment variables override it.
