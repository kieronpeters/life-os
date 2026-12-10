# LifeOS architecture

This document describes how the app is put together and why the boundaries sit
where they do. It is written to be useful when changing the code, not just as an
overview.

## 1. Layers

```
┌─────────────────────────────────────────────────────────────┐
│ ui/         Compose screens, sheets, navigator, view models │
├─────────────────────────────────────────────────────────────┤
│ domain/     pure rules (no Android types)                    │
├─────────────────────────────────────────────────────────────┤
│ data/       Room entities + DAOs, repositories, settings    │
│ sync/       discovery, engine, connectors, proposals,       │
│             backup, importers                               │
│ integration/package manager + intents                       │
├─────────────────────────────────────────────────────────────┤
│ di/         AppContainer (hand-wired graph)                 │
└─────────────────────────────────────────────────────────────┘
```

* **UI never writes to Room directly.** Screens call a repository or a view model
  action; view models own the coroutine scope and refresh the snapshot they expose.
* **domain/ has no Android dependencies.** `TaskGrouping`, `BudgetMath`,
  `PortfolioMath`, `ShoppingRules` and `FitnessMath` are plain Kotlin and are
  covered by JVM tests.
* **sync/ depends on interfaces, not Android.** `SyncLedger`, `SyncConnector`,
  `NetworkMonitor` and `CompanionBridge` are interfaces; Room, ConnectivityManager
  and PackageManager provide the implementations in `di/AppContainer`.
* **State is snapshots, not event streams.** Each screen’s view model exposes one
  immutable state class. Room remains the source of truth; the view model calls
  `refresh()` after actions and on entry.

## 2. Data model (Room, version 1)

| Table | Purpose |
| --- | --- |
| `tasks` | Reminders: title, notes, dueAt, allDay, done, priority, list, origin, source service. |
| `exercises`, `program_days`, `program_exercises` | The training programme imported in shape from Form Fitness. |
| `workout_sessions`, `workout_sets` | Logged sessions and their sets; volume/reps/sets are denormalised for fast charts. |
| `expenses`, `budgets` | Money in/out in integer minor units, plus monthly and per-category limits. |
| `shopping_items` | Text, quantity, status (`to-buy`, `bought`, `substituted`, `skipped`), external id. |
| `holdings`, `portfolio_snapshots` | Broker positions and dated valuations. |
| `services` | Registry: kind, status, package, detected flag, version, last sync/outcome. |
| `sync_runs`, `sync_events`, `conflicts` | Manual sync history and journal. |
| `proposals` | Cross-app changes awaiting approval with payload and outcome. |
| `notes`, `meta` | Local notes and bootstrap/settings metadata. |

Indices exist for every column used by an ordered or filtered query (`dueAt`,
`occurredAt`, `status`, `takenAt`, `startedAt`, …). Amounts are `Long` cents so no
floating-point drift can reach storage.

## 3. Sync

```
User taps Sync
   │
   ▼
SyncEngine.run(scope)
   ├─ ledger.startRun(scope, "manual", now)          → sync_runs row
   ├─ services = ledger.services()                   → catalogue snapshot
   ├─ for each connector (catalogue order):
   │     ├─ service missing            → FAILED
   │     ├─ status != connected        → NOT_CONNECTED
   │     ├─ needs network && offline   → SKIPPED_OFFLINE
   │     └─ else connector.run(ctx)    → SUCCESS / NEEDS_ATTENTION / FAILED
   │           └─ ledger.markService + ledger.recordEvent
   ├─ aggregate outcome (failures dominate, then success, then offline)
   └─ ledger.finishRun(summary, changes, servicesSynced)
```

Connectors in this release:

| Service | Connector behaviour |
| --- | --- |
| Reminders | Reports open/due-today/overdue counts and whether the app is present. |
| Fitness | Repairs missing session totals from logged sets; reports today's plan and week sessions. |
| Expenses | Recomputes this month's spend against the budget. |
| Shopping | Reports total and open item counts. |
| Google | Checks that a calendar composer is available (network-gated). |
| Drive | Writes the encrypted backup into the chosen folder (network-gated). |
| XTB / Revolut | Writes a valuation snapshot when the value changed. |

Network gating is explicit: offline runs never half-apply. Every service receives a
journal event even when it was skipped, so the Sync screen can explain itself.

## 4. Approved cross-app updates

```
Create/edit in LifeOS ──► local Room row (immediately usable)
        │
        └─ optional "send to companion" ──► proposals row (PENDING)
                                                │
                          Approvals screen ─────┤
                                                ├─ Approve → handoff → APPLIED / FAILED
                                                └─ Dismiss → REJECTED
```

Handoffs use only public Android surfaces:

* **Reminders** → targeted `ACTION_SEND` share to `com.todoplanner` (or the share
  sheet when it cannot receive directly); if the app is absent the change stays in
  the local mirror and the outcome says so.
* **Calendar** → `ACTION_INSERT` with `CalendarContract.Events` extras, which opens
  the calendar composer pre-filled. LifeOS never requests read access.
* **Shopping share** → `ACTION_SEND` of the current list.
* **Expense / shopping proposals** remain local mirror operations and are recorded
  as such.

Nothing in the app reads another application’s private storage: Android does not
allow it, and the product does not pretend otherwise.

## 5. Discovery

`DiscoveryEngine.evaluate(catalogue, installed)` is pure. For each entry it reports
`detected`, the package version (when available) and a human note. `statusAfterScan`
defines how a fresh scan interacts with the user’s choices:

* a **connected** service stays connected even if the app disappears (the local
  mirror is still valid, the UI annotates it);
* a **detected** companion app becomes “detected” rather than silently linked;
* an assistant entry is always unavailable.

## 6. Backup format

```
LIOS1 | salt (16) | iv (12) | AES-256-GCM ciphertext+tag
key = PBKDF2-HMAC-SHA256(passphrase, salt, 120_000, 256 bits)
```

Plain JSON backups are also supported (encryption toggle off). The payload is a
`BackupFile` with `format`, `version`, `createdAt`, `appVersion` and a snapshot of
tasks, expenses, budgets, shopping items, notes, holdings, portfolio snapshots,
sessions and sets. Restore validates the format marker, decrypts, then replaces
content in one `withTransaction` block. Wrong passphrases and tampered bytes fail
GCM authentication before anything is written.

The writer uses the Storage Access Framework (`ACTION_OPEN_DOCUMENT_TREE` +
`DocumentFile`), so Drive is one provider among others and no OAuth client is
needed. The passphrase is stored in app preferences so manual sync can write an
encrypted backup without a prompt; this protects the cloud copy, not a compromised
device.

## 7. Importers

| Source | Format | Rules |
| --- | --- | --- |
| Personal Expenses | CSV `Date,Type,Category,Amount,Currency,Note` | ISO/US/EU dates, quoted fields, category mapping, SHA-1 external ids, idempotent. |
| My Shopping List | JSON v2 `{version, items[]}` or bare array | Text/category normalisation, quantity clamp, duplicate ids skipped. |
| Form Fitness | `ExportBundle` JSON (`state.sessions[]`) | Completed and abandoned sessions imported; incomplete sets skipped; volume recomputed. |

All parsers are tolerant: a malformed row is counted as skipped and the rest still
imports. Parsers themselves are pure functions (`ImportParsers`) with their own
tests; `ImportService` adds Room persistence and de-duplication.

## 8. Design system

`core/design/Theme.kt` owns every colour token (`LifeOsColors`), the four accent
palettes and typography. `Glass.kt` provides the aurora backdrop, glass cards,
pills, chips, banners and headers. `Charts.kt` draws the sparkline, bars, progress
and ring with `Canvas`. Screens never hardcode colours; they read the tokens from
`LocalLifeOsColors` and the accent from `LocalLifeOsAccent`.

The app is edge-to-edge: screens apply `statusBarsPadding()` and reserve
`BottomNavSpace` for the floating glass navigation bar.

## 9. Testing boundaries

* Pure logic → JVM tests (fast, deterministic).
* Room schema/queries and the approval/backup services → instrumented tests with
  in-memory databases.
* Navigation and primary journeys → Compose UI tests launching `MainActivity`.
* The build itself is a check: `assembleDebug`, `assembleDebugAndroidTest`,
  `assembleRelease`, `lint`.

## 10. Deliberate non-goals

* Background sync and push. The product promise is manual.
* Reading companion-app databases.
* Trading or brokerage authentication.
* An AI assistant in this release (the switch is present and inert by design).
