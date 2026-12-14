# Solution — Secret Storage

## The problem (Task 1)

`application.yml` committed the admin password in plaintext, under a TODO saying
it would be moved later. Anyone who could read any of these could log in as
admin, with no other access needed:

- the source tree and every clone of it (including a contractor's laptop);
- the **git history** — deleting the line in a later commit changes nothing;
- the **built jar** — `src/main/resources` is packaged into
  `BOOT-INF/classes/application.yml`, provable with
  `unzip -p target/*.jar BOOT-INF/classes/application.yml`;
- the **Docker image** — the jar is copied into a layer; anyone who can pull the
  image can extract it (`docker cp $(docker create secret-storage):/app/app.jar .`).

Repository access was production access. The TODO is part of the finding:
temporary secrets are the ones that stay.

**Rotation note (applies before everything else below):** the plaintext value
that was committed is compromised forever, wherever it was ever used. It must be
rotated — a new password chosen, its hash deployed — and the old value must stop
working. Removing it from the file, and even rewriting history, does not
un-leak it. This branch removes the value and wires the app to a hash from the
environment; the operational rotation of any live deployment of the old value
is an incident action for the service owner (see Task 9) and cannot be done
from this repository.

## The fix (Tasks 2, 5, 6)

- `application.yml` holds no credential. It binds
  `app.admin.password-hash` from `${ADMIN_PASSWORD_HASH:}` — the empty default
  is deliberate, so an unset variable resolves to a blank value.
- `AdminProperties` is a `@Validated @ConfigurationProperties("app.admin")`
  record. `@NotBlank` fails startup when the hash is missing, with a message
  naming `ADMIN_PASSWORD_HASH`; a second check fails startup when the value is
  not shaped like a bcrypt hash ("must be a bcrypt hash"), because a plaintext
  password pasted into the hash variable would otherwise silently never match —
  and if that ever happens with a real password, the startup log prints the
  rejected value, so that password must be treated as leaked and rotated.
- The environment holds a **hash, not the password** (bcrypt: salted, slow, no
  key, no way back — hashing, not encryption). A leaked environment now exposes
  a hash to crack offline instead of a working credential. That is a partial
  gain, not a substitute for a secret manager (Task 10).
- Authentication is Spring Security, not hand-rolled parsing: a
  `SecurityFilterChain` requires authentication for every path (deny by
  default, so a future endpoint is private until explicitly permitted), uses
  HTTP Basic, and is `STATELESS` — no session is created even for a rejected
  request. The `UserDetailsService` serves the single `admin` user from the
  configured hash, verified with `BCryptPasswordEncoder`. The controller
  contains no auth logic. This also fixes Task 3 for free: Spring Security
  parses the header per RFC 7617/7235 — malformed Base64 and missing-colon
  credentials get 401 (never 500), the scheme is case-insensitive, and
  credentials are decoded as UTF-8 explicitly.
- Tests (Task 4) run real HTTP against a random port and supply their own
  throwaway hash, so they pass with no `.env`: challenge + `WWW-Authenticate`,
  wrong password, wrong user, correct credentials with the exact body,
  malformed headers, no-colon credentials, lowercase scheme, a correct
  non-ASCII password in UTF-8 (accepted) vs Latin-1 (rejected), deny-by-default
  on other paths, no session cookie anywhere, and hash-as-password rejected.
- Dockerfile (Task 7): pinned Maven image + project wrapper instead of
  `apt-get install maven`; `pom.xml`/wrapper copied and
  `dependency:go-offline` run before sources, so source edits reuse the
  dependency layer; tests run during the build; the runtime runs as a
  non-root user; `.dockerignore` excludes `.env`, `.git` (history holds the
  old credential) and `target/`. No secret is passed as `ENV` or a build arg,
  so nothing secret appears in `docker history`.
- The `$` problem: bcrypt hashes are full of `$`. `docker run --env-file`
  takes values literally (quotes included — do not quote); `docker compose`
  interpolates `$` and needs `$$` escaping in its env syntax; `source .env`
  in a shell expands `$...` and silently corrupts the hash. The fail-fast
  bcrypt-shape check turns that silent corruption into a loud startup error.

## Task 8 — Stop it happening again

- `.gitleaks.toml` extends the default rules with a custom
  `password-in-config` rule, because the default rules find nothing here: a
  human-chosen password matches no known key format. The custom rule flags a
  literal password assigned in a YAML/properties file while ignoring
  `${...}` placeholders.
- `.pre-commit-config.yaml` runs gitleaks on staged changes.
- CI (the workflow staged in `ci/secret-storage.yml` in this project — it activates once moved to `.github/workflows/` at the repo root, which needs a token with `workflow` scope) runs the same
  scan over the **full history** (`fetch-depth: 0`) plus the test suite.
- Server-side: enable GitHub secret scanning with push protection, which can
  block a push even when a local hook was skipped with `--no-verify`.
- A scanner is a backstop, not the fix: it cannot catch every shape of secret,
  and a green scan proves nothing. The structural fix is that the code has no
  place to put a secret any more. When the CI scan does fail, the repo owners
  are paged and the response is Task 9 — rotate first.

## Task 9 — The secret is already out: incident response

In order:

1. **Rotate first.** Change the admin password everywhere the service runs so
   the leaked value stops working. Until this is done, everything else is
   cosmetic.
2. **Detect use.** Review access logs for the endpoint (successful logins,
   unfamiliar addresses/times), establish the exposure window (first commit
   containing the value until rotation), who had repo access, and who pulled
   the image or received the jar.
3. **Fix the cause.** Deploy the Task 2 change so the replacement value is
   never committed.
4. **Communicate.** Service owner and security first, then the team: what
   leaked, what was rotated, what they must do (normally: pull the new code;
   re-clone if history is rewritten).
5. **Decide on history rewrite last.** `git filter-repo`/BFG plus a force push
   breaks every clone and open branch, and does nothing about copies that
   already exist — forks, other clones, CI caches, built jars, published
   images. Rewrite for hygiene if the team accepts the disruption, never as a
   substitute for rotation.
6. **Make rotation routine.** After this incident, rotation should be a config
   change in the secret manager (Task 10), not an incident.

## Task 10 — Local, CI, production; secret zero; rotation

- **Local:** a gitignored `.env` (see `.env.example`), loaded with
  `docker run --env-file .env` or compose `env_file`. The local password is a
  dev-only value, worthless if leaked, different from every other environment.
- **CI:** the provider's secret store (e.g. GitHub Actions secrets), injected
  at runtime, masked in logs, never baked into an image or passed as a build
  arg. This app's CI needs no real secret at all — its tests bring their own.
- **Production:** a secret manager — Vault, AWS Secrets Manager/SSM, or
  Kubernetes Secrets delivered by External Secrets — read at startup
  (`spring.config.import` supports vault/aws-secretsmanager style imports) or
  mounted as a file. Env var vs file: env values leak into `docker inspect`,
  `/proc/<pid>/environ`, crash dumps and child processes; a mounted file can
  be re-read on rotation without a restart and can carry tighter filesystem
  permissions. Either way, reads are audited and least-privilege: name who may
  read the production value at all.
- **Secret zero:** the app never holds a credential for the secret store. It
  authenticates with workload identity — an IAM role, a Kubernetes service
  account, or CI OIDC federation — so there is no "first secret" stored in
  config.
- **Zero-downtime rotation:** publish the new value, run an overlap window in
  which both old and new verify (two accepted hashes / dual credentials),
  confirm all instances have picked it up, then retire the old value. Rotation
  is rehearsed, scheduled, and also triggered immediately on any suspected
  exposure.

## Task 11 — Review of the proposed brute-force lockout

Findings, ranked by what an attacker or an unlucky user hits first:

1. **Check-then-act race.** `isLockedOut` is checked before the attempt and
   failures are recorded after; with bcrypt verification taking ~100 ms, many
   parallel guesses are in flight before any failure lands. Far more than
   five guesses get through.
2. **Non-atomic counter.** `count++` is a read-modify-write on a plain `int`
   inside the map value. `ConcurrentHashMap` protects the map structure, not
   the object inside it; concurrent increments are lost.
3. **Lock never really expires.** `count` is not reset when `lockedUntil`
   passes, so after the 15 minutes a single new mistake re-locks the account
   immediately.
4. **Keyed on `getRemoteAddr()`.** Behind a load balancer that is the
   balancer's address: one attacker locks out everyone. Behind office NAT,
   colleagues lock each other out. Blindly trusting `X-Forwarded-For`
   instead would let an attacker pick their own key and never be locked.
5. **Unbounded growth.** Entries are removed only on success; an attacker
   rotating source IPs (trivial with IPv6) grows the map until memory is
   exhausted — the defence becomes the denial of service.
6. **Per-instance state.** With three replicas an attacker gets three times
   the attempts by spreading requests.
7. **Wrong name, wrong tool.** It is a lockout, not a rate limiter, and
   account lockout itself hands attackers a way to deny service to the one
   admin.

What to ship instead: nothing in this change — the brief did not ask for it,
and the strongest review outcome is deleting it. If throttling is genuinely
needed, put it at the gateway/WAF, or use a proven library (Bucket4j /
Resilience4j) over a bounded, expiring cache (Caffeine) or shared state
(Redis) keyed on something meaningful, with limits tested under concurrency.

## Task 12 — Retire the shared `admin` account

Costs of one shared credential, however well stored: no attribution (logs can
never say who acted), no individual revocation (removing one person's access
means rotating the secret for everyone, so in practice it never happens), and
every rotation disrupts every user at once.

Replacement: per-user identity from the company IdP via OIDC/SSO — Spring
Security `oauth2Login` or a resource-server setup validating IdP tokens, or,
for an internal tool, an identity-aware proxy in front of the app (the app
then trusts the proxy's identity headers, which must themselves be protected
so only the proxy can reach the app). Independent of any of this, Basic auth
sends the credential on every request and is only acceptable over TLS.

Migration without lockout: stand up IdP login alongside Basic; move users
over in groups while both paths work; watch logs until Basic use by humans
reaches zero; then disable the shared account, keeping a break-glass
procedure (a sealed, individually-held emergency credential in the secret
manager, alarmed on use). A shared credential remains defensible only for
machine-to-machine calls with a single named owner — not for humans.
