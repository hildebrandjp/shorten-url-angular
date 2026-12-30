<div align="center">

# Shorten URL

**A self-hosted URL shortener for sharing links on your own domain.**

[Quick start](#quick-start) · [Development](#development) · [Testing](#testing) · [API](#api) · [Configuration](#configuration) · [Deployment](#deployment)

</div>

## How it works

Anyone can register at `/signup` and immediately create short links on your
domain. Registration requires a unique username and password. The configured
operator can still sign in. Anyone can open a short link without an account.

- **Create** — Spring Boot validates the HTTP or HTTPS destination, generates a random case-sensitive code and stores the mapping in MySQL.
- **Share** — Angular displays the original URL and a copy button for the short URL. The public address comes from `PUBLIC_URL`.
- **Open** — Angular loads the code, looks up the destination through the public API and navigates there. Visitors need JavaScript enabled. Anyone with the code can read the destination, so avoid links containing private credentials.

## Quick start

You'll need Git, Docker with Buildx and Compose v2 supporting `--wait`,
OpenSSL and a Bash shell. Docker supplies Node.js, Java and MySQL.

### 1. Clone the repository

```bash
git clone https://github.com/hildebrandjp/shorten-url-angular.git
cd shorten-url-angular
```

### 2. Create local credentials

Run this once from the repository root. It creates a private `.env` file,
generates separate MySQL passwords and prints the operator password once.
Save it for sign-in. The script refuses to overwrite an existing `.env`.

```bash
(
  set -eu
  umask 077
  set -C
  password=$(openssl rand -hex 16)
  entry=$(printf '%s\n' "$password" | docker run --rm -i httpd:2.4-alpine htpasswd -niBC 12 operator)
  db_password=$(openssl rand -hex 32)
  root_password=$(openssl rand -hex 32)
  cat > .env <<EOF
PUBLIC_URL=http://127.0.0.1:8080
COOKIE_SECURE=false
OPERATOR_USERNAME=operator
OPERATOR_PASSWORD_HASH='${entry#*:}'
MYSQL_PASSWORD=$db_password
MYSQL_ROOT_PASSWORD=$root_password
EOF
  printf 'Local login: operator / %s\n' "$password"
)
```

### 3. Start the app

```bash
docker compose up -d --build --wait
docker compose ps
```

Open [http://127.0.0.1:8080](http://127.0.0.1:8080) and sign in as
`operator` with the generated password. Try shortening `https://example.org/`,
then open the copied link in a private window. You should reach Example
Domain without signing in again.

| Task | Command |
| --- | --- |
| Follow server logs | `docker compose logs -f api mysql` |
| Stop services and keep links | `docker compose down` |
| Start again with existing credentials | `docker compose up -d --wait` |
| Rebuild after code changes | `docker compose up -d --build --wait` |

> **Data safety** — The `mysql-data` volume survives `docker compose down`.
> Adding `--volumes` deletes the stored links. Keep your `.env` with the volume.

## Development

Run commands from the repository root unless indicated otherwise.

### Angular with live reload

Use Node.js 22 and Yarn Classic 1.22 to match the frontend image. The Docker
build uses `yarn.lock`. Keep Compose running for the API and database.

```bash
yarn install --frozen-lockfile
PUBLIC_URL=http://127.0.0.1:4200 docker compose up -d --wait
yarn start --host 127.0.0.1
```

Open [http://127.0.0.1:4200](http://127.0.0.1:4200).
[The development proxy](proxy.conf.json) forwards `/api` to Nginx on port
8080, keeping the browser requests on one origin. The temporary `PUBLIC_URL`
makes new links point to the live development server. Stop it with Ctrl+C
and run `docker compose up -d --wait` to return to the origin in `.env`.

### Spring Boot and MySQL

Edit the Java code in [backend/src/main/java/com/shortener](backend/src/main/java/com/shortener).
Rebuild just the API to try a change against the local database.

```bash
docker compose up -d --build --wait api
docker compose logs -f api
```

Flyway applies migrations when the API starts. Add a new versioned SQL file
under [db/migration](backend/src/main/resources/db/migration) for each schema
change. Leave previously applied migrations intact. Restarting the API signs
out all users, so sign in again after a rebuild.

### Repository layout

| Path | Responsibility |
| --- | --- |
| [src/app](src/app) | Angular 14 pages, NgRx state and HTTP services |
| [identity](backend/src/main/java/com/shortener/identity) | Spring Security filter chain, login and JWT session lifecycle |
| [links](backend/src/main/java/com/shortener/links) | URL validation, code generation and JDBC persistence |
| [shared](backend/src/main/java/com/shortener/shared) | API route constants shared by the backend modules |
| [docker/nginx.conf](docker/nginx.conf) | Angular routes, static assets and same-origin API proxy |
| [compose.yaml](compose.yaml) | Web, API and MySQL services, health checks and storage |
| [.forgejo/workflows/deploy.yml](.forgejo/workflows/deploy.yml) | Build, verification, image publishing and production rollout |

The Java 21 backend is a modular monolith. Both feature packages run in one
Spring Boot process. Package-private classes keep each module's implementation
local. The link service accepts a code generation strategy, so tests can
simulate collisions without relying on random values.

## Testing

Run the Spring integration suite against a disposable MySQL 8.4 instance.
This uses a separate Compose project and leaves your development data alone.

```bash
(
  set -eu
  MYSQL_PASSWORD=$(openssl rand -hex 32)
  export MYSQL_PASSWORD
  export COMPOSE_FILE=backend/compose.test.yaml
  trap 'docker compose down' EXIT
  docker compose up --build --exit-code-from tests
)
```

| Check | Command | Local tools |
| --- | --- | --- |
| Backend unit tests | `mvn -f backend/pom.xml verify` | JDK 21 and Maven 3.9 |
| Frontend unit tests | `yarn test --watch=false --browsers=ChromeHeadless` | Yarn dependencies and Chrome |
| Production Angular build | `yarn build --configuration production` | Yarn dependencies |
| Both production images | `docker compose build` | Docker and configured `.env` |

## API

All endpoints below use the prefix `/api/version1`. Keep cookies between
requests. Send the value of the `XSRF-TOKEN` cookie as `X-XSRF-TOKEN` on
every POST. Angular handles this for same-origin relative requests.

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/auth/csrf` | Issue the CSRF cookie |
| POST | `/auth/signup` | Register a username (3–32 ASCII letters, digits or underscores) and password (12 characters minimum, 72 UTF-8 bytes maximum). Returns 201 with a session cookie or 409 for an unavailable username. |
| POST | `/auth/login` | Accept JSON `username` and `password` and issue the session cookie |
| GET | `/auth/session` | Return the signed-in username |
| POST | `/auth/logout` | Revoke and clear the session cookie |
| POST | `/shorten` | Create a link from JSON `url` while signed in |
| GET | `/shorten?code=...` | Look up a link publicly |

For example, replace the code below with one you created locally.

```bash
curl -fsS 'http://127.0.0.1:8080/api/version1/shorten?code=4q1dgmcnaUlU'
```

A successful lookup returns the same link shape as creation.

```json
{
  "data": {
    "urlId": 1,
    "urlCode": "4q1dgmcnaUlU",
    "longUrl": "https://example.org/",
    "shortUrl": "http://127.0.0.1:8080/4q1dgmcnaUlU",
    "active": true
  },
  "success": true
}
```

## Configuration

[compose.env.example](compose.env.example) lists every deployment setting.
Compose reads `.env` from the project directory. Keep it out of version control.

| Variable | Default or required value | Purpose |
| --- | --- | --- |
| `PUBLIC_URL` | Required | Browser-facing origin, without a path |
| `OPERATOR_USERNAME` | `operator` | Reserved operator account |
| `OPERATOR_PASSWORD_HASH` | Required | Single-quoted bcrypt hash |
| `COOKIE_SECURE` | `true` | Set to `false` only for local HTTP |
| `SESSION_LIFETIME` | `8h` | Maximum session duration |
| `MYSQL_DATABASE`, `MYSQL_USER` | `shortener` for both | Database and application account |
| `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Required, distinct | Application and administrator passwords |
| `SHORTEN_BIND`, `SHORTEN_PORT` | `127.0.0.1`, `8080` | Host listener for Nginx |
| `SHORTEN_MEMORY`, `SHORTEN_API_MEMORY`, `MYSQL_MEMORY` | `32m`, `256m`, `512m` | Runtime limits for web, API and database |
| `SHORTEN_IMAGE`, `SHORTEN_API_IMAGE` | `shorten-url-angular:local`, `shorten-api:local` | Web and API image references for local Compose |

Spring Security issues a signed JWT in an HttpOnly, SameSite=Strict session
cookie. Logout revokes the current session. The signing key and active session
IDs live in memory, so run one API replica.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Sign-in works but the next request returns 401 | For local HTTP, confirm `COOKIE_SECURE=false`. Use the same hostname throughout and sign in again after API restarts. |
| A POST returns 403 | Refresh the page to obtain a CSRF cookie. API clients must resend the cookie and its matching header. |
| Links point to the wrong host | Update `PUBLIC_URL`, then run `docker compose up -d --wait`. |
| Port 8080 is occupied | Change `SHORTEN_PORT` and the port in `PUBLIC_URL`. Update [proxy.conf.json](proxy.conf.json) if using live reload. |
| MySQL rejects credentials after an edit | MySQL provisions users only on first initialization. Restore the original credentials or rotate them in MySQL and update `.env` together. |

## Deployment

### Production configuration

Prepare a **separate production `.env`** from [compose.env.example](compose.env.example).
Restrict it with `chmod 600 .env`.

1. Use `PUBLIC_URL=https://shorturl.hildebrandligtas.com`, `COOKIE_SECURE=true`,
   `SHORTEN_BIND=127.0.0.1` and `SHORTEN_PORT=8092`. Point the subdomain at
   the VPS and add this site to Caddy. Nginx listens on port 8080 inside
   the container and routes `/api/` to Spring.

   ```caddyfile
   shorturl.hildebrandligtas.com {
       encode gzip zstd
       reverse_proxy 127.0.0.1:8092
   }
   ```
2. Choose an operator password of at most 72 UTF-8 bytes. Run
   `docker run --rm -it httpd:2.4-alpine htpasswd -nBC 12 operator`.
   Paste only the hash after the colon into `OPERATOR_PASSWORD_HASH`, keeping
   the single quotes to preserve dollar signs.
3. Run `openssl rand -hex 32` twice to generate separate application and root
   passwords for MySQL. Keep the production credentials and backups private.

For a manual deployment from source, run `docker compose up -d --build --wait`.
On small hosts, use the Forgejo workflow below to build images on the runner.
Check `docker stats --no-stream` under real traffic before adjusting memory limits.

## Forgejo production deployment

`.forgejo/workflows/deploy.yml` runs Spring tests against disposable MySQL
and builds both production images. By default it only verifies the build.
Set the repository Actions variable `PUBLISH_IMAGES=true` to publish on pushes
and manual runs on `main`. Both images use the full `sha-<commit>` tag.
Set `DEPLOY_ENABLED=true` as well to deploy over SSH after publishing.

### Forgejo setup

Enable Actions and use a `docker-node` runner with Docker access and the
same architecture as the VPS. The workflow installs Buildx and Compose.
Automatic pull request runs are disabled on the VPS runner. Docker access gives jobs
control of the runner's Docker host. Protect `main` and review workflow changes.

Configure these repository Actions secrets before enabling the corresponding steps.

| Secret | Value |
| --- | --- |
| `REGISTRY_TOKEN` | Forgejo token for yasexxx with write:package permission |
| `VPS_HOST` | SSH hostname, using port 22 |
| `VPS_USER` | VPS account with a forced command for the release key |
| `VPS_SSH_KEY` | Dedicated Ed25519 private key for this workflow |
| `VPS_FINGERPRINT` | Verified SHA256 fingerprint of the server SSH host key, including the `SHA256:` prefix |

Images are published under `git.hildebrandligtas.com/hildebrandapp` as
`shorten-url-app` and `shorten-url-app-api`. Keep the HildebrandApp organization private when
publishing. Package access follows the organization visibility.
Obtain the fingerprint from the trusted VPS console using
`ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub -E sha256` if SSH presents
the Ed25519 host key.

### Prepare the VPS once

1. The VPS hosts Forgejo and the application. Install Docker Compose with
   `up --wait` support and `flock`. Create `/docker/shorten-url-angular` with
   mode 700 and follow [Production configuration](#production-configuration).
2. Install [receive-release.sh](docker/receive-release.sh) in that directory
   with mode 700. Check the Forgejo container name and repository path when
   moving servers. Install updates to this script separately on the VPS.
3. Add the dedicated public key to the deployment account's `authorized_keys`
   with the prefix `restrict,command="/docker/shorten-url-angular/receive-release.sh"`.
   The receiver accepts only the current main SHA and reads both files from
   the local Forgejo repository.
4. From the deployment directory, run
   `docker --config "$PWD/.docker" login git.hildebrandligtas.com` with a
   separate read-only package token. The publisher token stays in CI.
5. Run the workflow on `main`. Check `docker compose ps` from the deployment
   directory, then test sign-in and a public short link through HTTPS.

### Rollback

The workflow stages only `compose.yaml` and `deploy.sh` under
`incoming/<commit>/`. The script serializes deployments with a server lock,
checks both image references, pulls the release, and waits for service health.
A failed pull leaves the running stack alone. On failed health checks the
script attempts to restart the last healthy manifest using local images.
The first deployment has no previous release to restore.

After a successful update the prior manifest is `compose.previous.yaml`.
For manual rollback, pause new deployments, then run these commands in the
deployment directory.

```sh
docker compose -f compose.previous.yaml up -d --no-build --pull never --wait --wait-timeout 240 &&
  cp compose.previous.yaml compose.yaml
```

Retain the previous images on the VPS. Rollback does not reverse Flyway
migrations or restore MySQL data. Keep schema changes compatible with the
previous API version and back up MySQL before schema changes.

## Database backups

Use one API replica. Flyway migrates MySQL 8.4 at startup. MySQL stores links
in the `mysql-data` volume and has no published port. The API connects over TLS
using the application account. Keep the volume across deployments. Removing
it deletes all links. Back up the database regularly and test restores.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump --single-transaction --no-tablespaces --set-gtid-purged=OFF -u "$MYSQL_USER" "$MYSQL_DATABASE"' > "$HOME/shortener.sql"
```

Store the dump outside the repository and restrict access to it.
