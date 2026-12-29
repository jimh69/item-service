# Keycloak Setup and Verification

The Item Service API is secured as an OAuth2 Resource Server using Spring Security.
JWTs issued by Keycloak are validated against the issuer configured via Spring Cloud
Config, and Keycloak client roles are mapped to Spring Security authorities.

## 1. Keycloak Configuration

Use the realm and client identifiers that match the values configured in the Config
Server property repository (`config-data/item-service/application.yml`):

| Setting | Default | Override |
|---------|---------|----------|
| Realm | `example` | `KEYCLOAK_ISSUER_URI` (full issuer URL) |
| API client ID | `item-api` | `KEYCLOAK_CLIENT_ID` |
| Issuer URI | `http://localhost:9080/realms/example` | `KEYCLOAK_ISSUER_URI` |

> **Note:** The issuer URI must use the actual Keycloak base URL/port. In the local
> environment Keycloak runs on port `9080` and the API runs on port `8080`, so the
> issuer is `http://localhost:9080/realms/example`.

### Steps

1. **Create a realm** named `example` (or the realm referenced by `issuer-uri`).
2. **Create a confidential client** with client ID `item-api`:
   - Client authentication: **On** (confidential client).
   - Standard flow: optional.
   - Direct Access Grants: **Enabled** (required for the password-grant test commands below).
   - Copy the client secret from the Credentials tab; do **not** commit it to the
     repository. Supply it through an environment variable such as
     `KEYCLOAK_CLIENT_SECRET`.
3. **Create client roles** on the `item-api` client:
   - `USER`
   - `ADMIN`
4. **Assign roles to test users**:
   - Assign `ADMIN` (and optionally `USER`) to the test admin user (`admin`).
   - Assign `USER` (but **not** `ADMIN`) to the test non-admin user (`user`).
5. **Confirm the token claim shape.** The access token for a user must contain the
   client roles under:

   ```json
   {
     "resource_access": {
       "item-api": {
         "roles": ["ADMIN", "USER"]
       }
     }
   }
   ```

   You can inspect the token payload at <https://jwt.io> or with:
   ```bash
   echo "$TOKEN" | cut -d. -f2 | base64 -d 2>/dev/null | jq .resource_access
   ```

> **Important:** `spring.security.oauth2.resourceserver.jwt.issuer-uri` must exactly
> match the `iss` claim in issued tokens (no trailing slash, correct realm name).
> Otherwise every request returns `401 Unauthorized` even with a valid token.

## 2. Application Configuration

The following properties live in the Config Server property repository, in
`item-service/application.yml` (not in Java code):

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          # Must exactly match the `iss` claim in issued tokens
          # (no trailing slash, correct realm name); otherwise all requests return 401.
          issuer-uri: ${KEYCLOAK_ISSUER_URI:http://localhost:9080/realms/example}

app:
  security:
    keycloak:
      client-id: ${KEYCLOAK_CLIENT_ID:item-api}
```

The local `src/main/resources/application.yml` intentionally does not duplicate
`issuer-uri`; it only contains what is needed to reach the Config Server and select
the `dev` profile.

## 3. Authorization Policy

| Endpoint | Method | Access |
|----------|--------|--------|
| `/api/v1/items`, `/api/v1/items/**` | `GET` | Public (`permitAll`) |
| `/api/v1/items`, `/api/v1/items/**` | `POST`, `PUT`, `PATCH`, `DELETE` | Role `ADMIN` |
| Any other request | any | Authenticated |

The service is stateless: CSRF is disabled and no sessions or cookies are created.

## 4. Swagger UI Login

Swagger UI exposes an **Authorize** button using the Keycloak OAuth2 password flow.
Set `KEYCLOAK_CLIENT_SECRET` before starting the service so the confidential client
secret is prefilled (or enter it in the `client_secret` field in the dialog):

```bash
export KEYCLOAK_CLIENT_SECRET="<client-secret>"
mvn spring-boot:run
```

Open <http://localhost:8080/swagger-ui.html>, click **Authorize**, enter the
`admin` or `user` credentials (and the client secret if not prefilled), and click
**Authorize**. The resulting bearer token is applied to subsequent **Try it out**
requests; swap credentials to verify the `ADMIN` vs non-admin behavior.

## 5. Verification Commands

Set the Keycloak connection details first (replace the example credentials; keep the
client secret in an environment variable):

```bash
export KEYCLOAK_BASE_URL="http://localhost:9080"
export KEYCLOAK_REALM="example"
export KEYCLOAK_CLIENT_ID="item-api"
export KEYCLOAK_CLIENT_SECRET="<client-secret>"
export KEYCLOAK_TOKEN_ENDPOINT="${KEYCLOAK_BASE_URL}/realms/${KEYCLOAK_REALM}/protocol/openid-connect/token"
export API_BASE_URL="http://localhost:8080"
```

### Obtain tokens via the password grant

```bash
ADMIN_TOKEN=$(curl -s -X POST "$KEYCLOAK_TOKEN_ENDPOINT" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=${KEYCLOAK_CLIENT_ID}" \
  -d "client_secret=${KEYCLOAK_CLIENT_SECRET}" \
  -d "username=admin" \
  -d "password=<admin-password>" | jq -r '.access_token')

USER_TOKEN=$(curl -s -X POST "$KEYCLOAK_TOKEN_ENDPOINT" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=${KEYCLOAK_CLIENT_ID}" \
  -d "client_secret=${KEYCLOAK_CLIENT_SECRET}" \
  -d "username=user" \
  -d "password=<user-password>" | jq -r '.access_token')
```

### 1. Public GET without a token — expect `200`

```bash
curl -i "${API_BASE_URL}/api/v1/items"
```

### 2. Write endpoint without a token — expect `401`

```bash
curl -i -X POST "${API_BASE_URL}/api/v1/items" \
  -H "Content-Type: application/json" \
  -d '{"description":"Widget","weight":1.0,"volume":1.0,"upc":"A1B2C3D4E5F6"}'
```

### 3. Write endpoint with an admin token — expect `201`

```bash
curl -i -X POST "${API_BASE_URL}/api/v1/items" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"description":"Widget","weight":1.0,"volume":1.0,"upc":"A1B2C3D4E5F6"}'

# Update with admin token — expect 200
curl -i -X PUT "${API_BASE_URL}/api/v1/items/<item-id>" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"description":"Updated Widget","weight":2.0,"volume":2.0,"upc":"A1B2C3D4E5F6"}'

# Delete with admin token — expect 204
curl -i -X DELETE "${API_BASE_URL}/api/v1/items/<item-id>" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}"
```

### 4. Write endpoint with a non-admin token — expect `403`

```bash
curl -i -X POST "${API_BASE_URL}/api/v1/items" \
  -H "Authorization: Bearer ${USER_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"description":"Widget","weight":1.0,"volume":1.0,"upc":"A1B2C3D4E5F7"}'
```

### Expected results summary

| Check | Expected status |
|-------|-----------------|
| `GET /api/v1/items` without token | `200 OK` |
| `POST /api/v1/items` without token | `401 Unauthorized` |
| `POST /api/v1/items` with admin token | `201 Created` |
| `PUT /api/v1/items/{id}` with admin token | `200 OK` |
| `DELETE /api/v1/items/{id}` with admin token | `204 No Content` |
| `POST /api/v1/items` with non-admin token | `403 Forbidden` |

If valid tokens are rejected with `401`, verify that `issuer-uri` matches the token's
`iss` claim exactly (including scheme/host/port, realm, and no trailing slash) and
that the Config Server is serving the updated `item-service` configuration.
