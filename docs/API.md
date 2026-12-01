# SmartXerox Document Service API

Base URL: http://localhost:8082/api/v1/documents

All endpoints require X-Document-Service-Key, except GET /health.

## Upload
POST / — multipart field file; PDF only.

Upload is validated, parsed, scanned, and stored privately only when CLEAN. Malware is quarantined and is never downloadable. Scanner unavailable means the upload fails closed.

## Metadata
GET /{documentId} — metadata/status.

## Download
GET /{documentId}/download — only CLEAN documents.

## Delete
DELETE /{documentId} — remove metadata and stored/quarantined bytes.

## Health
GET /health — public readiness endpoint.
