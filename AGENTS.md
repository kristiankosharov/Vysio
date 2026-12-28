# AGENTS.md: rules for anyone, human or AI, changing Vysio

Vysio is an Android notes app (Kotlin, Jetpack Compose, Material 3, Hilt, Room, Firebase AI Logic / Gemini).

## Build and test
- Build: `./gradlew assembleDebug`
- Tests: `./gradlew testDebugUnitTest` (coverage: `./gradlew koverVerifyDebug`, at least 90%)
- Never run `connectedAndroidTest` on a phone with real notes: it uninstalls the app and wipes them.

## Layers
- `data` ← `domain` ← `ui`. Repository interfaces and models live in `data`; rules and use cases in `domain`.
- UI may use `data` models but never repositories, Room or Firebase directly.

## AI calls
- Every Gemini call goes through `AiToolkit.call(feature) { … }` (`data/ai/AiToolkit.kt`). It checks the daily
  budget, times the call, records the outcome and the cost in euros, and logs it. Nothing calls
  `generateContent` or `sendMessage` outside it.
- Never log prompts, answers, note text or exception messages: logs hold numbers, feature names, outcomes and
  exception class names only.
- Note text sent to a model is fenced (`fenced()` / `buildSafePrompt()`), and every answer passes `outputProblems()`.

## Safety
- Every change to user data from AI (a task, a reminder) asks first, through `ApprovalGate` and the Allow card.
- Facts on screen (amounts, dates) come from Room, never from the model's words.
- Debug screens (Exam, Attack lab, Costs, AI health, Production) appear only when `BuildConfig.DEBUG`.

## Vysio style
- The app is called Vysio. Money is shown in euros (€).
- ViewModels never expose `StateFlow`: they use Jetpack AppState `transform(...)` over private `mutableStateOf`
  inputs, and tests use `transformTest`.
- Each new rule gets a unit test; break the line on purpose once to see the test catch it.
