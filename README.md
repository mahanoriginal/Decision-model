# VERDICT — Ramble. Review. Decide.

**حرف بزن، تصمیم بگیر**

Verdict is a private, native Android decision instrument (Kotlin + Jetpack Compose) that turns a messy spoken or typed ramble into calibrated probabilities using Google's Gemini APIs — without chatbots, trackers, ads, or middleman servers.

---

## Features

* **Voice-First Capture (Primary: Gemini Transcribe + Fallback: Android SpeechRecognizer)**
  * In-app M4A/AAC 16kHz mono recording with real-time mic amplitude rings, level meter, pause/resume, and multi-burst append mode.
  * Transcribes via `gemini-transcribe-1` (`POST /v1beta/interactions`, inline base64 for short rambles, Files API resumable upload for >6 MB audio, automatic fallback to `:generateContent` on the same model ID). Supports 93 languages including Persian + English mid-ramble code-switching.
  * Automatic fallback to Android `SpeechRecognizer` (`fa-IR` / `en-US` toggle with live interim partials) and manual typing.
  * Accepts shared text (`ACTION_SEND text/plain`) and shared audio (`ACTION_SEND audio/*`) from other apps.
* **Verbatim Structuring Brain (`gemini-3.5-flash-lite`)**
  * Converts raw rambles into a neutral, self-contained factual summary (`Situation / Facts / Constraints / Preferences / Unknowns`) plus 1–10 typed questions (`choice`, `noul`, `score`).
  * Supports Auto type mixing or forced type (`Auto / Yes-No / Choice / Score`) and Auto or fixed count (`1 / 3 / 5 / 10`).
  * 11-point app-side validation & repair pipeline before review: fence stripping, forced-type retry, cross-reference rejection, key/option slugification & dedupe, `"other"` catch-all insertion, `>8` option retry, oversize input compression, and Persian/Latin number invention warnings.
* **Review & Edit Studio**
  * Edit situation summary, question text, choice options, score rubric levels (low → high), and noul Yes/No boundaries; switch question types with sensible conversion; duplicate/delete/reorder; toggle raw Decisions API JSON preview; inline validation before submit.
* **Single-Request Decisions Engine (`gemini-decision-2`, fallback `gemini-decision-1`)**
  * Scores all approved questions independently in parallel in ONE `POST /v1beta/decisions` call.
  * Automatic 404 fallback from `gemini-decision-2` to `gemini-decision-1`.
* **Verdict-First Results & Interpretation**
  * Animated GPU-friendly probability bars (POCO C65 60Hz tuned, respects reduced-motion), tabular percentages, semantic color accents (`#C6F135` Verdict Lime, `#FFB84D` Amber, `#FF6B57` Coral, `#39D0B2` Teal).
  * Combined verdict anchored on `role=main`, gated by `constraint` nouls, qualified by `risk`/`urgency`.
  * Close-call amber dashed warning + runner-up + missing-fact hint extracted from `Unknowns`, `"other" >= 25%` framing warning, and polarized score distribution warning.
  * Ask follow-up, edit & resubmit, rerun, copy summary, share formatted text, or share a high-res PNG Verdict Card.
* **Local Decision Journal & Quota Dashboard**
  * Room SQLite database with search, stats (decisions made, average confidence), swipe-delete + Undo, and full reopen.
  * Local Pacific Time daily quota tracker (`structuring / 500`, `decisions / 10,000`, `transcribe / 300`).
* **Full English & Persian RTL UI**
  * Live LTR/RTL switching, bundled Latin & Persian TTF fonts, and bidi-safe LTR numbers/model IDs inside RTL layouts.

---

## Architecture

```
com.mahanoriginal.verdict
├── domain/          # Pure Kotlin models, Verbatim StructuringPrompt, StructuringValidator, VerdictInterpreter
├── data/
│   ├── db/          # Room VerdictDatabase, VerdictDao, VerdictEntity
│   ├── network/     # OkHttp clients (Structuring, Decisions, Transcribe, ConnectionTester, ApiErrors)
│   ├── SecurePrefs  # AES256-GCM EncryptedSharedPreferences for API key + settings
│   ├── QuotaTracker # America/Los_Angeles daily quota counters
│   └── VerdictRepository
├── audio/           # AudioRecorderManager (MediaRecorder M4A) & SpeechFallbackManager
├── share/           # Text summary builder & Canvas PNG Verdict card exporter
└── ui/
    ├── theme/       # Ink/Lime/Bone Swiss dark palette & bundled font Typography
    ├── i18n/        # Bilingual English & Persian string catalogs
    ├── components/  # Custom 1.8dp stroke Vector icons, animated probability bars, amplitude rings
    ├── state/       # VerdictViewModel & UI state machine
    └── screens/     # Onboarding, HomeRamble, Structuring, ReviewEdit, Results, History, Settings
```

---

## API Key Setup & Quotas

1. Create a free API key at [Google AI Studio](https://aistudio.google.com/apikey).
2. Paste it on the Verdict onboarding screen and tap **Test connection** to verify both `gemini-3.5-flash-lite` and `gemini-decision-2` (or fallback `gemini-decision-1`).
3. Your key is stored locally in Android Keystore-backed `EncryptedSharedPreferences` (`AES256_GCM`), never printed to logs, and never displayed in full after saving.

### Free-Tier Daily Quota Guide (Resets Midnight Pacific Time)
| Pipeline Stage | Default Model | Local Daily Counter |
| :--- | :--- | :--- |
| Voice Transcription | `gemini-transcribe-1` | 300 / day |
| Ramble Structuring | `gemini-3.5-flash-lite` | 500 / day |
| Calibrated Decisions | `gemini-decision-2` (fallback `gemini-decision-1`) | 10,000 / day |

All model IDs and the Transcribe endpoint mode are configurable in **Settings**. Legacy 2.5 models are never hardcoded.

---

## Worked Examples (Covered in Unit Tests)

### 1. English — Remote Startup Job Offer
* **Ramble**: `"remote job offer +20%, startup, lose stable job, rent monthly, 2 months savings, hate manager, answer by Friday"`
* **Structured Output**: Neutral `Situation / Facts / Constraints / Preferences / Unknowns` input + `main_decision` (`choice`: `accept_offer`, `stay_current`, `negotiate_first`, `other`), `savings_gate` (`noul` constraint), `downside_risk` (`score` 4 anchored levels).

### 2. Persian — تعمیر یا خرید گوشی
* **Ramble**: «باتری گوشیم داره می‌میره، تعمیرش مطمئن نیست درست شه، بودجه‌م محدوده ولی گوشی رو هر روز برای کار لازم دارم»
* **Structured Output**: Persian `title`, `input`, `instructions`, and option/level descriptions with ASCII `snake_case` keys (`main_decision` [`repair`, `buy_cheap`, `wait`, `other`], `repair_reliable`, `work_disruption`).

---

## Building Locally & CI

* **Requirements**: JDK 17, Android SDK 35 (`compileSdk 35`, `minSdk 26`, `targetSdk 35`).
* **Local build**:
  ```bash
  gradle testDebugUnitTest assembleDebug
  ```
* **GitHub Actions**: Push to `main` or trigger `.github/workflows/build.yml` manually. The workflow runs unit tests, builds `app/build/outputs/apk/debug/app-debug.apk`, surfaces any Kotlin compiler errors as inline annotations, and publishes a versioned GitHub Release (`v1.0.0`).

---

## Verification & Test Checklist

- [ ] **Onboarding**: Paste key, toggle visibility, run Test connection (pings structuring + decision models), verify key is masked in Settings after save.
- [ ] **Voice (FA)**: Record Persian ramble with English code-switching; confirm amplitude rings, timer, pause/resume, `"Transcribing…"`, and editable Persian transcript.
- [ ] **Voice (EN) & Append**: Switch locale to EN, record a second burst, verify append mode preserves prior text.
- [ ] **Typing & Share Intents**: Test word/char counts, paste/clear, and sharing both text and `audio/*` into Verdict from another app.
- [ ] **Forced Types & Counts**: Verify Auto / Yes-No / Choice / Score and Auto / 1 / 3 / 5 / 10 constraints.
- [ ] **Review & Edit**: Edit wording, convert types (Noul ↔ Choice ↔ Score), add/reorder/delete options & score levels, toggle raw JSON preview, verify inline validation blocks invalid submits.
- [ ] **Submit & Close-Call Results**: Verify single `POST /v1beta/decisions` call, animated bars, `"VERDICT"` highlight, close-call dashed amber warning + runner-up + missing-fact hint, `"other" >= 25%` warning, copy summary, and PNG card export.
- [ ] **History**: Confirm auto-save, search, stats bar, reopen full decision, swipe-delete + Undo restore.
- [ ] **Error & Offline States**: Test invalid API key (401/403), quota exceeded (429 naming failed model + preserved ramble), model 404 fallback (`decision-2` -> `decision-1`), and offline mode.

---

## Honest Limitations

* **Interactions API Evolution**: `gemini-transcribe-1` on `/v1beta/interactions` is a newer endpoint whose JSON envelope can evolve; Verdict automatically falls back to `:generateContent` on the same model ID, exposes an endpoint toggle in Settings, and offers Android `SpeechRecognizer` as an offline/quota fallback.
* **Device-Local Quota Tracking**: Daily usage bars track calls initiated from this installation only; API key usage on other devices is only discovered when Google returns HTTP 429.
* **Bundled Fonts**: Bundled Latin (`Lato`) and Persian (`Noto Sans Arabic`) TTFs keep the app 100% offline-safe out of the box. You can drop `SpaceGrotesk-*.ttf` and `Vazirmatn-*.ttf` directly over `app/src/main/res/font/verdict_{latin,persian}_*.ttf` without changing any Kotlin code.
* **Probabilities Are Model Judgments**: Outputs represent calibrated model judgments based strictly on the provided text — not guarantees or verified external facts.
