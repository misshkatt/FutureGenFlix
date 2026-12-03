# FutureGen Flix

A Netflix-style Android app for Circle Network FTP (BDIX) movies and series.
Developed by **Md Mishkatullah**, **FutureGen Academy**.

## Features
- Splash screen with "Md Mishkatullah · FutureGen Academy"
- Home: auto-sliding banner, Continue Watching, New, Trending, and every Circle category row
- Movies and TV Series tabs, "See all" grids with endless scrolling
- Search across Circle FTP
- Title page: Play/Resume, My List, Download, Share, open in VLC/MX, seasons and episodes with progress
- FTP server browser for Circle's direct index folders
- Player:
  - Audio track switching for dual-audio files (Bangla/Hindi/English…), with an automatic preferred language
  - Built-in subtitles and .srt/.vtt files found next to the video
  - Swipe for brightness and volume, swipe sideways to seek, double-tap ±10s
  - Speed 0.5x–2x, aspect ratio (Fit/Zoom/Stretch/16:9/4:3), screen lock
  - Picture-in-picture, sleep timer, auto next episode, resume where you stopped
  - "Open in VLC/MX" fallback if a file's codec isn't supported by the phone
- Works only on a Circle Network (BDIX) connection; the app hosts no content.

## How to get the APK (GitHub Actions, free)
1. Create a free account at github.com and make a **new repository** (any name).
2. Upload **everything inside this folder** (including the hidden `.github` folder) to the repository.
   Easiest from a computer: *Add file → Upload files*, then drag the folder contents in.
3. Open the **Actions** tab. The "Build APK" job starts by itself (or press *Run workflow*).
4. After about 5 minutes, open **Releases** on the repository page and download `FutureGenFlix.apk`.

## Or build with Android Studio
Open this folder in Android Studio, then *Build → Build APK(s)*.

Signing key: `app/futuregen.jks` (password `futuregen123`). Keep this same file so future
updates install over the old version.

## Windows PC version (`desktop/`)
The same app for Windows, built with Electron. Every push to `desktop/` builds two files in **Releases**:
- `FutureGenFlix-Setup-x.y.z.exe` installs the app with desktop and Start menu shortcuts
- `FutureGenFlix-Portable-x.y.z.exe` runs without installing

Keyboard: Space play/pause, ←/→ 10s, ↑/↓ volume, F fullscreen, M mute, N next episode, A audio, S subtitles, Esc back.
For files whose audio or video format the built-in player can't decode, install VLC: the app opens them in VLC with one click.
