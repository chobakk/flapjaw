# ورورو · Ververoo

A dubbing party game for Android. Watch a short film with no sound, give the characters your worst voices, watch it together and vote for the best one. 1 to 8 players, on one phone or on several phones on the same Wi-Fi or hotspot. No internet, no account, no ads.

Players can dub **their own videos** too: pick one, and the phone finds the best scenes, tells the people apart by their voices and faces, takes out what they said and makes a film to play, all offline. That takes some minutes, and goes on while the screen is off or another app is open.

**Films talk** the first time you watch them, and so do roles nobody records: a video with its original sound, the built-in films with the voices in `assets/talk/<fa|en>/<film>/<role>.m4a` or `.ogg`. What has no voice mumbles (`audio/Talk.kt`).

After each take a needle shows how well the **timing** sat on the original line, whatever was said and however loud; the best of the round is named beside the votes. How it is measured is in `audio/Timing.kt`, and `./build.sh test TimingTest` prints what made and real speech gets.

Every take loses the **noise and echo of the room** before anyone hears it: a small neural network ([DeepFilterNet3](https://github.com/Rikorose/DeepFilterNet), MIT) in plain Kotlin works along while the player is still recording, and whatever the player did loudly and near, laughs, claps and notes held for up to eight seconds, stays. A friend talking a few metres away mostly stays too. If a phone is too slow, the take stays as it was; **Settings > Clear voices** switches it off. The method is `audio/Cleaning.kt`, the same in Python to try on any recording is `tools/clean.py in.wav out.wav`, and `tools/clean-model.py` makes the network's file.

When the film is made, a page shows **who speaks when**: a track for each person, their windows as blocks over the sound. The plus on a track adds one at the red line, holding a person's button while the film runs marks what they say, and a window can be dragged, stretched, heard, given to someone else or deleted. Nobody has to: "Play now" is always there (`editor/Timeline.kt`, `Tracks` in `editor/Strips.kt`).

**Films stay** until the player deletes them, however the page is left; edits are on the disk within a second. They are under **Films** and **Your own video**, with their size. A minute takes up to 30 MB of picture, and 3 to 5 MB for the sound before and the voices found in it, which later edits need (`Pcm.pack` keeps them at 30 to 45 % of what they were).

Every finished film, with everyone's voices in it, can be **saved to the gallery** as a video and sent on from there.

**Install:** download the newest `.apk` from [Releases](../../releases/latest) and open it on a phone with Android 8.0 or newer. After that the game fetches new versions from GitHub by itself: it asks each time it is opened, the download goes on after every cut, also with the game closed, and one tap on the first page installs it. **Settings > About** has the switch.

## Publish an update

From any phone or computer, in one of two ways:

- **Button:** open [Actions > Release Ververoo](../../actions/workflows/release.yml), press **Run workflow** twice. Version and text are filled in from the files `VERSION` and `WHATS_NEW` (first line the version, then what's new) unless you type others.
- **Push:** push a commit that is on `main` to the branch `release`, for example `git push origin main:release`.

Both test, build, sign and publish, and players' phones fetch the update the next time they open the app. Nothing goes out that isn't on `main`, isn't newer than the last version, or hasn't passed the test on Android emulators (push the same commit to `device` first).

It needs two repository secrets: `SIGNING_KEY` (the `.jks` file as base64) and `SIGNING_PASSWORD`. Keep the key safe: phones refuse updates signed with any other key.

## The Cafe Bazaar version

`EDITION=bazaar ./build.sh apk` builds `build/bazaar/flapjaw.apk` for the Cafe Bazaar store: package `com.chobakk.ververoo`, no updater, no games with chips, and after two free rounds it sells a 30-day subscription through Bazaar (product `monthly_full`; the price comes from Bazaar). Put the RSA public key from the game's page in the Bazaar panel into `KEY` in `app/src/bazaar/kotlin/Shop.kt` first; without it the game refuses to sell. `EDITION=bazaar ./build.sh test` checks the shop. What differs is in `app/src/bazaar`; this repository's own version is in `app/src/own`. Every release run also builds it, under **Artifacts**. Upload it to Bazaar yourself, always signed with the same key.

[Privacy](PRIVACY.md) covers both versions.

## Build it yourself

On Ubuntu 24.04 with Java 21: `tools/fetch-libs.sh ~/flapjaw-libs`, then `export FLAPJAW_LIB=~/flapjaw-libs` and `./build.sh test` or `./build.sh apk`. The code is plain Kotlin without AndroidX, and builds without the Android SDK.

**On Android:** `python3 tools/phone_test.py --apk build/flapjaw.apk` plays the whole game on a plugged-in phone and saves pictures; options are at the top of the file. A push to the branch `device-bazaar` does it on emulators with Android 8 and 14, in English and Persian, together with the checks in `app/src/device` (`.github/workflows/device-test.yml`).

**The 3D theatre** is package `stage` (OpenGL ES 3.0, everything modelled in code). See it without a phone: `./build.sh check`, then `tools/glview/see.sh home moods` replays the app's own drawing calls in Chromium (needs Node with Playwright) and puts pictures in `build/glview`; the scenes are in `Takes.kt`: `foyer-tall`, `jury-wide`, `podium-small` and so on show each room with 1, 3 and 8 puppets, `travel`, `curtain` and `bursts` are strips of frames, and `award-tall-3-1` is the prize giving with three puppets and one winner. Rooms are in `Rooms.kt`, their light on the cast in `Engine.LIGHT`, everything see-through or flying in `Air.kt`. `tools/glview/pages.sh [regex]` puts the real pages, in Persian and English on a tall and a small phone, over the theatre behind them and saves them in `build/pages`: the game, the way from an own video to a film (`40-own-look` to `66-own-full`), and a film acted in 3D on every page that shows one (`71-acted-cast` to `76-acted-full`); `PagesTest.kt` walks through them. Don't run it beside `build.sh`: both use `build/main`. After changing a puppet, make the small faces again: `tools/glview/see.sh faces jewels && NODE_PATH=$(npm root -g) node tools/glview/pack.js build/glview app/src/main/assets/puppets`; `see.sh icon` gives the head on the launcher (`res/drawable-nodpi/ic_face.webp`).

**Films acted in 3D** ("Nobody Lives Here", "After You", "The Terror of Fog Lane", "The Last Crispy Piece", "The Penalty", "The Perfect Heist") use the same puppets; how to make one is written at the top of `stage/Director.kt`. `tools/glview/see.sh nobody@3.9,12.6,20-21.5/8` shows moments of one. After changing a film, make the photos that lists and phones without OpenGL ES 3 show: `tools/glview/stills.sh nobody`.

Fonts: Lalezar and Vazirmatn, SIL Open Font License. Your own videos are worked on by these networks, on the phone only:

| What for | Network | Licence |
|---|---|---|
| when anybody speaks | Silero VAD, pyannote segmentation 3.0 | MIT |
| whose voice it is | 3D-Speaker CAM++; WeSpeaker ResNet152-LM, trained on VoxCeleb | Apache 2.0; CC BY 4.0 |
| where faces are, and whose | YuNet; dlib's face network | BSD; public domain |
| whose lips go with the sound | LR-ASD | MIT |
| taking the voices out | BandIt v2 | Apache 2.0 (its code; its author calls the weights permissively licensed) |

`tools/voices-model.py` and `tools/film-nets.py` make the files in the APK from what their authors published. ONNX Runtime 1.28.0 (MIT) runs all but the two small ones, pyannote and CAM++, which are plain Kotlin. Newer versions of it for Android report their use to Microsoft, so look before going past that one.

The built-in films talk with the voices of Kokoro 82M (Apache 2.0). Their lines are in `tools/talk/lines.json`; `tools/talk/make.py` speaks them into `assets/talk`, and its first lines say how. Which voices were looked at and why this one: `tools/talk/VOICES.md`.
