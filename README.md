<p align="center"><img src="docs/images/hero.png" alt="Home Care: your home's private AI caretaker, shown on three iPhones with an on-device diagnosis, the home inventory and care tasks" width="100%"/></p>

<h1 align="center">Home Care</h1>
<p align="center"><b>Live web app: <a href="https://homecare-apps1.web.app">homecare-apps1.web.app</a></b></p>
<p align="center"><b>Your home's private AI caretaker.</b><br/>
Snap a photo of anything in your home and get an instant, private, on-device diagnosis and care plan.</p>

<p align="center">
  Built for the Firebase <b>#BuildHybridAI</b> hackathon (2026) ·
  Android · iOS · Web ·
  Firebase AI Logic hybrid inference
</p>

---

## Contents

- [Screenshots](#screenshots)
- [Why Home Care](#why-home-care)
- [Features](#features)
- [How hybrid inference is used](#how-hybrid-inference-is-used)
- [Privacy by design](#privacy-by-design)
- [Architecture](#architecture)
- [Getting started](#getting-started)
- [App Check](#app-check)
- [Testing](#testing)
- [For judges](#for-judges)
- [Known limitations](#known-limitations)
- [Pre-existing code and AI assistance](#pre-existing-code-and-ai-assistance)
- [License](#license)

## Why Home Care

Things at home wear out quietly: AC filters, inverter batteries, pipes, the roof, appliances.
Most people don't know whether to clean, repair, replace or call a pro, so they wait until it's
expensive. They also don't want to upload photos of the inside of their home to the cloud.

Home Care runs its AI **on the device first**. That keeps photos private, and the app keeps
working offline, which matters because things often break when the power or the internet is out.
The cloud is used only for text, and only with your consent, for deeper analysis such as
repair-vs-replace cost estimates, upgrade ideas and season checklists.

> **Privacy promise:** Photos of your home never leave your device. Only anonymous text
> descriptions go to the cloud, and only if you allow it.

## Screenshots

<p align="center"><img src="docs/images/gallery-ios.png" alt="iOS screens: on-device diagnosis, Repair or replace advice, a hurricane Season Mode checklist, the care graph and the Privacy Router consent dialog" width="100%"/></p>
<p align="center"><img src="docs/images/gallery-android.png" alt="Android screens: home inventory, care graph, tasks with undo, consent before the cloud and privacy settings" width="100%"/></p>
<p align="center"><img src="docs/images/platforms.png" alt="Home Care on the web, Android and iOS" width="100%"/></p>

The diagnosis, Repair or Replace advice and hurricane checklist on iOS above are real responses
from Apple Foundation Models through Firebase AI Logic, generated on the device. Individual
screenshots are in [docs/screenshots](docs/screenshots).

**Demo video (2:30):** *(YouTube link)*. The script and shot list are in
[docs/demo/VIDEO_SCRIPT.md](docs/demo/VIDEO_SCRIPT.md).

## Features

| Feature | What it does | Inference mode | Android | iOS | Web |
|---|---|---|:-:|:-:|:-:|
| **Scan** | Photo or description → item, condition, severity, one action (monitor / clean / repair / replace / call a pro), urgency, DIY steps, safety note | `PREFER_ON_DEVICE`; photos use `ONLY_ON_DEVICE` | Done | Done | Done |
| **Home inventory** | Label/nameplate photo or text → brand, model, category, year, power info, with a review step | `PREFER_ON_DEVICE` | Done | Done | Done |
| **Maintenance plan** | Up to 6 recurring tasks per item for a tropical, hurricane-prone climate with frequent outages | `PREFER_ON_DEVICE` | Done | Done | Done |
| **Tasks** | Due dates, overdue/today/soon status, done (recurring tasks roll over), snooze | local | Done | Done | Done |
| **Privacy Router** | On-device check for addresses, names, ID numbers, valuables, security or health details before any text goes to the cloud; offers a redacted version | `ONLY_ON_DEVICE` | Done | Done | Done |
| **Repair or Replace?** | From a scan result or any inventory item: recommendation, repair and replacement cost ranges (labeled as estimates, in your currency), up to 3 upgrades that save energy, water or money, and safety notes. Text only | `PREFER_IN_CLOUD` | Done | Done | Done |
| **Season Mode** | Hurricane, rainy season and power-outage checklists (up to 12 steps, high priority first) personalized from the inventory; check steps off or add them to Tasks | `PREFER_IN_CLOUD`, on-device fallback | Done | Done | Done |
| **Remote Config** | `cloud_model_name` picks the cloud model; `cloud_enabled = false` switches every feature to on-device only | n/a | Done | Done | Done |

Every AI result shows which model answered: **On-device** or **Cloud**.

**Interaction details**

- **Onboarding:** three swipeable pages: what the app does, the privacy promise, and the on-device model status with a download button.
- **Scan:** tappable example prompts, a step-by-step progress card while the model works, and an animated result that scrolls into view with haptic feedback.
- **Tasks as a care graph:** your home in the center, items around it and each item's tasks connected to it, colored by status (overdue nodes pulse). Tap a node to highlight its connections and see its history on a timeline (scheduled, completed, snoozed), with actions. A list view keeps swipe right to complete, left to snooze, and an undo bar after every action.
- **History:** every completion, snooze and removal is recorded on the device (Room `task_events`, with a migration from v1), so the app shows recent activity and what was done this month.
- **Maintenance plan:** pick which suggested tasks to schedule before adding them.
- **Repair or Replace?:** a button on every scan result and inventory item. The answer shows
  which option wins, both cost ranges side by side, upgrades and a safety note.
- **Season Mode:** one checklist per season with progress, priority labels and the inventory item
  each step is about. A step added to Tasks is linked to that item in the care graph.
- **Nothing is lost:** drafts, AI requests in progress, unsaved results, checklists and the open
  tab are saved on the device. Leaving a screen or closing the app never loses work; a request
  that was running resumes on the next launch.
- **Settings:** saved on the device (DataStore on mobile, localStorage on the web). A debug panel
(Settings → *Show AI debug panel*) logs the source and latency of each call.

## How hybrid inference is used

All three apps call **Firebase AI Logic** at runtime with hybrid inference. The cloud model is
Gemini through the Gemini Developer API backend (default `gemini-3.5-flash-lite`).

| | Android | iOS | Web |
|---|---|---|---|
| **On-device model** | Gemini Nano (AICore / ML Kit Prompt API) | Apple Foundation Models (Apple Intelligence) | Gemini Nano in Chrome (Prompt API) |
| **SDK** | `firebase-ai` 18.2.0 + `firebase-ai-ondevice` 16.0.0-beta08 | `FirebaseAILogic` ≥ 12.13 (SPM) | `firebase/ai` (JS SDK) |
| **Modes** | `OnDeviceConfig(mode = InferenceMode.…)` | `.hybridModel(primary:secondary:)`, `.systemModel()`, `.geminiModel(name:)` | `getGenerativeModel(ai, { mode: InferenceMode.… })` |
| **Structured output** | `@Generable` schemas + KSP → `generateObject()` | JSON shape in the prompt (hybrid structured output isn't public on iOS yet) | Same JSON Schema as `responseJsonSchema` (cloud) and `responseConstraint` (on-device) |
| **Photos** | One `Bitmap`, on-device | Apple Vision turns the photo into text on the device; the model only sees text | Inline JPEG/PNG |
| **Which model answered** | `response.inferenceSource` | `rawResponse.modelVersion` | `response.inferenceSource` |
| **Implementation** | [`AndroidAiEngine.kt`](androidApp/src/main/java/com/homecare/app/androidapp/ai/AndroidAiEngine.kt) | [`SwiftAiEngine.swift`](iosApp/iosApp/SwiftAiEngine.swift) | [`webAiEngine.ts`](web/src/ai/webAiEngine.ts) |

Each feature picks its mode in shared code:

- **Scan, Inventory, Maintenance plan:** `PREFER_ON_DEVICE`. A request that includes a photo is
  sent with `ONLY_ON_DEVICE`, so the SDK can never fall back to the cloud with it, unless the user
  turns on *Allow photos to the cloud* in Settings.
- **Privacy Router:** `ONLY_ON_DEVICE`. If the on-device model is unavailable, the text is treated
  as sensitive unless the user explicitly overrides.
- **Repair or Replace, Season Mode:** `PREFER_IN_CLOUD`. Text only, sent after the Privacy Router
  check and the user's consent. Repair or Replace sends a one-line description of the problem
  (never the photo); Season Mode sends item names, categories and ages only. If the user keeps
  the text on the device, the request runs `ONLY_ON_DEVICE` when an on-device model is available.

**Remote Config** (template in [`remoteconfig.template.json`](remoteconfig.template.json),
deployed with `firebase deploy --only remoteconfig`):

| Key | Default | Effect |
|---|---|---|
| `cloud_model_name` | `gemini-3.5-flash-lite` | Cloud model for every platform, sent with each request |
| `cloud_enabled` | `true` | `false` forces `ONLY_ON_DEVICE` everywhere, like the user's *On-device only* setting |

The defaults are built in, so the apps work offline and before the first fetch.

On-device constraints are designed in: single-turn requests only, short system instructions,
small flat schemas, and capped arrays (max 5 steps, 6 plan tasks, 12 checklist items). Android
retries `BUSY` quota errors with exponential backoff. Every response is validated against the
schema; an invalid answer is retried once with *"Return valid JSON only."*, then a friendly error
is shown.

## Design

- **Native navigation on iOS.** [Calf](https://github.com/MohamedRejeb/Calf) (Compose Adaptive Look & Feel)
  renders the real UIKit `UITabBar` and `UINavigationBar` from shared Compose code, so iOS 26+ gets
  Liquid Glass bars, alerts (`UIAlertController` for cloud consent) and switches. Android uses
  Material 3 equivalents. See [`HomeCareShell.kt`](features/scan/presentation/src/commonMain/kotlin/com/homecare/app/feature_scan_presentation/shell/HomeCareShell.kt).
- **Calm, typographic UI.** Manrope type, a deep green primary (`#1F6F5C`) on warm off-white,
  grouped sections with hairline borders, and tinted status chips. No emoji or decorative icons;
  only the native iOS tab bar uses SF Symbols, as native tab bars do.
- **Same design language on the web**, with a sidebar on desktop and a bottom bar on mobile.

## Privacy by design

```mermaid
flowchart TD
    A[User request] --> B{Includes a photo?}
    B -- yes --> C{Photos to cloud enabled?}
    C -- no --> D[ONLY_ON_DEVICE<br/>never leaves the device]
    C -- yes --> E[PREFER_ON_DEVICE]
    B -- no, text --> F{On-device model available?}
    F -- yes --> D
    F -- no --> G{AI preference}
    G -- On-device only --> H[Blocked<br/>nothing is sent]
    G -- Auto / Cloud allowed --> I[Privacy Router<br/>on-device classifier]
    I --> J{Verdict}
    J -- safe + Cloud allowed --> K[Send text to cloud]
    J -- safe --> L[Consent dialog]
    J -- sensitive --> M[Consent dialog<br/>offers redacted text]
    J -- unverified --> N[Consent dialog<br/>treated as sensitive]
    L & M & N -- Send --> K
    L & M & N -- Keep on device --> O[Kept on device]
```

- Photos are never stored. The inventory and tasks are text only and live in a local Room
  database, so they work offline.
- On iOS the photo never reaches any model: Apple Vision describes it on the device and only that
  description is used.
- The only things that can go to the cloud are text descriptions the user has seen and approved.

## Architecture

Android and iOS share one Kotlin Multiplatform codebase: the UI, domain logic, prompts and storage
are all shared. Only the AI engine is platform-specific, because each platform has its own
on-device model and SDK. The web app is a separate React app with the same UX and the same prompts.

```mermaid
flowchart LR
    subgraph Shared["Kotlin Multiplatform (Android + iOS)"]
        UI["presentation<br/>Compose Multiplatform screens<br/>MVI ViewModels"]
        DOM["domain<br/>models · prompts · AiEngine interface<br/>Privacy Router · CloudGate · scheduling"]
        DATA["data<br/>Room repository (offline, text only)"]
        UI --> DOM
        DATA --> DOM
    end

    subgraph Android["androidApp"]
        AE["AndroidAiEngine<br/>firebase-ai + firebase-ai-ondevice<br/>Gemini Nano ⇄ Gemini"]
    end

    subgraph iOS["iosApp (Swift)"]
        SE["SwiftAiEngine<br/>FirebaseAILogic + Apple Vision<br/>Foundation Models ⇄ Gemini"]
    end

    subgraph Web["web (React + Vite)"]
        WE["webAiEngine.ts<br/>firebase/ai<br/>Gemini Nano in Chrome ⇄ Gemini"]
    end

    AE -- implements AiEngine --> DOM
    SE -- IosAiBridge → IosAiEngine --> DOM
    P[["prompts/prompts.json<br/>prompts/schemas.json"]] -. generated into .-> DOM
    P -. imported by .-> WE
    AE & SE & WE --> FB[("Firebase AI Logic<br/>+ App Check")]
```

### Repository layout

```text
androidApp/            Android app: AndroidAiEngine, @Generable schemas, App Check per build type
composeApp/            Shared app shell: Koin setup, navigation, iOS entry point and IosAiEngine
features/
  scan/                Home Care feature module
    domain/            Models, prompts (single source of truth), AiEngine interface,
                       StructuredAi (validate + retry), Privacy Router, CloudGate,
                       TaskScheduler, settings, demo home
    data/              RoomHomeRepository
    presentation/      Scan, My Home, Tasks, Seasons, Settings screens and bottom navigation
  database/            Room database (items, tasks)
  core/ navigation/ locale/ resources/ notifications/ remote_config/ analytics/ purchases/
                       Infrastructure modules from the KMP Starter Template
starter/               Shared KMP utilities and UI kit (from the template)
iosApp/                Xcode project: SwiftUI host, SwiftAiEngine, App Check setup
web/                   React + Vite + TypeScript + Tailwind app (Firebase Hosting)
  src/ai/              webAiEngine.ts (firebase/ai hybrid), shared types
  src/domain/          TypeScript port of the shared rules: StructuredAi, Privacy Router,
                       CloudGate, scheduler, demo home
  src/store/           Local-first store (localStorage, text only)
  src/pages/           Onboarding, Scan, My Home, Tasks, Seasons, Settings
prompts/               prompts.json (templates, limits, JSON shapes) and schemas.json
                       (JSON Schemas): the single source of truth for every platform
firebase.json          Hosting (serves web/dist) and Remote Config deploy configuration
remoteconfig.template.json  Remote Config parameters (cloud model name, cloud kill switch)
```

### One set of prompts for every platform

Prompt templates, limits and JSON shapes live in [`prompts/prompts.json`](prompts/prompts.json);
JSON Schemas live in [`prompts/schemas.json`](prompts/schemas.json).

- **Kotlin (Android + iOS):** the `generatePrompts` Gradle task in `features/scan/domain` turns
  `prompts.json` into `PromptTemplates.kt` at build time. `Prompts.kt` fills the placeholders.
- **Web:** imports both files directly (`web/src/domain/prompts.ts`, `web/src/ai/webAiEngine.ts`).
- **Android structured output** needs compile-time `@Generable` classes
  ([`Schemas.kt`](androidApp/src/main/java/com/homecare/app/androidapp/ai/Schemas.kt)), which mirror
  `schemas.json`.

### Why the AI engine is injected

The shared code depends only on a small interface:

```kotlin
interface AiEngine {
    suspend fun onDeviceStatus(): OnDeviceStatus
    fun downloadOnDeviceModel(): Flow<DownloadProgress>
    suspend fun generate(request: AiRequest): AiResult<String> // task, prompt, image, mode, temperature
}
```

Each platform provides it through Koin at startup:

- **Android:** `MyApplication` registers `AndroidAiEngine`.
- **iOS:** Kotlin/Native can't call Swift-only APIs such as `FirebaseAILogic` and Foundation
  Models, and Swift can't implement Kotlin `suspend` functions. So Swift implements a
  callback-based `IosAiBridge` (`SwiftAiEngine`), which `IosAiEngine` adapts to `AiEngine`.
  `ContentView.swift` passes it to `mainViewController(aiBridge:)`.

Prompts, modes, privacy rules, validation and retries all live in shared code, so the behavior is
the same on both platforms.

## Getting started

### Prerequisites

| Tool | Version |
|---|---|
| JDK | 17 (e.g. `brew install openjdk@17`) |
| Android Studio | Latest stable, with the Kotlin Multiplatform plugin |
| Xcode | 26 or newer (tested with 27.2) |
| Node.js | 18 or newer (web) |
| Firebase project | **AI Logic** (Gemini Developer API) and **App Check** enabled |

### 1. Firebase configuration (never committed)

1. Create a Firebase project and enable **Firebase AI Logic** with the **Gemini Developer API**.
2. Register the apps:
   - Android package: `com.remeodev.homecareapp`
   - iOS bundle ID: `com.remeodev.homecareapp`
   - A Web app
3. Put the config files in place. Each one has a committed `.example` template:

| Platform | File | Template |
|---|---|---|
| Android | `androidApp/google-services.json` | `androidApp/google-services.json.example` |
| iOS | `iosApp/iosApp/GoogleService-Info.plist` | `iosApp/iosApp/GoogleService-Info.plist.example` |
| Web | `web/.env.local` | `web/.env.example` |
| Hosting | `.firebaserc` | `.firebaserc.example` |

### 2. Android

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew :androidApp:installDebug
```

- minSdk 26. On-device inference needs a
  [supported device](https://developers.google.com/ml-kit/genai#prompt-device), and the app must be
  in the foreground.
- If the Scan screen says the model is downloadable, tap **Download on-device model**.

### 3. iOS

1. Open `iosApp/iosApp.xcodeproj` in Xcode and wait for Swift packages to resolve.
2. Make sure Xcode can find JDK 17. Its build phase runs Gradle to build the shared framework.
3. Choose an Apple Silicon simulator or a device and run. From the command line, build with
   `ARCHS=arm64` (the shared Kotlin framework has no Intel simulator slice).
4. On-device inference needs iOS 26+ with **Apple Intelligence** enabled. On a Mac with Apple
   Intelligence, the simulator can use it too. Elsewhere the app uses the cloud model, with consent.

### 4. Web

```bash
cd web
npm install
npm run dev        # http://localhost:5173
npm run deploy     # build + firebase deploy --only hosting
```

On-device inference needs desktop Chrome 139 or newer with
`chrome://flags/#prompt-api-for-gemini-nano-multimodal-input` set to **Enabled**. Without it, the
app falls back to the cloud model (text only, with consent). The onboarding and the Scan screen
show the model status, the flag instructions and a **Download on-device model** button with
progress (`initializeDeviceModel()` runs after the click, as Chrome requires).

Without `web/.env.local` the app still runs: inventory, tasks and the demo home work, and a
banner explains that AI calls need Firebase.

## App Check

App Check is required for Firebase AI Logic and is enabled on every platform.

| Platform | Debug builds | Release builds |
|---|---|---|
| Android | `DebugAppCheckProviderFactory` ([debug source set](androidApp/src/debug/java/com/homecare/app/androidapp/AppCheckInstaller.kt)) | Play Integrity |
| iOS | `AppCheckDebugProviderFactory` ([iOSApp.swift](iosApp/iosApp/iOSApp.swift)) | App Attest |
| Web | Debug token (`self.FIREBASE_APPCHECK_DEBUG_TOKEN`) | reCAPTCHA Enterprise |

To register a debug token:

1. Run the app once and copy the token:
   - **Android:** Logcat shows `DebugAppCheckProvider: Enter this debug secret into the allow list in the Firebase Console for your project: <token>`
   - **iOS:** the Xcode console shows `[AppCheckCore][I-GAC004001] App Check debug token: '<token>'`
   - **Web:** the DevTools console shows `AppCheck debug token: "<token>"`. Put it in
     `VITE_APPCHECK_DEBUG_TOKEN` to reuse it across browsers.
2. In the Firebase console, open **Security → App Check → Apps**, then **⋮ → Manage debug tokens**,
   and add it.

## Testing

```bash
# Shared domain tests: scheduler, JSON parsers, retry, privacy rules
./gradlew :features:scan:domain:iosSimulatorArm64Test
```

**iOS engine smoke test:** a debug build launched with `-aiSelfTest` sends one `ONLY_ON_DEVICE`
diagnosis through `SwiftAiEngine` and prints the source, latency and JSON. On a Mac with Apple
Intelligence the simulator can run Foundation Models:

```bash
xcrun simctl launch --console-pty booted com.remeodev.homecareapp -aiSelfTest
# [AiSelfTest] source=ON_DEVICE latency=5989ms
# [AiSelfTest] {"item":"Air conditioning unit", "action":"call_pro", ...}
```

**Screenshot mode (iOS):** launch arguments open a tab with the sample home and can auto-run a
scan, which is how the images in this README were produced:

```bash
xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcTab TASKS
xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcTab SCAN -hcScanText "The AC unit drips water and smells musty"
# Season Mode and Repair or Replace on the on-device model:
xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcOnDeviceOnly -hcTab SEASONS -hcSeason HURRICANE
xcrun simctl launch booted com.remeodev.homecareapp -hcScreenshot -hcOnDeviceOnly -hcTab HOME -hcRepair
```

**Offline test:** turn on airplane mode on a device with an on-device model. Scan, Inventory,
Tasks and the Privacy Router keep working; cloud-only features say why they're unavailable.

## For judges

1. Open the web app at [homecare-apps1.web.app](https://homecare-apps1.web.app) in desktop Chrome. It works without the flag, using the
   cloud fallback.
2. In **My Home**, tap **Load sample home** to get an AC unit, fridge, water heater, inverter and
   batteries, water tank and roof, with realistic due dates.
3. In **Scan**, describe a problem (for example *"AC drips water and smells musty"*) or pick a
   photo. Watch the **On-device / Cloud** label on the result.
4. Try a description that includes an address. The Privacy Router flags it and offers a redacted
   version before anything is sent.
5. On a scan result or an item in **My Home**, tap **Repair or replace?** to compare costs and
   see upgrade ideas. Only a one-line text description is used, after your consent.
6. In **Seasons**, pick *Hurricane*, *Rainy season* or *Power outage* and tap **Create checklist**.
   Check steps off, or add one to Tasks and find it in the care graph.
7. Close the tab in the middle of a request and open the app again: it continues where it left off.
8. Turn on **Settings → Show AI debug panel** to see the source and latency of each call.

## Known limitations

- Hybrid inference in Firebase AI Logic is **experimental / public preview** on all platforms,
  and the APIs may change.
- **Android:** Gemini Nano runs only on supported devices and only in the foreground. On-device
  output is validated for English (and Korean), so AI answers in Spanish may be lower quality
  on-device.
- **iOS:** Foundation Models needs iOS 26 and Apple Intelligence. Hybrid structured output isn't
  public yet, so the JSON shape is described in the prompt and validated in shared code. In the
  simulator, Apple's default guardrail classifier fails, so simulator builds use the permissive
  guardrail setting; devices use the default.
- **Web:** on-device inference needs desktop Chrome 139 or newer with a flag; the model download
  can take several minutes.

## Pre-existing code and AI assistance

- The Kotlin Multiplatform scaffolding was generated with the
  [KMP Starter Template](https://github.com/DevAtrii/Kmp-Starter-Template) CLI
  (`@devatrii/starter`). Template files remain under the template's KS-1.0 license; see
  [NOTICE](NOTICE) and [third_party/LICENSE-KMP-STARTER.md](third_party/LICENSE-KMP-STARTER.md).
  Its RevenueCat and Mixpanel modules are compiled but never initialized.
- AI coding assistants (Claude Code) were used during development.

## License

Original Home Care code is licensed under the [Apache License 2.0](LICENSE). Files derived from
the KMP Starter Template keep their original license; see [NOTICE](NOTICE).
