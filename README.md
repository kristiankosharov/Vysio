# Vysio

**Point. Snap. Done.** Vysio turns a photo of a bill, an invite, a whiteboard or a handwritten page into a tidy note. Gemini reads the photo and suggests a title, the text, a date, an amount and a to-do list. You check and edit the result, then save it. Later you can search your notes by meaning, or ask them questions and get answers that quote the notes they came from.

Built day by day during **#31DaysOfAndroidAI**.

## Features

- **Snap or pick a photo:** take one with the camera or choose one with the system photo picker.
- **AI reading:** Gemini (`gemini-3.5-flash-lite` through Firebase AI Logic) returns structured JSON. Fields it couldn't read are `null`, and anything it isn't sure of is listed so you can check it.
- **Review before saving:** edit the title, date, amount, to-dos and text. Pinch to zoom into the photo. The review survives screen rotation.
- **Notes list:** saved notes are kept in Room. Each kind (bill, invite, whiteboard, handwritten, other) has its own colour. A bottom bar holds Search, a raised **Ask** button in the middle, and **+ Add photo**.
- **Similar notes:** each note shows the notes closest in meaning, using an on-device embedding model (EmbeddingGemma through LiteRT-LM).
- **Hybrid search:** notes are split into overlapping pieces, embedded and indexed in the background with WorkManager. Search by words, by meaning, or both fused with reciprocal rank fusion. A test screen measures Recall@5 and time per search on your own questions.
- **Ask your notes:** Gemini answers questions from your notes only. Each answer lists the notes it used and the exact words quoted from them. Tap a quote to open the note with those words highlighted. If the notes don't hold the answer, Vysio says so and offers a search instead. Three checks keep answers grounded:
  1. Only pieces that are close enough in meaning (`MIN_SCORE`), or that contain two of the question's words, are sent to Gemini.
  2. The prompt says to use only the sources and to answer `found: false` otherwise.
  3. Every quote must really be in its source, or the answer is dropped.
- **Meaning lab:** scores sentence pairs to pick the "similar" limit.
- **Photo size lab:** reads one photo at 384, 1024 and 2048 px and compares image tokens, file size, time and the answers Gemini gives.
- **Design:** colourful Material 3 design with an animated logo, a drifting gradient background and animated transitions. Supports light, dark and themed icons.

> Photos are sent to Gemini to be read. The app keeps its own small copy of each saved photo. Ask sends Gemini only the few pieces of notes that match the question, and says how many were sent. Embeddings and search run on the phone.

## Tech stack

| | |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| UI state | [Jetpack AppState](https://developer.android.com/topic/libraries/architecture/appstate) `transform` (Compose `State`, no `StateFlow`) |
| AI | Firebase AI Logic (Gemini), Firebase App Check |
| On-device AI | LiteRT-LM with EmbeddingGemma (embeddings) |
| Storage | Room (`notes.db` for notes, a separate `index.db` for the search index, which can be rebuilt) |
| Background work | WorkManager (indexing) |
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
| **data** | Repository interfaces and their implementations, plain-Kotlin models (`Note`, `PhotoReading`, `EmbeddingOutcome`, `AnswerReply`, …), Room, the Gemini clients, the embedder, the index worker, photo storage | Only this layer knows about Room, Firebase, LiteRT-LM, WorkManager and files. Their exceptions become values here (`PhotoError`, `AnswerError`, `EmbeddingOutcome.Failed`). |
| **domain** | Use cases (`ReadPhoto`, `SaveNote`, `SearchNotes`, `AskNotes`, `FindSimilarNotes`, `RunSearchTest`, …) and the rules: draft saving, ranking and fusion, the grounding checks (`buildPrompt`, `checkAnswer`, `findQuote`) | Plain Kotlin, with no Android, Room or Firebase types. Depends on the data interfaces. |
| **ui** | Hilt ViewModels, Compose screens and reusable components | ViewModels call use cases only. Screens draw state and send events back. |

**How data flows**

1. **Pick:** `SnapRoute` opens the camera or the photo picker and calls `SnapViewModel.onPhoto(uri)`.
2. **Read:** the ViewModel calls `ReadPhotoUseCase`. `PhotoRepositoryImpl` loads and scales the photo, asks Gemini, parses the JSON and returns a `PhotoReading`.
3. **Show:** the ViewModel exposes one `State<AppState>`, built with AppState's `transform`. It combines the current snap step (`Idle`, `Reading`, `Review`, `Unreadable` or `Error`) with the Room notes Flow. Compose reads it directly.
4. **Save:** `SaveNoteUseCase` applies the review edits and inserts the note through `NoteRepository`. The list updates on its own, because Room's Flow emits again. Saving also schedules indexing (`IndexWorker`), which chunks and embeds the new note into `index.db`.
5. **Ask:** `AskNotesUseCase` searches the index, keeps the close pieces, numbers them, and sends them to Gemini with the question. It reports its stage ("Searching…", "Reading N notes…") through a callback. Before the answer reaches the screen, each quote is checked against its source.

**Dependency injection:** Hilt binds each repository interface to its implementation (`RepositoryModule`). It also provides the Room databases (`DatabaseModule`, `IndexModule`), the two Gemini models (`AiModule`: photo reader and notes answerer, each created lazily on first use), the embedder (`EmbeddingModule`) and coroutine dispatchers (`DispatchersModule`).

### Project structure

```
app/src/main/java/com/vysio/
├─ data/
│  ├─ model/        Note, PhotoReading, EmbeddingOutcome, Probe, ModelAnswer, …
│  ├─ repository/   Note, Photo, Embedding, NoteIndex, Probe, Answer, Experiment (+ Impl)
│  ├─ local/        Room: notes + probes (NotesDb), chunks (IndexDb), migrations
│  ├─ mapper/       NoteEntity ↔ Note
│  ├─ ai/           Gemini prompts + schemas, JSON parsers, photo reader, notes answerer
│  ├─ embedding/    LiteRT-LM embedder, model file provider, vector maths
│  ├─ index/        chunking, vector bytes, IndexWorker, scheduler
│  └─ photo/        PhotoStorage (load, scale, save, delete)
├─ domain/
│  ├─ model/        NoteDraft, search, similarity and Ask models
│  └─ usecase/      one class per action, plus Ranking and Grounding rules
├─ di/              Hilt modules
├─ core/image/      shared ImageDecoder helper
└─ ui/
   ├─ VysioRoot.kt  top-level navigation
   ├─ snap/         SnapViewModel, AppState, SnapRoute
   ├─ notes/        notes list + bottom bar (Search, Ask, Add photo)
   ├─ ask/          Ask screen and ViewModel
   ├─ search/       search screen and search test screen
   ├─ detail/       note detail, similar notes, quote highlight
   ├─ meaning/      meaning lab
   ├─ review/       review & edit screen
   ├─ experiment/   photo size lab
   ├─ components/   logo, buttons, chips, status screens, animations
   └─ theme/        colours, typography, theme
```

## Getting started

1. **Clone** the repository and open it in Android Studio.
2. **Firebase:** create a Firebase project, add an Android app with package `com.vysio`, and enable **Firebase AI Logic** with the Gemini Developer API. Download `google-services.json` into `app/`. The file is git-ignored.
3. **App Check:** debug builds use the debug provider. On first launch, Logcat prints a debug token. Add it in the Firebase console under *App Check → Apps → Manage debug tokens*. Reinstalling the app or clearing its data creates a new token, which must be added again. Release builds use Play Integrity.
4. **Embedding model** (for Similar notes, Search and Ask): download `embeddinggemma-2-text-270m.litertlm` and push it to the phone. It is not in the repository.
   ```bash
   adb push embeddinggemma-2-text-270m.litertlm /sdcard/Android/data/com.vysio/files/
   ```
5. **Run:**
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
- **data:** the Gemini JSON parsers and schemas, the Room mapping, every repository (including how each error is mapped), chunking and vector bytes, the embedder provider, the Gemini clients, the photo-size experiment, and photo storage and decoding.
- **domain:** the draft save rules, ranking and fusion, the search and Ask use cases, and the grounding checks (quote matching, prompt layout, refusals).
- **ui:** every ViewModel, using fakes and AppState's `transformTest`, plus the formatting, text and bottom-bar helpers.

Android, Firebase and image types are replaced with MockK.

Two device tests run the real model; each uses its own in-memory index, so app data is untouched:
- `SearchRecallTest`: Recall@5 for words, meaning and both, on 12 sample notes.
- `AskNotesExperiment`: answerable, tempting and general questions, with and without each safety net, against real Gemini.

```bash
# Keep the APKs installed: by default the run uninstalls the app, wiping its notes and model file.
./gradlew connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true \
  -Pandroid.testInstrumentationRunnerArguments.class=com.vysio.ask.AskNotesExperiment
adb logcat -s AskNotes
```

Coverage is measured with [Kover](https://github.com/Kotlin/kotlinx-kover) on the app's logic. Compose UI (composables, theme, drawing), Hilt modules, Android entry points, Room's database class and generated code are excluded. See the `kover` block in `app/build.gradle.kts`.
