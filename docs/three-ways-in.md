# Three ways in

The choice at the door, the encouragement line on Reflections, and rested apps on the home
screen are in the app. Favourites and the quiet gong line are still later. What follows is
the account of how they were meant to feel.

December 2026. Three proposals. The first is a choice at the door, so the
practice tools are offered to the people they are for. The second is a quiet line of
encouragement for reading and sitting, kept too small to become a score. The third is where the
optional home screen can go once it is more than a list of names.

This file describes the app as it is, then the choice, then that line, then the home screen. It
does not change any behaviour. [Home screen](home-screen.md) still says what that option does
today, and the [README](../README.md) still says what the project is for.

## The app today

Hǎo Shield is an offline-first Kotlin app for putting the phone's noise at a distance. Android
(`app/`) is the main body, written in Jetpack Compose. Windows (`desktopApp/`) is the same
protected time on the machine where the hours go, in Compose for Desktop. The rules live in
`shared/domain` and `shared/data`, plain Kotlin with no Android in them. The design system and
the words of the introduction live in `shared/ui`, which is Compose Multiplatform so both apps
can use it.

The mechanism is a session. You choose which apps pull you away. You tap a Shield you made — an
NFC sticker under a stone or inside a wooden disc, or a code you print and keep off the screen —
and for as long as the session runs, those apps rest. Tapping the Shield again ends it. Software
mode is the lighter way to begin: the session starts and ends on screen, with no object. The
Windows app has the same two modes, its own block list, and the same way through. It does not
have the reader, the practices, the gong, or a home screen.

### Protected time

- **A boundary, not a wall.** A rested app can still be reached. Passing costs one written
  sentence about why, and lasts fifteen minutes (`UnblockPolicy`), after which the boundary
  returns. The sentence is kept in the journal against the app it was written for. The same pass
  exists for a rested website.
- **The journal keeps a season.** Entries dim as they age and are let go after thirty days
  (`JournalRetention`). The fade is visible. A journal left to grow would become a ledger, which
  is the hoarding this app exists to resist. It stays the light record; the encouragement line
  below does not turn it into a tally.
- **Ending is its own moment.** Closing a session opens a short reflection — did you come back to
  what you set the time aside for — and that note goes in the journal too. The fifteen minutes
  and the reflection are different doors into the same season of notes.
- **Websites.** Settings → Websites in browsers rests chosen sites in the phone's browsers during
  protected time, during set hours, or once a daily allowance is spent. See
  [website-blocking.md](website-blocking.md).
- **The session screen.** Since [#25](https://github.com/LLSForever/HaoShield/pull/25) the running
  session shows a larger incense sketch and no quotations. The place to name the time sits behind
  a swipe up. If the words are about reading, the session can open the reader
  (`ReadingIntention`). On the practice path Read, Gong, Practise and Journal sit in a centred
  row under the incense; the quiet path and the learn-more path keep Journal alone there.
  End session rests in the top-left corner. Play and pause for the session music sit on the
  lower right. The practice path plays the official Pudu track from `media.falundafa.org`;
  the other paths keep the bundled session music.

### Beside the session

These are present on Android today, on the same Home as the glyph, for everyone who finishes the
introduction.

- **Read.** Zhuan Falun, Essentials for Further Advancement, and Hong Yin through Hong Yin VI,
  each in English and in Chinese (`FalunDafaBooks`, `HongYinBooks`). No book text is in the
  repository. The phone loads pages from `en.falundafa.org` and `gb.falundafa.org` over HTTPS,
  and can keep a copy for offline use. At the end of a chapter a quiet footer offers Previous,
  with the previous chapter's title, on the left and Next, with the next chapter's title, on
  the right. The first chapter leaves the left side empty; the last leaves the right side empty.
  Contents stays on the tap-to-open reader menu. A Hong Yin poem is a chapter, so Next turns
  to the next poem.
- **Practise.** A sequence of recordings or quiet stretches, played inside the app, including with
  the screen off. The five Falun Dafa exercises are a preset, not a special case, and "The five
  exercises" is added the first time Practise is opened. Standing exercises, sitting meditation,
  and a silent twenty-minute sit are one tap away under Add a practice. Anyone can also make a
  practice from recordings on the phone or from an https link. See
  [practice-sessions.md](practice-sessions.md).
- **Gong timer.** Daily times, with a single strike or a run of timed parts. The schedule added
  on first launch is *Sending righteous thoughts*: 5:55, 11:55, 17:55 and 23:55 Beijing time,
  fifteen minutes in three parts of five, switched off. `HaoShieldApplication` writes it once,
  at process start, whether or not the gong page is ever opened. A second preset, a single daily
  strike with no practice attached, can be added by hand and is not written on its own. The gong
  page is opened from Practise. See [gong-sounds.md](gong-sounds.md).

The phone uses the network for those books, for the exercise music on `media.falundafa.org`, for
Pudu on the practice path, for a recording you add by link, and — on test builds only — to ask
GitHub whether a newer build exists. Nothing about you is sent. There is no account, no analytics,
and no cloud. The journal, your reading place, your practices and the saved copies live and die
on the device.

### How a new person arrives

There is one door.

1. Five short pages (`IntroPages`): the nature of Hǎo, what pulls us away, the need for space,
   what Hǎo Shield offers, how it works. They do not name Falun Dafa. Skip is there, and it
   finishes the introduction.
2. A last page asks which language you read in, so that language's books come first on the shelf.
   The guess is kept if you skip before reaching it.
3. "Two ways to begin" (`GettingStartedScreen`): make a Shield now, or begin lightly and make one
   later.
4. Home. The links are always Read, Practise, Journal and Settings. Apps appears as well when
   Hǎo Shield is the phone's home screen.

The only thing remembered is `hasSeenIntro`, on `SettingsRepository`. Once it is set, the app
opens on Home. Settings → Replay introduction shows the five pages again and then returns to
Settings; it does not show "Two ways to begin" a second time. Windows stores the same flag and
never shows the pages.

So today a person who wanted a quiet phone, and a person who wanted the books and the exercises,
walk through the same door and land on the same Home.

### The repository, as of this writing

- [#25](https://github.com/LLSForever/HaoShield/pull/25) is merged: "Hǎo Shield page: intention
  behind a swipe, no quotes, larger incense". That is the session screen described above.
- [#24](https://github.com/LLSForever/HaoShield/pull/24) is merged: "Reader: a quiet text footer in
  place of the turned page". A chapter ends with that footer.

## A choice at the door

The introduction already says the app does not force a particular path. The Home screen does not
yet live up to that: Read and Practise are simply there. The choice makes the path explicit, once,
in the same voice as the five pages, and leaves it easy to change.

The app never says "branch". That word is for this document.

### How it should feel

The same paper, the same ink, one drawing at most, the same quiet type. Three rows, the way
Settings already chooses Software mode or Shield mode: a title, one line under it, a dot when it
is selected. No illustrations of people practising. No recommended badge. Nothing pre-selected.

真 — each row says what it opens and what it leaves closed. 善 — the quiet path is a whole app,
not a lesser one with a prompt to upgrade. 忍 — it is one page. There is no quiz, no account of
why you chose, and no second ask on the next launch.

The five philosophy pages stay in front of the choice, on every path. They say what the room is
for. The choice says what you will do with the room.

Skip on those five pages jumps to the choice. The choice itself has no Skip. A silent default
would decide, for a stranger, whether the books appear. Existing installs are left where they
are: `hasSeenIntro` is already true, so they are on the practice path and are not asked again.
The other ways wait in Settings.

### Where it sits

After the five pages, before "Two ways to begin". "Two ways to begin" stays on every path,
because the Shield is the mechanism for everyone, practice or not.

The language page moves. It exists to order the books, so only the practice path sees it, and it
sees it after the choice. Settings → Language stays with that path too.

### The three paths

Branch A practises Falun Dafa. Branch B does not, and gets the quiet attention app. Branch C is
the learn-more lane: a plain explanation, a soft handoff, and the same attention app behind it.
Those names are for this document. The screen itself uses the sentences below.

Proposed words, in the voice of the introduction. The sense is the spec; the sentences can change.

> **How you use it**
>
> **I practise Falun Dafa.** The books, the exercises and the gong, along with protected time.
>
> **I'm here for the quiet.** Protected time and a journal. Nothing you have to practise.
>
> **I'd like to know what Falun Dafa is.** A short explanation, and a place to learn more if you
> want it. The practice tools stay closed.

| | A · Practises | B · Here for the quiet | C · Learn more |
| --- | --- | --- | --- |
| Protected time, Shield or Software mode | yes | yes | yes |
| Blocked apps, websites, the fifteen-minute pass | yes | yes | yes |
| Journal, reflection, incense, ambient sound | yes | yes | yes |
| Read, Practise, gong | yes | | |
| The short explanation, and the beginner site | | | yes |
| Asked which language you read in | yes | | |

### Branch A — Practises Falun Dafa

This is the app as it is now.

Home keeps Read, Practise, Journal and Settings. The five exercises are added the first time
Practise is opened, as they are today. *Sending righteous thoughts* is added switched off, as
today, but only once this path is chosen — see below, because at the moment it is added on every
launch. The language page and the reading shelf behave as they do now. A session whose intention
is about reading may still open the reader.

### Branch B — Here for the quiet

A complete attention app. The calm is the session itself, which already belongs to everyone: the
breathing glyph, the incense, the optional ambient sound, Do Not Disturb if you allow it, the
sentence behind a swipe, the reflection at the end, the journal that fades. Themes, the test-build
updater, the accessibility button and the optional home screen stay too.

What stays closed:

- Read, and with it Zhuan Falun, Essentials for Further Advancement, Hong Yin, and any fetch from
  `falundafa.org`.
- Practise, the exercise presets, and the gong. The gong is opened from Practise. Its first-run
  schedule is *Sending righteous thoughts*, and the screen that could add the plain daily strike
  is the same screen that offers that preset. The two stay closed together. The plain strike is
  the sort of thing a later quiet timer could offer on its own.
- The language question, and Settings → Language.
- The shortcut that opens the reader when a session's intention mentions reading.

Home's links are Journal and Settings, plus Apps when this is the phone's home screen. The glyph
and the temple do the rest. That is closer to the original mechanism than four equal doors.

Falun Dafa is not named on this path. The five introduction pages already speak of Hǎo and of
真善忍 without naming a practice; they stay as they are.

A plain sitting timer, with no exercise list beside it, would be a natural later addition if this
path feels bare. It is not part of this cut. The silent twenty-minute sit already exists, but only
inside Practise, next to the five exercises. Opening Practise to reach it would put the practice
tools back on the page.

### Branch C — Learn more

The same attention app as the quiet path, with a few pages of explanation first, and those pages
kept in Settings afterwards so they can be read again.

The pages are in the app, short, and offline. They use the introduction's type and its calm. They
do not use the beginner site's promotional voice: no health claims, no testimonials, no "sign up
now". Hǎo Shield explains what the practice is. The site is where someone goes to be taught.

Proposed substance, two pages:

> **What Falun Dafa is**
>
> Falun Dafa, also called Falun Gong, is a spiritual practice. It has five gentle exercises,
> including a sitting meditation, and a teaching about cultivating one's character. That teaching
> is held in three words: 真 truthfulness, 善 compassion, 忍 forbearance. The books and the
> instruction are free.

> **If you want to learn**
>
> The main book is Zhuan Falun. [learnfalungong.org](https://learnfalungong.org) offers free
> lectures and instruction in the exercises. Opening it leaves Hǎo Shield and uses your browser;
> it needs a connection. You can look later. The books and the exercises are not opened in the
> app on this path. Settings can open them if you ever want them here.

The site is a text link, not the primary button. The primary button continues into "Two ways to
begin" and then Home, whether or not the link was opened. That is the soft handoff: the way
forward does not depend on the site, and the app does not fetch it.

Opening the address is `ACTION_VIEW`, the person's own browser. It is not a page inside the app,
and `learnfalungong.org` is not added to the reader's allowlist (`ReaderHosts`) or to
`PracticeLinks.PRESET_HOSTS`. The app's rule stands: it still only talks to the Falun Dafa hosts
it already trusts, and to GitHub on test builds. The browser talks to the beginner site because
the person asked it to. If there is no connection, the pages in the app still make sense, and the
link can fail the way any link fails. Nothing is downloaded ahead of time.

These pages stay with what the practice is. They do not take up its history or its situation in
China. A person who opens the site will meet the site's own account of that.

After the pages, Home is the quiet path's Home. There is no "Learn about Falun Dafa" link on it.
The everyday screen stays the glyph and the temple. Settings keeps "What Falun Dafa is" beside
Replay introduction.

### Changing your mind

Settings gains a section, **How you use it**, with the same three rows. The current one is marked.
It sits with Replay introduction. Replaying the introduction does not ask the question again and
does not change the path; that is a separate row, on purpose.

Changing the path takes effect on the way back to Home. Nothing is deleted.

- Leaving the practice path hides Read and Practise. The reading place, saved book pages,
  routines, downloaded exercise music and gong schedules stay on the phone. Coming back later
  finds them as they were. The journal may already hold sentences about reading or the exercises;
  those fade on their own season and are not scrubbed.
- A practice that is playing, or a gong schedule that is switched on, keeps a way to be stopped.
  Hiding the only screen that can silence a gong would leave it ringing with no door back. One
  line is enough: the practice under way, or the schedules that are on, and a way to end them.
  Schedules that are off do not need a door on the quiet path.
- Choosing the practice path later shows Read and Practise, and then — only then — adds the
  first-run presets, once. `seedPresetsOnce` already promises that a person who deletes a preset
  is not given it back. That promise has to hold across leaving and returning: the "once" is for
  the life of the install, not for each visit to the path.
- The learn-more pages stay readable from Settings on that path, and also from the quiet path if
  someone wants them later. They are an explanation, not a mode that locks the others.

People who already use the app are on the practice path, because that is the app they have. The
new section is how they find the other two. They are not walked through the choice on the update
that introduces it.

### What has to be true in the code

The preference wants a home next to `hasSeenIntro` on `SettingsRepository`, stored the same way
on the phone and in the Windows stores. The two apps do not share settings. Windows has no
reader, no Practise and no gong; it uses the choice for the session music.

Windows now keeps the same choice, because the session music follows it: the practice path plays
Pudu, and the other paths keep the bundled track. Windows still has no reader, no Practise and no
gong, so it does not grow the session dock.

A few of today's behaviours assume the practice tools are always present. Each one has to follow
the path:

- **The gong preset is seeded at launch.** `HaoShieldApplication` calls
  `GongRepository.seedPresets()` every time the process starts, and that writes *Sending
  righteous thoughts* once, switched off. On the quiet path and the learn-more path that write
  has to wait. Seed it when the practice path is chosen, not before the choice, and not on a
  launch that is not on that path.
- **The five exercises are seeded when Practise opens**, in `PracticeListViewModel`. Keeping that
  screen off the quiet path is enough, as long as nothing else constructs it.
- **Home's links are fixed** in `HomeScreen`: Read, Practise, Journal, Settings, and Apps when
  `LocalHomeScreen` is set. Read and Practise follow the path.
- **An intention about reading opens the reader** from `ProtectedScreenViewModel`. That shortcut
  belongs to the practice path only.
- **A practice notification opens `Route.PracticeSession`.** If a practice is actually under way,
  that still has to work after a switch, so it can be ended. If none is under way, there is
  nothing to open.
- **The introduction's finish** in `HaoShieldNavHost` always continues to `GettingStarted` on
  first run, and the language page is glued to the end of `IntroScreen`. The language page becomes
  a step on the practice path only. The learn-more pages are a step on that path only. Both still
  arrive at "Two ways to begin".
- **Deep links and the accessibility button** that begin or end protected time are unchanged on
  every path. A printed Shield scanned by the camera still starts or ends the session.

### Left open

- The sentences on the choice and on the two explanation pages. The sense above is what they have
  to carry.
- Whether the quiet path should later grow a silent timer of its own, with no preset list beside
  it. The first cut leaves Practise closed and lets the session be the quiet.
- Whether the explanation should say anything about the practice's history. This spec keeps the
  pages to what it is, and leaves the rest to the site.

## Encouragement-only tracking

A line for someone on the practice path, so a stretch of diligence can be noticed and a gap can
pass without comment. Its job is to encourage the practice and the habit of returning to it. It
is not there to be beaten, protected, or compared.

The README refuses streaks, manufactured urgency, and scores. That refusal still governs the
session, Home, and anything that would rank a person against themselves or anyone else. This
section is the one narrow exception, and the limits below are what keep it inside the refusal. A
number you can lose, a chart you can study, or a board you can climb is the attachment the line
exists to avoid. When it is built, the README's "no streaks" and "no scores" are rewritten in
the same change, so they name this line and its limits. Until then they still describe the app
as it is.

### The page, and its name

The journal is already the light version of remembering, and the words stay the main event. It
holds the sentence written to pass a boundary, the reflection at the end of a session, and an
ending without the Shield. Entries dim as they age and are let go after thirty days. It does not
count days, sittings, or hours. Reading and sitting are not copied into the entries as figures.

The page may be renamed **Reflections**. That is the truer name for what a person does there.
If it is renamed, the Home link takes the new name with it. Until that choice is made, the app
and this document still say Journal for the screen as it exists (`JournalScreen`).

On that page the encouragement is a quiet hairline band, in caption ink, under the heading. It
is not an entry, and it is not a second column beside the words. Writing belongs during
protected time and when a time ends, not on this page. The band is there only while it has
something to say. Branches B and C have no reader and no practices, so they have no band: the
page is the season alone. Windows has neither yet. Home, Read, and Practise do not grow a copy
of the line.

### Writing

Today the journal page is a list of notes already written. The only box is the short one when a
session ends (`ReflectionScreen`): two lines, the placeholder "A few words, or none".

The page this spec describes has the box on it. It starts compact, a few lines, about the size
of that end-of-session field. If the person keeps writing, the same box grows until it is the
page: a full note, the header and the older entries giving way as the words need the room.
There is no second mode, no control that turns a short note into an editor, and no moment where
the text is carried onto a different screen. A short note never has to grow. Leaving the long
note brings the page back — the header if it has a line, the note just written, and the season
of older ones.

The box at the end of a session is this same field, so a reflection begun there is not a
different kind of writing.

### One sentence, for the last few days

Reading and sitting are kept apart. A day of each is not added into one score.

The header is a sentence about the last three or four days. That is the whole of the concrete
window.

- The model is "Three of the last four days." A run of days can be said the same way — "Three
  days in a row" — and that sentence is the whole of the streak. No flame, no badge, no
  "day 12", no longest run kept for later.
- A missed day changes the sentence and stops. It does not announce a loss, show a zero, or ask
  to be repaired. Nothing reminds you in order to save the run.
- An empty three or four days leaves the header off the page. Absence is not a nought.
- When a day slips out of that window, it leaves the sentence. It is not filed as a record of
  streaks.

Practice stays at days. The length of the sitting under way is already said by the player
(`PracticeProgress`, `describeLength`). That is the sitting you are in. It does not become a
total of sittings past. The line itself is said as "Practice.", not as a score of sittings.

### The reading horizon

Reading may also say how those recent days were spent. Past three or four days, the amounts fade
out of words and into a direction.

- Inside the window, the time can be a sentence: "One hour a day for three days." Concrete,
  recent, and in words. Not a row of amounts, and not a bar for each day.
- When the days don't share a shape, the sentence stays with the days — "Three of the last four
  days" — rather than letting one long day stand in as a total to beat.
- Older than that, the history fades into a directional graph with no numbers: up, down, or
  steady. No numeral beside it, and no tap that reveals one. Steady is said too. Calling a match
  a rise or a fall would be the app deceiving you.
- The graph is one quiet stroke in the same ink as the line drawings: a short rise, a short
  fall, or a level line. No scale, no axes, no history you can scroll. Several older stretches
  collapsing at once still leave that one direction, not a chart of the absence.
- Up, down, or steady compares the newest days that still have amounts with the stretch just
  older than them: more time, less time, or about the same. The comparison is made as those
  days fade, and then only the direction is kept.
- The fade is real. The daily amounts older than three or four days are let go, the way journal
  entries are let go. A graph that can be opened back into hours is a chart with a lid on it.
- The first few days have the sentence only. The graph appears once a day has actually faded
  behind the horizon. A new reader is not greeted with a down stroke.

### Where it would have to be remembered

Nothing in the app stores this today.

- `ReadingPlace` is the paragraph a book reopens at. One place per edition. It is not a log of
  time.
- `PracticeProgress` is the position inside the sitting that is playing. It is not a history of
  sittings.
- The journal remembers the words, and prunes them when it is opened.

The header wants a small record on the phone, with the other stores: no account, and nothing
sent. For sitting, the days inside the open three or four, and then nothing. For reading, those
days with their amounts, and behind them a single direction once a day has faded. The numbers
are dropped at the moment they age out, including on an open after a long absence, so a file
cannot be asked later for the hours. The record stays on the phone if someone leaves branch A,
as the books and the practices do, and the header is simply not shown until they return.

### Left open

- Whether the page takes the name Reflections, or keeps Journal. The header and the growing box
  do not wait on that choice.
- The exact wording of an uneven three or four days, beyond the preference above for naming the
  days when the hours don't match.

## The home screen, later

An option, off unless you choose it. [home-screen.md](home-screen.md) is the account of what
exists. This section is where it can go. The home screen is Android only.

### What exists now

This is stage 1, and it is rudimentary. It has not been tried on a real phone.

Settings → Home screen → Use as your home screen offers Hǎo Shield as a home app and then opens
Android's own screen to choose it. The app never makes that choice. Turning the switch off
withdraws the offer. The app list itself has "Choose another home screen". Uninstalling, or safe
mode, gives the phone back its usual launcher.

`HomeLauncherActivity` is the same app as `MainActivity` — both extend `HaoShieldActivity` — in a
task of its own. It ships disabled, with the HOME category. `HomeScreenRole` enables it and asks
Android to choose. Until it is enabled, Hǎo Shield is not in the phone's list of home apps.

Pressing Home opens the Home you already know: the 好 glyph, the temple, the way into Read and
Practise. A swipe up, or Apps, opens `AppsScreen`. The list is names only, alphabetical, from
Android's launcher service (`InstalledApps`). Hǎo Shield itself is left out. Search
(`AppSearch`) looks only at those names, ignores case and accents, and nothing typed leaves the
phone. A long press opens the phone's own page for that app. A work-profile app is listed with
"work" after the name. Back on Home stays on Home.

Protected time does not change the list. A rested app is still caught by the boundary after you
open it, and the boundary now returns you to this home screen. On many phones the recents screen
and the swipe-home animation still belong to the phone's own launcher. They work, and they can
look plainer.

The links on that Home follow the path from the choice. A quiet-path home screen does not grow
Read and Practise just because it is the home screen. The list of other apps is the same on every
path.

### What it is heading toward

The same restraint, taken further: Hǎo Shield's protected time, and a home screen that is a few
names on paper. Not a second launcher with a grid, badges, dots, widgets, suggestions, folders or
an icon pack. The list of names is the minimalist choice already made. Later stages add less to
look at, and they make the list tell the truth while a session runs.

Ordinary time and protected time are the same Home. The glyph already knows the difference. When
a session is running it reads "Protected · …" and a tap opens the session; when nothing is
running, a tap begins one. That stays. Home does not turn into the incense screen. The incense
is one tap away, and Home has to remain the place the app list and the other links are reached
from.

### Ordinary time

- Home as it is: glyph, temple, the links the path allows, Apps.
- The name list, search, long press, and the way back to another launcher, all as they are.
- Later, a few favourites: names you explicitly put on Home, empty until you do. No row of "apps
  you use a lot". A tally of openings would be a score, and the app does not keep scores.

### Protected time

- Apps you have chosen to rest leave the ordinary list. They are not offered as if they would
  open.
- They are not gone. A closed line at the foot of the list, **Rested**, holds them. Opening one
  is the same written sentence and the same fifteen minutes as the boundary. Hiding them with no
  way through would be a wall. The app's rule is that the door stays.
- Search does not surface a rested app while that line is closed. An empty search can say that
  some apps are resting, so the absence reads as the session and not as a lost app.
- Anything the list cannot see — a notification, recents, a link from another app — is still
  caught by the accessibility boundary, which already sends you back here. Folding the list does
  not replace the boundary. Websites are unchanged; the home screen never reads the browser.
- Strict blocking, where the phone is rooted and the person has turned it on in Settings, already
  keeps a rested app from opening. Folding it out of the list matches that. The fifteen-minute
  pass is still the way through.
- Favourites that are rested follow the list: they step off Home for the session and wait under
  Rested.
- Ending the session, with the Shield or in Software mode, puts the list back as it was. Nothing
  about the layout is saved per session.

### Later stages

The order already named in [home-screen.md](home-screen.md), spelled out.

1. **Stage 1, done.** The optional home screen above. Worth a pass on a real phone before the
   next stage is built on it. The known gaps — recents, the swipe-home animation — stay gaps
   through the later stages. They are the phone's, and fighting them is how a quiet home screen
   becomes a second launcher.
2. **Rested apps leave the list** during protected time, with the closed line and the same
   sentence. This is the blend: the home screen and the boundary telling the same story.
3. **Favourites.** A few names you choose, on Home, empty until you add them. During protected
   time a rested favourite steps away with the other rested apps.
4. **Quiet lines.** One line, at most, in the voice Home already uses for "Protected · 12
   minutes". The one worth having is the next gong, and only on the practice path, and only when
   a schedule is actually switched on. The quiet path has no gong to announce. No weather, no
   unread count, no verse.

### Left open

- The exact words on the rested line, and whether a long press there should still open the
  phone's own app page (yes, if we need a way to force-stop something that is resting; the
  sentence remains the way to *use* it).
- Whether favourites live above the temple links or as the top of the app list. Home is already
  full of the glyph and the temple; the list has more room. Either way they are names, and there
  are few of them.
- A real phone. Stage 1 says it has not had one. Later stages should follow that pass, not race
  it.
