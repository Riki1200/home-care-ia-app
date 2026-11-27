# Demo video script (2:30)

The draft video `docs/demo/home-care-demo.mp4` (1080p) is built from real screen recordings. The
narration is a synthetic voice; to re-record it in your own voice, read each segment's line over
the same footage. The cloud wasn't available while recording (billing), so every AI answer shown
comes from an on-device model.

| # | Time | On screen | Narration |
|---|---|---|---|
| 1 | 0:00 | Title: logo, "Home Care", "Your home's private AI caretaker" | Meet Home Care, your home's private AI caretaker. Built with Firebase AI Logic hybrid inference, on Android, iOS, and the web. |
| 2 | 0:10 | "Homes wear out quietly." | Things at home wear out quietly: AC filters, inverter batteries, roofs and pipes. Most people don't know whether to clean, repair, replace, or call a pro, so they wait until it gets expensive. And photos of a home are private. |
| 3 | 0:27 | iOS Scan: "The AC unit drips water and smells musty" → diagnosis with the On-device label | Describe a problem, or snap a photo. Home Care diagnoses it on the device, here with Apple Foundation Models, through Firebase AI Logic. You get one clear action, the urgency, steps, and a safety note. The label shows which model answered, and photos never leave the phone. |
| 4 | 0:46 | iOS: Repair or replace? → Privacy Router consent with a redacted version | Some features prefer the cloud. Before any text leaves the phone, an on-device Privacy Router checks it for personal details, and offers a redacted version. Nothing is sent without your consent. |
| 5 | 0:59 | iOS: Repair or replace? answer (On-device) | Repair or replace compares rough costs, suggests upgrades that save energy, water, or money, and flags safety risks. If you keep it on the device, the on-device model answers instead, as it does here. |
| 6 | 1:13 | iOS: Season Mode → hurricane checklist | Season Mode builds hurricane, rainy season, and power outage checklists from your own inventory, high priority first. Any step can become a task. |
| 7 | 1:25 | Android: care graph, node history, list with undo | Tasks become a care graph: your home in the center, its items around it, and every task colored by status. Tap a node to see its history, mark it done, or undo. On Android, the same Firebase SDK runs Gemini Nano on the device. |
| 8 | 1:43 | Android: type a draft, leave, force-close, reopen → draft is still there | Nothing is lost. Close the app in the middle of anything, and it picks up exactly where you left off, even a request that was still running. |
| 9 | 1:54 | Web on desktop: sample home, care graph, Seasons, Settings | The web app uses Gemini Nano in Chrome, with the cloud as a fallback. It shares the same prompts and schemas, and it's live on Firebase Hosting. |
| 10 | 2:11 | "One product, three hybrid engines" (architecture) | One set of prompts and JSON schemas drives all three platforms. App Check protects every call, and Remote Config can switch the cloud model, or turn the cloud off entirely, so everything stays on the device. |
| 11 | 2:25 | End card with the web link | Home Care. Private by default, helpful when it matters. |

## Worth adding once the cloud works

A 10-second shot of the cloud fallback: on the Android emulator (no on-device model), tap
**Repair or replace?**, then **Send anyway**, and show the answer with the **Cloud** label. That
shows both halves of hybrid inference in one video.

## How it was produced

- iOS: `xcrun simctl io booted recordVideo` with the screenshot-mode launch flags
  (`-hcScreenshot -hcOnDeviceOnly -hcTab SEASONS -hcSeason HURRICANE`, `-hcRepair`, `-hcScanText`).
- Android: `adb shell screenrecord` on the emulator.
- Web: Chrome DevTools Protocol screencast of the production build.
- Title cards rendered from HTML; narration with macOS `say` (voice Samantha); edited with ffmpeg.
