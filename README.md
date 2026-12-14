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
