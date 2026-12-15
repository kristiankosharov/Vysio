# Vysio

**Point. Snap. Done.** Vysio turns a photo of a bill, an invite, a whiteboard or a handwritten page into a tidy note. Gemini reads the photo and suggests a title, the text, a date, an amount and a to-do list. You check and edit the result, then save it.

Built day by day during **#31DaysOfAndroidAI**.

## Features

- **Snap or pick a photo:** take one with the camera or choose one with the system photo picker.
- **AI reading:** Gemini (`gemini-3.5-flash-lite` through Firebase AI Logic) returns structured JSON. Fields it couldn't read are `null`, and anything it isn't sure of is listed so you can check it.
- **Review before saving:** edit the title, date, amount, to-dos and text. Pinch to zoom into the photo. The review survives screen rotation.
- **Notes list:** saved notes are kept in Room. Each kind (bill, invite, whiteboard, handwritten, other) has its own colour.
- **Photo size lab:** reads one photo at 384, 1024 and 2048 px and compares image tokens, file size, time and the answers Gemini gives.
- **Design:** colourful Material 3 design with an animated logo, a drifting gradient background and animated transitions. Supports light, dark and themed icons.

> Photos are sent to Gemini to be read. The app keeps its own small copy of each saved photo.

## Tech stack

| | |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| UI state | [Jetpack AppState](https://developer.android.com/topic/libraries/architecture/appstate) `transform` (Compose `State`, no `StateFlow`) |
| AI | Firebase AI Logic (Gemini), Firebase App Check |
| Storage | Room |
| DI | Hilt (KSP) |
| Async | Kotlin Coroutines and Flow |
| Tests | JUnit 4, kotlinx-coroutines-test, AppState `transform-testing` |
| Min / target SDK | 28 / 37 |

## Architecture

The code is split into three layers. Each layer depends only on the one below it:

```
 ui  ──►  domain  ──►  data
```

| Layer | What it holds | Rules |
|---|---|---|
| **data** | Repository interfaces and their implementations, plain-Kotlin models (`Note`, `PhotoReading`, `PhotoError`, …), Room, the Gemini reader, photo storage | Only this layer knows about Room, Firebase and files. Their exceptions become `PhotoError` values here. |
| **domain** | Use cases (`ReadPhoto`, `SaveNote`, `ObserveNotes`, `DiscardPhoto`, `RunSizeExperiment`) and business rules (`NoteDraft.applyTo`: blank title → "Untitled", no zero amounts, no empty to-dos) | Plain Kotlin, with no Android, Room or Firebase types. Depends on the data interfaces. |
| **ui** | Hilt ViewModels, Compose screens and reusable components | ViewModels call use cases only. Screens draw state and send events back. |

**How data flows**

1. **Pick:** `SnapRoute` opens the camera or the photo picker and calls `SnapViewModel.onPhoto(uri)`.
2. **Read:** the ViewModel calls `ReadPhotoUseCase`. `PhotoRepositoryImpl` loads and scales the photo, asks Gemini, parses the JSON and returns a `PhotoReading`.
3. **Show:** the ViewModel exposes one `State<AppState>`, built with AppState's `transform`. It combines the current snap step (`Idle`, `Reading`, `Review`, `Unreadable` or `Error`) with the Room notes Flow. Compose reads it directly.
4. **Save:** `SaveNoteUseCase` applies the review edits and inserts the note through `NoteRepository`. The list updates on its own, because Room's Flow emits again.

**Dependency injection:** Hilt binds each repository interface to its implementation (`RepositoryModule`). It also provides the Room database (`DatabaseModule`), the Gemini model (`AiModule`, created lazily on first use) and coroutine dispatchers (`DispatchersModule`).

### Project structure

```
app/src/main/java/com/vysio/
├─ data/
│  ├─ model/        Note, NoteKind, PhotoReading, PhotoError, SizeResult
│  ├─ repository/   NoteRepository, PhotoRepository, ExperimentRepository (+ Impl)
│  ├─ local/        Room: NoteEntity, NoteDao, NotesDb
│  ├─ mapper/       NoteEntity ↔ Note
│  ├─ ai/           Gemini prompt + schema, JSON parser, GeminiPhotoReader, PhotoSizeExperiment
│  └─ photo/        PhotoStorage (load, scale, save, delete)
├─ domain/
│  ├─ model/        NoteDraft + save rules
│  └─ usecase/      one class per action
├─ di/              Hilt modules
├─ core/image/      shared ImageDecoder helper
└─ ui/
   ├─ VysioRoot.kt  top-level navigation (Notes ↔ Lab)
   ├─ snap/         SnapViewModel, AppState, SnapRoute
   ├─ notes/        notes list + snap menu
   ├─ review/       review & edit screen
   ├─ experiment/   photo size lab
   ├─ components/   logo, buttons, chips, status screens, animations
   └─ theme/        colours, typography, theme
```

## Getting started

1. **Clone** the repository and open it in Android Studio.
2. **Firebase:** create a Firebase project, add an Android app with package `com.vysio`, and enable **Firebase AI Logic** with the Gemini Developer API. Download `google-services.json` into `app/`. The file is git-ignored.
3. **App Check:** debug builds use the debug provider. On first launch, Logcat prints a debug token. Add it in the Firebase console under *App Check → Apps → Manage debug tokens*. Release builds use Play Integrity.
4. **Run:**
   ```bash
   ./gradlew installDebug
   ```

## Tests

```bash
./gradlew testDebugUnitTest      # run the unit tests
./gradlew koverHtmlReportDebug   # coverage report: app/build/reports/kover/htmlDebug/index.html
./gradlew koverVerifyDebug       # fails if line coverage drops below 90%
```

The unit tests cover:
- **data:** the Gemini JSON parser and schema, the Room mapping, the repositories (including how every error maps to a `PhotoError`), the photo-size experiment, the Gemini reader, and photo storage and decoding.
- **domain:** the note-draft save rules.
- **ui:** both ViewModels, using fake repositories and AppState's `transformTest`, plus the formatting, colour and message helpers.

Android, Firebase and image types are replaced with MockK.

Coverage is measured with [Kover](https://github.com/Kotlin/kotlinx-kover) on the app's logic. Compose UI (composables, theme, drawing), Hilt modules, Android entry points, Room's database class and generated code are excluded. See the `kover` block in `app/build.gradle.kts`.
