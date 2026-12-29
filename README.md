# Beta Mode

**“Maa ko phone sikhane ke liye ab call nahi karna padega.”**  
*So you don't have to get on a call every time Maa needs help using her phone.*

<p align="center">
  <!-- Replace with your recorded GIF at docs/media/demo.gif -->
  <img src="docs/media/demo.gif" alt="Beta Mode demo: voice prompt to live spotlight guide" width="300" />
</p>

<p align="center">
  <!-- Replace # with your hosted demo video URL -->
  <a href="#"><strong>▶ Watch the demo</strong></a>
  &nbsp;·&nbsp;
  <a href="#what-she-can-say">What She Can Say</a>
  &nbsp;·&nbsp;
  <a href="#how-it-works">How It Works</a>
  &nbsp;·&nbsp;
  <a href="#privacy-table">Privacy</a>
  &nbsp;·&nbsp;
  <a href="#setup-clone-to-first-demo">Setup</a>
</p>

Maa wants to send a photo on WhatsApp or listen to a bhajan on YouTube.  
Her family is busy, and she hesitates because she is afraid of pressing the wrong button.  
Beta Mode speaks a calm hint in her language and puts a pulsing blue ring on the next button — so she learns to do it herself.

- **Shows, never acts:** Highlights where to tap with a pulsing ring and voice guidance, but **never auto-taps or auto-types** in other apps.
- **7 core workflows run offline:** WhatsApp photo, message, voice note, video call, voice call, saving a contact, and phone calling all use local rules with zero cloud AI calls.
- **Stays away from banking & OTP screens:** Banking, UPI, SMS, password apps, password fields, and OTP/CVV/PIN/payment screens are blocked locally; real payment mode is voice-only with no screen reading or overlays.

---

## What She Can Say

Voice input uses Android's `SpeechRecognizer` (with system dialog fallback) across **8 supported locales**: Hindi (`hi`), English (`en`), Bengali (`bn`), Gujarati (`gu`), Kannada (`kn`), Marathi (`mr`), Tamil (`ta`), and Telugu (`te`).

| Task | Example phrases | App opened | Mode |
| :--- | :--- | :--- | :--- |
| Send a WhatsApp photo | `"Rahul ko photo bhejna hai"`, `"राहुल को फोटो भेजनी है"` | WhatsApp | **Offline** (local rules) |
| Send a WhatsApp text message | `"Rahul ko message bhejna hai"`, `"मम्मी को मैसेज भेजना है"` | WhatsApp | **Offline** (local rules) |
| Record & send a WhatsApp voice note | `"Rahul ko voice message bhejo"`, `"मम्मी को आवाज़ रिकॉर्ड करके भेजो"` | WhatsApp | **Offline** (local rules) |
| WhatsApp video call | `"Rahul ko video call karo"`, `"पापा को वीडियो कॉल लगाना है"` | WhatsApp | **Offline** (local rules) |
| WhatsApp voice call | `"Papa ko WhatsApp call lagao"` *(when WhatsApp is named)* | WhatsApp | **Offline** (local rules) |
| Save a new contact | `"Naya phone number save karo"`, `"Papa ka naya contact save karo"` | Contacts | **Offline** (local rules) |
| Phone call from Contacts | `"mujhe call milani hai"`, `"माँ को फ़ोन लगाना है"` | Contacts / Dialer | **Offline** (local rules) |
| Practice payments & scam drill | `"Paytm se paise bhej"` *(or open **Learn More → Learn Payments**)* | Built-in sandbox | **Offline** (fake demo only) |
| Play a bhajan on YouTube | `"bhajan chalao"`, `"YouTube par aarti lagao"` | YouTube | **Needs internet** *(local rules, no AI)* |
| Alarm *(Clock)* | `"alarm lagana hai"`, `"अलार्म लगाना है"` | Clock | **Beta** *(opt-in, needs internet)* |
| Stopwatch *(Clock)* | `"stopwatch chalao"` | Clock | **Beta** *(opt-in, needs internet)* |
| Wi-Fi settings | `"Wi-Fi ki settings"` | Settings | **Beta** *(opt-in, needs internet)* |
| Directions *(Maps)* | `"Maps mein rasta dikhao"` | Google Maps | **Beta** *(opt-in, needs internet)* |

> **Note on voice-to-text:** Decision-making for the 7 core workflows and YouTube is 100% local (no Groq calls). Whether speech-to-text works completely offline depends on whether the phone has the language's offline speech pack installed for Android's `SpeechRecognizer`.
>
> **Note on General helper (beta):** It is **OFF by default** behind the PIN-locked Family Settings screen and requires explicit family consent before enabling. On the current `general-helper` branch, `"alarm lagana hai"` has been verified end-to-end once by real voice on Samsung One UI (`stopwatch_tab → Alarm → Add alarm → Save`); **Maps Directions Step 2** currently stops safely with `NOT_SURE` because unrecognized screen labels are dropped rather than guessed.

### Built-in Safety & Learning Tools
- **Minimal Elder Home:** One large mic button, one short prompt line, and an **Aur Seekhein** (Learn More) button hiding the full task list so the home screen stays uncluttered.
- **3 Family Voice Clips:** During setup, family members can record `"Tap here"`, `"Wrong tap, go back"`, and `"Well done, all done!"` in their own voice (with TTS fallback if skipped).
- **Scam Screen-Share Shield:** Detects remote-access apps (`AnyDesk`, `TeamViewer`, `QuickSupport`, `RustDesk`, `AirDroid`, `AirMirror`, `Zoho Assist`, `HopToDesk`, `AweSun`, `Splashtop`), shows a full-screen red warning with spoken alert and a one-tap Home exit button. Includes a **Test Alert** button inside Family Settings.
- **Offline UPI Practice Sandbox:** Demo QR scan (works via CameraX + ML Kit **or** a 1-tap demo scan with no printed QR), fake ₹50 recipient screen, fake 4-digit PIN pad, demo receipt, and a scam-call drill (`"Scan this QR to RECEIVE ₹5,000"`).
- **Real Payment Voice Coach:** A foreground notification (`Repeat` / `Next`) speaks 4 calm steps while any UPI app is open. Accessibility overlays are completely disabled inside banking/UPI packages.
- **What AI Sees (Inspector):** Located inside PIN-locked Family Settings. Shows `"Not sent — nothing left this phone"` when nothing was sent, or the **full, un-truncated `goal` + `controls` JSON payload** when General helper (beta) sends a request, plus counts of dropped items.

---

## Task Walkthrough: Sending a Photo on WhatsApp (Offline)

1. **Tap the mic & speak:** *“Rahul ko photo bhejna hai.”*
2. **Confirm before anything opens:** Beta Mode shows the heard phrase and waits for **Yes, go**.
3. **Pick the contact:** Rings either the matched chat row or the Search bar, with a spoken Hindi/regional cue.
4. **Attach & Gallery:** Rings the paperclip Attach icon, then the Gallery option.
5. **Select & Send:** Rings the photo picker, green preview arrow/Done button, and finally the green Send button — then returns to a calm **Well done** screen.

| 1. Home (Mic) | 2. Confirm | 3. Spotlight in WhatsApp | 4. Attach / Gallery | 5. Send & Done |
| :---: | :---: | :---: | :---: | :---: |
| ![Home screen](docs/media/step-1-home.png) | ![Voice confirm](docs/media/step-2-confirm.png) | ![WhatsApp spotlight](docs/media/step-3-whatsapp-search.png) | ![Attach photo](docs/media/step-4-attach.png) | ![Done screen](docs/media/step-5-done.png) |

*(Placeholder paths — see the recording checklist below to capture these on your phone.)*

---

## How It Works

```mermaid
flowchart TD
    A["Elder taps mic & speaks"] --> B["Android SpeechRecognizer<br/>(8 supported locales)"]
    B --> C["LocalQueryParser<br/>(on-device rules)"]

    C -->|"7 core workflows<br/>or Payment Practice"| D["OfflineFallbackEngine<br/>(100% local, zero network)"]
    C -->|"Clear bhajan / aarti request"| E["YouTubeBhajanGuide<br/>(opens YouTube search; local rules)"]
    C -->|"Unsupported OR clean alarm phrase<br/>AND Family beta switch ON"| F{"GeneralHelperSafetyLayer<br/>scrubGoal + sensitive-app check"}

    F -->|"Unsafe goal / blocked screen / offline"| G["Do not send.<br/>Calm stop card + Call family (ACTION_DIAL)"]
    F -->|"Safe goal + up to 30 allowlisted controls"| H["GeneralHelperAuditStore<br/>('What AI Sees' exact JSON)"]
    H --> I["GeneralHelperGroqClient<br/>openai/gpt-oss-120b · strict JSON schema · 5s timeout"]
    I -->|"Valid n / SCROLL / BACK"| J["Verify screen changed<br/>(max 2 misses, max 8 steps)"]
    I -->|"NOT_SURE / timeout / 429 / bad JSON"| G

    D --> K["SpotlightOverlayController<br/>(pulsing ring + compact bubble + voice)"]
    E --> K
    J --> K
    K --> L["Elder taps the real button herself<br/>(Beta Mode never auto-taps or auto-types)"]
```

---

## Why It Does Not Guess (General Helper Beta)

General helper (beta) is deliberately constrained so an LLM cannot invent actions or navigate blindly:

- **Strict allowed answers:** Groq (`openai/gpt-oss-120b`, `reasoning_effort="low"`, `temperature=0`, `max_tokens=240`) must return a strict JSON schema matching `{"choice": "<enum>"}`, where `<enum>` contains **only** the listed control numbers (`1..N`, max 30), `"SCROLL"`, `"BACK"`, or `"NOT_SURE"`.
- **Local validation:** `GeneralHelperGroqClient.validateChoice()` parses and checks the returned value locally. Anything missing, out of range, or unexpected becomes `NotSure(BAD_RESPONSE)`.
- **5-second timeout:** OkHttp enforces `5000ms` connect/read timeout (`5500ms` call timeout). Timeouts, rate limits (`HTTP 429`), offline state, and bad responses never fall back to guessing.
- **Screen-change verification:** After every guided prompt, `GeneralHelperSession` compares the next screen's signature (`app` + control list). Two consecutive unchanged screens (`MAX_MISSES = 2`) stop the session.
- **8-step cap:** Sessions stop automatically after `MAX_STEPS = 8` guided steps.
- **Calm fallback — Call family:** Any stop (`NOT_SURE`, timeout, rate limit, offline, bad response, 2 misses, 8 steps, or unsafe goal) shows a calm card with **Call family** (`Intent.ACTION_DIAL`, opening the dialer without auto-calling) and **Close**.
- **Blocked actions:** Controls matching `Pay`, `Buy`, `Order`, `Checkout`, `Delete`, `Uninstall`, `Install`, `Allow`, `Grant`, `Send money`, `Transfer`, etc. (English, Hinglish, and Hindi) are dropped before the model ever sees them.
- **Blocked screens:** Password fields, OTP/CVV/PIN/card/payment cues (English and Hindi), and banking/UPI/SMS/password apps refuse the entire screen locally with zero overlays drawn.
- **Scrubbed spoken goal:** `scrubGoal()` keeps at most 60 characters / 6 words and drops the entire goal if it contains digits, `@`, URLs, sensitive/banned words, or **any word outside its strict allowlist** (so names and private phrases are refused rather than sent).

---

## Privacy Table

`android:allowBackup="false"` is set in the manifest so app preferences and family recordings are not backed up automatically.

| Data | Stays on phone or sent? | When & details |
| :--- | :--- | :--- |
| Contact names & phone numbers on screen | **Stays on phone** | Dropped by `StrictAllowlistRedactor` (7 workflows) and `GeneralHelperSafetyLayer` (beta). |
| Messages, chat rows, typed text, list/card content | **Stays on phone** | Dropped locally. Safe search inputs in beta are emitted only as `"SEARCH_BOX"` with zero inner text. |
| Banking, UPI, SMS, OTP, CVV, PIN, password screens | **Stays on phone (blocked)** | `SensitivePackageGuard` and `GeneralHelperSafetyLayer` hide overlays and refuse the entire screen. |
| Family PIN & saved family phone number | **Stays on phone** | Stored locally in `SharedPreferences`; `familyPhoneNumber` is used only for `ACTION_DIAL` and is never logged or transmitted. |
| Recorded family voice clips (3 short clips) | **Stays on phone** | Saved under app-private `filesDir/voice_clips/`. |
| Spoken audio (`SpeechRecognizer`) | **Handled by Android** | Processed by the device's configured recognition service; offline use depends on installed language packs. |
| 7 core workflow screen data & decisions | **Stays on phone** | Driven by `OfflineFallbackEngine` with zero Groq/network calls. |
| YouTube bhajan search | **Search query sent to YouTube app** | Launched via `ACTION_VIEW` to `youtube.com/results?search_query=...`; UI matching inside YouTube is 100% local (no AI). |
| Scrubbed spoken goal + up to 30 allowlisted button/tab/icon/`SEARCH_BOX` labels | **Sent to Groq (opt-in only)** | Sent **only** when General helper (beta) is switched ON after PIN-locked family consent, the goal passes `scrubGoal()`, and the screen is non-sensitive. Inspectable verbatim in **What AI Sees**. |
| Stage debug logs (`BetaModeGeneral`) | **Local Logcat only** | Logs stage name, reason code, screen class, control count, and chosen control's already-allowlisted label. Never logs spoken goal, typed text, contacts, phone numbers, or API key. |

---

## Challenges We Solved

1. **YouTube pre-roll ads & Shorts traps:** In YouTube search results, sponsored cards, pre-roll ad containers, and the bottom `Shorts` tab can look like playable video nodes. `YouTubeBhajanGuide` explicitly filters ad/sponsored/Shorts phrases, checks for `Skip`, and falls back to `"choose a bhajan video yourself"` (`ask_user_choose`) when unsure rather than guessing.
2. **Android 13+ Restricted Settings (sideloaded APK):** Sideloading an app with an `AccessibilityService` triggers Android's Restricted Settings gate. The 3-step **Family Setup Checklist** walks family members through Restricted Settings, Accessibility Helper, and Battery Unrestricted once during setup.
3. **LLM hallucinations & rate limits on redacted nodes:** Earlier prototypes routed the 7 core workflows through a cloud LLM on redacted labels, causing hallucinations and rate-limit failures. We locked the 7 core workflows to local `OfflineFallbackEngine` rules (tag `stable-7`) and built the General helper (beta) separately behind strict JSON schema validation and a family consent switch.
4. **Alarm colliding with `"lagana"` in `LocalQueryParser`:** Real-voice testing caught that `"alarm lagana hai"` / `"अलार्म लगाना है"` was misclassified as `call_contact` because `LocalQueryParser` matched `"lagana"`/`"लगाना"` as a call verb. Adding a narrow `isAlarmGeneralHelperRequest()` override for General helper (beta) fixed alarm routing without touching `GroqNavigatorClient.kt` or the 7 working workflows.
5. **Cancelled in-flight requests logging as `TIMEOUT`:** When rapid window changes cancelled an in-flight OkHttp request during transition frames, the failure callback logged `TIMEOUT`. We now check `call.isCanceled()` and log cancelled requests accurately as `CANCELLED`.
6. **Leftover Clock tab state:** Samsung Clock reopens on the last active tab (e.g., `Stopwatch`). With live stage logging, we confirmed `openai/gpt-oss-120b` navigated `stopwatch_tab → Alarm → Add alarm → Save` in ~0.4–0.5s per step.
7. **WhatsApp & Samsung One UI quirks:** Handled `isLongClickable` + corner fallback for the WhatsApp voice-note mic (excluding `Play voice message` bubbles), caption/Send preview detection, Samsung Contacts `expand_item_call`, and overlay coordinate alignment against display cutouts.
8. **8-language TTS consistency:** Filled missing localized strings across all 8 locales (`hi`, `en`, `bn`, `gu`, `kn`, `mr`, `ta`, `te`) and updated `PaymentVoiceCoachService` so spoken guidance matches the selected language.

---

## Setup: Clone to First Demo

<details>
<summary><strong>1. Prerequisites</strong></summary>

- **Android Studio** with JDK 17 (bundled JBR works)
- **Android SDK** (`compileSdk 37`, `targetSdk 35`, `minSdk 26`) and `platform-tools` (`adb`)
- An **Android phone** (tested on Samsung `SM_E156B`, Android 16 / One UI 8.5) with USB debugging enabled
- Optional: a **Groq API key** (required **only** if you turn on General helper (beta); not needed for the 7 offline workflows, YouTube bhajan, or Payment Practice)

</details>

<details>
<summary><strong>2. Clone & Configure <code>local.properties</code></strong></summary>

```bash
git clone https://github.com/sauronisback/betamode_nsut.git
cd betamode_nsut
```

Create or update `local.properties` in the project root (already ignored by `.gitignore` — **never commit it**):

```properties
sdk.dir=C:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk
# Optional — only needed for General helper (beta)
GROQ_API_KEY=your_groq_api_key_here
```

</details>

<details>
<summary><strong>3. Build, Test & Install</strong></summary>

**Windows PowerShell:**

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

**macOS / Linux:**

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If **Google Play Protect** flags the sideloaded APK (common for apps declaring `AccessibilityService`), tap *More details → Install anyway* or install via `adb install -r` above.

</details>

<details>
<summary><strong>4. First-Time Family Setup (on the phone)</strong></summary>

1. Choose her language (`hi`, `en`, `bn`, `gu`, `kn`, `mr`, `ta`, or `te`) and optional name.
2. Complete the **3-step Permission Checklist**:
   - On Android 13+, open **App info → ⋮ → Allow restricted settings** (only appears for sideloaded APKs).
   - Enable **Beta Mode Helper** under Accessibility settings.
   - Set Battery to **Unrestricted**.
3. Create a **4-digit Family PIN**.
4. Optionally record the 3 short voice clips (`Tap here`, `Wrong tap, go back`, `Well done!`), or skip to use TTS.
5. Hand the phone over — or open **Lock icon → Family PIN** to configure **Scam Screen-Share Shield**, **Largest Text Home**, **General helper (beta)** (OFF by default), local **Family phone number** (`ACTION_DIAL`), and **What AI Sees**.

</details>

<details>
<summary><strong>5. Quick 2-Minute Demo Script</strong></summary>

1. **Offline workflow:** Tap the mic → say *"Rahul ko photo bhejna hai"* → **Yes, go** → follow the ring inside WhatsApp (or tap **Aur Seekhein**).
2. **YouTube bhajan:** Say *"bhajan chalao"* → watch it skip ads/Shorts and highlight a normal video (requires internet).
3. **Safety sandbox:** Open **Aur Seekhein → Learn Payments** → run the 1-tap Demo QR scan and Scam Trap drill.
4. **Scam Shield:** Open **Family Settings (PIN) → Test Alert** to preview the AnyDesk warning overlay.
5. **General helper (beta, optional):** Save a family number → switch **General helper (beta)** ON & accept consent → say *"alarm lagana hai"* → open **What AI Sees** afterward to inspect the exact JSON sent.

</details>

---

## Project Structure

```text
app/src/main/java/com/betamode/app/
├── MainActivity.kt                         # Compose NavHost & locale wrapper
├── accessibility/
│   ├── BetaModeAccessibilityService.kt     # Core offline + YouTube + isolated beta routing & Scam Shield
│   ├── GuideSessionManager.kt              # StateFlow for the 7 workflows & YouTube
│   └── SpotlightOverlayController.kt       # Pulsing ring, draggable bubble, Scam Shield & Call family stop card
├── ai/
│   └── GroqNavigatorClient.kt              # LocalQueryParser & OfflineFallbackEngine (7 workflows); legacy client unused
├── audio/
│   └── BetaAudioEngine.kt                  # Family clips (MediaPlayer) + 8-language TTS
├── data/
│   └── BetaModePrefs.kt                    # SharedPreferences (PIN, locale, beta consent, local family number)
├── guide/
│   └── YouTubeBhajanGuide.kt               # Local-only YouTube search launcher & ad/Shorts-aware rules
├── payment/
│   └── PaymentVoiceCoachService.kt         # Foreground voice-only coach for real UPI apps (no screen reading)
├── privacy/
│   └── StrictAllowlistRedactor.kt          # SensitivePackageGuard, RemoteAccessGuard & redactor for core flows
├── safety/
│   ├── GeneralHelperSafetyLayer.kt         # Isolated beta safety rules, scrubGoal, SEARCH_BOX, app resolver
│   ├── GeneralHelperGroqClient.kt          # openai/gpt-oss-120b strict JSON schema client (5s timeout)
│   ├── GeneralHelperSession.kt             # Independent beta session (max 8 steps, max 2 misses)
│   └── GeneralHelperAuditStore.kt          # Exact un-truncated payload snapshot for 'What AI Sees'
└── ui/
    ├── components/BetaComponents.kt        # Shared elder-friendly Material 3 components & PIN pad
    ├── theme/BetaModeTheme.kt              # High-contrast calm color tokens
    └── screens/
        ├── FamilyOnboardingScreens.kt      # Welcome, 3-step checklist, PIN creation, voice clip recorder
        ├── ElderHomeAndVoiceScreens.kt     # Minimal mic Home, SpeechRecognizer, confirmation, Aur Seekhein
        └── PaymentAndFamilyScreens.kt      # Practice Hub, QR sandbox, Scam drill, Family Dashboard, What AI Sees
```

---

## Tech Stack

- **Language & UI:** Kotlin `2.2.10`, Jetpack Compose + Material 3, Navigation Compose `2.8.4`
- **Build:** Android Gradle Plugin `9.5.3`, Gradle `9.6.0`, JDK `17`, `minSdk 26`, `targetSdk 35`, `compileSdk 37`
- **Android Platform:** `AccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY`), `SpeechRecognizer`, `TextToSpeech`, `MediaPlayer`, foreground service (`mediaPlayback`)
- **Offline QR Sandbox:** CameraX `1.4.0` + ML Kit Barcode Scanning `17.3.0`
- **General helper (beta) Networking:** OkHttp `4.12.0` + `kotlinx-serialization-json 1.7.3` → Groq Chat Completions (`openai/gpt-oss-120b`, strict JSON schema, `reasoning_effort="low"`)
- **Localization:** 8 resource locales (`hi`, `en`, `bn`, `gu`, `kn`, `mr`, `ta`, `te`) with `locales_config.xml`

---

## Unit Tests (`45` tests · `0` failures · `0` errors)

Run with `./gradlew :app:testDebugUnitTest --no-daemon`:

| Test Suite | Tests | What it verifies |
| :--- | :---: | :--- |
| `ExistingSevenWorkflowsParserTest` | 1 | Locks baseline phrase matching for all 7 core workflows, payment practice, and unsupported exclusions |
| `WhatsAppCallAndNavigationTest` | 26 | WhatsApp photo, message, voice note, video/voice call, and Contacts save/call edge cases |
| `YouTubeBhajanGuideTest` | 5 | Devotional query parsing, ad/Shorts filtering, and safe fallback |
| `GeneralHelperSafetyLayerTest` | 6 | Blocked apps, password/OTP/CVV/PIN refusal (EN + HI), banned actions, redaction, 30-control cap, Settings/Clock/Maps payloads |
| `GeneralHelperStepBTest` | 7 | `scrubGoal`, `isAlarmGeneralHelperRequest`, `SEARCH_BOX` with zero inner text, unsafe search blocking, `validateChoice`, 2-miss / 8-step caps, reason mapping |

---

## Limitations & Next Steps

### Current Limitations
- **OEM UI variation:** The 7 offline workflows and beta app resolvers were tuned and tested on a Samsung phone (`SM_E156B`, Android 16 / One UI 8.5); other OEMs (MIUI, ColorOS, Pixel) may label buttons differently.
- **General helper (beta) coverage:** Currently maps Clock, Settings, and Google Maps locally; Google Maps `Directions` Step 2 drops unrecognized labels and stops safely with `NOT_SURE`. The alarm flow has been verified end-to-end once by voice (and still loops back to `Add alarm` after saving instead of auto-completing).
- **No 3× repeated live voice verification yet** for General helper (beta) alarm or Maps flows.
- **Speech pack dependency:** Offline voice recognition depends on the user's phone having the chosen language pack downloaded for Android's `SpeechRecognizer`.
- **No automated Espresso/UI tests** yet — unit tests cover parsers, rules, safety filters, and session limits.
- **Legacy class retained:** `GroqNavigatorClient` remains inside `ai/GroqNavigatorClient.kt` (unused by the 7 offline workflows) to avoid refactoring working code before finals.

### Next Steps
1. Verify `"alarm lagana hai"` 3 times in a row by real voice and add a clean post-`Save` completion check for Clock.
2. Expand the strict allowlist carefully for Google Maps `Directions` (`Choose destination` / start navigation) without relaxing personal-data drops.
3. Add an `ACTION_SHOW_ALARMS` launch check so Clock opens directly on the Alarm tab rather than the last-used tab.
4. Test the 7 offline workflows across stock Pixel/Google Contacts and Xiaomi/OnePlus UI trees.
5. Add automated instrumentation tests and remove the unused legacy `GroqNavigatorClient` class once core flows are refactored post-hackathon.

---

## Git Branches & Tags

- `main` (`stable-7` → `youtubeV1`): 7 offline workflows + local YouTube bhajan.
- `general-helper`: Adds General helper (beta) safety layer (Step A), `openai/gpt-oss-120b` client (Step B), stage logging, and alarm parser override.

