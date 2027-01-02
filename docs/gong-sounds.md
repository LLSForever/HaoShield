# The gong timer and its sounds

Practise → Gong timer keeps a gong at the times a practice is kept, like an alarm. The page is
empty paper: a faint 好, a hanging temple gong that plays a sitting, a thin ring closing around
the disc while it runs, and the timetable behind the mark in the corner. A tap on empty paper
rests the screen, the same way protected time does; the sitting and its gongs keep going in the
dark.

## Schedules

A schedule is a few daily times, the days it sounds, which clock it reads, and what follows each
time: nothing (a single strike), or a run of timed parts with a gong at the start, at each change
and at the end. A reminder can come a few minutes beforehand: a notice and a softer strike in
its own sound (the singing bowl unless you choose another), so it is never taken for the first gong.

A schedule reads its times on one of two clocks:

- **Your phone's time.** 7:00 stays 7:00 wherever the phone travels.
- **A set time zone.** The times belong to one place, and the phone works out the matching local
  time, following travel and daylight saving. A practice kept at the same moment around the world
  uses this.

The app ships one preset, *Sending righteous thoughts*: 5:55, 11:55, 17:55 and 23:55 Beijing time,
fifteen minutes in three five-minute parts, with a reminder five minutes before in the singing bowl. In Brisbane those read 7:55, 1:55 pm, 7:55 pm and
1:55 am. It is added switched off, and like any schedule it can be changed, copied by adding it
again, or deleted. No practice text is included; the parts are labelled by number and can be
renamed.

## How it rings

The next gong is set with Android's alarm clock (`AlarmManager.setAlarmClock`), which keeps time
through Doze and shows the alarm icon in the status bar. On Android 12 and later this needs the
"Alarms & reminders" permission; without it the gong still sounds but may be some minutes late,
and the Gong screen says so. Only the next gong is ever set; after it sounds, and after a reboot,
a time or zone change or an app update, the one after is set.

The gong plays on the alarm stream at the schedule's share of the alarm volume. With *Sound when
the phone is silent* off, it keeps quiet on silent or Do Not Disturb and only the notice appears.
The notice names the part under way and offers *Silence this sitting*. Tapping the notice, a strike alert, or the alarm mark opens the Gong page.

A scheduled *Sending righteous thoughts* sitting, including a copy of that preset, adds one to the day's Gong count on Reflections when the person is there for the start: the Gong page is open in a resumed app, or protected time is running, at the first strike or within five minutes after it. Each occurrence counts once. A sitting begun by hand at another time still counts as before.

The Gong page's menu chooses how a strike is felt: **Sound** (the default), **Sound & vibrate**,
or **Vibrate only**. A pulse follows that sound's own envelope — a crisp strike, then a decaying
tail — and is marked as an alarm, so it still reaches the hand when the phone is silent. When
vibration is on, the menu also chooses **Gentle**, **Medium** (the default) or **Strong**, and
plays a short preview of the pulse as the choice is made. Vibrate only skips the audio and lets
the player stay until that pulse has finished. The choice covers both the timetable and a sitting
started by hand.

**Watch & Fitbit alerts** is a separate switch, off until chosen. When it is on, each strike also
posts a brief notification on its own *Gong strikes* channel, naming the schedule and the part
(for example *Sending righteous thoughts · Part 1 of 3*). The channel itself is silent, so it
never adds a chime over the gong. The sitting's own notice stays separate, so a watch can treat
each strike as a new event. Watches only mirror an app once Hǎo Shield is enabled in the watch's
own app.

## The sounds

| File | Sound |
| --- | --- |
| `app/src/main/res/raw/gong_temple.ogg` | Temple gong, about 16 s |
| `app/src/main/res/raw/gong_hand.ogg` | Hand gong, about 8 s |
| `app/src/main/res/raw/gong_bowl.ogg` | Singing bowl, about 14 s |

**Source.** Each sound is synthesised by [`scripts/gong/make_gongs.py`](../scripts/gong/make_gongs.py)
from decaying sine partials struck by a soft mallet (modal synthesis). No recording or sample is
used, so no one else's licence applies. The script is deterministic: running it again writes the
same files.

**Licence.** The script and the three sounds are dedicated to the public domain under
[CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/).

To change a sound, change the script and run it:

    python3 scripts/gong/make_gongs.py

It needs numpy and an ffmpeg built with libvorbis.
