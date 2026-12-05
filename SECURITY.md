# Security

## Where to get TwinnDroid

The only official place to download TwinnDroid right now is the [Releases page](../../releases) of this repo. If I publish it somewhere else later (F-Droid, Orion Store, Google Play), I'll list it here and in the README myself.

Copies on other sites weren't uploaded by me and may be old or modified. TwinnDroid installs and signs apps on your phone, so please only get it from a source you trust.

## Checking your copy is official

Every official release is signed with my release key. Its SHA-256 certificate fingerprint is:

```
1C:DA:AA:9B:7F:DB:AA:1A:BE:FD:D6:1B:59:D8:F7:2A:A6:E6:3F:65:6C:29:88:B8:F4:7B:9E:E5:AB:95:EE:FC
```

TwinnDroid Lab, the experimental companion app, is signed with its own, separate key. Its SHA-256 certificate fingerprint is:

```
13:E9:67:4F:4E:BC:C3:98:22:99:2A:4D:FE:C5:23:CB:55:1E:04:C7:2C:05:C5:92:7A:C8:84:93:59:8B:30:0A
```

You can check TwinnDroid two ways:

- **In the app:** Settings → About shows **Official build** with a tick. A copy signed by anyone else shows **Unofficial build** instead.
- **On a computer:** `apksigner verify --print-certs TwinnDroid.apk` and compare the `SHA-256 digest` line with TwinnDroid's fingerprint above. Do the same with `TwinnDroid_Lab.apk` and Lab's fingerprint.

Android also won't let a differently signed copy install over an official one, so if an "update" from somewhere else refuses to install, that's why.

## What TwinnDroid connects to

- **GitHub's public API**, once when the app starts, to see if there's a newer release. You can turn this off in Settings → Updates. Nothing about you or your clones is sent.
- **GitHub's release downloads**, only if you turn on **Download and install updates in TwinnDroid** (off by default), to fetch the update APK. See below.
- **Shizuku**, locally on your phone, if you've set it up.
- **Your browser**, when you use **Report an issue**. TwinnDroid only opens a prefilled GitHub issue form there. It sends nothing itself, and you decide whether to submit it.

There are no analytics, ads or trackers.

## In-app updates

The switch is off by default and stays off on an unofficial build. When it's on, TwinnDroid checks all of this before it hands anything to Android's installer:

- It only asks for an address that starts with `https://github.com/starlightjulie/TwinnDroid/releases/download/`, followed by a tag and a file named exactly `TwinnDroid.apk`. Anything else, including any other asset in the release, is ignored. GitHub redirects that address to its own storage, and TwinnDroid follows the redirect without checking where it ends up, so the checks below on the file itself are what you rely on.
- The downloaded APK must be TwinnDroid's own package, and every signer on it must match the official SHA-256 fingerprint above. A file with no signer, or with an extra one, fails.
- Its version code must be higher than the one installed, so it can't be used to move you back to an older version.
- Android's own installer then asks you to confirm. TwinnDroid never installs an update silently.

If any check fails, the file is thrown away and nothing installs. Android would also refuse an update signed with a different key anyway.

## Get Lab in the app

**Get Lab** uses the same switch as in-app updates, off by default. When it's on, TwinnDroid checks all of this before it hands anything to Android's installer:

- It only asks for an address that starts with `https://github.com/starlightjulie/TwinnDroid/releases/download/`, followed by a tag and a file named exactly `TwinnDroid_Lab.apk`. Any other asset is ignored. As with TwinnDroid's own update, GitHub redirects that address to its own storage and TwinnDroid doesn't check where it ends up, so the checks on the file itself are what you rely on.
- The downloaded APK must be package `com.twinndroid.lab`, and every signer on it must match Lab's SHA-256 fingerprint above. That fingerprint is pinned inside TwinnDroid. A file with no signer, or with an extra one, fails.
- Android's own installer then asks you to confirm. TwinnDroid never installs Lab silently.

If any check fails, the file is thrown away and nothing installs. TwinnDroid and Lab never accept each other's keys: Lab's download has to be signed with Lab's key, TwinnDroid's updates have to be signed with TwinnDroid's key, and neither is accepted in place of the other.

## The sandbox and device admin

The sandbox needs TwinnDroid to be the owner of a work profile, so Android's setup calls it an admin. That only applies inside the sandbox. It has no control over the rest of your phone, and it can't read your personal apps or data.

The two halves of TwinnDroid talk through one bridge. Only apps signed with the same key as TwinnDroid can use it, so nothing else on your phone can send it commands.

Apps in the sandbox are only as separated as Android's work profile makes them, and clones are only as locked down as the options you pick. Screenshots and anything with accessibility access can still see the screen, and network traffic still goes out through the same connection.

## Spaces and Shizuku

Spaces are made with Shizuku, which runs TwinnDroid's helper as the shell user. That helper only accepts a few fixed commands, and never runs anything you type. Before it changes a space, it checks that the user is a clone profile with a name TwinnDroid gave it, so it can't touch your personal profile, the sandbox, Secure Folder or a clone profile your phone made for its own dual apps. TwinnDroid itself is never put into a space.

Apps in a space are kept apart by Android, the same way any second user is, except that clone profiles share photos and media with your personal side.

Three more helper methods came with 3.0.0, and they have limits too:

- **`testLaunch`** starts an app's launcher activity in the main user so TwinnDroid can say why it won't start. In the app it's only used for clones, but the service itself accepts any well-formed `package/Activity` name (never TwinnDroid itself), and it waits 3 to 10 seconds, whatever it's asked for. It reads the log without clearing it and sends back only log lines about that app (at most 256 KB, cut at a whole line): its own processes in the main user (so the same app in a space or the sandbox doesn't get mixed in), crash reports that name it, and the system's "Start proc" lines for it. It doesn't return the rest of the log. The log lines are text for you to read, and nothing is run from them.
- **`stopSpace`** stops a space that's running. It runs the same check as the other space commands first, so it only works on clone profiles TwinnDroid made.
- **`runningUsers`** only reads which users are running. It changes nothing.

None of these runs anything you type, and they all need Shizuku, so they only work when you've set it up and authorized TwinnDroid.

## TwinnDroid Lab

TwinnDroid Lab is a separate, experimental app. TwinnDroid never trusts it, binds to it, reads anything back from it or gives it a permission. All TwinnDroid ever does is send Lab one outgoing message with a package name in it, so Lab knows which app you picked, and it sends it only to Lab's own package. Apps inside Lab share one identity, so treat Lab as a convenience, not as isolation.

Lab is signed with its own key and never TwinnDroid's. That matters for two reasons: a compromised or malicious Lab can't pass itself off as TwinnDroid, and it can't push an update over TwinnDroid, because Android only accepts an update signed with the same key as the app it replaces. It also means Lab can't use TwinnDroid's bridge, which only accepts apps signed with TwinnDroid's key.

Lab only checks GitHub for its own updates. Once when it starts, it asks GitHub's public API whether a newer Lab release exists, and if one does, it shows a dialog that opens the release page in your browser. Lab never downloads or installs an update itself, and nothing about you or the apps inside it is sent.

## Reporting a problem

If you find a security issue, please don't open a public issue. Use GitHub's [private vulnerability reporting](../../security/advisories/new) instead, and I'll get back to you as soon as I can.
