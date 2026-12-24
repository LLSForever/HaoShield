# Hǎo Shield art direction: the manuscript

December 2026. This replaces the first direction (`art-direction-midjourney.md`) for
Read, Practise, the intro cards, the blocking overlay and the gong page. The other
pieces keep their place until they are redrawn.

## The idea

The app reads like a hand-made book. Each page is a sheet of paper, and its drawing works
like the drawing in a manuscript margin: a few light lines at the edge of the page that
set its mood and leave the words and controls alone.

The model is the tree line and temple at the foot of Home. It sits at the edge, runs off
the screen, has no frame and no shading, and you never have to look past it to use the
page.

## Rules for every piece

- **Line:** hatched pen-and-ink, matching `ill_home_temple.png`: black strokes whose
  opacity is the drawing. No colour, washes, gradients or paper texture in the file.
- **Colour:** none in the file. Source art is transparent black ink and the app tints it
  with the page's quiet ink (`inkSoft` / `inkFaint` / `stone`), so it follows Calm, Dusk
  and Black.
- **Subject:** one specific thing per page, chosen for what the page is for. No scenes.
- **Space:** at least two thirds of the picture is empty paper.
- **Place:** at an edge of the page and running off it: hanging from the top, standing on
  the foot, or leaning in from a corner. Never framed, never behind words or controls.
- **Size:** no more than about a quarter of the screen's height.
- **Sources:** Chinese ink painting (the "three friends" pine, plum and bamboo), scroll
  margins, woodblock-printed book illustration, and Japanese minimalism's empty space.

## Where art sits on each page

| Page | Drawing | Placement | Shape |
|---|---|---|---|
| Home | tree line and temple (kept) | foot of the screen, full width | as it is |
| Gong | hanging temple gong | centre of the page; idle with no ring, running with a thin progress ring around the disc | 759×700 |
| Read | a plum branch in blossom | sweeps across the head from the top-right, above the title | 1280×186 |
| Practise | a pine bough | sweeps across the head from the top-right, above the title | 1280×186 |
| Intro cards | one motif per card | a band across the head of the card, running off both sides | 1280 wide |
| Blocking overlay | temple bell at rest | centred at its natural aspect | 720×557 |

## What's in the app now

The finished pieces live in `app/src/main/res/drawable-xxhdpi/` as transparent black-ink
PNGs (`ill_*_ink.png`) and are tinted at runtime, the same way as `ill_home_temple.png`
and `ill_session_incense.png`.

## Midjourney prompts

Paste each prompt, then the shared style on the end. Generate a few of each and keep
the ones that look drawn by the same hand. Once one image lands the feel, reuse its
`--seed` for the rest.

### Shared style (add to every prompt)

```
, minimal Chinese ink line drawing in the manner of a woodblock book illustration, one fine even line, a few strokes only, black ink on plain white paper, vast empty space, quiet and elegant --style raw --stylize 50 --no shading, hatching, cross-hatching, fill, texture, gradient, wash, watercolor, color, border, frame, text, seal, signature
```

### Gong page

Empty paper, a faint 好, and the hanging temple gong are the sitting. At rest the gong
stands cleanly, with no ring around it. While a sitting runs, a thin circular progress
ring hugs the disc rim.

### Read, `--ar 7:3`

```
a plum branch with a few five-petal blossoms and closed buds, entering from the top right corner of the picture and reaching left, angular wood, the lower left left empty
```

### Practise, `--ar 7:3`

```
a pine bough with tufts of needles drawn as small fans, entering from the top right corner of the picture and reaching left, the lower left left empty
```

### Intro cards, `--ar 8:3`

1. The Nature of Hǎo (好 is 女 and 子, mother and child):

```
a mother and child seen from behind, sitting together on a low bench, small at the right of a long empty ground line that runs out past both sides of the picture
```

2. What Pulls Us Away:

```
a single leaf carried on a slow current, the water a few long horizontal lines that run out past both sides of the picture, a thin crescent moon high on the left
```

3. The Need for Space:

```
a round moon gate in a long plain garden wall that runs out past both sides of the picture, a far hill seen through the opening, an empty path leading in
```

4. What Hǎo Shield Offers:

```
a small open pavilion, just its upturned roofline, two posts and a floor, with a thin line of mist on each side running out past the edges of the picture
```

5. How It Works:

```
a small round stone resting on still water, three rings spreading from it, the water line running out past both sides of the picture
```

## From Midjourney to the app

Send the images back as they come. Each is turned into the app's ink with
`scripts/prepare_art.py` (black ink to transparency, tinted in the app) and sized for
its place in the table above.
