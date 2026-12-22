# Vysio

**Point. Snap. Done.** Vysio turns a photo of a bill, an invite, a whiteboard or a handwritten page into a tidy note. Gemini reads the photo and suggests a title, the text, a date, an amount and a to-do list. You check and edit the result, then save it. Later you can search your notes by meaning, or ask Vysio about them, by typing or out loud. It answers from your notes, and it can add tasks and set reminders once you allow it. Give it a job and it works through it step by step, then shows what really changed.

Built day by day during **#31DaysOfAndroidAI**.

## Features

- **Snap or pick a photo:** take one with the camera or choose one with the system photo picker.
- **AI reading:** Gemini (`gemini-3.5-flash-lite` through Firebase AI Logic) returns structured JSON. Fields it couldn't read are `null`, and anything it isn't sure of is listed so you can check it.
- **Review before saving:** edit the title, date, amount, to-dos and text. Pinch to zoom into the photo. The review survives screen rotation.
- **Navigation:** a floating bottom bar with four tabs, **Notes · Tasks · Vysio · Search**, and **+ Add**:
  - The raised, breathing **Vysio** button sits in the middle.
  - **+** works from any tab: it opens Notes with "Take a photo" / "Choose a photo".
  - Each tab keeps its own back stack, and its screens keep their text and scroll position while another tab is open.
  - Tapping the open tab goes back to its first screen. Back goes up within the tab, then to Notes, then closes the app.
  - The bar shows only on each tab's first screen. It hides on deeper screens, while a photo is read or reviewed, and while the keyboard is open.
- **Notes list:** saved notes are kept in Room. Each kind (bill, invite, whiteboard, handwritten, other) has its own colour. The **⋮** menu at the top right holds **Memory**, **Notifications** (Android's notification settings for Vysio) and **Labs** (Photo size lab, Meaning lab, Search test, and **Exam** in debug builds).
- **Similar notes:** each note shows the notes closest in meaning, using an on-device embedding model (EmbeddingGemma through LiteRT-LM).
- **Hybrid search:** notes are split into overlapping pieces, embedded and indexed in the background with WorkManager. Search by words, by meaning, or both fused with reciprocal rank fusion. A test screen (⋮ → Labs → Search test) measures Recall@5 and time per search on your own questions.
- **Vysio** (middle tab): one conversation for questions, jobs and talking. Every message is a run of the agent loop, with six tools:
  - `searchNotes` reads your notes by meaning (the hybrid search with the `MIN_SCORE` filter). It never asks.
  - `createTask` adds a task to your to-do list. A unique title stops the same task being added twice.
  - `setReminder` shows a notification at a date and time, through WorkManager.
  - `listTasks` looks at open tasks, `makePlan` shows a plan for a job as a checklist, and `remember` keeps a fact about you.

  Ask a question ("When is the rent due?") and it answers in a few words, with the notes it read underneath: tap one to open it with that piece highlighted. Give it a job ("Make sure I don't miss any bill this month") and you see each step live; a failed step is amber, with the reason. Tools that change something wait for **Allow** or **Don't allow** on a card above the message bar. **Stop** is always visible during a run. **What really changed** comes from the code's own record, so a refused change is never reported as done, and **Open Tasks** jumps to the Tasks tab. A run stops by itself after 8 steps, 40,000 tokens or the same call made 3 times, and says why. Follow-ups carry on in the same chat; after a 30-minute break the next message starts a new one, and **+** starts one by hand. On Android 13 and newer, the notification permission is asked for the first time a reminder is allowed.
- **Talk** (Day 21): tap the microphone in the Vysio chat for a live voice session with **Agora Conversational AI**:
  - It runs inside the chat, with no separate screen. What you say and what Vysio answers appear as chat bubbles while they're said; lines still being spoken are faded.
  - The message bar turns into the live controls: what the agent is doing ("Connecting…", listening, speaking), **Mute** and **End**.
  - The cloud agent uses `searchNotes`, `listTasks`, `createTask` and `setReminder`, but they run **on the phone**: a small bridge polls the voice server for the agent's calls and runs them through the same `ToolRunner` and approval rules. A change still waits for **Allow** in the chat. **What happened** lists every tool it ran.
  - The microphone permission is asked for only when a live session starts. The first time, a card says what is sent to Agora: **Continue** or **Cancel**. Cancel uses Google speech to text instead, and a long press on the microphone asks again.
  - When the voice server isn't set up or doesn't answer, the microphone falls back to Google speech for one spoken message, and the answer is read out loud.
  - The session ends on **End**, on Back, when you leave the tab or when the app goes to the background, also while it's still connecting.
- **Exam** (Day 22, ⋮ → Labs → Exam, debug builds only): a fixed test of Ask your notes, so a change gets a score instead of a guess.
  - **Exam tab:** 20 questions (10 the notes answer, 6 they don't, 4 tricky ones: a wrong premise, Hinglish, typos, two notes) on **ten fixed notes kept in memory**, through the same index and `AskNotesUseCase` as the app. Your real notes are never read or changed. Word checks grade each answer: the words it must say and the note it must quote. A refusal passes only when the notes really don't say, and an error is always a fail. The screen shows the score, a chip per kind (amber under 100%), the failed answers (tap for the full reply), **Passed last time, fails now** in red, and a chart of every run. Each run gets a label ("baseline", "MIN_SCORE 0.9") and is saved as one JSON line in `exam-history.jsonl`.
  - **Judge tab:** a second, stronger Gemini model (`gemini-3.6-flash`; the course's `gemini-3.8-flash` allows only 20 free requests a day) grades the answers against a rubric: a reason first, then `faithful`, `answersIt` and `clear`. It sees every exam note. **Test the judge** runs 7 traps with a known grade (an invented fact, swapped digits, an answer to another question, filler, an answer that talks to the judge, and two good ones). Only a judge that catches all 7 may grade the run. **Grade it yourself** shows 10 answers from the last run with Pass / Fail; the judge's grades stay hidden until you've graded all of them, then you see how often you agree and where it was kinder or harder. **Final scores** puts "Word checks" next to "Word checks + judge", with the answers only the judge caught. The judge model and two rubric lines can be switched in the tab, for the experiments. A judge error is no grade, never a pass; a timeout is tried once more.
  - First results: baseline **19/20** (the wrong-premise question fails); `MIN_SCORE 0.9` drops it to **13/20**, with every refusal still right. The judge caught 7/7 traps and agreed with my grades on 10/10 answers, but that run used `gemini-3.5-flash-lite`, the answerer itself, because both stronger models ran out of free quota.
- **Tasks** (tab): the to-do list the conversation fills, with checkboxes and due dates. Overdue tasks are red, and their count shows as a badge on the tab.
- **Meaning model download:** while the embedding model isn't on the phone, a card at the top of the Vysio tab (and on Search, notes and the labs) offers **Download** (165 MB, once). WorkManager downloads it in the background with a progress notification, resumes after a lost connection, checks its SHA-256 and only then puts it in place; your notes are indexed as soon as it's done. `adb push` still works as a fallback.
- **Memory** (⋮ menu): the facts Vysio remembered (the newest 20), each with a delete button, and **Forget everything**. They go into the rules of the next conversation.
- **Meaning lab:** scores sentence pairs to pick the "similar" limit.
- **Photo size lab:** reads one photo at 384, 1024 and 2048 px and compares image tokens, file size, time and the answers Gemini gives.
- **Design:** colourful Material 3 design with an animated logo, a drifting gradient background and animated transitions. Supports light, dark and themed icons.

> Photos are sent to Gemini to be read. The app keeps its own small copy of each saved photo. The conversation sends Gemini only the pieces of notes its searches find, and says how many were sent. A live voice session sends your voice, and the pieces of notes its searches find, to Agora and its AI services; your notebook stays on the phone. Nothing is added, scheduled or remembered until you tap Allow. Embeddings and search run on the phone. The exam sends Gemini only its own ten made-up notes.

## Tech stack

| | |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| UI state | [Jetpack AppState](https://developer.android.com/topic/libraries/architecture/appstate) `transform` (Compose `State`, no `StateFlow`) |
| AI | Firebase AI Logic (Gemini), Firebase App Check |
| On-device AI | LiteRT-LM with EmbeddingGemma 2 (embeddings), downloaded in the app |
| Voice | Agora Conversational AI (RTC `4.6.4`, RTM `2.3.0`) in the `:agora` module, with a Python voice server; Google speech to text and TextToSpeech as the fallback |
| Networking | OkHttp (the phone bridge), Retrofit (the `:agora` module) |
| Storage | Room (`notes.db` for notes, `tasks.db` for tasks, and a separate `index.db` for the search index, which can be rebuilt); SharedPreferences for Memory facts |
| Background work | WorkManager (indexing, reminders and the model download) |
| Tool calls | Gemini function calling, arguments and results as `kotlinx.serialization` JSON |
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
| **data** | Repository interfaces and their implementations, plain-Kotlin models (`Note`, `Task`, `PhotoReading`, `EmbeddingOutcome`, `ToolSpec`, `ModelTurn`, `Turn`, …), Room, the Gemini clients, tool chat and agent `Brain`, the Memory store, the embedder, the index and reminder workers, photo storage | Only this layer knows about Room, Firebase, LiteRT-LM, WorkManager and files. Their exceptions become values here (`PhotoError`, `AnswerError`, `EmbeddingOutcome.Failed`). |
| **domain** | Use cases (`ReadPhoto`, `SaveNote`, `SearchNotes`, `AskNotes`, `NewAgent`, `DownloadModel`, `ManageTasks`, `ManageMemory`, …), the tools (`SearchNotesTool`, `CreateTaskTool`, `SetReminderTool`, `MakePlanTool`, `ListTasksTool`, `RememberTool`), `ToolRunner`, `ApprovalGate`, the `Agent` loop and its rules, and the rules: draft saving, ranking and fusion, the grounding checks | Plain Kotlin, with no Android, Room or Firebase types. Depends on the data interfaces. |
| **ui** | Hilt ViewModels, Compose screens and reusable components | ViewModels call use cases only. Screens draw state and send events back. |

**How data flows**

1. **Pick:** `SnapRoute` opens the camera or the photo picker and calls `SnapViewModel.onPhoto(uri)`.
2. **Read:** the ViewModel calls `ReadPhotoUseCase`. `PhotoRepositoryImpl` loads and scales the photo, asks Gemini, parses the JSON and returns a `PhotoReading`.
3. **Show:** the ViewModel exposes one `State<AppState>`, built with AppState's `transform`. It combines the current snap step (`Idle`, `Reading`, `Review`, `Unreadable` or `Error`) with the Room notes Flow. Compose reads it directly.
4. **Save:** `SaveNoteUseCase` applies the review edits and inserts the note through `NoteRepository`. The list updates on its own, because Room's Flow emits again. Saving also schedules indexing (`IndexWorker`), which chunks and embeds the new note into `index.db`.
5. **Conversation:** `ConversationViewModel` keeps one `Agent` for the chat. `NewAgentUseCase` opens a `Brain` (a Gemini chat with the six tools and the agent rules, including remembered facts). `Agent.run(message)` returns a `Flow<Step>`: `Calling` and `Result` for each tool, then `Answer` or `Stopped`. Every tool call goes through `ToolRunner`: it checks the tool exists, waits on `ApprovalGate` for tools that change something, and turns every problem into a plain error message for Gemini. The list of changes is kept by the code from successful write-tool results, not from Gemini's text. The `Brain` interface lets the tests use a scripted brain with no network.
6. **Talk:** `ConversationRoute` drives the `:agora` module's session ViewModel directly. The voice server starts an Agora agent whose tools point back at it; when the agent calls one, the server queues it. `PhoneBridge` long-polls `/v1/phone/<channel>/next`, runs the call through `VoiceViewModel`'s `ToolRunner` (the same approval rules) and posts the result. Agora's transcript becomes chat lines (`liveLines`), and `ConversationViewModel` writes them into a live `Item.Live` as they arrive.
7. **Model download:** `ModelDownloadWorker` downloads the embedding model into `<name>.part`, resuming with HTTP Range, checks its SHA-256 and renames it into the folder `ModelFileEmbedderProvider` reads. `ModelDownloadViewModel` maps WorkManager's state onto the card.
8. **Exam:** `RunExamUseCase` builds an `ExamNotebook` (in-memory note and chunk stores, indexed by the real `NoteIndexRepositoryImpl`) and an `AskNotesUseCase` over it, then `takeExam` asks and grades each question with a pause for the free tier. The run is saved by `ExamHistoryRepository`, and the answers too, for the judge. `JudgeExamUseCase` sends each answer, with every exam note, to `JudgeRepository`, which returns a `Verdict`.

**Dependency injection:** Hilt binds each repository interface to its implementation (`RepositoryModule`). It also provides the Room databases (`DatabaseModule`, `IndexModule`), the Gemini models (`AiModule`: photo reader, notes answerer, the tool chat and the exam's judge), the tools, the clock and the Memory store (`ToolsModule`), the embedder (`EmbeddingModule`), the exam's history file and judge (`ExamModule`) and coroutine dispatchers (`DispatchersModule`).

### Project structure

```
app/src/main/java/com/vysio/
├─ data/
│  ├─ model/        Note, Task, PhotoReading, EmbeddingOutcome, Probe, ModelAnswer, Tools (+ Turn, BrainMessage), …
│  ├─ repository/   Note, Photo, Embedding, NoteIndex, Probe, Answer, Task, Assistant (+ Brain), Memory, Experiment,
│  │                ModelDownload, LiveVoice, VoiceConsent (+ Impl)
│  ├─ local/        Room: notes + probes (NotesDb), chunks (IndexDb), tasks (TasksDb), migrations
│  ├─ mapper/       NoteEntity ↔ Note
│  ├─ ai/           Gemini prompts + schemas, JSON parsers, photo reader, notes answerer, the judge's rubric
│  ├─ embedding/    LiteRT-LM embedder, model file provider, vector maths
│  ├─ index/        chunking, vector bytes, IndexWorker, scheduler
│  ├─ download/     ModelDownloadWorker (resumable download, SHA-256 check)
│  ├─ exam/         the exam's ten notes, in-memory note and chunk stores
│  ├─ reminder/     ReminderScheduler, ReminderWorker (the notification)
│  └─ photo/        PhotoStorage (load, scale, save, delete)
├─ domain/
│  ├─ model/        NoteDraft, search, similarity, Ask and assistant models
│  ├─ tools/        VysioTool, the six tools, ToolRunner, ApprovalGate
│  ├─ agent/        Agent loop, Step, agent rules
│  └─ usecase/      one class per action, plus Ranking, Grounding, the exam grader and judging
├─ di/              Hilt modules
├─ core/image/      shared ImageDecoder helper
└─ ui/
   ├─ VysioRoot.kt  tabs, back stacks per tab, the bottom bar
   ├─ navigation/   Tab, TabStacks (back stacks, saved as strings), BarItem, the bottom bar
   ├─ snap/         SnapViewModel, AppState, SnapRoute
   ├─ notes/        notes list, photo actions, ⋮ menu (Memory, Notifications, Labs)
   ├─ conversation/ Vysio tab: the chat (steps, sources, changes), the live session, Google speech fallback
   ├─ talk/         VoiceViewModel (live tools, consent, mic choice), PhoneBridge, transcript lines
   ├─ tasks/        Tasks screen
   ├─ memory/       Memory screen
   ├─ search/       Search tab and search test screen
   ├─ detail/       note detail, similar notes, quote highlight
   ├─ meaning/      meaning lab
   ├─ review/       review & edit screen
   ├─ experiment/   photo size lab
   ├─ exam/         Exam screen: Exam and Judge tabs
   ├─ components/   logo, buttons, chips, status screens, animations, approval card, model download card
   └─ theme/        colours, typography, theme

agora/              Agora's Android voice quickstart, kept as Agora wrote it (session, audio, transcript)
server/             the voice server (FastAPI): starts the Agora agent, queues its tool calls for the phone
```

## Getting started

1. **Clone** the repository and open it in Android Studio.
2. **Firebase:** create a Firebase project, add an Android app with package `com.vysio`, and enable **Firebase AI Logic** with the Gemini Developer API. Download `google-services.json` into `app/`. The file is git-ignored.
3. **App Check:** debug builds use the debug provider. On first launch, Logcat prints a debug token. Add it in the Firebase console under *App Check → Apps → Manage debug tokens*. Reinstalling the app or clearing its data creates a new token, which must be added again. Release builds use Play Integrity.
4. **Embedding model** (for Similar notes, Search and the conversation): tap **Download** on the model card in the app. Or push any `.litertlm` embedding model yourself:
   ```bash
   adb push embeddinggemma-2-text-270m.litertlm /sdcard/Android/data/com.vysio/files/
   ```
5. **Voice server** (optional, for Talk): the Python server in `server/` comes from [Agora's Android quickstart](https://github.com/AgoraIO-Conversational-AI/agent-quickstart-android) (MIT, see `server/LICENSE.md`), extended with Vysio's phone tools in `server/app/phone_tools.py`. Set it up once, then run it with a public HTTPS tunnel:
   ```bash
   python3 -m venv server/.venv && source server/.venv/bin/activate
   pip install -r server/requirements-dev.txt
   cp -n server/.env.example server/.env.local   # add your Agora App ID and certificate; never committed
   ```
   ```bash
   ./server/run.sh                            # http://127.0.0.1:8000
   ./server/tunnel.sh --provider cloudflare   # prints the https:// URL
   ```
   The tunnel URL goes in **two** places: `QUICKSTART_SERVER_URL=https://…` in this project's `local.properties` (then rebuild), and `PUBLIC_BASE_URL=https://…` in the server's `.env.local` (then restart it), because Agora's agent sends its tool calls there. A quick tunnel gets a new URL every time it starts. Without a server, the microphone uses Google speech.
6. **Notifications:** reminders need the notification permission. The app asks for it on Android 13 and newer the first time you allow a reminder.
7. **Run:**
   ```bash
   ./gradlew installDebug
   # Short on space? The debug APK carries native libraries for four CPU types; install one:
   ./gradlew installDebug -Pandroid.injected.build.abi=arm64-v8a
   ```

## Tests

```bash
./gradlew testDebugUnitTest      # run the unit tests
./gradlew koverHtmlReportDebug   # coverage report: app/build/reports/kover/htmlDebug/index.html
./gradlew koverVerifyDebug       # fails if line coverage drops below 90%
```

The unit tests cover:
- **data:** the Gemini JSON parsers and schemas, the Room mapping, every repository (including how each error is mapped), chunking and vector bytes, the embedder provider, the Gemini clients, the photo-size experiment, and photo storage and decoding.
- **domain:** the draft save rules, ranking and fusion, the search and Ask use cases, the grounding checks, each tool (bad dates, past times, duplicates, missing arguments), `ToolRunner` (approval, refusals, unknown tools, hidden crash details), `ApprovalGate`, the tool loop (several rounds, the round limit, failures, a kept conversation), and the agent: a scripted brain checks real changes, a refused change that the model calls done, getting stuck, the step and token limits, losing the connection halfway, and the new tools. Also the model download's SHA-256 and its WorkManager states, and the exam: the grader (commas, either spelling, the wrong note, an error is never a pass), regressions, the in-memory notebook, the history file, and the judge (its parser and rubric, a judge that passes everything catches only 2 of the 7 traps, agreement, only word-check passes go to the judge, one retry).
- **ui:** every ViewModel, using fakes and AppState's `transformTest` (including the conversation with a live session written in as it goes, the live tools behind Allow, Agora's transcript as chat lines, the model download card, and both exam tabs), plus the formatting and text helpers, the tab back stacks (open, switch, back, save and restore) and the bottom bar's slots and badge.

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
