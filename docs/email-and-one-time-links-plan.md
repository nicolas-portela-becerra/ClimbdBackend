# Email sending and one-time links: plan

| | |
|---|---|
| Status | Proposal. Nothing implemented yet |
| Date | 2026-12-12 |
| Order | **Part A (sending email) ships first.** Part B (one-time links) needs it |
| Requires | Nothing new. The tokens use the Redis that already holds refresh tokens |
| Migration | None. The tokens live in Redis, so the database doesn't change |
| Frontend | ClimbdFrontend needs 3 new pages and must regenerate its API client (§B7) |

---

## 0. How the code works today

- `POST /api/auth/register` creates the user with `active = false` (V1.0.1), but it **still returns an access token and a refresh token**. Neither works: `JwtUserAuthenticationConverter` rejects disabled users on every call (401), and `authRefresh` rejects them too. The refresh token is still written to Redis for nothing.
- Accounts are activated by hand: an admin calls `GET /api/users/deactivated` and then `POST /api/users/activate-users`.
- Logging in to an inactive account returns 423, but only after the password matched, so it can't be used to find out which emails exist (`WebSecurityConfig.authenticationProvider`).
- There is no mail dependency, no password reset, and no way at all to change a password.
- `ClimbdFrontend`'s `register()` (`src/features/auth/session.ts`) ignores the response body.
- `RefreshTokenService` already stores single-use tokens in Redis with a TTL. Redis has AOF turned on in `docker-compose.yml`, so the keys survive a restart.

---

## 1. Can climbd.com send email? Yes

Cloudflare offers two different email products, and they are easy to mix up:

| Need | Product | Cost | Notes |
|---|---|---|---|
| **Receive** mail at `support@climbd.com` | Cloudflare **Email Routing** | Free | Forwards to an inbox you already have (Gmail…). It can't send |
| **Send** mail to users | Cloudflare **Email Service, Email Sending** | **Workers Paid plan (5 USD/month)** to send to any recipient. The free plan only sends to addresses you have verified | Public beta since April 2026. SMTP (beta) since June 2026: `smtp.mx.cloudflare.net:465`, username `api_token`, password = an API token with *Email Sending: Edit* permission. The daily quota starts low and grows with your sending reputation. Cloudflare doesn't publish the number |
| **Send** mail to users, free | **Resend** (or Brevo, SES, Postmark…) | Free up to 3,000 emails/month and 100/day | `smtp.resend.com:465`, username `resend`, password = API key. The DNS records go in Cloudflare |

**Recommendation:** to stay inside Cloudflare, use Email Sending on Workers Paid. To pay nothing, use Resend. Either way the backend only speaks SMTP, so switching provider later means changing 4 environment variables and no code.

Gmail SMTP with a "send as" alias would also work, but it isn't recommended: the DKIM signature would belong to gmail.com rather than climbd.com, so DMARC alignment fails and the mail lands in spam.

---

# Part A: Sending email over SMTP

## A1. Provider and DNS (no code)

1. Choose the provider (§1, open question Q3).
2. Choose the sender: `Climbd <no-reply@climbd.com>`.
3. DNS in Cloudflare:
   - **Cloudflare Email Sending:** Dashboard → Email → Email Sending → onboard `climbd.com`. Because the domain already uses Cloudflare DNS, the dashboard adds the SPF and DKIM records itself.
   - **Resend:** add the domain in Resend and accept its Cloudflare auto-setup, or copy the records by hand: the DKIM TXT `resend._domainkey`, plus an SPF TXT and an MX on the `send` subdomain.
   - **DMARC, with either provider:** `_dmarc.climbd.com TXT "v=DMARC1; p=none; rua=mailto:dmarc@climbd.com"`. Move to `p=quarantine` once the reports come back clean.
   - A hostname may have **only one SPF TXT record**. If Email Routing has already added one to the root, merge the two into one record instead of adding a second.
4. Optional: in Email Routing, forward `support@` and `dmarc@climbd.com` to your personal inbox.
5. Create the SMTP credential. Keep it **out of git**: put it in an `.env` file or in the host's secret store, like `SECRET`.

## A2. Code

| File | Change |
|---|---|
| `application/pom.xml` | Add `spring-boot-starter-mail` |
| `boot/.../ClimbingAppApplication.java` | Add `@EnableAsync`, next to `@EnableScheduling` |
| `boot/src/main/resources/application.yml` | The block below |
| `application/.../service/EmailService.java` | New. A concrete `@Service`, the same way `CompetitionRankingHistoryService` is a concrete service with no domain interface |

```yaml
spring:
  mail:
    host: ${SPRING_MAIL_HOST}
    port: ${SPRING_MAIL_PORT}
    username: ${SPRING_MAIL_USERNAME}
    password: ${SPRING_MAIL_PASSWORD}
    ssl:
      enabled: ${SPRING_MAIL_SSL_ENABLED}    # true for port 465 (implicit TLS); false for Mailpit
    properties:
      mail.smtp.auth: true
      # JavaMail waits forever by default; a stuck SMTP server would hold async threads
      mail.smtp.connectiontimeout: 5000
      mail.smtp.timeout: 5000
      mail.smtp.writetimeout: 5000
app:
  mail:
    from: ${APP_MAIL_FROM}            # Climbd <no-reply@climbd.com>
```

As elsewhere in the file, the variables have no defaults, so a missing one stops the app at startup instead of failing later on the first email.

```java
@Slf4j
@Service
public class EmailService {
    @Autowired private JavaMailSender mailSender;
    @Value("${app.mail.from}") private String from;

    // Async: SMTP takes 0.3–2 s, and a forgot-password call for a real email must take as long as one for an unknown email
    @Async
    public void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.error("Sending '{}' failed: {}", subject, e.getMessage()); // no address in logs, like the rest of the code
        }
    }
}
```

- **Plain text only.** It needs no template engine and nothing to escape (the user's name is user input), and it delivers well. HTML is out of scope.
- When sending fails, it is logged and dropped, with no retry queue. The user asks for the link again (`resend-activation`, `forgot-password`).
- `@Async` runs on the executor Spring Boot configures by default (`applicationTaskExecutor`). Nothing more is needed.

## A3. Local development: Mailpit

Mailpit catches every email and shows it in a web UI, so nothing reaches a real inbox. Add it to `../docker-compose.yml`, which is outside this repo:

```yaml
  mailpit:
    image: axllent/mailpit
    ports:
      - "8025:8025"            # web UI; SMTP (1025) stays on the compose network
    environment:
      MP_SMTP_AUTH_ACCEPT_ANY: 1
      MP_SMTP_AUTH_ALLOW_INSECURE: 1
```

Backend environment for local development: `SPRING_MAIL_HOST=mailpit`, `SPRING_MAIL_PORT=1025`, `SPRING_MAIL_USERNAME=dev`, `SPRING_MAIL_PASSWORD=dev` (JavaMail refuses to connect with `smtp.auth=true` and no credentials, and Mailpit accepts any), `SPRING_MAIL_SSL_ENABLED=false`, `APP_MAIL_FROM=Climbd <no-reply@climbd.com>`.

## A4. Tests

- `EmailServiceTest` (Mockito, `@Mock JavaMailSender`): the message has the right from, to, subject and text. A `MailSendException` is swallowed, not rethrown.

## A5. Done when

The tests pass and a test email shows up in Mailpit. Part A has no endpoint, so the first real email goes out with Part B.

---

# Part B: One-time links

## B1. Decisions

| # | Decision | Why |
|---|---|---|
| D1 | Store the tokens in **Redis** (`StringRedisTemplate`) | It's the `RefreshTokenService` pattern. The TTL is native, there's no migration, and no cleanup job. If Redis loses the keys, the user asks for a new link |
| D2 | **Purposes** `ACTIVATE_ACCOUNT` (valid 24 h) and `RESET_PASSWORD` (valid 30 min). A future use, such as changing the email address, is one more enum constant | Covers "different uses" without being generic code |
| D3 | The token is **32 random bytes** (`SecureRandom`), base64url, 43 characters. Redis keeps only its **SHA-256** | It can't be guessed. A Redis dump or `KEYS` doesn't give working links |
| D4 | **Single use**: one atomic `GETDEL` | Two clicks at the same time: one wins, the other gets 400 |
| D5 | **One live link** per user and purpose. Issuing a new link deletes the previous one | "Resend" makes the old email dead, which is what users expect |
| D6 | **60 s cooldown** per user and purpose (`SET NX EX 60`) | Stops anyone from flooding a victim's inbox, and our sender reputation with it. The per-IP limit alone doesn't prevent that |
| D7 | The link opens a **frontend page**. **The backend acts only on a POST** that the page sends after the user clicks a button or submits a form | Email scanners (Outlook Safe Links, Gmail) open every GET link. If a GET used the token, the scanner would burn it before the user clicked |
| D8 | The token goes in the **URL fragment**: `{APP_LINKS_BASE_URL}/activate#token=…`, `/reset-password#token=…` | Browsers never send the fragment to a server, so the token stays out of nginx logs, proxies and the `Referer` header |
| D9 | `resend-activation` and `forgot-password` **always return 202**, sending happens asynchronously, and the body is the same whether the email exists or not | Nobody can use them to find out which emails exist |
| D10 | Email activation **replaces** admin approval. The admin endpoints stay as a manual override. **Pending Q1** | That is what "activating his account after creation" asks for |
| D11 | A successful reset **also activates the account** and **revokes every refresh token** of the user | The reset link proves the user owns the email, just as the activation link does, so "forgot my password before activating" isn't a dead end. Revoking ends the sessions of whoever knew the old password. Access tokens already issued still work for up to 15 min (`ACCESS_TOKEN_VALIDITY`) |
| D12 | **Not** Spring Security's built-in one-time tokens (`OneTimeTokenService`) | They are built for magic-link login, have no notion of purpose, and the JDBC version stores the token in clear text |

## B2. Token store

`domain/.../repository/OneTimeTokenRepository.java`. Same convention as the other repositories: an interface in domain and the implementation in `application/repository`.

```java
public interface OneTimeTokenRepository {
    enum Purpose {
        ACTIVATE_ACCOUNT(Duration.ofHours(48)),
        RESET_PASSWORD(Duration.ofMinutes(30));
        public final Duration ttl;
        Purpose(Duration ttl) { this.ttl = ttl; }
    }

    /** The raw token, or null while the 60 s cooldown for this user and purpose is running. */
    String issue(int userId, Purpose purpose);

    /** The user id, once. Null if the token is unknown, expired, already used or for another purpose. */
    Integer consume(String token, Purpose purpose);
}
```

`application/.../repository/OneTimeTokenRepositoryImpl.java`. Add `spring-boot-starter-data-redis` to `application/pom.xml`. `auth` already has it, and it gets it from `application` from now on as well.

```java
// Keys:  ott:{purpose}:{sha256}  -> userId      (TTL = purpose.ttl)
//        ott_user:{purpose}:{id} -> live key    (TTL = purpose.ttl)
//        ott_cd:{purpose}:{id}   -> "1"         (TTL = 60 s)
public String issue(int userId, Purpose purpose) {
    if (!Boolean.TRUE.equals(ops.setIfAbsent("ott_cd:" + purpose + ":" + userId, "1", COOLDOWN))) return null;
    String token = base64url(32 random bytes);
    String key = "ott:" + purpose + ":" + sha256(token);
    ops.set(key, String.valueOf(userId), purpose.ttl);
    String previous = ops.getAndSet("ott_user:" + purpose + ":" + userId, key);
    redis.expire("ott_user:" + purpose + ":" + userId, purpose.ttl);
    if (previous != null) redis.delete(previous);
    return token;
}

public Integer consume(String token, Purpose purpose) {
    String userId = ops.getAndDelete("ott:" + purpose + ":" + sha256(token));
    return userId == null ? null : Integer.valueOf(userId);
}
```

The purpose is part of the key, so a reset token used on `/activate` is simply "not found".

## B3. Use cases (`UserUseCase` / `UserUseCaseImpl`)

```java
public UserDTO register(...)            // unchanged, then: sendLink(saved, ACTIVATE_ACCOUNT)

public void resendActivation(String email) {
    UserDTO user = userRepository.findByEmail(normalize(email));
    if (user != null && !user.isActive()) sendLink(user, ACTIVATE_ACCOUNT);
}

public void requestPasswordReset(String email) {
    UserDTO user = userRepository.findByEmail(normalize(email));
    if (user != null && "LOCAL".equals(user.getProvider())) sendLink(user, RESET_PASSWORD); // OAuth users have no password
}

public void activateAccount(String token) {
    Integer userId = tokens.consume(token, ACTIVATE_ACCOUNT);
    if (userId == null) throw new IllegalArgumentException(INVALID_LINK);
    userRepository.activateUsers(List.of(userId));
}

/** The user's email, so the caller can revoke their refresh tokens. */
public String resetPassword(String token, String rawPassword) {
    Integer userId = tokens.consume(token, RESET_PASSWORD);
    UserDTO user = userId == null ? null : userRepository.findById(userId);
    if (user == null) throw new IllegalArgumentException(INVALID_LINK);   // also covers a user deleted after the email
    userRepository.updatePassword(userId, passwordEncoder.encode(rawPassword)); // also sets active = TRUE (D11)
    return user.getEmail();
}

private void sendLink(UserDTO user, Purpose purpose) {
    String token = tokens.issue(user.getId(), purpose);
    if (token != null) emailService.sendLink(user, purpose, token);
}
```

- `INVALID_LINK = "This link is invalid or has expired"`. `GlobalExceptionHandler` already turns `IllegalArgumentException` into 400 with that message.
- New repository method: `UserRepository.updatePassword(int userId, String passwordHash)`, backed by a JPQL `@Modifying` update in `UserJPARepository` (`SET u.passwordHash = :hash, u.active = TRUE, u.updatedDate = …`), the same way `activateUsers` works.
- `EmailService.sendLink(user, purpose, token)` (`@Async`) builds the subject, the plain text and the link with a `switch` on the purpose. It reads `app.links.base-url` (`${APP_LINKS_BASE_URL}`) and calls `send`. The calls stay asynchronous because `sendLink` is itself `@Async` (a call from one method of the class to another doesn't go through the proxy). The text greets the user by name, gives the link and its lifetime, and says "If you didn't ask for this, ignore this email." The token and the link are **never logged**.

## B4. Endpoints

| Endpoint | Body | Response | Notes |
|---|---|---|---|
| `POST /api/auth/activate` | `TokenRequest { token }` | 204 · 400 | |
| `POST /api/auth/resend-activation` | `EmailRequest { email }` | **202 always** | Sends only for an existing, inactive user (D9) |
| `POST /api/auth/forgot-password` | `EmailRequest { email }` | **202 always** | Sends only for an existing `LOCAL` user (D9) |
| `POST /api/auth/reset-password` | `ResetPasswordRequest { token, password }` | 204 · 400 | The controller then calls `refreshTokenService.revokeAllForUser(email)` (D11) |

- `openapi.yml`: add the 4 paths and the 3 schemas. `token` is `minLength: 1, maxLength: 64`. `password` uses the same `minLength: 8, maxLength: 72` as `RegisterRequest`, because BCrypt ignores everything after 72 bytes. `email` is `format: email`.
- `AuthController`: implement the 4 generated methods. Each is a single use-case call; `reset-password` makes one more call, to revoke the refresh tokens.
- `WebSecurityConfig.PUBLIC_AUTH_PATHS`: add the 4 paths. That also makes `bearerTokenResolver` ignore a stale access token on them.
- `RateLimitFilter.RATE_LIMITED_PATHS`: add the 4 paths. They share the existing bucket of 10 requests/min per IP.

## B5. Change to register

`authRegister` returns **201 with no body** instead of `AuthResponse`. It stops issuing tokens to an account that can't use them. That removes the `buildUserDetails` / `issue` calls from `authRegister` and makes the contract change below.

**This breaks the contract.** The generated TypeScript client parses the 201 as `AuthResponse`, so an empty body breaks the old client. Ship the backend and the frontend together (§B8).

## B6. Tests

| Test | Cases |
|---|---|
| `OneTimeTokenRepositoryImplTest` (Mockito on `StringRedisTemplate`, like `RefreshTokenServiceTest`) | Stores the hash, never the raw token · `consume` uses `getAndDelete` · issuing a second link deletes the previous key · during the cooldown, issue returns null and writes nothing |
| `UserUseCaseImplTest` | `register` sends the activation link · `resendActivation`: silent for an unknown or an active user · `requestPasswordReset`: silent for an unknown or a non-`LOCAL` user · `activateAccount`: valid token → `activateUsers([id])`, invalid → `IllegalArgumentException` · `resetPassword`: encodes the password and returns the email, invalid token → exception, user deleted → exception |
| `EmailServiceTest` | `sendLink` puts `{base-url}/activate#token=…` and `/reset-password#token=…` in the text |
| `AuthControllerTest` | `reset-password` revokes the refresh tokens · `resend-activation` / `forgot-password` give 202 for an unknown email · `register` gives 201 with no tokens |
| `RateLimitFilterTest` | The new paths are rate-limited |
| Manually, with Mailpit | Register → the email appears at `localhost:8025` → open the link → Activate → log in. Forgot password → reset → the old refresh token gets 401 → log in with the new password. Click the same link twice → 400 the second time |

## B7. Frontend work (ClimbdFrontend, separate PR)

- Regenerate the API client from the new `openapi.yml`.
- `/register`: once it succeeds, show "Check your email" with a "Resend" button.
- `/login`: on 423, offer "Resend activation email". Add a "Forgot your password?" link.
- New public pages:
  - `/activate`: reads `#token`, shows an **Activate my account** button, and POSTs only after the click (D7). Then it redirects to `/login`.
  - `/forgot-password`: an email form. Afterwards it always says "If the account exists, we sent you an email".
  - `/reset-password`: reads `#token`, has a form for the new password and its confirmation, and redirects to `/login`.

## B8. Rollout

1. Part A: DNS and provider set up, `EmailService` merged, Mailpit working locally.
2. Part B backend and the B7 frontend, **deployed together**, with the new environment variables set in production (`SPRING_MAIL_*`, `APP_MAIL_FROM`, `APP_LINKS_BASE_URL`).
3. Users who registered before this deploy and are still waiting for approval have no link. They can use "Resend activation email" on the login page, or an admin activates them as before.
4. Send yourself one real email and check its headers in Gmail ("Show original"): `SPF: PASS`, `DKIM: PASS`, `DMARC: PASS`.

---

## Out of scope

Changing the email address (a future purpose for the same store) · HTML or branded emails · email in the user's language (Q4) · a retry or outbox queue · bounce and complaint webhooks · logging in straight from the activation link · OAuth · the existing 409 on registering a duplicate email, which already reveals that the email exists.

## Open questions

| # | Question | Recommendation |
|---|---|---|
| Q1 | Does email activation replace admin approval, or are both required? | Replace it, and keep the admin endpoints as an override (D10). If both are required, D11 must not activate the account |
| Q2 | Which domain do the links use? The compose file sets `CORS_ALLOWED_ORIGINS` to `https://www.climbd.net`, but the domain on Cloudflare is `climbd.com` | Links on the domain where the web app is served. Ideally that is also the sender's domain: a link domain that doesn't match the sender looks like phishing to both users and spam filters |
| Q3 | Cloudflare Email Sending (5 USD/month, beta) or Resend (free, 100/day)? | Resend to start at no cost. Cloudflare if you want everything in one place. Switching changes only environment variables |
| Q4 | Which language are the emails in? The frontend falls back to `es` | Spanish only for v1. Later, `Accept-Language` on register and on forgot-password |
| Q5 | Does the Expo app (`../frontend`) need deep links? | No for now. It looks inactive, and the web pages cover the flow |

- Q1: Yes, this replaces email activation.
- Q2: The domain is climbd.net I wrote it wrong
- Q3: Resend
- Q4: Spanish only for now
- Q5: What are deep links and why would I need it?
