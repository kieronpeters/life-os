# Testing LifeOS

## Environment

| Item | Value |
| --- | --- |
| Host | Windows 11 |
| JDK | Eclipse Adoptium 21.0.13 |
| Gradle | 8.14.3 (wrapper) |
| AGP / Kotlin / KSP | 8.13.2 / 2.2.21 / 2.2.21-2.0.4 |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 |
| Emulator | `sm_test` — API 35, x86_64, Google APIs |
| Compose BOM | 2025.09.01 |

The emulator had the four companion apps installed (`com.todoplanner`,
`com.personalexpenses.tracker`, `io.github.kieronpeters.shoppinglist`,
`com.google.android.calendar`, `com.google.android.apps.docs`), so discovery
exercised both the “detected” and “app not installed — local mirror” branches
(Form Fitness was absent).

## Automated tests

### JVM unit tests — 66

| Suite | Covers |
| --- | --- |
| `MoneyTest` | euro formatting, grouping, signed deltas, minor-unit conversion, percentages |
| `TaskGroupingTest` | overdue/dated/undated/completed ordering, filters, due labels |
| `BudgetMathTest` | remaining/overage, near-limit threshold, zero-budget safety, category sorting, monthly pace |
| `PortfolioMathTest` | provider split, day change fraction, empty safety, window delta, series order, allocation |
| `ShoppingRulesTest` | text normalisation, quantity clamps, toggle semantics, legacy keys, summaries |
| `DiscoveryEngineTest` | companion detection, Google variants, Drive, brokers, assistant, scan/link interaction |
| `SyncEngineTest` | success aggregation, offline skipping, failure isolation, unlinked services, scoped runs, empty catalogue |
| `BackupCryptoTest` | AES-GCM round-trip, fresh salt/IV, wrong passphrase, tampering, truncation, empty passphrase |
| `ImportParsersTest` | CSV quoting, US/EU dates, category mapping, shopping JSON, Form Fitness bundle, malformed input |
| `DatesTest` | greeting boundaries, relative labels, week/month ranges, timed vs all-day labels |

```bash
./gradlew :app:testDebugUnitTest
```

Result: **66 tests, 0 failures** (`app/build/reports/tests/testDebugUnitTest/index.html`).

### Instrumented tests — 29

Run against the emulator only (avoids touching a connected phone):

```bash
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w -r \
  com.lifeos.hub.debug.test/androidx.test.runner.AndroidJUnitRunner
```

| Suite | Tests | Result |
| --- | --- | --- |
| `LifeOsDatabaseTest` | 7 | OK |
| `ProposalApprovalTest` | 8 | OK |
| `BackupRestoreTest` | 6 | OK |
| `ImportServiceTest` | 3 | OK |
| `AppUiTest` (Compose) | 5 | OK |

Coverage highlights:

* Seed creates 9 tasks, 10 expenses, 5 shopping items, 6 holdings, 30 snapshots,
  3 notes, 9 services, 5 programme days, 24 exercises and 3 sessions; seeding twice
  does not duplicate.
* Expense sums are month-scoped and split by kind.
* Approval records `applied` plus a journal event; a missing app keeps the local
  copy; the clipboard fallback is used when sharing is unsupported; a failed
  handoff is `failed`; rejection never shares; approving twice does not re-apply.
* Encrypted backups restore every record after tables are cleared; a wrong
  passphrase leaves the database untouched; plain JSON backups are readable;
  foreign JSON is rejected.
* Imports are idempotent for CSV, shopping JSON and Form Fitness sessions, and
  keep normalisation/clamping rules.
* Compose journeys: dashboard and navigation, add reminder, Services/Sync tabs,
  Settings → Back, Fitness screen.

## Manual verification on the emulator

| Flow | Result | Evidence |
| --- | --- | --- |
| Onboarding (3 steps, all skippable) | Works, state persists | `onboarding-*.png` |
| Dashboard cards, quick actions, greeting | Works | `dashboard.png` |
| Sync all (7 linked services) | `Synced 7 of 8 services · 2 changes applied`; Drive reported not linked, assistant never synced | `sync-after.png`, `sync-activity.png` |
| Approval → clipboard handoff | Journal: “Team meeting — Copied to the clipboard — paste it into Todo Planner”; Todo Planner opened | `approvals-pending.png`, `sync-activity.png` |
| Offline sync | Banner shown; Google reported “Waiting for a network connection — local changes are safe”, local services still synced | `sync-offline.png` |
| Workout logging | Started Upper Body, logged a set (1/4, 480 kg), finished; week volume rose 36.6k → 37.1k kg | `fitness-session.png`, `fitness-finished.png` |
| Expense add | Added €12.50; month total updated to €1,261.40 | `expenses.png`, `expenses-added.png` |
| Shopping add + toggle | Added “Oat milk”, toggled to Bought; summary 4 to buy · 2 of 6 collected | `shopping.png`, `shopping-toggled.png` |
| CSV import via system picker | Imported 2 rows from `lifeos-import.csv`; second attempt reported “already imported” | `import-report.png` |
| Encrypted Drive-style backup | Chose `Download/LifeOSBackups`, saved passphrase, wrote `lifeos-backup-20261210-1120.json.enc` (20 333 bytes) | `settings-backup.png` |
| Notes create | “Weekly planning” saved and listed | `notes-created.png` |
| Theme + palette | Light/dark switch and four accent palettes render correctly | `dashboard-light.png` |
| Service discovery | Real device packages detected; Form Fitness shows “app not installed · local mirror” | `services-scanned.png` |
| Release APK | Installed and launched; R8 does not break Room, Gson or Compose | manual |

### Screenshot capture

`tools/capture-screenshots.ps1` and `tools/ui-helpers.ps1` document the exact
adb/uiautomator steps used for the review walkthrough. They are developer tools,
not part of the app build.

## Build checks

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease     # signed with keystore/keystore.properties
./gradlew :app:lintDebug
```

`lintVitalRelease` initially failed because `backup_rules.xml` excluded a path it
had not included; the rule was removed and the release build now passes. Remaining
lint findings are informational (unused parameters/imports) and do not fail.

## Physical device verification

The signed 1.0.0 release was installed over wireless adb on a Samsung Galaxy
S23 Ultra (`SM_S918B`, Android 17 / API 37, 1080×2316 at 450 dpi) with the real
companion apps installed: Form Fitness, Personal Expenses, Todo Planner,
My Shopping List, Google Calendar, Samsung Calendar and Google Drive.

| Check | Result |
| --- | --- |
| Install and launch | Release APK installs; onboarding and dashboard render correctly; no crashes in logcat |
| Service discovery | 6 of 9 detected: all four companion apps, Google services and Drive; XTB/Revolut correctly report “Manual import · no trading access” |
| Open a companion app | “Open app” on Form Fitness foregrounded `com.kieronpeters.form` and returned cleanly |
| Reminder handoff | Approved “Team meeting” → Todo Planner opened; journal recorded “Copied to the clipboard — paste it into Todo Planner” (the planner declares no share receiver) |
| Calendar handoff | Approved “Gym — Upper Body” → Samsung Calendar event composer opened prefilled (title, 16:30–17:30, account); cancelled without saving |
| Sync against the real apps | `7 services synced · 2 changes applied`, “Last run succeeded”; per-service messages came from live local mirrors (`8 open reminders · 3 due today · 1 overdue · app detected`, `5 items · 4 to buy`, etc.) |

Phone screenshots are intentionally not committed because they contain the
device owner’s name/account; the emulator screenshots above are the public
evidence set. The phone was left with LifeOS installed and the app open.

## Known limitations of the suite

* UI tests run against the real app database and add one reminder titled
  “Automation test reminder”; clearing app data resets content.
* Compose tests assert on visible text/content descriptions, so wording changes
  require assertion updates.
* The emulator is software-rendered; tests use `waitUntil` rather than fixed sleeps.
* The Storage Access Framework picker is system UI and is not covered by
  instrumented tests; it was exercised manually (see table) and the crypto/restore
  path is covered by `BackupCryptoTest` and `BackupRestoreTest`.
* No test asserts real Drive latency or Drive-specific quota errors.
