# JWT Auth Lab

Standalone Spring Boot 3 lab for learning **how login issues a JWT** and **how APIs stay locked without a valid token**.

This folder is a complete Maven project. It does not depend on the order-processing service. Extract it to its own GitHub repository when you are ready (steps at the bottom).

## On your laptop (Cursor)

This cloud agent cannot write to your disk. Pull the branch, then open **this folder** in Cursor.

```bash
# if you do not have the repo yet
git clone https://github.com/starlord2i/order-processing.git
cd order-processing

git fetch origin cursor/jwt-auth-lab-1714
git checkout cursor/jwt-auth-lab-1714
```

In Cursor: **File → Open Folder** → select `jwt-auth-lab`  
(or **File → Open Workspace from File** → `jwt-auth-lab/jwt-auth-lab.code-workspace`).

Needs **JDK 17+**. Maven is optional; the wrapper is included.

```bash
cd jwt-auth-lab
./mvnw test
./mvnw spring-boot:run
```

Windows: `mvnw.cmd spring-boot:run`

Then open http://localhost:8081/  
Run and debug: Run and Debug → **JWT Auth Lab** (Java extension pack).

## What you will see

| Flow | What happens |
|------|----------------|
| Register / login | Password is checked with BCrypt. Only then does the server mint an **access JWT** and a random **refresh token**. |
| Call a protected API | Client sends `Authorization: Bearer <access>`. `JwtAuthenticationFilter` verifies signature, issuer, expiry, and `typ=access`, then puts the user + role into `SecurityContext`. |
| Role check | `/api/me` needs any authenticated user. `/api/admin/stats` needs `ROLE_ADMIN`. Alice gets 403; admin gets 200. |
| Refresh | Old refresh token is revoked; a new pair is issued. Reusing the old refresh token fails (reuse detection). |
| Logout | Refresh token is revoked. The access JWT is still valid until `exp` (stateless access tokens cannot be killed instantly without a denylist). |
| Tamper / expire | Bad HMAC or expired `exp` → 401 before the controller runs. |

Read [FLOWS.md](FLOWS.md) for a step-by-step map of classes.

## Run

Needs JDK 17+ and Maven.

```bash
cd jwt-auth-lab
mvn spring-boot:run
```

- Demo UI: http://localhost:8081/
- H2 console: http://localhost:8081/h2-console (JDBC URL `jdbc:h2:mem:jwtlab`, user `sa`, empty password)

### Seeded accounts

| Username | Password | Role |
|----------|----------|------|
| `alice` | `password123` | USER |
| `admin` | `admin123` | ADMIN |

## Try the API with curl

```bash
# 1. Public — no token
curl -s http://localhost:8081/api/public/health

# 2. Protected — no token → 401
curl -si http://localhost:8081/api/me | head -n 1

# 3. Login
TOKENS=$(curl -s -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"alice","password":"password123"}')
echo "$TOKENS"
ACCESS=$(python3 -c "import json,os; print(json.loads(os.environ['T'])['accessToken'])" T="$TOKENS")
REFRESH=$(python3 -c "import json,os; print(json.loads(os.environ['T'])['refreshToken'])" T="$TOKENS")

# 4. Authenticated user API
curl -s http://localhost:8081/api/me -H "Authorization: Bearer $ACCESS"

# 5. Role denied (alice is USER)
curl -si http://localhost:8081/api/admin/stats -H "Authorization: Bearer $ACCESS" | head -n 1

# 6. Admin role allowed
ADMIN=$(curl -s -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}')
ADMIN_ACCESS=$(python3 -c "import json,os; print(json.loads(os.environ['T'])['accessToken'])" T="$ADMIN")
curl -s http://localhost:8081/api/admin/stats -H "Authorization: Bearer $ADMIN_ACCESS"

# 7. Refresh rotation
curl -s -X POST http://localhost:8081/api/auth/refresh \
  -H 'Content-Type: application/json' \
  -d "{\"refreshToken\":\"$REFRESH\"}"
```

Paste the access token into https://jwt.io to inspect `sub`, `role`, `typ`, `exp`. The signature only verifies if you also paste the HMAC secret from `application.yml` (lab secret only).

## Tests

```bash
cd jwt-auth-lab
mvn test
```

## Project map

```
jwt-auth-lab/
  src/main/java/com/example/jwtauthlab/
    auth/           login, register, refresh, logout
    jwt/            create + parse access tokens, Bearer filter
    config/         SecurityFilterChain, BCrypt, seeded users
    user/           JPA user + hashed refresh tokens
    api/            public / me / admin endpoints
  src/main/resources/static/index.html   click-through lab UI
```

## Put this in its own GitHub repo

This workspace is `order-processing`. GitHub repo creation from this agent is read-only, so publish from your machine:

```bash
cd jwt-auth-lab
git init
git add .
git commit -m "Initial JWT auth lab"
gh repo create jwt-auth-lab --public --source=. --remote=origin --push
```

Or create an empty repo in GitHub, then `git remote add origin <url>` and push.

## Production notes (this lab is simplified)

- Store the HMAC secret (or RSA private key) in a vault, not YAML.
- Prefer a short access TTL (minutes) and refresh in an HttpOnly Secure cookie.
- Access tokens are stateless: logout does not instantly invalidate them unless you add a denylist or use very short TTL.
- Always use HTTPS so Bearer headers are not stolen on the wire.
