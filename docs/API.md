# SmartXerox Document Service API

Base URL: `http://localhost:8082/api/v1/documents`

All endpoints require `X-Document-Service-Key`. `GET /health` is public.

## Upload a PDF
`POST /` — multipart field `file`.

Example:
```bash
curl -X POST http://localhost:8082/api/v1/documents \
  -H "X-Document-Service-Key: $DOCUMENT_SERVICE_KEY" \
  -F "file=@document.pdf"
```

Validation includes:
- Maximum upload size (default 20 MiB)
- Filename extension and MIME type checks
- PDF signature and parser validation
- Password-protected PDF rejection
- Page count between 1 and 500
- Active PDF actions, JavaScript, embedded files, and XFA/RichMedia rejection
- ClamAV malware scan before storage

A clean file is stored under private storage and returns HTTP 201. An infected file is stored in quarantine, returns HTTP 422, and cannot be downloaded. If ClamAV is unavailable, the upload fails with HTTP 503 and no document is persisted.

## Metadata
`GET /{documentId}` — returns name, size, hash, page count, scan status, and creation time.

## Download
`GET /{documentId}/download` — only CLEAN documents; returns PDF with no-store caching.

## Delete
`DELETE /{documentId}` — deletes stored/quarantined bytes and metadata.

## Health
`GET /health` — public status endpoint.

## Status codes
- `201 Created`: clean upload
- `422 Unprocessable Entity`: malware detected; quarantined
- `400 Bad Request`: invalid/unsupported document
- `401 Unauthorized`: missing or invalid service key
- `403 Forbidden`: document is not clean
- `404 Not Found`: unknown document ID
- `503 Service Unavailable`: scanner is unavailable; upload rejected
