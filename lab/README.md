# TwinnDroid Lab (experimental)

TwinnDroid Lab is a separate app that runs other apps inside itself, as many as you like, without root and without a work profile. It's for the apps that refuse to be cloned: they keep their real name and signature because Lab never rebuilds them. It's based on [NewBlackbox](https://github.com/ALEX5402/NewBlackbox) (see [NOTICE](NOTICE)).

**Read this before you use it.** Lab doesn't keep apps apart the way TwinnDroid's sandbox and spaces do. Every app you add runs as part of Lab itself, so:

- apps in Lab can read each other's data, whichever space they're in
- they all get whatever permissions you give Lab
- some apps notice they're running inside another app and refuse to work

It's a convenience for compatibility, not isolation. Don't put banking apps, password managers or anything sensitive in here. For real separation, use the sandbox or spaces in TwinnDroid.

**Play Protect will warn you when you install it.** Lab is built for an older version of Android (target SDK 28), because the engine needs that to run other apps inside itself, and Play Protect flags anything built for a version more than two behind your phone's. It'll say **Unsafe app blocked**. To install it anyway, tap **More details**, then **Install anyway**.

## What it does

- **Named spaces.** Make as many as you want, rename them, delete them. Each space keeps its own copy of an app and its data. The first one, Lab 1, can't be deleted.
- **Add app.** Pick any app you have installed and Lab puts a copy in the current space. Your real app isn't touched. **From a file** takes .apk, .apks, .xapk and unencrypted .apkm files instead, so the app doesn't have to be installed. Lab has one version of each app for all its spaces, so adding a file for an app that's already in Lab replaces it everywhere.
- **Locked shortcuts.** Put an app from a space on your home screen. Every shortcut carries a secret key that only Lab knows, so no other app can start one by sending Lab a plain intent.
- **Open in Lab.** In TwinnDroid, **Open in Lab** on an app sends Lab its package name. Lab opens, shows you the app and always asks before adding it. TwinnDroid never gets anything back.
- **Settings.** Light, dark or system theme, colour presets, two Christmas backgrounds and app icons, wallpaper colours, installing Google services into a space, a background helper, 23 languages, and the open-source notice.
- **Updates.** Once each time Lab starts it asks GitHub whether a newer Lab exists, and the dialog just opens the release page. Lab never downloads or installs anything itself, and you can turn the check off.

## What's different from NewBlackbox

- Renamed to `com.twinndroid.lab`, and signed with its own key, never TwinnDroid's, so nothing inside Lab can talk to TwinnDroid's sandbox.
- No crash log uploads and no logcat dump to your Downloads folder. NewBlackbox sends logs and device info to a third-party server when an app crashes.
- No VPN, no fake location, no Xposed module screens, and no settings that hide root or let screenshots through on screens apps keep private.
- NewBlackbox's old screens are gone. Lab has its own, in TwinnDroid's look.
- A warning the first time you open it.

## Building

Lab is its own Gradle project and isn't part of TwinnDroid's build.

- JDK 21 and Android NDK `29.0.13846066`
- The folder you build from can't have spaces in its path. `ndk-build` can't handle them, so copy `lab/` somewhere like `C:\src\lab` first if you need to.
- Debug builds and the unit tests need nothing else:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

- Release builds are signed with Lab's own key, which isn't in the repo. Put the keystore at `~/.twinndroid-signing/lab-release.jks` and next to it a `lab-keystore.properties` with these keys:

```
storeFile=...
storePassword=...
keyAlias=...
keyPassword=...
```

```bash
./gradlew :app:assembleRelease
```

If `lab-keystore.properties` isn't there, a release build stops with an error rather than quietly signing with the debug key. Never use TwinnDroid's key for Lab. The release APK is attached to TwinnDroid's releases as `TwinnDroid_Lab.apk`, and its certificate fingerprint is in TwinnDroid's [SECURITY.md](../SECURITY.md).

## Credits and license

Lab is built on [NewBlackbox](https://github.com/ALEX5402/NewBlackbox), which is Apache License 2.0, and so is Lab. See [LICENSE](LICENSE) and [NOTICE](NOTICE).
