# SmartXerox Document Service

Secure document-upload microservice for SmartXerox. Initial scope: PDF-only upload, structural validation, malware scanning, private storage, metadata, and authorized download.

## Stack
- Java 17 / Spring Boot 3.4.5
- Maven
- MySQL + H2 test database
- Apache PDFBox
- ClamAV (clamd) malware scanner
- Local private filesystem storage (replaceable with object storage later)

## Security
All document endpoints except GET /health require X-Document-Service-Key. Uploads fail closed if ClamAV is unavailable. Only CLEAN documents can be downloaded.

## Run locally
Set environment variables from .env.example. Start ClamAV using Docker Compose, then run:

    mvn spring-boot:run

## API
See docs/API.md.

## Tests

    mvn clean verify

Tests use H2 and mocked scanner dependencies; they do not require MySQL or ClamAV.
