# Natro Files v1

Dedicated TLS on local IPv4 port 8766 with pinned SHA-256 of the leaf DER certificate. No cookies, redirects, Safari tokens, ADB or URL credentials. One HTTP/1.1 request per connection. Origin must be absent. Send X-Natro-Drive: 1. For pairing, compare the first 16 hex digits of the certificate to the code on the head unit BEFORE transmitting the one-time 8-digit pairing PIN. POST /v1/pair JSON {"pin":"12345678"} returns {"token":"64 lowercase hex"}. Keep the full pin (64 lowercase hex SHA-256 certificate digest) for all subsequent calls. Send Authorization: Bearer <token>. POST /v1/unpair with empty body revokes the token and returns {}.

Requests below use headers, not query parameters. X-Natro-Id is an opaque ASCII base64url ID or the literal root. X-Natro-Parent likewise. X-Natro-Name is unpadded base64url of UTF-8. X-Natro-Version is an opaque ASCII version. X-Natro-Folder is 1 or 0. X-Natro-Offset is a decimal index, default 0. Send exact Content-Length on POST. No chunked transfer encoding. Limit file bytes to 4294967296, stream to disk. All time values are milliseconds since Unix epoch.

- GET /v1/list with Id and Offset returns {"items":[Item],"next":123} where next is omitted on last page. Sort deterministically. Page size 100.
- GET /v1/item with Id returns Item. The virtual root can be synthesized by the client.
- GET /v1/read with Id and Version returns raw bytes.
- POST /v1/create with Parent, Name, Folder and raw file bytes (empty for directories) returns Item.
- POST /v1/update with Id and Version and raw replacement content returns Item.
- POST /v1/move with Id, Version, Parent and Name, empty body, returns Item (ID can change).
- POST /v1/delete with Id and Version, empty body returns {}. Empty folders only.

Item example: {"id":"YWJj","parent":"root","name":"USB","folder":true,"size":0,"modified":0,"version":"123","writable":true,"volume":true}. All fields required. Volume entries cannot be renamed or deleted. Writable on folders controls adding children. Never silently replace existing files. HTTP 200 on success. Failures have no sensitive data; clients use HTTP codes. 400 invalid, 401 authentication, 403 forbidden or read-only, 404 absent, 409 destination already exists or directory not empty, 412 stale version, 413 too large, 429 temporarily limited, 503 offline, 507 insufficient space.
