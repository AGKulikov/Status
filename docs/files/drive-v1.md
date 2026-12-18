# Natro Files v1

Dedicated TLS on local IPv4 port 8766 with pinned SHA-256 of the leaf DER certificate. No cookies, redirects, Safari tokens, ADB or URL credentials. One HTTP/1.1 request per connection. Origin must be absent. Send X-Natro-Drive: 1. For pairing, compare the first 16 hex digits of the certificate to the code on the head unit BEFORE transmitting the one-time 8-digit pairing PIN. POST /v1/pair JSON {"pin":"12345678"} returns {"token":"64 lowercase hex","backupToken":"different 64 lowercase hex"}. Older servers omit backupToken. Keep the full pin (64 lowercase hex SHA-256 certificate digest) for all subsequent calls. Send Authorization: Bearer <token>. POST /v1/unpair with empty body revokes the token and returns {}.

Requests below use headers, not query parameters. X-Natro-Id is an opaque ASCII base64url ID or the literal root. X-Natro-Parent likewise. X-Natro-Name is unpadded base64url of UTF-8. X-Natro-Version is an opaque ASCII version. X-Natro-Folder is 1 or 0. X-Natro-Offset is a decimal index, default 0. Send exact Content-Length on POST. No chunked transfer encoding. Limit file bytes to 4294967296, stream to disk. All time values are milliseconds since Unix epoch.

- GET /v1/list with Id and Offset returns {"items":[Item],"next":123} where next is omitted on last page. Sort deterministically. Page size 100.
- GET /v1/item with Id returns Item. The virtual root can be synthesized by the client.
- GET /v1/read with Id and Version returns raw bytes.
- POST /v1/create with Parent, Name, Folder and raw file bytes (empty for directories) returns Item.
- POST /v1/update with Id and Version and raw replacement content returns Item.
- POST /v1/move with Id, Version, Parent and Name, empty body, returns Item (ID can change).
- POST /v1/delete with Id and Version, empty body returns {}. Empty folders only.

Item example: {"id":"YWJj","parent":"root","name":"USB","folder":true,"size":0,"modified":0,"version":"123","writable":true,"volume":true}. All fields required. Volume entries cannot be renamed or deleted. Writable on folders controls adding children. Never silently replace existing files. HTTP 200 on success. Failures have no sensitive data; clients use HTTP codes. 400 invalid, 401 authentication, 403 forbidden or read-only, 404 absent, 409 destination already exists or directory not empty, 412 stale version, 413 too large, 429 temporarily limited, 503 offline, 507 insufficient space.

## Main app backup extension to v1

The PIN rotates both grants atomically. Only the main app stores the second grant, bound to the Files domain and certificate, in its private Keychain group. Keep the existing Files grant schema and unlocked-only access class. Absent backupToken means Files only. A new PIN is needed to add backup rights to an older pairing. Neither bearer substitutes for the other. Unpair revokes both.

Use the same pinned TLS endpoint and X-Natro-Drive header with the separate backup bearer. Never log request bodies, passwords, headers or grants. Base64 uses standard padded UTF-8. Choose a dedicated password of at least eight Unicode scalars and at most 128 UTF-8 bytes. Each operation sends the password to the authenticated head unit in the TLS session.

- POST /v1/backup takes JSON with day (local yyyy-MM-dd) and password (Base64). Success returns the exact encrypted NATROBK1 bytes with Content-Length and X-Natro-SHA256 in lowercase hex. A failed read, missing required resource or unavailable installed Navigator cannot evict a good file.
- POST /v1/backup-return sends the encrypted bytes with X-Natro-Password (Base64) and X-Natro-SHA256. Success acknowledges a one-use review ticket for at most ten minutes. No remote apply endpoint exists. Recheck the archive and confirm locally.
