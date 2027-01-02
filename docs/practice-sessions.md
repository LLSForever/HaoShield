# Practise: guided sessions

Practise plays a sequence of steps, each a recording or a quiet stretch, inside the app. The
sound keeps going with the screen off, and the lock screen shows the step with play, pause,
previous and next. The app never opens a browser or another app to play anything.

## Presets and your own practices

A practice is just a list of steps, so the five Falun Dafa exercises are a preset rather than
a feature built in for one discipline. Presets (in `PracticePresets`):

| Preset | Steps |
| --- | --- |
| The five exercises | Exercises 1 to 5, about 2 hours |
| The standing exercises | Exercises 1 to 4, about 1 hour |
| Sitting meditation | Exercise 5, about 1 hour |
| Quiet sitting | 20 minutes of quiet, no sound |

"The five exercises" is added on first use; the others are one tap away under Add a practice.
Anyone can make their own practice from recordings on the phone (the app keeps permission to
read only the files chosen), from https links, or from quiet stretches, so other traditions can
bring their own guides.

## Where the sound comes from

- The exercise music is the official 320 kbps recording the Falun Dafa site offers for
  download, at `https://media.falundafa.org/media1/media/dafa/exercise/320k/exercise_0N.mp3`.
  Preset links are only ever followed on that host (`PracticeLinks.PRESET_HOSTS`); a redirect
  anywhere else is refused.
- None of the music is in this repository. The phone streams it, and "Save for offline use"
  downloads each file once into the app's own storage (not backed up), where it stays until
  removed. The five files together are about 220 MB.
- Links a person adds must be https; they are played from where they point.

## What a practice does around the sound

- **Protect the time** begins protected time (Software mode) when none is running. In Shield
  mode protected time only begins with the Shield, so the practice says so instead. Protected
  time a practice began keeps running when the practice ends; ending it is the usual gesture.
- **Quieten the phone** turns Do Not Disturb to priority only, if it was fully off and the person
  has allowed Do Not Disturb access, and turns it back off when the practice ends, however it
  ends. A setting the person chose is never overwritten or undone.
- The ambient sound pauses while a practice plays.
- Reflections counts a practice only when a step reaches its natural end: the quiet stretch
  runs out, or the recording finishes. Starting, stopping early, skipping and restarting do
  not count. The five exercises done through count five. On the practice path the Practice
  row says exercises; the Gong row still says sittings.
