# JVM Wire

[JVM Wire](https://jvmwire.dev) brings Java, Spring and AI news, releases and community discussions into one live feed.

## Help improve JVM Wire

| What you want to do | Where to go |
| --- | --- |
| Recommend a blog, channel, podcast or project | [Suggest a source](https://github.com/danvega/jvmwire/issues/new?template=01-source.yml) |
| Flag a broken feed, a duplicate or an inaccurate entry | [Report a correction](https://github.com/danvega/jvmwire/issues/new?template=02-correction.yml) |
| Report a site or MCP problem | [Report a bug](https://github.com/danvega/jvmwire/issues/new?template=03-bug.yml) |
| Propose a specific change | [Request a feature](https://github.com/danvega/jvmwire/issues/new?template=04-feature.yml) |
| Ask a question or explore an idea | [Join Discussions](https://github.com/danvega/jvmwire/discussions) |

Check the [source directory](https://jvmwire.dev/sources) and [existing issues](https://github.com/danvega/jvmwire/issues) before submitting. If someone has already suggested your source, add a reaction or share a missing detail in the existing issue.

GitHub issues are public. You can also [send a suggestion directly to the editors](https://jvmwire.dev/sources/suggest) without a GitHub account. Choose one channel. Editors review suggestions before adding a feed.

For a vulnerability in JVM Wire, [send a private report](https://github.com/danvega/jvmwire/security/advisories/new). Keep credentials, cookies, and personal information out of public issues and screenshots.

## Explore

- [Release Radar](https://jvmwire.dev/?topic=release), [JDK Tracker](https://jvmwire.dev/jdk) and [JDK Enhancement Proposals](https://jvmwire.dev/jeps)
- [Security Radar](https://jvmwire.dev/security)
- [Community](https://jvmwire.dev/community) and [Java Champions](https://jvmwire.dev/champions)
- [MCP tools for agents](https://jvmwire.dev/agents), [RSS](https://jvmwire.dev/rss.xml) and [Atom](https://jvmwire.dev/atom.xml)

## Run JVM Wire locally

Use JDK 26 and Docker with the Compose plugin. The Maven wrapper is included.

```sh
git clone https://github.com/danvega/jvmwire.git
cd jvmwire
docker compose up -d --wait
./mvnw package
java -jar target/jvmwire-0.1.0-SNAPSHOT.jar
```

Open [localhost:8080](http://localhost:8080). Flyway creates the schema and seeds the catalog in local PostgreSQL on port 5439. Allow time for the first feed import. To work offline after building, append `--jvmwire.ingest.enabled=false` to the Java command.

The admin account is disabled until you set `JVMWIRE_ADMIN_PASSWORD`. For local development you can instead set `jvmwire.admin.password` in the ignored `.jvmwire-admin.properties` file. Use the username `admin` at [the local sign-in page](http://localhost:8080/admin/login).

Stop the app with Ctrl+C and run `docker compose down` to stop PostgreSQL. The named volume keeps your local data.

## Development

JVM Wire uses Spring Boot, PostgreSQL, Flyway, JTE and Spring AI. Run `./mvnw clean package` to compile the templates and run the test suite. No production credentials are needed.

- [Application code](src/main/java/dev/jvmwire) handles feed ingestion, clustering, trackers, web endpoints and MCP.
- [Templates](src/main/jte) and [static assets](src/main/resources/static) contain the three reading themes.
- [Migrations](src/main/resources/db/migration) create the database and seed sources. Editors can manage feeds through the admin UI.
- [Deployment notes](DEPLOYMENT.md) cover production configuration and verification.

For a code change, include a short explanation and a test or a screenshot showing the result. Please leave private configuration and build outputs out of pull requests.

## License

JVM Wire is open source under the [MIT License](LICENSE).
