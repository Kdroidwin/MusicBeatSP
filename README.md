# MusicBeatSP

### A local-first music player for Android
**Lossless audio · Synchronized lyrics · Customizable library and player · ReplayGain · AI-powered lyric synchronization · Multiple saved queues · Audio-guided lyric editor · Advanced parametric EQ · Automix · radiko · 音泉 · Podcasts · Music2Emo · Deep player customization · Google Cast**

<br/>

[![Latest release](https://img.shields.io/github/v/release/Kdroidwin/MusicBeatSP?style=for-the-badge&color=6366f1&labelColor=0d1117)](https://github.com/Kdroidwin/MusicBeatSP/releases)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white&labelColor=0d1117)](https://developer.android.com)
[![Hardware audio](https://img.shields.io/badge/Dolby%20Atmos-OnePlus%20%2F%20OPPO-FF0055?style=for-the-badge&labelColor=0d1117)](#oneplus--oppo-hardware-audio)
[![Forked from BitChord](https://img.shields.io/badge/Forked%20from-BitChord-007ACC?style=for-the-badge&logo=github&logoColor=white&labelColor=0d1117)](https://github.com/kushagrasinghx/BitChord)
[![License](https://img.shields.io/github/license/Kdroidwin/MusicBeatSP?style=for-the-badge&color=22c55e&labelColor=0d1117)](LICENSE)
<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Kdroidwin/MusicBeatSP">
    <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png"
         alt="Get it on Obtainium"
         height="55">
  </a>
</p>
<br/>

[**Features**](#features) · [**Download**](#download) · [**Build from source**](#build-from-source) · [**Credits**](#credits-and-attribution)

</div>

---

> **MusicBeatSP** is the MusicBeat fork under a new name and Android application ID. It builds on the open-source BitChord foundation and adds an extensive local music library, playlist, playback, lyrics, artwork, and customization feature set.

The standard Android package is `io.pockets.musicbestsp`. Because this differs from the previous MusicBeat package, Android installs MusicBeatSP as a separate app; app-private settings and data are not migrated automatically.

<p align="center">
  <img src="https://github.com/Kdroidwin/MusicBeatSP/blob/main/Images/Screenshot_20261114-163242.png?raw=true" width="180" alt="スクリーンショット 1">
  <img src="https://github.com/Kdroidwin/MusicBeatSP/blob/main/Images/Screenshot_20261114-163249.png?raw=true" width="180" alt="スクリーンショット 2">
  <img src="https://github.com/Kdroidwin/MusicBeatSP/blob/main/Images/Screenshot_20261114-163303.png?raw=true" width="180" alt="スクリーンショット 3">
  <img src="https://github.com/Kdroidwin/MusicBeatSP/blob/main/Images/Screenshot_20261114-162824.png?raw=true" width="180" alt="スクリーンショット 4">
  <img src="https://github.com/user-attachments/assets/cc14a50e-4b7a-4f8b-ab16-f4de9a063572" width="180" alt="スクリーンショット 5">
    <img src="https://raw.githubusercontent.com/Kdroidwin/MusicBeatSP/9c6d2044608a41f73e8acdbe7f4ddba27793572d/Images/Screenshot_20261114-162601.png" width="180" alt="スクリーンショット 6">
</p>

</div>

## Features

### Audio playback and controls

- Play local high-resolution audio including FLAC, ALAC, WAV, AAC, MP3, OPUS, and OGG Vorbis.
- Use gapless playback and configurable crossfade, playback speed, and pitch controls.
- Override silence skipping per track or playlist without changing the app-wide setting.
- Adjust audio focus from level 0 to 4, control whether playback can start at zero volume, and apply ReplayGain metadata.
- Choose standard ReplayGain leveling, attenuation only, or boost only, and scan local tracks for missing ReplayGain tags.
- Optionally pause playback when the volume reaches zero.
- Play CUE sheets as separate tracks when their referenced local audio is available.
- Choose bit-perfect output on supported Android 14+ USB DAC paths. Optional parametric EQ and reverb default to off; equalizer profiles can be saved per output device.
- Search the AutoEQ headphone catalog and apply a downloaded profile as an approximation for the built-in five-band EQ. Profile lookup requires an internet connection; it is a separate convenience from the parametric EQ.
- Use high-precision parametric EQ with up to 64 filters per channel, shared Global filters and independent Left/Right filters, per-channel preamp, and peak, shelf, low-pass, high-pass, band-pass, notch, and all-pass filter types.
- Save and select EQ presets, import or export supported EEL2 and Equalizer APO filter data, and retain EQ settings in app backup. Imported EEL files are parsed as data; scripts are not executed.
- Enable Automix for analyzed, beat-aware transitions, or use regular crossfade. Automix and crossfade are mutually exclusive; choose an Efficient, Balanced, or Performance analysis mode.
- Adjust stereo width from 0% to 200% with mid/side processing. It is off by default, supports stereo PCM, and is bypassed for bit-perfect output.
- Optionally enable headphone crossfeed: each stereo channel receives a quiet, low-passed blend of the other. It is off by default, applies to stereo PCM, and is bypassed for bit-perfect output.
- Optionally normalize local PCM tracks with EBU R128 integrated loudness (LUFS), separately from ReplayGain. It is off by default, supports an adjustable loudness target, and leaves tracks with no measurement at unity gain.
- Use optional three-band multiband compression and an inter-sample true-peak limiter on the regular PCM playback path. Tune crossover points, each band's threshold, ratio and make-up gain, and the limiter ceiling. Both processors are off by default and bypassed during bit-perfect playback.
- Monitor live momentary LUFS, EBU R128 integrated/short-term/momentary loudness, dynamic range, sample peak (dBFS), and true peak (dBTP). Each meter can be enabled separately and its readings can be reset.
- Optionally enable 360° Surround for a stereo-to-surround mix that can use Android's spatializer and supported headphone head tracking. 360° Panorama adds height cues and quiet room reflections. Both are off by default; headphones and a compatible spatializer are recommended.
- Turn on the lyrics-view karaoke controls for centre-channel vocal reduction and vocal/instrument balance. They are off by default, affect stereo PCM, and are bypassed during bit-perfect playback.
- Automix analyzes beats/downbeats and vocal activity on-device with `beat_this_int8.onnx` and `vocals_umxhq_int8.onnx`. Models can be downloaded into app storage or selected from an external folder; model weights are not bundled in the APK.
- Optionally export separate vocal and accompaniment WAV files from local tracks with the existing Open-Unmix vocal model. This offline action is off by default and uses bounded audio windows; on Android 10+ the files appear under `Music/MusicBeat/Stems`.
- Optionally use SponsorBlock for YouTube-origin tracks to skip selected segments such as sponsor messages, self-promotion, intros, and outros. It is off by default, can color the matching seekbar ranges, and never submits local-only or other-source tracks.
- Optionally enable the app's native DSEE HX software DSP for supported stereo WAV, FLAC, MP3, and AAC sources, including positively identified AAC streams. The native kernel is built for `arm64-v8a` and `x86_64`; unsupported codecs and bit-perfect playback bypass it, and output rates follow the selected route's reported capabilities. It is off by default and does not turn on a phone maker's system DSEE effect.
- Optionally enable Pioneer Stellanova Master Sound Revive (MSR) for stereo PCM input at 32–48 kHz. Its native SDK is not bundled in the source tree or APK; the listener selects a copy of the previously bundled ARM `.so`. The app validates its ELF architecture and requires an ABI-specific SHA-256 match to the pinned binaries documented in [licenses/mastersoundreviveSDK.md](licenses/mastersoundreviveSDK.md), then copies it into private read-only app storage and loads it only when MSR is enabled. This `.so` is executable native code, not a model, and runs with the app's permissions. A hash match confirms identical bytes, not the SDK's provenance, license, or safety. MSR requires an ARM32/ARM64 device with 4 KB memory pages and an output route that advertises packed PCM 24-bit/96 kHz. Unsupported routes and bit-perfect playback use the ordinary path. It is off by default.
- Play DSF and uncompressed DSDIFF as 24-bit PCM through Media3. Native DSD, DoP, and DST-compressed DFF are not supported by this path; DSD playback is off by default.
- Choose to decode otherwise unsupported local audio formats temporarily with FFmpeg. Already-supported formats are left on their normal playback path.
- Save and restore the position of tracks that are at least 15 minutes long, including when switching tracks or stopping playback.
- Open the playback queue with both upcoming tracks and recently played tracks.
- Optionally restart from the first queue item when playback reaches the end.
- Customize Android media controls with a star favorite, a selectable Shuffle/Playlists/Lyrics/Queue action, or hide the app's custom actions while keeping standard playback controls.
- Save named queue snapshots, switch between them, replace or remove them, and load their saved current track and position after a restart.
- Save multiple playback-position bookmarks per track from the player menu, jump back to a saved position, and reorder or remove bookmarks.
- Cast supported local tracks to Google Cast receivers on the local network.
- View audio codec, sample rate, bit depth, bitrate, channels, and buffer information in Stats for Nerds.

### Player customization

- Choose System, Light, Dark, AMOLED Black, Album Art, or a theme based on a locally selected image. Album Art colors the app background, surfaces, controls, and accents from the playing cover.
- Hide lyrics status messages, the saved-lyrics indicator, and audio-quality labels such as Lossless and Hi-Res.
- Show, hide, and reorder available player actions, including Shuffle, Repeat, Like, Playlist/Library, Search, and Queue. Hiding a control does not change its playback state; the Playlist control can use a Library icon.
- Choose and reorder player shortcuts beside the favorite button, including Lyrics, Add to Playlist, Speed and Pitch, Queue, Playlists, Search, Chromecast, and track details. The favorite button can also be reordered.
- Adjust the player background blur independently of the app-wide theme, up to 128 dp.
- Switch to the optional Walkman-style player with a centered cover and track information plus circular playback controls. Tune artwork and lyric transition animations independently from Reduce animation.
- Choose whether portrait and landscape cover art keeps its original proportions in the player, album and playlist pages, and compact-player transitions.
- Enable the **4:3 cover art** option to show still artwork in a tall 3:4 frame in the full-screen player, independently of the library's cover-art layout.
- Show an optional custom full-screen lock-screen player, with paused-state visibility, clock style, animated or tall artwork, flashlight, and a choice of BitChord or camera as the second quick action. Android's overlay permission is required; device authentication remains controlled by Android.
- Swipe down on the main player to return to the mini-player, or swipe up to open the selected lyrics or queue panel. This player gesture setting is on by default and does not apply inside lyrics, queue, or audio-output panels.
- Choose the Now Playing vinyl-record, poster, tape-deck, or speaker layout in addition to the standard and Walkman-style players.
- Keep the floating tab bar or replace it with a popup navigation menu; customize tab order, visibility, labels, and the mini-player's swipe gestures.
- Choose BitChord's Apple-style Liquid Glass navigation: the floating player and tabs use the upstream pill layout, Search joins the expanded tab pill, and the selected tab uses a refractive glass lens. The existing classic and other glass styles remain available.
- Optionally use full-bleed artwork in the player and keep the cover at full size while playback is paused.
- Use translucent frosted-glass surfaces for the queue manager, player details, and compact lyrics artwork area; each has its own setting.
- Match the local track details sheet backdrop to the selected track's artwork.
- Match player action accents and the mini-player surface to the current album art.
- Route the shared app HTTP and HTTPS clients through an optional HTTP, HTTPS, or SOCKS5 proxy. Local services and separate Android/WebView network stacks may still connect directly.
- Optionally show white, black-icon Play and Shuffle controls below album and playlist artwork for stronger contrast on dark album-art themes.
- Replace the main Settings gear with a three-dot overflow icon through a separate display option.
- On wide screens, optionally show synchronized lyrics beside the player. This replaces the old left-side library pane only in this mode; the existing split layout remains available, and artwork taps are disabled only for the side-by-side lyrics mode.
- Replace only the artwork area with lyrics while keeping playback controls, progress, volume, and player shortcuts visible.
- Optionally render a MilkDrop-style audio-reactive visualizer behind the player controls; it is off by default.
- Choose whether the favorite button appears beside the More menu, keep artwork full-size while paused, and open lyrics by tapping the cover.
- Switch the player favorite glyph between a heart and a star.
- Optionally show the artist detail page's Shuffle and library favorite actions in a translucent Liquid Glass style; enabled by default.
- Show or hide the artist name, automatically hide “Unknown Artist,” and center the track information.
- Show or hide the YouTube audio/video version switch; it is hidden by default.
- Keep the screen awake, independently show or hide the Android status and navigation bars, choose portrait, landscape, or system orientation, and select the tab opened at startup.
- Select a pink, black, or green launcher icon.
- Use Japanese translations for the Settings screen and player More menu; additional app languages fall back to English where translations are not available.
- Publish the current track as Discord Rich Presence and customize its activity text and buttons. The account credential is encrypted on-device; this account automation uses Discord's protocol and violates Discord's terms, so the app presents a warning before connecting.
- multichannel downmix

### Library and playlists

- Browse Songs, Albums, Artists, Genres, Playlists, Folders, Composers, Years, Record Labels, and other available library sections. Reorder tabs and hide individual tabs; Composer, Year, and Record Label tabs are hidden by default.
- Save YouTube Music albums and playlists as library shortcuts and reopen them from the Library tab. When signed out, the player’s heart/star remains usable as a device-local favorite; signed-in YouTube Music ratings continue to use the account.
- Add an Album Artists tab alongside Artists, choose to browse an artist's albums before its tracks, and reorder or hide available library tabs.
- Choose whether artist pages open to albums, use a folder hierarchy in search results, and hide the collection top bar on detail pages.
- Long-press to select multiple tracks and add them to a playlist in one action. Search folder results can act on all tracks in that folder.
- Sort folder search results by filename, including numbered names such as `1-01. example.flac`, while displaying the track title and artist from metadata.
- Import `.m3u` and `.m3u8` playlists through Android's file picker. Import playlists from Musicolet backup ZIP files; unavailable tracks are skipped so the rest can still be imported.
- Export every saved local playlist and Favorites together as an archive ZIP containing M3U files.
- Sync playlists and Favorites as M3U files in a Syncthing-shared folder. Scheduled local-folder backup and pCloud WebDAV backup are also available; these jobs are off by default.
- Display folder names from the resolved local directory path, including folders on removable storage, with provider labels as a fallback.
- Connect self-hosted Jellyfin, Navidrome/OpenSubsonic, pCloud, WebDAV, and SMB libraries. pCloud uses its regional official HTTPS WebDAV endpoint; when remote-library display is enabled, compatible remote tracks can appear in This device search and the Songs, Albums, Artists, and Album Artists views.
- Add compatible HTTP music-source endpoints and select them alongside built-in sources when searching. The newer ADDON type queries a configured API and does not download or execute add-on JavaScript. Previously configured legacy JavaScript modules remain supported for compatibility and run in a resource-limited QuickJS sandbox; only configure modules you trust.
- Export playlists as M3U from the playlist menu.
- Choose a persistent app-private storage location for extracted local album artwork so it survives cache cleanup and app restarts, without requesting additional storage access.
- Drag to reorder playlists and reorder tracks within a playlist independently.
- Reorder tracks in a playlist by dragging, select tracks in bulk, and adapt selection action contrast to the current surface.
- Choose a custom image for a playlist cover, and use list or grid layouts with optional small album artwork in list view.
- Browse listening history and most-played tracks. Search settings by name and include settings, playlist data, and saved queue snapshots in app backup and restore.
- Review tag-edit history and restore a previous set of metadata values for a track.
- Keep long playlist titles on one line by default, with user-entered line breaks preserved; playlist detail rows remain independently laid out.
- Rip audio CDs with a compatible USB optical drive. Configure the available output format, destination, naming, and quality options; the CD source itself is 16-bit/44.1 kHz stereo.
- Search MusicBrainz for track and release metadata from the tag editor.
- Music2Emo can optionally analyze local music for Home recommendations. Its roughly 91 MB models are downloaded separately; audio stays on-device. The mobile port omits chord-progression estimation.
- Shazam

### Lyrics and artwork

- Display the first lyric line for timed and plain lyrics while preserving synchronized scrolling and highlighting.
- Create synchronized lyrics with the audio-guided editor, which records line timestamps during playback. The optional furigana setting renders `漢字((かんじ))` readings above their kanji as ruby text instead of showing the marker parentheses.
- Hide generated lyric status text, unavailable and saved-lyrics labels, or instrumental gap notes. Set lyric size and alignment, and choose which playback controls appear on the lyrics screen.
- Configure double-tap seeking and optional skip buttons, including their intervals and whether seconds labels appear.
- Cache and prefetch local album artwork to speed up track changes; optionally load the local artwork library at startup.
- Use high-resolution local artwork in the player and customize playlist cover images.
- Use the optional audio cutter from local track details to export a trimmed AAC copy; the original file remains unchanged.
- Optionally translate lyrics into the device language on-device with the PLaMo 3 Translate 0.8B Q4_K_M GGUF model. The model is downloaded separately (about 573 MB), is not included in the APK, and requires the Standard build with network access for its initial download. Original lyrics and timestamps are preserved; translations are cached locally.
- Use the downloaded PLaMo model to preview Japanese lyric orthography corrections before applying them.
- Align plain lyrics to audio with optional CTC forced alignment. First use downloads a separate model of about 1.26 GB; the audio is processed on-device.
- Optionally append a separate one-character-synchronized search result made with the CTC model. Regular provider results appear first; the CTC model then aligns a found lyric, or a fetched fallback lyric, to locally available track audio. This setting is off by default and may download the approximately 1.26 GB model.
- Search full local lyrics from the Search tab and identify word-synchronized results in the result list.
- Lyrics are supported from Apple Music, KuGou, LyricsPlus, LRCLIB, Irc.red, PaxSenix, BiniLyrics, BetterLyrics, BetterLyrics Portato, PaxSenix: Spotify, PaxSenix: Musixmatch, Unison, YouTube captions, YouTube Music, Musixmatch, Genius, PetitLyrics, QQ Music, Followlyrics, NetEase Cloud Music, JoySound, 歌ネット, UtaTen and　J-Lyric.

### Widgets and appearance

- Keep the two existing playback widgets and add a third square album-art widget with track title and playback controls.
- Adjust widget-wide transparency or widget-background transparency separately, where the selected widget layout supports that setting.
- Expose playback state, track metadata, and artwork through Android's standard media session for external music widgets such as KWGT.
- Use the album-art color theme throughout the app, in addition to the System, Light, Dark, and AMOLED Black themes.
- Enable Offline Mode to block the app's network requests; local files and saved caches remain available. Online catalog, lyrics, casting, and connected services need their respective network or device connections.

### Supported Sources

- YouTube Music search and playback are opt-in and disabled by default; the app does not make YouTube Music requests while the feature is disabled or Offline Mode is active.
- YouTube Music video browsing, selectable YouTube Podcasts in the Radio tab, local audio, and optional in-app video playback. In-app video playback is off by default.
- radiko and 音泉（onsen.ag） radio services and podcast streams.
- Browse live internet-radio stations by city with the map-based World Radio source.
- Khinsider soundtrack listings, compatible user-configured ADDON APIs, and retained legacy modules.
- Tidal and Qobuz track search with verified lossless streaming through the Zarz broker.
- Jellyfin, Navidrome/OpenSubsonic, pCloud through regional WebDAV, generic WebDAV, and SMB remote libraries.
- Imported local playlists, audio CDs on compatible USB drives, and supported podcast feeds.

### Lyrics and metadata tools

- Search multiple lyrics providers by title, artist, and album, with word-synchronized karaoke lyrics where available.
- Embed downloaded lyrics into supported audio tags and edit common metadata fields, including title, artist, album, track number, disc number, year, and genre.
- Use Android's storage framework and permission flows for local media access and metadata writes.

## OnePlus / OPPO hardware audio

OxygenOS and ColorOS devices can whitelist specific package IDs for system audio effects such as Dolby Atmos, Dirac Audio, and OReality Audio. The standard edition uses the MusicBeatSP package ID; the dedicated QQ Music and KuGou editions retain their vendor-whitelisted IDs for compatible devices.

| Edition | Android application ID | Intended use |
| :--- | :--- | :--- |
| Standard | `io.pockets.musicbestsp` | General Android devices |
| QQ Music compatibility | `com.tencent.qqmusic` | OnePlus, OPPO, and Realme system audio effects |
| KuGou compatibility | `com.kugou.android` | Alternative OnePlus / OPPO whitelist |

## Download
Download APK from the [Releases](https://github.com/Kdroidwin/MusicBeatSP/releases)

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Kdroidwin/MusicBeatSP">
    <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png"
         alt="Get it on Obtainium"
         height="55">
  </a>
</p>

Download APK artifacts from the [Android CI workflow](https://github.com/Kdroidwin/MusicBeatSP/actions/workflows/android.yml), not from GitHub Releases. Choose a successful run on `main`, then download `musicbeat-standard-release` or `musicbeat-nointernet-release` from its Artifacts section. Each artifact contains the ABI-specific APKs for that edition. GitHub requires users to be signed in with read access to download workflow artifacts.

To start a build manually, select **Run workflow** on the Android CI page and choose `standard`, `nointernet`, or `both`. The default is `both`; each selected edition is uploaded as its own artifact. Main-branch pushes no longer publish GitHub Releases; the Release Pipeline runs only for version tags or when started manually.

| APK | Recommended devices |
| :--- | :--- |
| `arm64-v8a` | Most modern Android phones |
| `universal` | Devices when the CPU architecture is unknown |
| `armeabi-v7a` | Legacy 32-bit devices |
| `x86` | 32-bit x86 devices and emulators |
| `x86_64` | Emulators and x86 devices |

## Build from source

### Requirements

- JDK 17
- Android SDK Platform 37 and Android Build Tools 36.0.0
- CMake 3.22.1 or newer for the native TagLib components

### Commands

```bash
git clone https://github.com/Kdroidwin/MusicBeatSP.git
cd MusicBeatSP

# Standard release APK
./gradlew assembleStandardRelease

# Offline release APK without the INTERNET permission
./gradlew assembleNoInternetRelease

# Android Automotive OS media APK (Standard edition)
./gradlew assembleStandardAutomotive

# Standard Wear OS companion APK
./gradlew :wearos:assembleStandardRelease

# OnePlus / OPPO compatibility editions
./gradlew assembleQqmusicRelease
./gradlew assembleKugouRelease

# Development build
./gradlew assembleDevDebug
```

APK files are written to `app/build/outputs/apk/<flavor>/<build-type>/`. The `automotive` build type is a separate Android Automotive OS media-app APK: it exposes the shared media library service to the car's system UI and excludes the phone launcher UI. It can be requested from Android CI's manual `android-auto` edition (this is for Android Automotive OS direct installs; the Standard phone APK keeps Android Auto projection support). Release signing is configured locally through `keystore.properties`; do not commit the keystore or its passwords.

YouTube Music PoToken support requires `YOUTUBE_PO_TOKEN_API_KEY` in `local.properties` or the build environment. Keep the key out of source control. Android client keys are included in the resulting APK, so restrict them to the intended API and client where possible.

## Linux desktop

The Linux edition is a dedicated offline fork of BitChord's Compose Desktop app, included under [`linux-offline/`](linux-offline/README.md). It scans and plays local files, reads embedded and sidecar artwork, keeps a persistent queue and playlists, and keeps BitChord's desktop player UI. Network catalogs, accounts, online lyrics fallback, Canvas, and Listen Together are disabled in this build. The AppImage build and local source-tree details are documented in [`linux-offline/README.md`](linux-offline/README.md).

## Security and binary provenance

- Untrusted legacy modules and lyric extensions use a public-internet transport. Both DNS answers and the address of the connected socket are checked, so an IP-literal URL or a redirect cannot bypass the private-network boundary. The newer ADDON API does not execute downloaded JavaScript.
- Legacy module scripts with Ed25519 metadata are verified before QuickJS execution. Older unsigned module indexes remain supported with a per-source first-use SHA-256 pin for compatibility; that TOFU pin cannot authenticate the first download, so only configure a legacy source you trust.
- The DLNA/UPnP renderer is disabled by default, binds only to an active Wi-Fi or Ethernet interface, accepts subscriptions only from the same LAN, limits active subscriptions, and re-checks callback addresses before every notification. It still has no user authentication; enable it only on a trusted local network.
- External `file://` intents are rejected. Import/open flows must use a scoped `content://` provider grant so another app cannot point MusicBeatSP at its private files.
- Release builds are produced in a read-only build job. The GitHub token is not persisted by checkout; only the separate publication job receives `contents: write`.
- API keys and client credentials included in an Android APK are public by definition. Last.fm, Musixmatch, Tidal/Zarz, and other provider values must be scoped, rate-limited, and revocable at their provider; moving them to CI alone cannot make an installed APK secret.
- The Pioneer MSR native SDK is not shipped by this repository. Users must obtain a compatible library from a source they trust; it is executable code with app-level permissions. The app checks ABI and ELF format, but cannot attest to the library's provenance or safety. See [`licenses/mastersoundreviveSDK.md`](licenses/mastersoundreviveSDK.md).

## Credits and attribution

- **[BitChord](https://github.com/kushagrasinghx/BitChord)** — Created by [Kushagra Singh](https://github.com/kushagrasinghx). MusicBeatSP retains and builds on the project's UI and playback foundation.
- **[MusicBeat](https://github.com/SamuelAdmand/MusicBeat)** — Developed by [SamuelAdmand](https://github.com/SamuelAdmand). Forked from BitChord, MusicBeat builds on its UI and playback foundation while adding local music library features and enhanced audio support.
- **[Tinque](https://github.com/nanbeimerco/Tinque)** — Developed by [nanbeimerco](https://github.com/nanbeimerco). Forked from MusicBeatSP, Tinque builds on its foundation with independent left/right parametric EQ, channel swapping, folder browsing, and updated animations.
- **[Auris](https://github.com/OreoMuncher45/Auris)** — Developed by [OreoMuncher45](https://github.com/OreoMuncher45). A community fork of BitChord, Auris is a lossless-first Android music player for local music and YouTube Music, with a redesigned interface, offline downloads, lyrics, and optional lossless audio add-ons. 
- **[SimpMusic](https://github.com/maxrave-dev/SimpMusic)** — Reference for lyric and online music metadata provider integrations.
- **[ReChord](https://github.com/dabestakoh/ReChord)** — Source for the vinyl-record, poster, tape-deck, and speaker Now Playing artwork components, the live audio-fidelity settings display, and the DNS-over-HTTPS resolver, adapted under GPL-3.0.
- **[Laya](https://github.com/impin2rex/Laya)** — Reference for the Tidal/Qobuz catalogue and Zarz session integration, adapted under GPL-3.0.
- **[Mornye](https://github.com/mornyeapp/Mornye)** and **[Mornye-Extension](https://github.com/mornyeapp/Mornye-Extension)** — References for Zarz signed-session and Tidal/Qobuz stream broker protocols (LGPL-3.0).
- **[SponsorBlock](https://github.com/ajayyy/SponsorBlock)** — Community-maintained segment database and API used for optional YouTube-only segment skipping; see [sponsor.ajay.app](https://sponsor.ajay.app/).
- **[Booming Music](https://github.com/mardous/BoomingMusic)** — Reference for the fast-scroller design and tag-editor workflow.
- **[TagLib](https://github.com/kyant0/taglib)** — Audio metadata parsing and writing.
- **[Haze](https://github.com/chrisbanes/haze)** — Compose backdrop blur effects.
- **[AndroidX Media3](https://github.com/androidx/media)** — Android playback and media-session APIs.
- **[DSEE HX HEQ/DSX kernel](https://github.com/x1aoqv/DSEE_HX_RE)** — MIT-licensed C kernel adapted for the optional application-side native DSP; see [`THIRD_PARTY_NOTICES.md`](app/src/main/cpp/dsee/THIRD_PARTY_NOTICES.md).
- **[PLaMo 3 Translate](https://huggingface.co/pfnet/plamo-3-translate-0.8b-GGUF)** — Optional separately downloaded on-device lyric translation model from Preferred Networks; the GGUF model weights are not bundled in the APK.
- **[llama.cpp](https://github.com/ggml-org/llama.cpp)** — CPU inference runtime used by the optional PLaMo model.
- **Google Cast SDK** — Cast sender integration.
- **[Uyatame-CD-Ripping-Tool-UCRT](https://github.com/uyatame/Uyatame-CD-Ripping-Tool-UCRT)** — Android app to rip and play audio CDs with a USB optical drive (FLAC, AAC, MP3, MusicBrainz).
- **[Radikall](https://github.com/baudmusic/radikall)** — Android radio client for Japanese stations — listen to every Radiko station from anywhere in the world.
- **[AntennaPod](https://github.com/AntennaPod/AntennaPod)** - A podcast manager for Android
- **[BeatFlow](https://github.com/AbhiDevkota/BeatFlow)** - A modern YouTube music client with clean aesthetics inspired from Apple Music.


<div align="center">

**[MusicBeatSP](https://github.com/Kdroidwin/MusicBeatSP)** · Built for local music libraries and everyday listening.

</div>
