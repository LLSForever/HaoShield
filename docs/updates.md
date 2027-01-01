# Updating a test build from inside the app

Test builds of Hǎo Shield update themselves from the
[Latest debug build](https://github.com/LLSForever/HaoShield/releases/tag/debug-latest)
release, so a merge to `main` reaches the phone with a tap or two.

## How it looks

- **Home:** when a newer build is out, one quiet line sits above Journal and Settings:
  "Build 52 is ready", with **Update** and **Not now**. Not now sets that build aside, so
  Home doesn't mention it again; a later build is offered as usual. Nothing shows on Home
  while protected time runs.
- **Settings > Updates:** which build is on the phone, a switch for looking when the app
  opens (on by default), the state of any update, and **Look now**.

## What happens on Update

1. The app reads `build-info.txt` again, so Update and Try again use the release as it is now.
2. It downloads `haoshield-debug.apk` from the release into its own cache.
3. It checks the download against that fresh `build-info.txt`: same size, same SHA-256, the same app,
   a higher build number, and signed with the same key as the copy on the phone. If the size or
   the hash does not match, it reads `build-info.txt` once more and, when the release has changed,
   downloads again.
4. It hands the APK to Android's package installer, which shows its own screen to confirm.
   The first time, Android asks you to let Hǎo Shield "install unknown apps"; the line on
   Home or in Settings takes you there with **Allow**, and the update carries on when you
   come back.

Android keeps the app's data, its permissions and its accessibility service switched on
across an update, as for any app update.

## What the release carries

CI writes `build-info.txt` beside the APK on every build of `main`:

```
versionCode=52
versionName=1.0.0-build.52
commit=abc1234
sha256=<SHA-256 of the APK>
size=<bytes>
signer=<SHA-256 of the signing certificate, if apksigner could read it>
```

The build number is GitHub's run number, the same one stamped into the APK's version code,
so a higher number is always a newer build.

## Signing: one key for every build

Android only installs an update over an app signed with the same key. Without the
repository secret `DEBUG_KEYSTORE_BASE64`, every CI run signs with a throwaway key, and no
update can go over the last one. The app sees this before downloading (from the `signer`
line) and says so, with a link to the release page.

To fix it once and for all, add the secret (Settings > Secrets and variables > Actions >
New repository secret, name `DEBUG_KEYSTORE_BASE64`, value the base64 text of a debug
keystore whose alias is `androiddebugkey` and passwords are `android`). After that, the
copy already on the phone still carries an old throwaway key, so it has to be uninstalled
once, which clears its data, and the next build installed from the release page. Every
build after that updates in place.

## Limits

- Only CI builds look for updates. A build made on a computer is always version 1 and
  says so in Settings.
- A look that fails on opening (no signal, the release being replaced at that moment) is
  silent; Settings > Updates shows the reason when you look by hand.
- The updater only talks to `github.com` and GitHub's download hosts, over HTTPS, checked
  again after redirects.
