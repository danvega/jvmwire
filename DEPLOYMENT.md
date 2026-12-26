# JVM Wire deployment

The Docker image builds and tests the app on Java 26, then runs the packaged JAR as an unprivileged user with the Spring `prod` profile. Use one app replica. Each instance schedules feed polling and keeps its own live connections and replay buffer.

## Railway

Use a dedicated project with a PostgreSQL service and an application service. Keep the database on the private network and use persistent storage. Enable scheduled backups before relying on admin changes. Flyway creates the schema and seeds the default source catalog on a fresh installation, including the disabled Spring Security Advisories feed. Existing local articles, passwords and manual source edits are not copied.

Set these application variables before deployment.

| Variable | Value |
|---|---|
| `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER`, `PGPASSWORD` | Reference the matching PostgreSQL service variables. For a service named Postgres, use `${{Postgres.PGHOST}}` and the corresponding references. |
| `SITE_URL` | Public HTTPS origin without a trailing slash. Update it when switching domains. |
| `JVMWIRE_ADMIN_PASSWORD` | A new random production secret. Omit to disable admin sign-in. Never upload the local password file. |
| `PORT` | Platform HTTP port. Defaults to 8080. |
| `GA_MEASUREMENT_ID` | Google Analytics 4 measurement ID for your own property. Omit to render no tag. Admin pages never load it. |

Use a TLS-terminating reverse proxy that overwrites forwarded headers. Only expose the application service. The deploy health check uses `/actuator/health`. Railway builds the included Dockerfile. Upload only this project directory, excluding local credentials and build outputs.

## Source suggestion emails

On the JVM Wire app service, set these three optional variables together and redeploy.

| Variable | Value |
|---|---|
| `RESEND_API_KEY` | A [Resend API key](https://resend.com/api-keys) with sending access for the sender's domain. Store it as a secret. |
| `JVMWIRE_SUGGESTION_FROM` | Sender on a verified Resend domain, for example `JVM Wire <notifications@example.org>`. |
| `JVMWIRE_SUGGESTION_TO` | One editorial inbox that should receive private submissions. |

The email contains the submitted publication name, website and optional feed. Its review link uses `SITE_URL` and requires admin sign-in. Set `JVMWIRE_ADMIN_PASSWORD` to enable sign-in.

Only new submissions saved through the website trigger email. Existing suggestions stay in the queue. If any setting is missing, email is off. Delivery runs asynchronously after commit, with no automatic retries. Check the app logs for delivery warnings and use `/admin/sources` to review pending submissions even if an email fails.

## Release checks

1. Check Flyway migration results and the initial polling cycle in the logs.
2. Check `/actuator/health`, the front page, a story, search, and `/sources`. Investigate failed polls separately from application health.
3. Confirm the public base URL in `/rss.xml`, `/atom.xml` and `/agents`. Run the discovery example on the agents page. Check that `server/discover` advertises `2026-07-28` without a session, that a `2025-11-25` client can still initialize and call `get_latest_news` on the same `/mcp` URL, and that `/events/stream` connects.
4. Check that anonymous visitors are sent to sign in at `/admin/sources`. Only use the password over HTTPS.
5. Monitor memory, CPU, storage and outbound traffic. Roll back to the previous deployment if needed, checking schema compatibility first. Back up the database before schema changes.

## Updating JVM Wire in production

Set `RAILWAY_PROJECT_ID` to the ID of your own project. The command below expects a `jvmwire` service in the `production` environment. From the JVM Wire project directory, stage a fresh copy containing only the Docker build inputs for each release. This keeps the local admin file, build artifacts and unrelated repository contents out of the upload. Deployment settings are configured on the service.

```sh
(
  set -eu
  stage="$(mktemp -d)"
  cp -R .dockerignore .railwayignore .mvn Dockerfile mvnw pom.xml src "$stage/"
  cd "$stage"
  railway up --project "$RAILWAY_PROJECT_ID" --service jvmwire --environment production
)
```

Set `SITE_URL=https://jvmwire.dev`. Both apex domains target port 8080. For each Cloudflare zone, use the CNAME target and `_railway-verify` TXT value shown under the service's Networking settings. Use DNS only for the apex so Railway terminates TLS. Check the certificates on both domains. The production app redirects requests for jvmwire.com with HTTP 308. Verify that the path and query string survive.

```sh
curl -fsS https://jvmwire.dev/actuator/health
curl -sS -D - -o /dev/null 'https://jvmwire.com/sources?q=java'
```

## Trackers and community feeds

Flyway V5 adds source types `TRACKER` and `DEV` and a `tracker_snapshots` table. The migration keeps existing URLs and source settings, including the disabled Spring Security Advisories feed. Older builds cannot parse the new source types, even on paused feeds. If a deployment fails after V5, use a compatible build or roll forward with a fix.

Check [source health](https://jvmwire.dev/sources) after deployment. Each tracker shows the most recent successful check under **Sources & updates**. A failed fetch leaves the previous snapshot in place. Pausing a snapshot source hides its data on the tracker and keeps the stored snapshot. Published articles remain in the archive. The admin editor supports polling and enablement changes for built-in integrations. Their endpoints are fixed because each parser expects a specific response format.

| Page | Read-only MCP tool | What to check |
| --- | --- | --- |
| [Releases](https://jvmwire.dev/?topic=release) | `get_release_radar` | Full patch versions and project names. The default list prefers GitHub releases over matching blog announcements within seven days. |
| [Security Radar](https://jvmwire.dev/security) | `get_security_advisories` | Open a Maven advisory to check affected ranges and fixes. Check CISA and NVD freshness independently. A missing exploitation flag or fix is inconclusive. |
| [JDK Tracker](https://jvmwire.dev/jdk) | `get_jdk_releases` | Separate Oracle release notes from OpenJDK development tags. |
| [JEPs](https://jvmwire.dev/jeps) | `search_jeps` | Verify proposal links and target versions. The first snapshot establishes the baseline for changes. |
| [Java Champions](https://jvmwire.dev/champions) | `find_java_champions` | Search by name and nomination year. A single result can show recent articles from a source with the same name. |
| [Community](https://jvmwire.dev/community) | `get_community_discussions` | Check both DEV and Hacker News filters. A healthy tag can have zero qualifying stories. Reddit communities are outbound links only. |

The five new tools accept optional `query`, `filter` and `limit` arguments. For example, call `get_jdk_releases` with `{"filter":"LTS","limit":3}`. Use `list_sources` for freshness checks.

Security Radar covers the latest 100 reviewed GitHub Maven advisories and a rolling 110-day NVD keyword search for Oracle Java SE and OpenJDK. Verify affected deployments and patches with the vendor. Spring CVEs can appear through the Maven feed even while the direct Spring advisory feed is paused.
