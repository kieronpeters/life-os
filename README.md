# LifeOS

**Your personal life hub.** A polished, glassmorphic Android dashboard that brings
Fitness, Expenses, Reminders and Shopping together with your portfolio, Google
services and an encrypted Drive backup — local-first, offline by default, and
manual in every action that leaves the device.

<p align="center">
  <img src="docs/screenshots/dashboard.png" width="240" alt="LifeOS dashboard" />
  <img src="docs/screenshots/my-day.png" width="240" alt="My Day reminders" />
  <img src="docs/screenshots/portfolio.png" width="240" alt="Portfolio" />
</p>
<p align="center">
  <img src="docs/screenshots/services.png" width="240" alt="Service discovery" />
  <img src="docs/screenshots/approvals-pending.png" width="240" alt="Approvals" />
  <img src="docs/screenshots/dashboard-light.png" width="240" alt="Light theme" />
</p>

*Screenshots captured on the `sm_test` emulator (API 35). More in
[`docs/screenshots/`](docs/screenshots/).*

---

## What it does

| Area | Behaviour |
| --- | --- |
| **Dashboard** | Greeting, quick actions, My Day preview, fitness, portfolio, expenses and shopping cards, sync status and the service strip. |
| **My Day** | Reminders grouped by overdue/today/upcoming/no date, priorities, timed vs all-day items, completion, and handoff actions. |
| **Fitness** | Today's programme day from Form Fitness, per-exercise prescriptions, set logging, weekly volume chart and session history. |
| **Expenses** | Month spend against budget, category breakdown, transaction history, quick add, budget editing. |
| **Shopping** | The My Shopping List model (quantities, four statuses, ordering) with local mirroring and share handoff. |
| **Portfolio** | XTB + Revolut totals, allocation, 30-day snapshot trend, day change and position list. |
| **Services** | Package-based discovery of the four companion apps, Google services and Drive, then explicit linking. |
| **Sync** | One manual pass, per-service outcomes, run history, activity journal, conflicts and offline handling. |
| **Approvals** | Every cross-app change is held until you approve or dismiss it. |
| **Notes** | Local notes, pinning, search, Markdown export to the Drive folder. |
| **Settings** | Name, dark/light/system, four accent palettes, weekly target, budgets, backup folder, passphrase, import. |
| **Onboarding** | Welcome, connect services, import data — each step skippable. |
| **AI assistant** | Present as an explicitly unavailable future feature; off by default. |

## Visual identity

LifeOS uses a purpose-built design system instead of stock Material surfaces:

* **Aurora backdrop** — a deep vertical gradient with three soft light sources.
* **Glass cards** — layered translucent gradients, a 1 dp gradient border and a
  subtle press-scale, all drawn in Compose (`core/design/Glass.kt`).
* **Palettes** — Violet (default), Aurora, Sunset and Emerald, plus light/dark/system.
* **Charts** — a smoothed sparkline with gradient fill, weekly bar series,
  gradient progress tracks and sweep rings, drawn on `Canvas`.
* **Mark** — the three stacked glass layers are vector-drawn at any size and are
  also the adaptive launcher icon.

## Architecture

```
app/src/main/java/com/lifeos/hub
├── core/            design system (theme, glass, charts, logo), dates, network
├── data/
│   ├── local/       Room database, DAOs, entities, first-run seed
│   ├── model/       enums, money and percentage formatting
│   ├── repository/  task, fitness, expense, shopping, portfolio, service, sync, notes
│   └── settings/    SharedPreferences-backed settings store
├── domain/          pure rules: task grouping, budgets, portfolio maths,
│                    shopping normalisation, training week, workout models
├── integration/     package-manager bridge, share/calendar handoffs
├── sync/            catalogue, discovery, engine, connectors, proposals,
│                    backup crypto/service/writer, importers
├── ui/              root shell, navigator, view models, screens, sheets, components
└── di/              hand-wired AppContainer
```

**Local-first**: every write goes to Room first. Sync only moves copies of local
state, and nothing runs in the background — a sync pass is always an explicit tap.

**Manual synchronisation**: `SyncEngine` runs the connectors of linked services,
records a run plus one journal event per service, and reports partial failures
without stopping the rest. Network-dependent connectors are skipped while offline.

**Approved cross-app updates**: `ProposalService` stores a payload, the target
service and a detail line. Approving performs the handoff (a targeted share, or the
calendar composer) and records the outcome; dismissing leaves the local data intact.

**Service discovery**: `DiscoveryEngine` is a pure function over the catalogue and
the installed packages, which makes the rules testable on the JVM.

**Backups**: the encrypted format is `magic | salt | iv | ciphertext` using
PBKDF2-HMAC-SHA256 (120 000 iterations) and AES-256-GCM. Files are written into a
`LifeOS` folder inside a document tree the user picks (Drive, SD card, any
provider). Restore replaces local content in a single transaction.

## Foundations reused from the existing projects

| Project | What LifeOS reuses |
| --- | --- |
| **Form Fitness** (`fitness-app`) | Exercise library shape, programme-day/prescription model, session/set model, weekly plan and volume maths, backup format. |
| **Personal Expenses** (`personalExpensesTracker`) | Category taxonomy, integer-cents money handling, CSV export format (`Date,Type,Category,Amount,Currency,Note`) and budget/report ideas. |
| **Todo Planner** (`todo-planner`) | Due-date rules (`DueDates`/`TaskGrouping`), Room patterns, Compose theme approach, keystore setup. |
| **My Shopping List** (`shopping-list-app`) | v2 schema semantics: text normalisation, quantity clamps (1–99), four statuses, toggle behaviour, ordering. |
| **XTB** (`xtb-trading`, `project-equity`) | Verified account figures and the snapshot-as-report idea; the seeded portfolio mirrors the current XTB/Revolut split. |

## Build

Requirements: JDK 17+ (JDK 21 used here), Android SDK 36 with build-tools 36.0.0.

```bash
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:testDebugUnitTest    # 66 JVM tests
./gradlew :app:assembleRelease      # signed release (keystore/keystore.properties)
./gradlew connectedDebugAndroidTest # device/emulator tests
```

Release signing material lives in `keystore/` (see `keystore/README.md`); without
`keystore.properties` Gradle still builds, it just produces an unsigned release.

## Testing

* **JVM** — money formatting, task grouping/filters, budget maths, portfolio
  maths, shopping rules, dates, discovery, sync engine (fakes for the ledger,
  network and connectors), backup crypto and every import parser: **66 tests**.
* **Instrumented** — Room schema and queries (7), proposal approval including the
  clipboard fallback (8), encrypted backup round-trip (6), import services (3) and
  Compose UI journeys (5): **29 tests**.
* **Manual** — onboarding, sync, offline sync, approval handoff, workout logging,
  expense/shopping/notes edits, CSV import, encrypted Drive-style backup, light
  theme and service discovery, all on the emulator. See
  [`docs/TESTING.md`](docs/TESTING.md) for the matrix and screenshots.

```bash
./gradlew :app:testDebugUnitTest
adb -s emulator-5554 shell am instrument -w -r \
  com.lifeos.hub.debug.test/androidx.test.runner.AndroidJUnitRunner
```

`lintDebug` reports **0 errors** (33 informational warnings). The signed release
APK installs and launches without R8 issues.

## Privacy and limits

* No account, analytics, ads or telemetry. The only network-capable features are
  the Drive writer (through the system document provider) and the calendar
  composer.
* Companion apps are **not** read directly: LifeOS cannot access another app's
  private database. Integration is export/import plus explicit handoff.
* XTB and Revolut are manual imports; no trading permissions, no order placement.
* Backup passphrases are stored in app preferences so the manual sync can write an
  encrypted backup without prompting; the encryption protects the cloud copy, not
  a compromised device. Cross-device restore needs the same passphrase.
* The AI assistant is intentionally absent in this release.

## Roadmap

* Notification delivery for due reminders (needs POST_NOTIFICATIONS scheduling).
* Read-only Google Calendar consent flow.
* Signed cross-device key exchange for restores.
* Curriculum of extra palettes and dashboard layouts.
* Optional AI assistant behind an explicit, revocable setting.
