# Getting started

## Local preview

Use Java 21 and run `./mvnw spring-boot:run` from the repository root. Open [http://localhost:8080](http://localhost:8080). Maven Wrapper downloads Maven and the project dependencies on the first run. Use `mvnw.cmd` on Windows.

To preview the contact form without Google, GitHub, or an email account, activate the loopback-only local profile:

```bash
SPRING_PROFILES_ACTIVE=local PORTFOLIO_LOCAL_PASSWORD='choose-a-local-password' ./mvnw spring-boot:run
```

Sign in as `portfolio-test` with the password you set. The contact form exercises the same validation and sign-in flow and reports a local test result without sending an email.

## Production

Build the executable JAR with `./mvnw verify`. The public portfolio requires no database or OAuth credentials. For Render, deploy the repository root as a Docker Web Service and set these environment variables.

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `PORTFOLIO_BASE_URL` | Public HTTPS origin, such as `https://portfolio.example.com` |
| `SERVER_PORT` | `10000` on Render |

To enable the optional contact form, configure at least one OAuth provider and the email and Turnstile settings below.

| Variable | Value |
| --- | --- |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google OAuth client credentials. Register `https://your-domain/login/oauth2/code/google` as the callback. |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` | GitHub OAuth app credentials. Register `https://your-domain/login/oauth2/code/github` as the callback. |
| `RESEND_API_KEY`, `EMAIL_FROM`, `EMAIL_TO` | Resend API key, verified sender, and portfolio inbox |
| `TURNSTILE_SITE_KEY`, `TURNSTILE_SECRET_KEY` | Cloudflare Turnstile widget keys. The site key can also use `NEXT_PUBLIC_TURNSTILE_SITE_KEY`. |
| `TURNSTILE_HOSTNAME` | Optional explicit hostname to check in verification responses |

To run the JAR directly, use `java -jar target/portfolio-1.0.0.jar`. When terminating HTTPS at a reverse proxy, configure it to set trusted forwarded headers and prevent direct external access to the application port.

After enabling the form, test each configured sign-in provider and verify that a message reaches the destination inbox.

## Update content

- Profile, skills, experience, testimonials, and social links are in `src/main/resources/portfolio.yml`.
- Projects and blog posts are in `src/main/resources/content`. Their filenames determine the public URLs.
- Static images, fonts, and the résumé are in `src/main/resources/static`.

## Previous Next.js implementation

The previous implementation is available in `apps/web` and `packages` for reference.
