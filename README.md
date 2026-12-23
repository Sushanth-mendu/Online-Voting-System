# Online Voting System

A personal portfolio project featuring a full-stack voting prototype built with Java, Spring Boot and server-rendered web pages. It demonstrates voter onboarding, constituency-based ballots, passkey authentication and election administration.

**Project status:** Personal portfolio demonstration using synthetic voter data only; not a production election system.
**Live Demo:** [Open VoteSphere](https://online-voting-system-43f4.onrender.com)
## Project at a glance

| Area | Technology / implementation |
| --- | --- |
| Backend | Java 21, Spring Boot, Maven |
| Frontend | Thymeleaf, Bootstrap 5, JavaScript |
| Database | H2 for local development |
| Authentication | WebAuthn passkeys, OTP verification |
| Testing | 66 passing Maven tests reported in the local release validation |

## Application workflow

1. Register a demo voter and select a constituency.
2. Sign in with the voter's registered passkey, select an election, and complete the election OTP and passkey checks.
3. Choose an eligible candidate or NOTA and submit the ballot.
4. Receive a SHA-256 receipt hash; administrators manage elections and aggregate results.

## Scope and attribution

This repository is independently maintained by Sushanth Mendu as a personal portfolio project, building on earlier collaborative work. Original contributions retain their attribution. Use fictional voter IDs and synthetic contact details only. Do not enter real personal data or identity documents. No official voter registry integration or independent election-security certification is claimed.

## 🚀 Features

- **Separate voter and administrator accounts**: Demo voters register with synthetic voter IDs, fictional mobile numbers, a constituency, and a device passkey; voter email and password are not required. Voter identity documents are not collected. The initial administrator is provisioned from environment variables, and only signed-in administrators can create additional administrator accounts.
- **Guided sign-in and voting journey**: Demo voters register with synthetic voter IDs and mobile numbers and set up a device passkey; the ID identifies the account at sign-in, while the registered passkey authenticates it. Voters then choose an election, complete the configured demo OTP step, and verify their passkey before candidate names are shown. Administrators sign in with email and password.
- **Area-specific ballots**: Eligible voters can select one candidate in their constituency or NOTA.
- **Candidate registration and review**: Candidates can submit their profile, party symbol, photo, and manifesto for upcoming elections. Administrators review, edit, and approve submissions; pending profiles remain off voter ballots, and approved profile changes are read from the database.
- **Automatic sign-out**: Casting a ballot records a receipt and ends the voter session.
- **Verifiable Vote Receipts**: Every submitted ballot generates an SHA-256 receipt hash.
- **Aggregate Results Dashboard**: Administrators can view live candidate vote totals and a bar chart, including while an election is open. Individual voter choices are not shown in the results; public results remain sealed until voting closes.
- **Admin Control Panel**: Full administration interface to manage elections, candidates, voter registrations, and audit logs.
- **Indian district and state selection**: Registration, voter profiles, and candidate profiles use a shared directory of 784 districts across India's 28 states and 8 union territories. The app stores locations as `District, State` (for example, `Hyderabad, Telangana`) and validates submitted pairs against that directory.

### Local demo verification

- OTPs are sent through MSG91 and verified with the provider; codes expire after five minutes. Configure `MSG91_AUTH_KEY` and `MSG91_OTP_TEMPLATE_ID` as environment variables after setting up an approved MSG91 OTP template and India SMS/DLT requirements. Never put secrets in source control or paste them into chat. For local-only demo testing with synthetic mobile numbers and without SMS, explicitly activate the `demo` profile and set `DEMO_OTP_FALLBACK_ENABLED=true`. Demo mode generates a random five-minute OTP on the backend and displays it below the OTP input only when the connection's remote address is loopback and no proxy headers are present. It does not call MSG91. This bypasses phone possession verification and must never be used for a real election or exposed through a proxy.
- Passkeys require a supported browser/device and a secure context. For local development, use `http://localhost:8080`.
- Voter sign-in requires the account's registered passkey; entering a voter ID alone never authenticates an account. Passkeys must be discoverable and enrollment is limited to the server-side session created during registration. There is no ID-only fallback or account recovery flow for accounts without a usable passkey.
- Use synthetic voter IDs, fictional mobile numbers, and other test values only. Registration and voting do not accept or store voter-ID images or other identity documents. The local demo does not verify voter eligibility or identity against an official registry.
- Configure `WEBAUTHN_HOSTNAME` and `WEBAUTHN_ORIGIN` to match the deployed HTTPS domain before using passkeys outside local development.
- The district directory at `src/main/resources/static/data/india-states-districts.json` is from [KTBsomen/Indian-state-district-json](https://github.com/KTBsomen/Indian-state-district-json/tree/eca3f1febe35c7c5fc4c3c9bc78e3438529e4c80), pinned to commit `eca3f1febe35c7c5fc4c3c9bc78e3438529e4c80` (2026-09-20). Its README identifies the Government of India IGOD state/district directory as its source. See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for the required MIT license notice. This dataset is provided for convenience; verify administrative boundaries and names against current official records before operational use. Existing exact generic demo labels such as `North District` are migrated to `Hyderabad, Telangana`; this is a placeholder replacement, not a claim about those records' actual locations.

## 📁 Project Structure

```
election-vote/
├── pom.xml
├── README.md
├── AGENTS.md
└── src/
    ├── main/
    │   ├── java/com/electionvote/
    │   │   ├── ElectionVoteApplication.java
    │   │   ├── config/        (SecurityConfig, WebAuthnConfig)
    │   │   ├── controller/    (PageController, AuthController, WebAuthnController,
    │   │   │                   ElectionController, BallotController, AdminController)
    │   │   ├── model/         (Voter, PasskeyCredential, Election, Candidate,
    │   │   │                   EligibilityRecord, Ballot, VoteReceipt)
    │   │   ├── repository/    (VoterRepository, PasskeyCredentialRepository, etc.)
    │   │   ├── service/       (VoterService, WebAuthnService, ElectionService, VotingService, ResultsService)
    │   │   └── dto/           (LoginRequest, RegistrationRequest, BallotSubmissionDto, etc.)
    │   └── resources/
    │       ├── application.properties
    │       ├── schema.sql
    │       ├── static/
    │       │   ├── css/       (main.css)
    │       │   ├── js/        (webauthn.js, search.js, ballot.js, app.js)
    │       │   ├── vendor/bootstrap/   (bootstrap.min.css, bootstrap.bundle.min.js)
    │       │   ├── favicon.svg
    │       │   └── favicon.ico
    │       └── templates/
    │           ├── fragments/ (header.html, footer.html)
    │           ├── index.html
    │           ├── elections.html          (browse + search results)
    │           ├── election-detail.html
    │           ├── candidate.html
    │           ├── ballot.html             (the "cart")
    │           ├── review.html             (the "checkout")
    │           ├── confirmation.html
    │           ├── my-votes.html           (the "order history")
    │           ├── results.html
    │           ├── register.html
    │           ├── login.html
    │           ├── account.html
    │           ├── how-it-works.html
    │           ├── help.html
    │           ├── contact.html
    │           ├── privacy.html
    │           ├── terms.html
    │           ├── error.html
    │           └── admin/ (dashboard.html, election-form.html, candidates.html, voters.html)
    └── test/java/com/electionvote/   (VotingServiceTest, WebAuthnFlowTest, PageSmokeTest)
```

## 🛠️ Getting Started

### Prerequisites
- JDK 21+
- Apache Maven 3.8+

### Running the Application Locally
```bash
mvn spring-boot:run
```
Access the application at `http://localhost:8080`.

No administrator or voter credentials are seeded. Register a synthetic demo voter through the UI; do not enter real personal information. To create the initial administrator, provide both `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` through a local environment or secret manager for one application startup. The password must be at least 16 characters. The bootstrap is idempotent for an existing administrator; unset the variables after the account has been created. Public administrator registration is disabled. A signed-in administrator can create additional administrator accounts.

For a local PowerShell session, for example:

```powershell
$env:ADMIN_BOOTSTRAP_EMAIL = "admin@example.org"
$securePassword = Read-Host "Enter a unique 16+ character bootstrap password" -AsSecureString
$env:ADMIN_BOOTSTRAP_PASSWORD = (New-Object System.Net.NetworkCredential("", $securePassword)).Password
mvn spring-boot:run
Remove-Item Env:\ADMIN_BOOTSTRAP_EMAIL, Env:\ADMIN_BOOTSTRAP_PASSWORD
Remove-Variable securePassword
```

### Database and Deployment Configuration

The default local profile uses an H2 file database under `data/`; the H2 console is disabled. The PostgreSQL profile requires `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `WEBAUTHN_HOSTNAME`, and `WEBAUTHN_ORIGIN` from the deployment environment and disables the local demo-election seed. Use a secret manager for database credentials, use a least-privilege database account, and never commit `.env` files or real credentials. Production passkeys require a public HTTPS origin whose hostname exactly matches the WebAuthn relying-party ID.

The demo OTP fallback is disabled by default, including in the `demo` profile. To enable it for local testing only, set `SPRING_PROFILES_ACTIVE=demo` and `DEMO_OTP_FALLBACK_ENABLED=true`; do not run it behind a reverse proxy or expose it publicly. Production profiles disable this fallback even if the demo profile is also active.

## Run the test suite

```bash
mvn test
```

See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for third-party attribution.
