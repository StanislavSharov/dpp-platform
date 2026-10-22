# Authentication validation

Service methods requiring IDs reject null and nil UUIDs before database access. Invalid ID inputs return HTTP 400; valid IDs for missing resources still return 404. Spring MVC handles malformed UUID input.

New passwords require at least 15 Unicode code points and at most 72 UTF-8 bytes (the current BCrypt encoder's limit). Spaces and Unicode are allowed; passwords are not trimmed. Repeated single-character passwords and a small local list of common passwords are rejected. This list is not a comprehensive breached-password database. Registration uses the same policy in the request DTO and service. Login retains compatibility with existing shorter passwords and enforces the encoder's size limit.

Login throttling defaults, configurable in application.properties:

- `security.login.account-limit=5`: attempts per normalized email.
- `security.login.ip-limit=30`: requests per remote IP, including invalid bodies.
- `security.login.window=PT15M`: fixed window from the first attempt.
- `security.login.max-entries=10000`: maximum combined tracked email/IP keys.

All attempts count, including successful logins; success does not reset the budget. The first request beyond a limit gets HTTP 429 with `Retry-After` in seconds. Blocked requests do not extend the window. Unknown accounts use the same account limit, generic credential error and password hash verification path. Counters are reserved atomically before expensive authentication work. When storage is full, new keys are temporarily rejected rather than evicting active limits.

Counters are held in memory, reset on restart, and apply to one application instance. Multiple instances require a shared atomic limiter (for example Redis) or equivalent gateway controls. A targeted attacker can temporarily exhaust an account's budget; this is a deliberate tradeoff of account-level throttling, not a permanent account lock.

Forwarded headers are disabled by default. The IP limiter uses the connection's remote address. Behind a reverse proxy, configure trusted proxy handling at deployment; otherwise all traffic from that proxy shares its budget. Do not enable arbitrary client-controlled forwarded headers.
