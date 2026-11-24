# 🏠 Home Care — your home's private AI caretaker

> Built for the Firebase **#BuildHybridAI** hackathon (2026).
> Status: 🚧 work in progress — Android: Scan, Inventory, Tasks and Privacy Router done; iOS and Web in progress.

Snap a photo of anything in your home (an AC filter, inverter batteries, a pipe, the roof) and get an
instant, **private, on-device** diagnosis and care plan. It works offline, which matters because
things tend to break when the power or internet is out. The cloud is only used, **with your
consent**, for deeper analysis like repair-vs-replace cost estimates, upgrade ideas and how-to guides.

> 🔒 **Privacy promise:** Photos of your home never leave your device. Only anonymous text
> descriptions go to the cloud, and only if you allow it.

## Features (MVP)

| Feature | Inference mode | Status |
|---|---|---|
| Scan (photo → diagnosis) | `PREFER_ON_DEVICE` (photo uses `ONLY_ON_DEVICE` unless photos-to-cloud is enabled) | ✅ Android |
| Home inventory (label → item) | `PREFER_ON_DEVICE` | ✅ Android |
| Maintenance plan + recurring tasks | `PREFER_ON_DEVICE` | ✅ Android |
| Privacy Router (+ consent before any cloud call) | `ONLY_ON_DEVICE` | ✅ Android |
| Repair or Replace? | `PREFER_IN_CLOUD` (text only) | ⏳ |
| Season Mode | `PREFER_IN_CLOUD` | ⏳ |

## How Firebase AI Logic hybrid inference is used

| Platform | On-device model | SDK |
|---|---|---|
| Android | Gemini Nano (AICore / ML Kit Prompt API) | `com.google.firebase:firebase-ai` + `firebase-ai-ondevice` |
| iOS | Apple Foundation Models (text-only; photos go through Apple Vision first) | Firebase AI Logic Swift SDK ≥ 12.13.0 (SPM) |
| Web | Gemini Nano in Chrome (Prompt API) | `firebase/ai` with `InferenceMode` |

Every result shows which model answered: 🔒 On-device or ☁️ Cloud.

## Architecture

```text
androidApp/        Android entry point (App Check installer per build type)
composeApp/        Compose Multiplatform shared UI (Android + iOS)
features/          Feature modules, each split into data / domain / presentation
  scan/            Home Care feature module (domain: models, prompts, AiEngine, Privacy
                   Router, scheduling · data: Room repository · presentation: all screens)
  core/ database/ locale/ navigation/ notifications/ remote_config/ resources/
starter/           Shared KMP utilities and UI kit (from the KMP Starter Template)
iosApp/            Xcode project (SwiftUI host for Compose; Swift AI engine)
web/               React + Vite + TypeScript + Tailwind app (Firebase Hosting)
```

## Setup

### Prerequisites

- JDK 17 (e.g. `brew install openjdk@17`), Android Studio with the Kotlin Multiplatform plugin
- Xcode 26+ (iOS)
- Node.js 18+ (web)
- A Firebase project with **Firebase AI Logic** (Gemini Developer API) and **App Check** enabled

### Firebase config files (never committed)

| Platform | Copy | To |
|---|---|---|
| Android | `androidApp/google-services.json.example` | `androidApp/google-services.json` (or download yours from the console) |
| iOS | `iosApp/iosApp/GoogleService-Info.plist.example` | `iosApp/iosApp/GoogleService-Info.plist` (or download yours) |
| Web | `web/.env.example` | `web/.env.local` |
| Hosting | `.firebaserc.example` | `.firebaserc` |

Register the apps with the bundle and package id `com.homecare.app` (iOS: `com.homecare.app.nativeapp`).

### Android

```bash
./gradlew :androidApp:installDebug
```

minSdk 26. On-device inference requires a [supported device](https://developers.google.com/ml-kit/genai#prompt-device), and the app must be in the foreground.

### iOS

Open `iosApp/iosApp.xcodeproj` in Xcode, let SPM resolve packages, and run.
On-device inference requires a device with Apple Intelligence enabled.

### Web

```bash
cd web
npm install
npm run dev        # http://localhost:5173
npm run deploy     # build + firebase deploy --only hosting
```

On-device inference requires desktop Chrome ≥ 139 with
`chrome://flags/#prompt-api-for-gemini-nano-multimodal-input` set to **Enabled**. Without it, the
app falls back to the cloud model.

## App Check debug tokens

App Check is enforced on all platforms. Debug builds use the debug provider. Register each token in
**Firebase console → Security → App Check → Apps → ⋮ → Manage debug tokens**.

| Platform | Where the token appears |
|---|---|
| Android | Logcat: `DebugAppCheckProvider: Enter this debug secret into the allow list ... : <token>` |
| iOS | Xcode console: `[AppCheckCore][I-GAC004001] App Check debug token: '<token>'` |
| Web | DevTools console: `AppCheck debug token: "<token>"`. Put it in `VITE_APPCHECK_DEBUG_TOKEN` to reuse it. |

Release builds use Play Integrity (Android), App Attest (iOS) and reCAPTCHA Enterprise (Web).

## Pre-existing code & AI assistance disclosure

- The Kotlin Multiplatform scaffolding was generated with the
  [KMP Starter Template](https://github.com/DevAtrii/Kmp-Starter-Template) CLI (`@devatrii/starter`).
  Template files remain under the KS-1.0 license; see [NOTICE](NOTICE) and
  [third_party/LICENSE-KMP-STARTER.md](third_party/LICENSE-KMP-STARTER.md).
- AI coding assistants (Claude Code) were used during development.

## License

Original Home Care code: [Apache License 2.0](LICENSE). Template-derived files: see [NOTICE](NOTICE).
