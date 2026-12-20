# ClearRupee (v1) — Local-First INR Expense Tracker

**ClearRupee** is a fast, private, offline-first Android expense tracker built with **Kotlin**, **Jetpack Compose**, **Room**, and **Material 3** in a **Fintech Slate with Emerald** design system (Light & Dark mode).

Clone the repository and press **Run** — zero Firebase keys, zero SHA-1 setup, zero sign-in walls, and zero sensitive permissions.

---

## Highlights

- **100% Local-First (Room + DataStore):** Instant startup with Room SQLite (`expenses`, `budgets`) as the single source of truth and DataStore Preferences for theme, biometric lock, and privacy masking.
- **Exact Integer Paise Math:** Every rupee amount is stored as `Long` paise (`₹20.00 = 2000L`) and formatted in Indian numbering (`₹1,24,500.50`) with tabular figures (`tnum`).
- **On-Device Bank & UPI SMS Parser + Share Intent:** Paste or share any HDFC, ICICI, SBI, Axis, Kotak, GPay, PhonePe, Paytm, or BHIM debit alert via Android's Share Sheet (`ACTION_SEND`) or deep link (`clearrupee://add?text=...`). Works 100% offline via a pluggable `PaymentMessageParser` interface.
- **Interactive Animated Donut Chart:** Custom Jetpack Compose `Canvas` donut chart with smooth sweep animation, touch hit-testing, spring slice expansion, halo ring, and animated center `₹` readout.
- **Monthly Category Budgets:** Overall and per-category INR caps with live color-shifting progress bars (Emerald `< 80%`, Amber `80–99%`, Crimson `≥ 100%`).
- **Zero Sensitive Permissions:** No `READ_SMS`, no storage permissions. CSV export uses zero-permission Storage Access Framework (`CreateDocument`).
- **Biometric / Device Lock:** Optional `BiometricPrompt` gate (`BIOMETRIC_STRONG` or `DEVICE_CREDENTIAL`) with configurable auto-lock grace period (`Immediate`, `1 min`, `5 min`).
- **One-Tap Demo Mode:** Load 24 realistic INR transactions spanning two months plus default category budgets from the welcome screen or Settings.

---

## Screenshots

> Add emulator screenshots to `docs/screenshots/` after your first run:
>
> | Overview (Light) | Overview (Dark) | History & Search | Add / Parse SMS |
> | :---: | :---: | :---: | :---: |
> | `overview_light.png` | `overview_dark.png` | `history.png` | `add_sms.png` |

---

## Quick Start (Zero Configuration)

### Prerequisites
- **Android Studio** Ladybug / Meerkat or newer (JDK 17 bundled)
- Android SDK 36 (`compileSdk = 36`, `minSdk = 26`)

### Build & Run
```bash
git clone <your-repo-url>
cd ClearRupee

# Open directly in Android Studio, or build from the command line:
./gradlew assembleDebug
```
*(If cloning without `gradle-wrapper.jar`, either open the folder in Android Studio—which provisions Gradle 8.11.1 automatically—or run `gradle wrapper` once.)*

### Run Unit Tests (JVM + Robolectric)
```bash
./gradlew :app:testDebugUnitTest
```

---

## Testing Share-SMS & Deep Links via `adb`

With an emulator or device connected, trigger the `clearrupee://add` deep link directly:

```bash
adb shell am start -a android.intent.action.VIEW \
  -d "clearrupee://add?text=HDFC%20Bank%3A%20Rs.%20285.50%20debited%20via%20UPI%20to%20Swiggy%20on%2019-Dec."
```

Or test Android's Share Sheet (`ACTION_SEND`):

```bash
adb shell am start -a android.intent.action.SEND -t "text/plain" \
  --es android.intent.extra.TEXT "INR 1,849.00 spent on ICICI Bank Credit Card XX9012 at Amazon India." \
  com.clearrupee.app/.MainActivity
```

---

## Architecture

```text
Android App (Jetpack Compose · Material 3 · Fintech Slate & Emerald)
 ├── BiometricLockScreen (FragmentActivity + BiometricPrompt + Grace Timer)
 ├── Incoming Intent Handler (ACTION_SEND text/plain & clearrupee://add?text=...)
 ├── Adaptive Navigation (NavigationBar on phones · NavigationRail >= 600dp)
 │    ├── OverviewScreen   (Interactive Canvas Donut Chart, Budgets, Recent 5)
 │    ├── HistoryScreen    (Live Search, Category Chips, Sort, Grouped LazyColumn)
 │    └── SettingsScreen   (Budgets Editor, Lock, Theme, SAF CSV Export, Demo Mode)
 ├── Shared AddEditExpenseSheet (Manual Form + Collapsible On-Device SMS Parser)
 ├── MVVM ViewModels (ExpenseViewModel · SettingsViewModel · LockViewModel)
 ├── Domain Layer (InrFormatter · PaymentMessageParser · LocalIndianSmsParser)
 └── Local Data Layer (Room SQLite: expenses & budgets · DataStore · CsvExporter)
```

---

## Signed Release APK & GitHub Release Checklist

1. **Generate a release keystore (keep it out of git):**
   ```bash
   keytool -genkey -v -keystore clearrupee-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias clearrupee
   ```
2. **Create `keystore.properties` in the project root (already gitignored):**
   ```properties
   storeFile=../clearrupee-release.jks
   storePassword=YOUR_STORE_PASSWORD
   keyAlias=clearrupee
   keyPassword=YOUR_KEY_PASSWORD
   ```
3. **Build the signed release APK / AAB:**
   ```bash
   ./gradlew assembleRelease bundleRelease
   ```
4. **Tag & publish a GitHub Release:**
   ```bash
   git tag -a v1.0.0 -m "ClearRupee v1.0.0 — Local-First INR Expense Tracker"
   git push origin v1.0.0
   gh release create v1.0.0 app/build/outputs/apk/release/app-release.apk \
     --title "ClearRupee v1.0.0" \
     --notes "Local-first INR expense tracker with on-device SMS parsing, animated donut chart, monthly budgets, biometric lock, and SAF CSV export."
   ```

---

## Future Work

Because Room repositories and `PaymentMessageParser` are clean interfaces, v2+ features can be layered in without rewriting the UI:

- **Optional Cloud Backup & Sync:** Pluggable Google Sign-In + encrypted Firestore sync behind `ExpenseRepository` / `BudgetRepository`.
- **Optional Notification Listener Auto-Capture:** Opt-in `NotificationListenerService` feeding payment notifications into `PaymentMessageParser`.
- **AI Receipt Scanning & Cloud Fallback Parser:** Optional Gemini-powered implementation of `PaymentMessageParser` for unstructured receipts and multi-item bills.
- **Multi-Month Trends & Insights:** 6-month category velocity charts and recurring bill detection.
