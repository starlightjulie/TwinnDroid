# Changelog

Everything that's changed in TwinnDroid, newest first. You can grab any version's APK from the [Releases](../../releases) page.

## 3.1.0

🎄 **Merry Christmas and happy holidays to everyone!** Thank you for using TwinnDroid this year.

- **Two Christmas looks.** **Candy cane** and **Xmas lights** are new presets in Appearance, each with its own moving background and a matching app icon. The candy cane icon is a candy cane, and the lights one is a Christmas tree wrapped in lights. Switch to another preset and your old background comes back. Random only picks the Christmas backgrounds in December.
- **Keep the original package name.** An app you import from a file can now keep its own package name, as long as the original isn't on your phone. There's a button for it under the package field. It's still signed by TwinnDroid, so the Play Store can't update it. (#14)
- **Facebook and Instagram clones leave out their built-in browser.** It could crash the whole clone when it started. If you already have one, rebuild it to get the fix. (#18)
- **TwinnDroid Lab 0.2.0: add apps from a file.** **Add app → From a file** takes .apk, .apks, .xapk and .apkm files, so the app doesn't have to be installed first. It picks out the pieces your phone needs. OBB files aren't copied. (#12)
- **TwinnDroid Lab 0.2.0 dresses up too,** with both Christmas presets, their moving backgrounds and icons. Pick them in Lab's settings.
- Everything new is translated into all 23 languages.

## 3.0.1

- **Leaner spaces.** Some phones put a copy of every built-in app into each new space, like YouTube, Camera, Gallery, Contacts and Files. New spaces now get those taken out straight away, and **Remove extra apps** in a space's menu cleans up the ones you already have. Settings, the Play Store, Chrome, the file picker, your keyboard and anything you added yourself stay, and **Add app** brings anything back.
- **A ping when there's a new version.** If TwinnDroid isn't set to download updates itself, it now sends one notification when a new version is out. Turn off the update check in **Settings → Updates** if you don't want it.
- Fixed the **Add app** list in the sandbox only scrolling from one part of it.
- Clone update notifications are translated now.
- **TwinnDroid Lab 0.1.1:** its always-on notification is called **Lab engine** now instead of BlackBox Core, with Lab's own icon.
- **TwinnDroid Lab 0.1.1 is a lot steadier.** Apps like CoinGecko and Joplin were crashing as soon as they opened on Android 16, and that's fixed. Apps that come from the Play Store in several pieces, like Brave and Chrome, now open instead of showing "Couldn't open". Apps keep working in Lab after they update, and a few newer Android checks no longer crash apps that use them. Chromium browsers (Brave, Chrome, Edge) now start, but they can't show web pages inside Lab yet.

## 3.0.0

- **Spaces.** The Sandbox tab can now make extra spaces on phones that allow it, up to whatever your phone's limit is. A space is one of Android's own clone profiles: apps go in unchanged, keep their real name and signature, and get their own data, so apps that refuse clones can still run more than once. Making spaces and adding apps needs Shizuku. Opening apps and shortcuts doesn't. Photos and media are shared with your personal side.
- **Shortcuts to apps in spaces**, from each app's menu or from your launcher's shortcut list under **Sandbox app**.
- If you reinstall TwinnDroid, it finds the spaces it made before.
- **Report an issue.** **Settings → Help and feedback** and the warning card on a clone both open a GitHub issue form that's already filled in with your app, version and phone details. It opens in your browser and nothing is sent by TwinnDroid itself. You read it, change it and press submit on GitHub.
- **Optional in-app updates.** Off by default. Turn it on in **Settings → Updates** and TwinnDroid downloads the update itself, only the official `TwinnDroid.apk` from this repo's releases. It checks the file is signed with my key and is newer than what you have, then Android's own installer asks you before anything changes. On an unofficial build the switch stays off.
- **Why won't it start?** In a clone's menu, and as a **Test launch** button after a build. TwinnDroid starts the clone for a few seconds with Shizuku, reads its log and tells you in plain words why it closed, with suggestions like trying it in a space or the sandbox.
- **Open in Lab.** There's a link to TwinnDroid Lab now. It's an experimental companion app and a separate download. Apps inside it share one identity, so it's a convenience and not isolation. TwinnDroid only tells it which app you picked and never trusts anything back from it.
- **More for spaces.** Install the original app into a space from the editor, pause a space until restart and resume it, and spaces are now in your backups. When you restore, TwinnDroid offers to recreate them. Their data and logins aren't in the backup, so they start fresh.
- **Get Lab in the app.** The Get Lab button now downloads TwinnDroid Lab for you instead of sending you to the releases page. It uses the same switch as in-app updates (**Settings → Updates**), only takes the official `TwinnDroid_Lab.apk`, and checks it's signed with Lab's own key before Android's installer asks you. If the switch is off, the button still opens the releases page. Play Protect will probably call Lab unsafe because it's built for an older version of Android, which its engine needs. Tap **More details**, then **Install anyway**.
- **What's new.** Tap **See what's new** next to **Official build** in Settings. It lists what's new, changed, fixed or removed in the version you have, and it stays there after updates.
- **First-time hints.** On a fresh install each screen shows a few short hints, each with a **Got it** button and a bit more detail if you want it. **Skip hints** turns them all off, and **Settings → Help and feedback → Show hints again** brings them back.
- **Opening animation.** A short intro in your theme colours when you open the app. Pick **Off**, **Fast** or **Default** in Appearance or on the main Settings screen. Tap it to skip.
- Shizuku installs no longer time out, and special access shows correctly on Android 8 and 9.
- Everything new is translated into all 23 languages.

## 2.3.0

- **Tidier Sandbox tab.** Adding apps and moving files now sit behind one **Add** button, and the rules open in their own sheet, so your apps come first.
- **Removed the Allow personal files rule.** It didn't do anything. Android already lets apps in the sandbox pick personal files and photos through the system pickers, and **Block sharing in** is what turns that off, so its description says that now. Picking a whole personal folder still isn't possible, because Android doesn't support it from a work profile.
- **Took out the texting and dialling change from 2.2.1.** Android already sets that up for every work profile, so it wasn't fixing anything. Sorry for the confusion there.
- Fixed the Sandbox list scrolling up under the status bar.
- Everything new is translated into all 23 languages.

## 2.2.1

- **Fixed Reddit clones failing to install.** Some apps keep a file provider's name in a string resource instead of the manifest. TwinnDroid wasn't renaming those, so the clone clashed with the original and Android refused to install it. It renames them now, so the app's own code uses the new name too.
- **Texting and calling from the sandbox works on every Android version.** On some versions, apps in the sandbox couldn't hand a text or a phone number over to your normal messages or phone app. Banks use that to verify your number. *(Turned out Android already did this on every version, so this changed nothing. Taken out in 2.3.0.)*

## 2.2.0

- **Sandbox app shortcuts from your launcher.** Launchers and shortcut apps now list **Sandbox app** under shortcuts. Pick a sandboxed app and you get a shortcut that opens it, frozen or not. Opening it from an activity launcher asks which app you want.
- **Let sandbox apps pick your personal files.** A new rule, off by default. Turn on **Allow personal files** and the system file and photo pickers inside the sandbox can reach your personal side, so you can upload things without moving them across first. Newer Android versions already let some pickers through on their own; this opens the rest, and older versions need it for any of them. Apps with their own built-in gallery still only see the sandbox. *(Turned out this didn't do anything, because Android already allows it. Removed in 2.3.0.)*
- **A heads-up about developer options.** Some banking and payment apps won't run while developer options are on, and that's a setting for the whole phone that the sandbox can't hide. The Sandbox tab now tells you when they're on and takes you to the switch.
- **Clearer README.** It now says up front that clones don't need a work profile and the sandbox is the optional part that does.
- Everything new is translated into all 23 languages.

## 2.1.0

- **My themes.** There's a new **My themes** page under Match app icon in Appearance, with drop-downs for custom colours, background & effects, text size and the home header. Set it all up how you like, save it under a name, and switch between your saved themes with one tap. Everything's still in the Appearance menu too.
- **Fixed the old theme colour sticking around** behind everything when you changed themes with the background animation off.
- **Fixed clones of some apps getting the wrong icon.** Signal's clone showed one of its welcome pictures instead of its icon and badge, because TwinnDroid's icon could end up sharing an ID with an image from the app's split files. Clones built before this need a rebuild to pick up the fix.
- Everything new is translated into all 23 languages.

## 2.0.0

- **The Sandbox is here.** A new tab sets up a separate space on your phone where apps get their own storage, accounts and contacts, and can't see anything outside it. Android keeps it apart, not TwinnDroid, and it doesn't need root.
- **Apps that wouldn't clone now run.** The sandbox runs apps unchanged, so games like Clash Royale that crash as clones work fine in there. These apps get one copy in the sandbox, on top of your normal install. The warning in the clone editor now has an **Add original to sandbox** button that puts it there in one tap.
- **As many copies as you want of apps that can be cloned.** Put the original and any number of clones of an app in the sandbox, each with its own login. If you're coming from Shelter, that's the big difference, and everything else Shelter does is in here too: freezing, auto-freeze on lock, unfreeze-and-launch shortcuts, moving files across, widgets and the NFC payment stub.
- **Hardened clones.** The clone editor has a new **Sandbox and isolation** section. A clone can get its own signing key, lose sight of other apps, stop other apps reaching it, and lose shared storage, backups, the ad ID, start at boot or internet. It works on any phone, and Android enforces all of it.
- **Control any sandboxed app.** Block camera, location, contacts and more per app, reset an app's data, or set rules for the whole sandbox like blocking copy and paste.
- **Fixed the Customize button** breaking into vertical letters when a clone had an update waiting. Buttons now wrap onto a new line on narrow screens, with big text or in longer languages.
- Everything new is translated into all 23 languages.

## 1.1.5

- **TwinnDroid speaks 23 languages.** Pick one from the new **Settings → Language** menu. That covers the 20 most spoken languages in the world (English, Mandarin, Hindi, Spanish, French, Arabic, Bengali, Portuguese, Russian, Urdu, Indonesian, German, Japanese, Nigerian Pidgin, Egyptian Arabic, Marathi, Telugu, Turkish, Tamil and Cantonese) plus Italian, Vietnamese and Korean. Arabic and Urdu flip the whole layout right to left. It only changes TwinnDroid, not your clones. Some translations might be a bit off, so fixes are very welcome.
- **Update pop-up.** When a new version is out, TwinnDroid tells you when you open it, with the version and what's new. **Update now** opens the latest release here on GitHub. You can turn this off or check by hand in **Settings → Updates**.
- **Official build check.** **Settings → About** now shows whether your copy is an official build signed with my key. TwinnDroid is only officially available from this GitHub page for now, so if it says unofficial, it came from somewhere else.
- **New license.** TwinnDroid is now under the GNU GPL v3 with a few extra terms: forks have to stay open source, keep the credit, say they're modified, and use their own name and icon. 1.1.4 and older stay under MIT.

## 1.1.4

- **Fixed clones getting stuck on "grant file access".** Managers and patchers ask for All files access or Install unknown apps, but their "Open settings" button took you to the original app's page, so the clone could never get it. TwinnDroid now flags any clone that's missing one of these ("Needs … · tap to grant") and lets you grant it in one tap with Shizuku, or opens the clone's own Settings page instead.
- Added **Special access** to each clone's ⋮ menu so you can check and change these any time.
- Tested with Revenge Manager, Shiggy Manager and Morphe.

## 1.1.3

- **Warns you before cloning apps that won't run.** Some apps (Clash Royale and Clash of Clans, for example, plus a lot of banking apps) use anti-tamper protection and close straight away when cloned. There's no way around that without root, so the editor now spots them and tells you up front.
- **Icon editing has its own screen**, and the preview stays pinned at the top while you change the badge, colours and tint.
- **The light theme is easier on the eyes.** The background isn't blinding white anymore, cards stand out, and the animated backgrounds actually show.

## 1.1.2

- **New logo:** the "split droid", one droid head split in two with the clone half lifting off. It's on every app icon, the themed icon, the home header and the README.
- **New cloning animation:** the droid splits apart while your app is copied and turns into two whole droids when the clone is ready.

## 1.1.1

- **Reworked backgrounds**, inspired by [Morphe Patcher](https://github.com/MorpheApp/morphe-manager). Space is now a warp starfield, Circles, Mesh, Shapes, Snow and Lava lamp got redone, and Aurora looks like an actual aurora now.
- **New backgrounds:** Waves, Fireflies, Bokeh and Meteors, plus a **Preview background** button.
- **Customisable home header:** Gradient, Glass, Solid or None, with opacity, real blur, roundness and a floating style, and optional frosted pills behind the icon, title and buttons.
- **5 new presets** (Lavender, Cyberpunk, Nord, Dracula, Matcha), each with a matching app icon, plus a **Match app icon** option.
- Background & effects and Home header got their own menus.

## 1.1.0

- **Animated backgrounds**, theme presets, custom colours, Material You, glass cards and text size.
- **New bottom tab bar**: swipe or tap between Clones, New clone and Extract.
- **Extract APKs** from any installed app as `.apk`, `.apks`, `.xapk`, `.apkm`, or one merged `.apk`.
- **Icon tweaks for clones**: hue, saturation, brightness, contrast, tint, invert, flip and rotate.
- **Animated cloning screen** that shows each step as it happens.
- **Backup & restore** for your clones, signing key and settings.
- Switched to a proper release signing key, and the app is now about 8 MB instead of 26 MB.
- Fixed Discord clones hanging on the loading screen.

## 1.0.0

- First release. Clone installed apps (split APKs included) or `.apk` / `.apks` / `.xapk` / `.apkm` files into separate copies, each with its own login.
- Give each copy its own name, icon (original, number badge or your own picture) and permissions.
- Get told when the original updates, and update the clone in one tap without losing its data.
- Optional prompt-free installs with Shizuku.
