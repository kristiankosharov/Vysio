import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
    alias(libs.plugins.kover)
}

// Measure's key and URL (Day 26), from local.properties: never committed, the repo is public.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
val measureKey = localProperties.getProperty("MEASURE_API_KEY").orEmpty()
val measureUrl = localProperties.getProperty("MEASURE_API_URL").orEmpty()

android {
    namespace = "com.vysio"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.vysio"
        minSdk = 28 // ImageDecoder
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        manifestPlaceholders["measureApiKey"] = measureKey
        manifestPlaceholders["measureApiUrl"] = measureUrl
        // Without a key (CI, a fresh clone) Measure is never started: calls still go to the health screen.
        buildConfigField("boolean", "MEASURE_ON", "${measureKey.isNotBlank() && measureUrl.isNotBlank()}")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        // Compose's runtime (used by AppState's transform in ViewModel tests) calls android.os.Trace.
        // On the JVM those stubs would throw; let them return defaults instead.
        unitTests.isReturnDefaultValues = true
    }
    packaging {
        jniLibs.pickFirsts += "**/libaosl.so" // two Agora libraries share it
    }
    buildFeatures {
        compose = true
        buildConfig = true // App Check picks the debug provider on debug builds
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Firebase AI Logic, as on Day 1.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    implementation(libs.firebase.appcheck.playintegrity)
    implementation(libs.firebase.appcheck.debug)

    // Hilt: dependency injection, and hiltViewModel() for Compose.
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.appstate.transform)

    // LiteRT-LM: runs the embedding model on the phone (Day 16).
    implementation(libs.litertlm.android)

    // WorkManager: builds the search index in the background, even after the app closes (Day 17).
    implementation(libs.androidx.work.runtime.ktx)

    // DataStore: what was spent on AI today, so a restart doesn't reset the budget.
    implementation(libs.androidx.datastore.preferences)

    // Tool calls (Day 19): the model's arguments and our results are JSON objects.
    implementation(libs.kotlinx.serialization.json)

    // Live voice (Day 21): Agora's quickstart in its own module, and OkHttp for the bridge that runs its tools here.
    implementation(project(":agora"))
    implementation(libs.okhttp)

    // Measure (Day 26): a span and an ai_call event for every AI call, numbers and labels only.
    implementation(libs.measure.android)

    // Room: the one notes table every later day reads from.
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    // The real org.json: android.jar's copy is a stub in JVM tests, so parseNote needs this one.
    testImplementation(libs.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.appstate.transform.testing)
    testImplementation(libs.mockk)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
// Unit-test coverage of the app's logic: data, domain, ViewModels and helpers.
// Run: ./gradlew koverHtmlReportDebug (report) or ./gradlew koverVerifyDebug (fails under 90%).
kover {
    reports {
        filters {
            excludes {
                // Compose UI is not unit-tested here: composables and the code that only draws.
                annotatedBy("androidx.compose.runtime.Composable")
                classes(
                    "*ComposableSingletons*",
                    "com.vysio.ui.theme.*",
                    "com.vysio.ui.components.VysioIcons*",
                    "com.vysio.ui.components.VysioMarkKt*",
                    "com.vysio.ui.components.MarkPaths*",
                    "com.vysio.ui.components.ButtonsKt*",
                    "com.vysio.ui.components.StatusScreensKt*",
                    "com.vysio.ui.components.EmbeddingKt*",
                    "com.vysio.ui.*.*ScreenKt*",
                    "com.vysio.ui.*.*RouteKt*",
                    "com.vysio.ui.VysioRootKt*",
                    "com.vysio.ui.navigation.VysioBottomBarKt*", // the bar's drawing; its slots (BarItem) and TabStacks are tested
                    "com.vysio.ui.Destination*",
                    // Android entry points and Hilt wiring.
                    "com.vysio.MainActivity*",
                    "com.vysio.VysioApp*",
                    "com.vysio.di.*",
                    // Room's database class and builder: covered by Room itself, needs a device.
                    "com.vysio.data.local.NotesDb*",
                    "com.vysio.data.local.IndexDb*",
                    "com.vysio.data.local.TasksDb*",
                    "com.vysio.data.local.MigrationsKt*",
                    // WorkManager needs a device: the worker and the scheduler only hand work over.
                    "com.vysio.data.index.IndexWorker*",
                    "com.vysio.data.index.WorkManagerIndexScheduler*",
                    "com.vysio.data.reminder.ReminderWorker*",
                    "com.vysio.data.reminder.WorkManagerReminderScheduler*",
                    // The model download: a real network and WorkManager. sha256 and toModelState stay covered.
                    "com.vysio.data.download.ModelDownloadWorker",
                    "com.vysio.data.download.ModelDownloadWorker\$*",
                    "com.vysio.data.repository.WorkManagerModelDownloadRepository",
                    "com.vysio.data.repository.WorkManagerModelDownloadRepository\$*",
                    // LiteRT-LM's native engine and a real model file: needs a device.
                    "com.vysio.data.embedding.LiteRtEmbedder*",
                    // The bridge's network loop and VoiceScreen: need the server and a device.
                    "com.vysio.ui.talk.PhoneBridge*",
                    "com.vysio.ui.talk.VoiceKt*",
                    "com.vysio.data.repository.AgoraLiveVoiceRepository*", // a network call to the voice server
                    // Generated code: Hilt, Dagger, Room, BuildConfig.
                    "*Hilt_*",
                    "*_HiltModules*",
                    "*_Factory*",
                    "*_MembersInjector*",
                    "*_GeneratedInjector*",
                    "*_Impl*",
                    "dagger.hilt.internal.*",
                    "hilt_aggregated_deps.*",
                    "com.vysio.BuildConfig",
                )
            }
        }
        variant("debug") {
            verify {
                rule("Line coverage of the app's logic") {
                    minBound(90)
                }
            }
        }
    }
}
