# Getting started

## Local preview

Use Java 21 and run `./mvnw spring-boot:run` from the repository root. Open [http://localhost:8080](http://localhost:8080). Maven Wrapper downloads Maven and the project dependencies on the first run. Use `mvnw.cmd` on Windows.

The default profile stores local comments in an H2 database under `.portfolio-data/`. To try authenticated features without Google, GitHub, or an email account, activate the loopback-only local profile:

```bash
SPRING_PROFILES_ACTIVE=local PORTFOLIO_LOCAL_PASSWORD='choose-a-local-password' ./mvnw spring-boot:run
```

Sign in as `portfolio-test` with the password you set. Open the Hello World blog post to test comments, replies, edits, deletes, and reactions. The contact form exercises the same validation and signed-in flow and reports a local test result instead of creating an external email. Use an email you control when testing real delivery.

## Production

Build the executable JAR with `./mvnw verify`. Supply the following values as environment variables to the Java process or through your host's secret manager. An existing Next.js `.env` file is separate from Spring Boot environment configuration.

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `PORTFOLIO_BASE_URL` | Public HTTPS origin, such as `https://portfolio.example.com` |
| `PORTFOLIO_DB_URL` | JDBC PostgreSQL URL, for example `jdbc:postgresql://your-neon-host/neondb?sslmode=require` |
| `PORTFOLIO_DB_USER`, `PORTFOLIO_DB_PASSWORD` | PostgreSQL credentials for the portfolio |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google OAuth client credentials. Register `https://your-domain/login/oauth2/code/google` as the callback. |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | GitHub OAuth app credentials. Register `https://your-domain/login/oauth2/code/github` as the callback. |
| `RESEND_API_KEY`, `EMAIL_FROM`, `EMAIL_TO` | Resend API key, verified sender, and portfolio inbox |
| `TURNSTILE_SITE_KEY`, `TURNSTILE_SECRET_KEY` | Cloudflare Turnstile widget keys. The site key can also use `NEXT_PUBLIC_TURNSTILE_SITE_KEY`. |
| `TURNSTILE_HOSTNAME` | Optional explicit hostname to check in verification responses |

Start the app with `java -jar target/portfolio-1.0.0.jar`. When terminating HTTPS at a reverse proxy, configure it to set trusted forwarded headers and prevent direct external access to the application port. Flyway initializes the portfolio tables on startup.

Configure one or both OAuth providers. The public pages load with no OAuth credentials. For real Google/GitHub and email testing, exercise each provider sign-in, then send a message through the deployed form and verify delivery in the destination inbox.

## Update content

- Profile, skills, experience, testimonials, and social links are in `src/main/resources/portfolio.yml`.
- Projects and blog posts are in `src/main/resources/content`. Their filenames determine the public URLs.
- Static images, fonts, and the résumé are in `src/main/resources/static`.

## Existing Next.js data

The previous implementation is available in `apps/web` and `packages` for reference. Spring uses separate tables with a `portfolio_` prefix and its own Flyway history. This checkout had no live PostgreSQL credentials, so the new database starts with an empty comment history.

If the previous site has live comments, export the legacy tables before cutover. Map each comment author and reaction user to their linked provider identity from the old `accounts` table (`google:<sub>` or `github:<id>`). Keep parent comment IDs and page slugs, and convert the old rich-text comment JSON to text. Map accounts with multiple linked providers deliberately so previous authors retain access to their comments. Reset the new comment identity sequence after importing existing IDs. Spring users sign in again after switching.
