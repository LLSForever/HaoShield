# Hǎo Shield

Protected time, begun and ended by a small physical object you make yourself.

Hǎo Shield is an app for putting the phone's noise at a distance — an Android app first,
with a Windows desktop companion. You choose which apps pull you away, you tap a Shield
you made — a stone, a wooden disc, a printed card — and for as long as the session runs,
those apps rest. Tapping the Shield again ends it. That is the whole mechanism. Everything
else in this repository is in service of making that mechanism honest, kind, and quiet.

## The idea

The app's first-run introduction says it in five short movements, and they are the truest
statement of what this project is for:

1. **The nature of Hǎo.** 好 points to an innate true nature — an original goodness and
   harmony that already exists in a person. It is not something to be created from
   nothing, but something to return to and cultivate. It resonates with three qualities:
   真 truthfulness, 善 compassion, 忍 forbearance.
2. **What pulls us away.** Constant distraction and the distorted currents of modern
   culture quietly draw us from that nature — fragmenting attention, stirring agitation.
3. **The need for space.** Cultivating it takes neither more stimulation nor better
   self-control techniques, but actual room, free from the constant pull.
4. **What Hǎo Shield offers.** A way to create that room: a simple physical object that
   lets you temporarily step out of the flow of distraction.
5. **How it works.** In the protected time this creates, you are free to give your
   attention to what you actually choose — work, family, handcraft, quiet cultivation.
   The app does not force a particular path. It provides conditions.

## The character

好, the character for *good*, is not an abstraction. It is two figures side by side:
女, the mother, and 子, the child. Whoever first cut it into bone three thousand years
ago answered a question philosophers still circle — what is good? Not an idea. A bond;
care, embodied.

The codebase keeps this the way stone carvers signed cathedrals in places no visitor
would look: [Hao.kt](shared/domain/src/main/kotlin/com/haoshield/domain/Hao.kt), in the
one module with no platform, computes nothing and optimises nothing. It holds the
character, the three qualities, and the one rhythm the whole app breathes to — 4.2
seconds, a resting human breath. Every animation that breathes, breathes at that pace.
The app's pulse is not a frame rate; it is a person at ease.

## Three qualities, three design decisions

真善忍 are not decoration. Each governs decisions that were made before they had names:

- **真 — the app does not deceive.** No manufactured urgency, and no invented numbers.
  On the practice path, Reflections may keep one quiet line about the last three or four
  days of reading and of practice, said in words — "three of the last four days", or
  "one hour a day for three days". A missed day changes the sentence and stops. Nothing
  asks you to repair it, and no longest run is kept. When a day leaves that window its
  amount is let go; what remains is a single stroke, up, down, or steady, with no numeral
  and no way to open one. Where the blocking can be slipped past, the copy says so plainly
  rather than implying a wall that isn't there.
- **善 — the boundary is kind.** It *rests* an app rather than forbidding it, it always
  offers a way through, and the journal keeps intentions rather than a tally of failures.
- **忍 — the friction is the practice.** A written intention, a slow fade, a countdown
  that must simply be waited out: each asks the person to sit a moment with an impulse
  instead of acting on it.

## Why a physical object

Most screen-time tools are software promising to protect you from software. Hǎo Shield
moves the key off the screen entirely. The Shield is something you make — an NFC sticker
under a stone or inside a wooden disc, or a code you print and keep beside your desk —
and a Shield session ends only when that object is presented. Reaching for it is a
deliberate, bodily gesture; the tap becomes a small ritual, and the making of the object
is part of the practice. (A software-only mode exists as a lighter way to begin.)

## A boundary, not a wall

During a session, a blocked app can still be reached: passing the boundary costs one
written sentence about why, and lasts fifteen minutes, after which the boundary quietly
returns. Passing through is a renewal of intention, not a toll paid once. The sentence is
kept in Reflections against the app it was written for.

Reflections is a quiet look at the days: a reading stroke that stays visible, and one card
for each day of practice or quiet time. The Journal library keeps written pages — intentions,
session notes, and pages begun by hand — until the person chooses to let one go. The
encouragement band is not a tally of those pages.

## What the app refuses

- **No phoning home.** The app uses the network for two things, both over HTTPS. The
  reader loads the books from `en.falundafa.org` and `gb.falundafa.org`, and Practise plays
  the five exercises' music from `media.falundafa.org`; each can keep a copy on the phone
  for offline use. On the practice path a session plays the official Pudu track from that
  same host, kept on the device after the first fetch. A recording you add to a practice by
  link is played from the address you gave. Test builds (the ones CI publishes) also ask GitHub for the newest test build
  when the app opens, at most every few hours; that can be turned off in Settings > Updates
  (see [docs/updates.md](docs/updates.md)). If the owner unlocks Dev notes on a phone and
  enters a webhook, notes written there are posted to that address; ordinary use never
  does this, and nothing about a person is sent. No other host is contacted. No accounts, no
  analytics, no cloud. The journal, your reading place, your practices and the saved
  copies live and die on the device.
- **No scores.** Nothing ranks you, against yourself or anyone else. The session screen
  shows an incense sketch, not a stopwatch to win. The one exception is the line on
  Reflections described above: recent days, in words, and then only a direction. It is
  not a chart, a board, or a score.
- **No shouting.** The visual language is loose hand-drawn ink lines on paper — sparse,
  tinted softly, at most one piece per screen. If a screen already feels calm, it does
  not get a picture. Art whispers; the 好 glyph anchors.

## The shape of the repository

- [shared/domain](shared/domain) — the principle, platform-free: session rules, the
  Shield token, the unblock policy, the kept journal, and practices with their
  presets. Pure Kotlin, no Android.
- [shared/data](shared/data) — session management and stores built on those rules, and
  the reader's page parser. No book text is kept in this repository; the phone fetches it.
- [shared/ui](shared/ui) — the Compose design system and the app's words (the
  introduction, the Make-Your-Shield guide), shared across platforms.
- [app](app) — the Android body: NFC and camera scanning, the accessibility-based
  blocking service, the overlay, the journal database, and the practice player. No
  exercise music is kept in this repository; the phone fetches it (see
  [docs/practice-sessions.md](docs/practice-sessions.md)).
- [desktopApp](desktopApp) — the Windows body, with its own
  [README](desktopApp/README.md): the same protected time on the machine where the
  hours actually go.
- [docs](docs) — among them the
  [Midjourney art direction](docs/art-direction-midjourney.md) that keeps the fourteen
  ink pieces reading as one hand, and [the gong timer](docs/gong-sounds.md) with where
  its sounds come from, [the optional home screen](docs/home-screen.md), and
  [three ways in](docs/three-ways-in.md) for the choice at the door and the home screen's
  later stages.

## Building

Android: `gradlew :app:assembleDebug`. Desktop: `gradlew :desktopApp:run`. Both work
with the JDK bundled in Android Studio — if `java` is not on your PATH, set `JAVA_HOME`
to `C:\Program Files\Android\Android Studio\jbr`. Packaging the Windows installer has
its own requirements, covered in the [desktop README](desktopApp/README.md).

---

If you found this repository looking for a harder cage, this is not that. The blocking
is honest about its limits, the door is always there, and the friction is gentle on
purpose. Hǎo Shield is not trying to defeat you at your worst; it is trying to give you
room to remember what you are like at your best.
