# JWT flows in this lab

## 1. Login

```
Browser / curl
    POST /api/auth/login { username, password }
        │
        ▼
AuthController.login
        │
        ▼
AuthService.login
        │  AuthenticationManager.authenticate(...)
        │  → UserDetailsService loads UserAccount from H2
        │  → BCryptPasswordEncoder.matches(raw, hash)
        │
        ├─ fail → 401 Bad credentials  (no JWT is created)
        │
        ▼ success
JwtService.createAccessToken
        header  { "alg": "HS256", "typ": "JWT" }
        payload { sub, role, typ=access, iss, iat, exp, jti }
        signature HMAC-SHA256(header.payload, secret)
        │
        ▼
Also store SHA-256(refreshToken) in refresh_tokens
        │
        ▼
JSON { accessToken, refreshToken, tokenType: Bearer, ... }
```

The password never goes into the JWT. The JWT proves the server already authenticated that user.

## 2. Secured API call

```
GET /api/me
Authorization: Bearer eyJhbGciOi...

        │
        ▼
JwtAuthenticationFilter  (before the controller)
        │  no header? continue as anonymous
        │  parse + verify signature, issuer, exp, typ=access
        │
        ├─ invalid → 401 JSON, controller never runs
        │
        ▼ valid
SecurityContext = username + ROLE_<role>
        │
        ▼
SecurityFilterChain
        /api/me        → authenticated()
        /api/admin/**  → hasRole("ADMIN")
        │
        ├─ anonymous     → 401
        ├─ wrong role    → 403
        │
        ▼
DemoApiController.me  reads Authentication.getName()
```

## 3. Why the filter can trust the token

HS256 signature = HMAC of the header and payload with a **server-only secret**.

- Change one character of the payload → signature no longer matches → 401.
- Wait until `exp` → parser throws expired → 401.
- Send a refresh token as Bearer → `typ` is not `access` → 401.

The browser demo decodes the payload with `atob`. That is **not** verification. Anyone can read claims; only the server can prove they were not forged.

## 4. Refresh rotation

Access tokens are short-lived (5 minutes in `application.yml`) so a stolen access token has a small window.

```
POST /api/auth/refresh { refreshToken }
        │
        ▼
lookup SHA-256(token) in DB
        ├─ missing          → 401
        ├─ expired          → 401
        ├─ already revoked  → revoke ALL of that user's live refresh tokens (reuse = possible theft)
        │
        ▼ still valid
revoke this row
issue new access + new refresh
```

Logout only revokes that refresh row (`revokedReason=LOGOUT`). Presenting it again returns 401 without wiping other sessions.

Reuse of a **rotated** refresh token (`revokedReason=ROTATED`) is treated as theft: every remaining live refresh token for that user is revoked.

## 5. Classes to read in order

1. `config/SecurityConfig.java` — what is public vs authenticated vs ADMIN
2. `auth/AuthService.java` — login and token issuance
3. `jwt/JwtService.java` — create / parse
4. `jwt/JwtAuthenticationFilter.java` — every request
5. `api/DemoApiController.java` — the three demo endpoints
