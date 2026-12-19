# Hǎo Shield as your home screen

An option, off unless you choose it. Most people keep their usual launcher and never see any of
this.

## Turning it on and off

- **Settings → Home screen → Use as your home screen.** Turning the switch on lets Android see
  Hǎo Shield as a home app (until then it isn't even in the phone's list), then opens Android's
  own screen to choose it. On Android 10 and later that is the system's "use as your home app?"
  question; on Android 8 and 9 it is the phone's home app settings page. The app never makes the
  choice for you.
- **Turning it off** withdraws the option and, if Hǎo Shield was your home screen, opens the
  phone's home app page so you can pick your usual launcher again.
- **From the home screen itself:** the bottom of the app list has "Choose another home screen".
- **Always:** uninstalling Hǎo Shield gives the phone back its usual launcher, and safe mode
  starts the phone's own launcher.

## What it is

Pressing Home opens the same Home you know: the 好 glyph and the temple along the foot of the
screen, the way into Read and Practise. A swipe up, or the "Apps" link, opens a plain list of
your apps by name, with a search that looks only at the names on the phone. A long press on an
app opens the phone's own page for it. Work-profile apps are listed with "work" after the name.

Back on Home stays on Home. Pressing Home from anywhere inside comes back to it.

## How it works

`HomeLauncherActivity` is the same app as `MainActivity` (both extend `HaoShieldActivity`) in a
task of its own, declared disabled in the manifest with the HOME category. `HomeScreenRole`
enables it and asks Android to choose it. The app list comes from Android's launcher service
(`InstalledApps`), so no permission beyond the existing launchable-apps query is needed.

## What it doesn't do yet

This is stage 1 of the plan. Protected time doesn't change the list yet: apps you rest are
still caught by the boundary as they are today, which now sends you back to this home screen.
Folding resting apps away during protected time, favourites, and quiet lines such as the next
gong come in later stages. [Three ways in](three-ways-in.md) sets those stages out, along with
the choice of what Home opens onto.

## Known limits

- On many phones the recents screen and the swipe-home animation still belong to the phone's
  own launcher when another app is the home screen. They work, but can look plainer.
- Not yet tried on a real phone.
