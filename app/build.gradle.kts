import java.util.Properties
import java.io.FileInputStream
import java.security.MessageDigest
import java.net.URL
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/** Bundle the matching Wear APK in the phone build for Settings' install/update flow. */
abstract class BundleWearApk : DefaultTask() {
    @get:InputFiles
    abstract val apks: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        val out = outputDir.get().asFile.resolve("wear")
        out.deleteRecursively()
        out.mkdirs()
        val apk = apks.asFileTree.matching { include("*.apk") }.files.singleOrNull()
            ?: throw GradleException("Expected exactly one watch APK in ${apks.files}")
        val target = out.resolve("BitChordWear.apk")
        apk.copyTo(target, overwrite = true)
        val digest = MessageDigest.getInstance("SHA-256")
        target.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        out.resolve("BitChordWear.sha256").writeText(digest.digest().joinToString("") { "%02x".format(it) })
    }
}

if (providers.gradleProperty("musicbeat.bundleWear").orNull != "false" && findProject(":wearos") != null) {
    androidComponents.onVariants { variant ->
        val flavor = variant.productFlavors.firstOrNull { it.first == "distribution" }?.second
            ?: return@onVariants
        val type = variant.buildType ?: return@onVariants
        if (type != "debug" && type != "release") return@onVariants
        val cap = variant.name.replaceFirstChar { it.uppercase() }
        val bundle = tasks.register<BundleWearApk>("bundleWearApk$cap") {
            dependsOn(":wearos:assemble$cap")
            apks.from(rootProject.layout.projectDirectory.dir("wearos/build/outputs/apk/$flavor/$type"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(bundle, BundleWearApk::outputDir)
    }
}

/**
 * Signing details, kept out of the repository in `keystore.properties`
 * (see keystore.properties.example). Absent on a fresh checkout, in which case
 * the release build still runs and simply comes out unsigned rather than
 * failing — only whoever holds the key can produce a shippable APK.
 */
val signing = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val lastfmApiKey: String = (
    localProps.getProperty("LASTFM_API_KEY")
        ?: System.getenv("LASTFM_API_KEY")
        ?: ""
    ).trim()
val lastfmSecret: String = (
    localProps.getProperty("LASTFM_SECRET")
        ?: System.getenv("LASTFM_SECRET")
        ?: ""
    ).trim()
val youtubePoTokenApiKey: String = (
    localProps.getProperty("YOUTUBE_PO_TOKEN_API_KEY")
        ?: System.getenv("YOUTUBE_PO_TOKEN_API_KEY")
        ?: ""
    ).trim()

// Spotify's Android App Remote is distributed as a release AAR rather than
// from Maven Central. Verify the pinned official artifact before compilation.
val spotifyAarName = "spotify-app-remote-release-0.8.0.aar"
val spotifyAarUrl = "https://github.com/spotify/android-sdk/releases/download/v0.8.0-appremote_v2.1.0-auth/$spotifyAarName"
val spotifyAarSha256 = "b5a6dd880eaf01f63a871cba9ef7af77c341f8a94ffc8fdf2e9021f9a9d4c198"
val spotifyAar = layout.buildDirectory.file("spotify/$spotifyAarName")
val fetchSpotifyAar = tasks.register("fetchSpotifyAar") {
    outputs.file(spotifyAar)
    doLast {
        val output = spotifyAar.get().asFile
        fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
            .digest(bytes).joinToString("") { "%02x".format(it) }
        if (output.exists() && digest(output.readBytes()) == spotifyAarSha256) return@doLast
        val connection = URL(spotifyAarUrl).openConnection().apply {
            connectTimeout = 20_000
            readTimeout = 60_000
        }
        val bytes = connection.getInputStream().use { it.readBytes() }
        check(digest(bytes) == spotifyAarSha256) { "Spotify App Remote SDK SHA-256 mismatch" }
        output.parentFile.mkdirs()
        output.writeBytes(bytes)
    }
}

android {
    // Keep the Kotlin/R resource namespace stable; applicationId below is the
    // package Android exposes to installers and to other applications.
    namespace = "com.music.bitchord"
    compileSdk = 37
    buildToolsVersion = "36.0.0"
    ndkVersion = "27.0.12077973"

    // AGP 9 disables generated BuildConfig and resValue resources by default;
    // existing flavors and API key BuildConfig fields depend on both.
    buildFeatures {
        buildConfig = true
        resValues = true
    }

    sourceSets {
        getByName("main") { java.srcDir("../wearos/protocol") }
    }

    defaultConfig {
        applicationId = "io.pockets.musicbestsp"
        // 26 keeps reach wide; real-time blur (RenderEffect) kicks in on API 31+,
        // Haze falls back to a translucent scrim below that.
        minSdk = 26
        targetSdk = 36
        versionCode = rootProject.extra["musicBeatVersionCode"] as Int
        versionName = rootProject.extra["musicBeatVersionName"] as String

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Last.fm credentials are supplied locally and never committed.
        buildConfigField("String", "LASTFM_API_KEY", "\"${lastfmApiKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "LASTFM_SECRET", "\"${lastfmSecret.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        // YouTube's public-client key is supplied locally and never committed.
        buildConfigField("String", "YOUTUBE_PO_TOKEN_API_KEY", "\"${youtubePoTokenApiKey.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        // The Automotive variant is a media-service-only install with no phone activity.
        buildConfigField("boolean", "IS_AUTOMOTIVE", "false")

        externalNativeBuild {
            cmake {
                // Match the app's actual minimum API. Without this, a fresh
                // CMake configure can fall back to API 22, where llama.cpp's
                // Android mmap code cannot see posix_madvise declarations.
                arguments += listOf("-DANDROID_PLATFORM=android-26")
            }
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }


    flavorDimensions += "distribution"
    productFlavors {
        create("standard") {
            dimension = "distribution"
            applicationId = "io.pockets.musicbestsp"
            resValue("string", "app_name", "MusicBeatSP")
        }
        // OnePlus / OPPO whitelisted package flavor 1: unlocks native Dolby Atmos / Dirac / OReality hardware audio enhancements
        create("qqmusic") {
            dimension = "distribution"
            applicationId = "com.tencent.qqmusic"
            resValue("string", "app_name", "MusicBeatSP")
        }
        // OnePlus / OPPO whitelisted package flavor 2: unlocks native hardware audio enhancements
        create("kugou") {
            dimension = "distribution"
            applicationId = "com.kugou.android"
            resValue("string", "app_name", "MusicBeatSP")
        }
        create("dev") {
            dimension = "distribution"
            applicationId = "com.dev.musicbeat"
            resValue("string", "app_name", "MusicBeatSP Dev")
        }
        create("noInternet") {
            dimension = "distribution"
            applicationId = "io.pockets.musicbestsp.nointernet"
            resValue("string", "app_name", "MusicBeatSP Offline")
        }
    }

    signingConfigs {
        val storePath = System.getenv("KEYSTORE_FILE")
            ?: signing.getProperty("storeFile")
        val store = storePath?.let { rootProject.file(it) }
        val sPassword = System.getenv("STORE_PASSWORD")
            ?: System.getenv("KEYSTORE_PASSWORD")
            ?: signing.getProperty("storePassword")
        val kAlias = System.getenv("KEY_ALIAS")
            ?: signing.getProperty("keyAlias")
        val kPassword = System.getenv("KEY_PASSWORD")
            ?: signing.getProperty("keyPassword")

        if (store != null && store.exists() && sPassword != null && kAlias != null && kPassword != null) {
            create("release") {
                storeFile = store
                storePassword = sPassword
                keyAlias = kAlias
                keyPassword = kPassword
            }
        }
    }

    buildTypes {
        release {
            /*
             * Off deliberately. Stream resolution runs YouTube's own player
             * JavaScript through Rhino, and NewPipe, Ktor and
             * kotlinx.serialization all reach for classes reflectively — none
             * of which R8 can see. Shrinking that reliably is a set of keep
             * rules to be written and then proven on a device, because the
             * breakage it causes appears at runtime rather than at build time.
             * Until then, a larger APK that works beats a smaller one that
             * might not. The rules below stay wired up for when it's revisited.
             */
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Null without a keystore to sign with: the build then produces
            // app-release-unsigned.apk instead of failing outright.
            signingConfig = signingConfigs.findByName("release")
        }
        // A dedicated AAOS APK: source code and MediaLibraryService are shared,
        // while src/automotive supplies the car-only manifest and removes the
        // phone launcher activities. Keep the existing mobile release variants
        // and their output paths unchanged.
        create("automotive") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            buildConfigField("boolean", "IS_AUTOMOTIVE", "true")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            // Bouncy Castle's split artifacts ship the same license resource.
            excludes += "META-INF/LICENSE.md"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    testOptions {
        unitTests {
            // Unit tests run against a stub android.jar whose methods throw
            // rather than return. That is the right default for anything whose
            // behaviour depends on the framework, and wrong for android.util.Log
            // — which [TrackLog] calls on every decision the source layer makes,
            // so a test of that layer fails on the logging rather than on the
            // logic it was written to check.
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}



dependencies {
    implementation(files(spotifyAar).builtBy(fetchSpotifyAar))
    implementation("com.spotify.android:auth:5.0.0")
    implementation("com.google.code.gson:gson:2.10.1")
    // ---- Compose (Material 3) ----
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    // Pinned above the BOM's 1.7.6: [IosOverscroll] uses OverscrollFactory,
    // which that version doesn't have. Newer foundation alongside the BOM's
    // older ui/material3 is a combination Compose supports deliberately —
    // foundation depends on ui, not the reverse — and this exact pairing was
    // already in effect (foundation was reaching 1.10.0 transitively through
    // the liquid-glass library before that dependency was removed).
    implementation("androidx.compose.foundation:foundation:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // ---- Media playback: Media3 / ExoPlayer ----
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
    implementation("androidx.media3:media3-transformer:1.11.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.1")
    // Keep MIDI isolated to Media3's optional extractor/renderer extension.
    // It feeds the existing AudioSink, while all non-MIDI formats retain the
    // existing renderer and processor path unchanged.
    implementation("androidx.media3:media3-exoplayer-midi:1.11.1")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.documentfile:documentfile:1.1.0")
    // Official Google Cast sender framework. Device discovery and route UI
    // are initialized only when the player details menu is opened.
    implementation("com.google.android.gms:play-services-cast-framework:22.3.1")
    // Wear OS companion: phone-side Data Layer bridge and watch output.
    implementation("com.google.android.gms:play-services-wearable:20.0.1")
    implementation("androidx.wear:wear-remote-interactions:1.1.0")
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1") {
        exclude(group = "org.bouncycastle")
    }
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.85")
    // Audio is progressive, but Apple serves its motion artwork as HLS — this
    // is what lets the animated sleeve play it. See CanvasArtworkPlayer.
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    // Source modules hand back manifests rather than files, and which kind is
    // the backend's choice, not ours: the Tidal one served `.m3u8` until
    // September 2026 and `.mpd` after it, for the same track and the same
    // request. Without this artifact a DASH manifest is not merely unplayed —
    // DefaultMediaSourceFactory cannot build a source for it, falls back to
    // progressive, and the extractors try to sniff XML as audio
    // (ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED). See withResolvedStreamType.
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")

    // ---- Images: Coil 3 + Palette (dominant colors for the mesh gradient) ----
    implementation("io.coil-kt.coil3:coil-compose:3.0.4")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.0.4")
    implementation("io.coil-kt.coil3:coil-svg:3.0.4")
    implementation("androidx.palette:palette-ktx:1.0.0")

    // ---- Frosted glass / progressive blur (Telegram-style bars) ----
    implementation("dev.chrisbanes.haze:haze:1.3.1")
    implementation("dev.chrisbanes.haze:haze-materials:1.3.1")


    // ---- Innertube (YouTube Music) client: Ktor + kotlinx.serialization ----
    implementation("io.ktor:ktor-client-core:3.5.2")
    implementation("io.ktor:ktor-client-okhttp:3.5.2")
    implementation("io.ktor:ktor-client-content-negotiation:3.5.2")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.5.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // HTML parsing for Genius lyrics scraper
    implementation("org.jsoup:jsoup:1.22.2")

    // ---- Discord Rich Presence: the gateway is a WebSocket, so Ktor needs the plugin ----
    implementation("io.ktor:ktor-client-websockets:3.5.2")

    // BitChord Connect: the desktop app pairs with this phone over an encrypted LAN WebSocket.
    implementation("io.ktor:ktor-server-cio:3.5.2")
    implementation("io.ktor:ktor-server-websockets:3.5.2")

    // Used by SpotifyCanvas for binary protobuf parsing
    implementation("com.google.protobuf:protobuf-javalite:4.35.0")

    // ---- Auth/session storage ----
    implementation("androidx.security:security-crypto:1.1.0")
    // Musicolet's legacy .mpl backup members use Blowfish, which is not
    // available from every Android JCA provider. Use its portable primitive.
    implementation("org.bouncycastle:bcprov-jdk18on:1.85")

    // ---- JS module execution: QuickJS VM for style source plugins ----
    implementation("io.github.dokar3:quickjs-kt-android:1.0.14")

    // YouTube playback follows BitChord's extraction order: InnerTubeX's
    // client/cipher catalog first, then NewPipe's signature + `n` fallback.
    // NewPipe v0.26.3 is pinned because v0.26.4's parser fails on the current
    // YouTube player JavaScript used by this fork.
    implementation("com.github.MetrolistGroup.innertubex:innertubex-android:v0.7.0")
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.26.3")
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    // Direct SMB2/3 file access, ported from BitChord's source implementation.
    implementation("com.hierynomus:smbj:0.15.0")
    // BitChord Automix beat/downbeat and vocal analysis models.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.28.0")
    // CTC alignment only: keep MediaCodec as the first path and use FFmpeg
    // as a local-file fallback for formats a device decoder cannot read.
    // This maintained prebuilt includes arm64-v8a and x86_64; other ABIs retain MediaCodec.
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7")
    implementation("com.arthenica:smart-exception-java:0.2.1")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("org.mozilla:rhino-engine:1.8.1")

    // ---- Audio tag & cover editing: Native TagLib ----
    implementation("io.github.kyant0:taglib:1.0.6")


    testImplementation("junit:junit:4.13.2")
    // A real HTTP server for the addon tests. The addon protocol is entirely
    // "what does this app send, and what does it do with what comes back", and
    // a hand-rolled fake of the client would be a test of the fake. Pinned to
    // the OkHttp version already on the runtime classpath.
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}

// Keep the existing standard/release directory, but publish only the requested
// app-full-* artifact names for every ABI split and the universal APK.
val renameStandardReleaseApks = tasks.register("renameStandardReleaseApks") {
    doLast {
        val outputDir = layout.buildDirectory.dir("outputs/apk/standard/release").get().asFile
        if (!outputDir.isDirectory) return@doLast

        // AGP may keep the freshly packaged APK under intermediates/apk after
        // this task renamed the previous output. In that case, scanning only
        // outputs/apk finds no app-standard file and leaves a stale app-full
        // APK in place. Always publish the newest standard APK for each ABI.
        val intermediateDir = layout.buildDirectory.dir("intermediates/apk/standard/release").get().asFile
        val candidates = sequenceOf(outputDir, intermediateDir)
            .filter { it.isDirectory }
            .flatMap { dir ->
                dir.walkTopDown()
                    .filter {
                        it.isFile && it.name.startsWith("app-standard-") &&
                            (it.name.endsWith("-release.apk") || it.name.endsWith("-release-unsigned.apk"))
                    }
                    .asSequence()
            }
            .distinctBy { it.canonicalPath }
            .groupBy { it.name.replaceFirst("app-standard-", "app-full-") }

        // A previous run may have left artifacts for an ABI that is no longer
        // produced. Clear published full names before copying the current set.
        outputDir.walkTopDown()
            .filter {
                it.isFile && it.name.startsWith("app-full-") &&
                    (it.name.endsWith("-release.apk") || it.name.endsWith("-release-unsigned.apk"))
            }
            .forEach { it.delete() }

        candidates.forEach { (outputName, files) ->
            val source = files.maxByOrNull { it.lastModified() } ?: return@forEach
            val destination = outputDir.resolve(outputName)
            if (source.canonicalFile != destination.canonicalFile) {
                source.copyTo(destination, overwrite = true)
                destination.setLastModified(source.lastModified())
            }
        }

        outputDir.walkTopDown()
            .filter {
                it.isFile && it.name.startsWith("app-standard-") &&
                    it.name.endsWith("-release.dm")
            }
            .forEach { apk ->
                val destination = apk.resolveSibling(apk.name.replaceFirst("app-standard-", "app-full-"))
                if (!apk.renameTo(destination)) {
                    throw GradleException("Could not rename ${apk.name} to ${destination.name}")
                }
            }
        val metadata = outputDir.resolve("output-metadata.json")
        if (metadata.isFile) {
            metadata.writeText(metadata.readText().replace("app-standard-", "app-full-"))
        }

        // AGP emits app-standard-* as its intermediate public output. Keep the
        // user-facing output directory unambiguous: Standard artifacts are
        // named app-full-* only, never a second app-standard-* copy.
        outputDir.walkTopDown()
            .filter {
                it.isFile && it.name.startsWith("app-standard-") &&
                    (it.name.endsWith("-release.apk") || it.name.endsWith("-release-unsigned.apk"))
            }
            .forEach { apk ->
                if (!apk.delete()) throw GradleException("Could not remove duplicate Standard APK ${apk.name}")
            }
    }
}

tasks.matching { it.name == "assembleStandardRelease" }.configureEach {
    finalizedBy(renameStandardReleaseApks)
}
