---
version: alpha
name: Matte Sculpt
description: "A dark instrument-panel iOS style: a matte charcoal canvas tiled with flat, borderless slate tiles; giant ultra-condensed numerals with a two-line caps unit stacked beside them; tiny monospaced uppercase data labels; label–hairline–value leader rows; exactly one white inverted tile per screen; and one matte, clay-like red object with a soft contact shadow as the only thing on screen that has depth."
colors:
  signal-red: "#F02A3E"
  signal-cyan: "#12B5F5"
  signal-amber: "#F8A808"
  ink: "#191919"
  dark:
    canvas: "#191919"
    tile: "#2B2B2D"
    raised: "#3A3A3D"
    mute: "#55555A"
    inverse: "#FFFFFF"
    on-inverse: "#191919"
    on-inverse-2: "#5C5C61"
    text-1: "#FFFFFF"
    text-2: "#A8A8AC"
    text-3: "#6E6E73"
    divider: "rgba(255,255,255,0.12)"
rounded:
  bar: 3px
  row-tile: 22px
  tile: 24px
  hero-tile: 26px
  full: 9999px
spacing:
  page-margin: 16px
  tile-gap: 12px
  tile-padding: 16px
  wide-tile-padding: 18px
  leader-row: 32px
---

# Design System: Matte Sculpt (iOS)

All dimensions are iOS points (the front matter writes `px`; 1px = 1pt). The reference device is a 393–402pt-wide iPhone. This file describes a *style*. The four reference screens happen to show a timer product; their labels and numbers are only examples. Carry the treatment to whatever the product is.

## 1. Visual Theme & Atmosphere

Matte Sculpt looks like the faceplate of a well-made piece of hardware photographed in a dark studio. The screen is a matte charcoal canvas (`#191919`) covered by a tight grid of flat slate tiles (`#2B2B2D`) with big continuous corners (22–26pt) and 12pt gaps. The tiles have no borders, no shadows, no gradients and no blur — they are printed plates, not floating cards. On those plates, information is *printed* in three voices that never blend: **giant ultra-condensed heavy numerals** (the reading), **tiny monospaced uppercase labels** (the engraving around it), and **heavy grotesk titles** (the name of the thing).

The numeral is the star of the type system. The key number of a tile is set as tall as the tile allows — 148pt in a hero tile, 84pt in a half-width tile, 52pt at the end of a row — in a compressed heavy grotesk, with its unit stacked as two short lines of condensed caps sitting on the numeral's baseline (`24:35` + `MIN / LEFT`, `50` + `MIN / FOCUSED`). Everything else is small and quiet: 11pt mono caps in grey, separated by spaced middle dots (`TODAY · 2 OF 6`).

Then there is the one thing with depth: **a sculpted object**. Each main screen has one matte, clay-like form — a dial, a chunky key, a stack of pucks, a fader — modelled in signal red (`#F02A3E`), lit softly from the top-left, with no gloss and one soft contact shadow falling to the bottom-right. It sits on the hero tile like a physical control bolted to the plate, and it is tied to the hero number: the dial points at the minutes left, the fader thumb sits at the chosen value. All the depth on the screen belongs to that object; chrome stays flat.

One tile per screen is **inverted** — pure white with charcoal text. It marks the single "current / now / selected" thing and is the main place actions live. Against the grey grid it reads as a lit key.

**Key Characteristics:**
- Matte charcoal canvas, flat slate tiles (radius 22–26pt, 12pt gaps, 16pt margin) — no borders, shadows, gradients or blur on tiles
- Exactly one inverted white tile per screen for the current / selected thing
- Giant ultra-condensed heavy numerals (52–172pt) with a two-line caps unit stacked on the baseline
- Mono uppercase data labels, 10–11pt, tracked +6%, grey, joined with ` · `; heavy grotesk titles
- Leader rows (label — hairline — value) instead of grouped tables
- One sculpted matte red object per main screen: top-left light, soft contact shadow, no gloss
- Signals rationed: red = the object, cyan = data fill, amber = one alert capsule; never two in one tile
- Printed tick scales and segment strips instead of progress rings
- Dark-led; the light appearance follows the same rules

## 2. Color Palette & Roles

### Canvas & Surfaces (Dark — the default)
- **Canvas** (`#191919`): the whole screen, behind status bar and home indicator. Never pure black.
- **Tile** (`#2B2B2D`): every content tile. Flat fill.
- **Raised** (`#3A3A3D`): small keys that sit on a tile — secondary round buttons, the selected tab's capsule, unselected chips.
- **Mute** (`#55555A`): unlit ticks, empty segments, zero-value bars.
- **Inverse** (`#FFFFFF`): the one inverted tile; also the fill of the primary button and round key.
- **Divider** (`#FFFFFF` at 12%): leader hairlines, chart gridlines. On the inverted tile: `#191919` at 12%.

### Canvas & Surfaces (Light)
- Canvas `#E4E4E6`, Tile `#FFFFFF`, Raised `#ECECEE`, Mute `#CDCDD2`, Inverse `#191919`, Divider `#191919` at 12%. Signals unchanged.

### Text
- **Text 1** (`#FFFFFF`): numerals, titles, values, the one label per tile that matters.
- **Text 2** (`#A8A8AC`): default data labels, finished/dimmed titles.
- **Text 3** (`#6E6E73`): the quietest labels — axis ticks, hints (`TAP TO USE`), labels of finished rows.
- **On Inverse** (`#191919`) / **On Inverse 2** (`#5C5C61`): primary and secondary text on the white tile.

### Signals
- **Signal Red** (`#F02A3E`): the sculpted object. Not text, not chart bars, not button fills, not badges.
- **Signal Cyan** (`#12B5F5`): data fill only — completed segments of a strip, chart bars, the "special" spans in a proportion bar. Never text or icons.
- **Signal Amber** (`#F8A808`): the alert capsule, always with `#191919` text and glyph. At most one per screen.
- **One signal per tile.** A tile that holds the red object has no cyan and no amber; a tile with a cyan chart has no amber capsule. The screen header (outside tiles) may carry the amber capsule.

### Clay (the object's paint only)
Highlight `#FF6A70` → Face `#F02A3E` → Skirt `#C01D31` → Shade `#7C0D1D`; crease/occlusion `#4E0611`; pale lip `#FF8A8C`. A neutral part of an object (a rail, a base) uses charcoal clay `#6C6C71 → #55555A → #2E2E31`. These tones never appear in the UI chrome.

### Semantic
- Warning: the amber capsule. Done: a grey check + `DONE` label (finished things go quiet, not green). Destructive: an inverse (white) button. No green, purple or blue links.

## 3. Typography Rules

### Font Family
- **Numerals**: SF Pro *Compressed* Heavy (SwiftUI `.system(size:, weight: .heavy).width(.compressed)`). Stand-ins when loading fonts: Anton, Bebas Neue, Barlow Condensed ExtraBold, Oswald Bold.
- **Stacked units & row values**: SF Pro *Condensed* Heavy / Bold.
- **Titles**: SF Pro (normal width) Heavy.
- **Data labels**: SF Mono Medium (`Menlo`, `ui-monospace`, `monospace` as fallbacks), always uppercase.
- **Chinese**: the compressed, condensed and mono faces have no CJK glyphs — set Chinese in **PingFang SC**: Semibold (600–700) for titles and stacked units, Medium for data labels (11pt). A label that mixes both uses the stack `Menlo, "PingFang SC", monospace` (CJK font before the generic family) so digits stay mono. Keep numerals, times and Latin units (`MIN`, `KM`, `%`, `°C`) in the Latin faces; where no Latin unit exists the unit lines are Chinese, 2–3 characters each, at 0.85× size.
- **If no condensed face can be loaded** (plain React Native / web without font assets): set the numeral in the system sans at weight 900 and squeeze it horizontally — `transform: scaleX(0.62)` with `transformOrigin: 'left bottom'` — inside a box you size yourself: width ≈ fontSize × (0.36 × digits + 0.16 × colons/points), height ≈ fontSize × 0.80 — the unit must end up 6–10pt from the last digit, so trim the box if a gap opens. Units and row values get the same treatment at `scaleX(0.8)` (box width ≈ 0.45 × fontSize per character); a normal-width bold value looks too loud. Never fall back to a normal-width numeral; the tall narrow figure is the style.

### Hierarchy

| Role | Font | Size | Weight | Line Height | Tracking | Notes |
|------|------|------|--------|-------------|----------|-------|
| Hero numeral | Compressed | 148–172pt | Heavy | 0.82 | 0 | One per screen, in the hero tile |
| Tile numeral | Compressed | 84–96pt | Heavy | 0.82 | 0 | Half-width stat tile, inverted tile |
| Plate numeral | Compressed | 60–68pt | Heavy | 0.82 | 0 | Third-width plates, small stat tiles |
| Row numeral | Compressed | 52pt | Heavy | 0.82 | 0 | Trailing figure in a row tile |
| Stacked unit | Condensed | 0.14–0.25 × numeral (13–22pt) | Heavy | 0.9 | 0 | Two lines, caps, on the numeral's baseline |
| Row value | Condensed | 15–17pt | Bold | 1.0 | 0 | Right end of a leader row, caps (`25 MIN`, `11:51 AM`) |
| Screen title | SF Pro | 28pt | Heavy | 1.1 | 0 | One line |
| Tile title | SF Pro | 25–26pt | Heavy | 1.1 | 0 | Name inside the inverted tile |
| Row title | SF Pro | 18–20pt | Heavy | 1.1 | 0 | Row tiles |
| Data label | Mono | 11pt | Medium (Semibold for the lead label) | 1.2 | +0.66pt | Uppercase; default colour Text 2 |
| Small data label | Mono | 10pt | Medium | 1.2 | +0.6pt | Axis ticks, hints, plate captions |
| Tab label | SF Pro | 10pt | Semibold | 1.2 | 0 | Tab bar only |

### Principles
- **Three voices, no fourth.** Compressed numeral, mono label, heavy title. There is no regular-weight body text; a sentence of prose (an empty state, a description) is set in SF Pro 15pt Medium, Text 2, max three lines.
- **The numeral is as tall as the tile allows.** Size it so it fills the tile's free height, then put the unit beside it. Never shrink the numeral to make room for more rows — remove a row.
- **Numeral + unit is a lockup.** Row, aligned on the last baseline, gap ≈ 7% of the numeral size (min 6pt). The unit is two stacked lines (`MIN` over `LEFT`); a one-word unit gets a second line that says what is measured.
- **Labels are engraved, not written.** Uppercase, mono, one line, never wrapping, never truncated — shorten the wording. Join facts with ` · `. Time ranges use an en dash (`8:40 – 9:05 AM`).
- **One bright label per tile.** Most labels are Text 2; at most one or two per tile are Text 1 (the lead caption, the current value).
- **Compressed numerals have large built-in leading**: pull the lockup's vertical padding in by ≈18% of the font size (or use lineHeight 0.82) so the glyphs, not the line box, sit 14–18pt from the tile edge.

## 4. Component Stylings

### Screen Header
- Left: a mono data label kicker (11pt, Text 2 — product · date, or section · context), 5pt gap, then the Screen Title (28pt Heavy, Text 1). Inset 4pt beyond the page margin on both sides (text at 20pt).
- Right, bottom-aligned with the title: *either* one Alert Capsule *or* two right-aligned mono lines (first Text 1, second Text 2) summarising the screen.
- No navigation bar background, no large icon buttons. A needed action glyph (back, add, settings) is a 38pt Round Key (see Buttons) at the trailing end, or a bare 20pt white glyph before the kicker for "back".
- Good for: where am I + one status. Not for: search fields, segmented controls (put those in their own row below).

### Tile (the base container)
- Fill Tile `#2B2B2D`, radius 24pt (26pt for full-width tiles, 22pt for row tiles), continuous corners. Padding 16pt; full-width data tiles 18pt horizontal, 16pt top, 8–12pt bottom.
- Layout inside a stat tile: mono label pinned top-left, numeral lockup in the middle, a footer row pinned to the bottom (label left, label right). The three are spread with flexible space, not stacked tight.
- Good for: one reading with its context, one chart, one small table of leader rows. Not for: long text, nested tiles, more than one numeral lockup.

### Hero Tile
- Full width, 300–360pt tall, radius 26pt. Three zones: **captions** top-left at 20pt inset (2–3 mono lines, 6pt apart, the first in Text 1); **the sculpted object** in the top-right or across the lower-middle; **the hero numeral lockup** pinned bottom-left (18pt left, 14–16pt bottom) or directly under the captions.
- Heights: 330–360pt when two rows of tiles follow, 300–320pt when three do. The object *with its printed scale* stays 10–12pt inside the tile edge. The object and the numeral may come within 12pt of each other but never overlap. Leave the remaining tile area empty — the plate needs dark space around the object.
- Good for: the single most important reading of the screen plus the object. Not for: lists, buttons, charts. If the product has no natural hero number, use a count or a time.

### Sculpted Object
The signature. One per main screen, 110–170pt across, always inside the hero tile (or the inverted tile, as the screen's main action key). It should be an *instrument*, not an illustration: a dial or knob with a pointer, a chunky key with a pressed glyph, a stack of pucks whose thickness is data, a fader thumb on a rail, a plain dome, a toggle. It should mean something — point at, sit at, or be sized by the hero value. No faces, no mascots, no literal pictures of the subject.

Anatomy (top-down view, light from top-left):
1. **Contact shadow** — the object's silhouette in black 55%, blurred ≈10% of its size, offset (+8%, +12%); plus a tight second shadow, black 55%, blur 4pt, offset (2%, 3%). On the white tile use 30–36%.
2. **Skirt** — the full silhouette in a diagonal gradient `#E83245 → #C01D31 → #7C0D1D` (top-left to bottom-right). Optional: 40–44 short radial flutes pressed into it (dark `#4E0611` 50% line with a pale `#FF8A8C` 20% twin).
3. **Occlusion** — a `#4E0611` 60% blurred (2.5pt) copy of the cap, nudged 1–2pt down-right.
4. **Cap** — 80% of the size, a domed face: radial gradient centred at (32%, 27%), `#FF6E73 → #F7404F → #F02A3E → #C91D32 → #9E1426`. Corner radius for square objects: 27% of size (skirt), 20% (cap).
5. **Pressed details** — a ring groove, pause bars, grip lines: fill `#7A0C1C` with a pale lip (`#FF8A8C` 55%) copy offset 1pt right, 1.4pt down. An inlaid pointer is an off-white `#F6EFEF` capsule (≈4% × 15% of size) near the rim.
6. **Matte finish** — no white specular spot, no rim light, no glass. Optional fine grain.

Objects are seen from above. The one exception is a stack whose *thickness* is the data: draw it three-quarter, as one cylinder tower 90pt wide — each puck a body (flat `#E12A3D`, shading to `#6E0A19` on the right) whose height is its value, capped by an elliptical top face (90 × 24pt, `#F7404F`), pucks jittered ±3pt sideways, one contact shadow under the tower.

Without gradient support, build it from two nested views with shadows only — this is enough:
- Skirt: `backgroundColor #C01D31`, `boxShadow: 14px 20px 17px rgba(0,0,0,0.55), 3px 5px 4px rgba(0,0,0,0.55), inset 10px 8px 16px rgba(232,50,69,0.9), inset -12px -14px 20px rgba(101,9,22,0.9)`.
- Cap (80%, centred): `backgroundColor #F02A3E`, `boxShadow: 2px 3px 5px rgba(78,6,17,0.6), inset 14px 12px 26px rgba(255,110,115,0.85), inset -14px -16px 28px rgba(158,20,38,0.85)`.
- Scale the offsets with the object (values above are for 166pt). Add the pointer / groove / bars as small flat views on the cap.

Around a round object, a **printed scale** may sit on the tile: 40–60 ticks (one per unit of the value range — a full circle or a 270° arc) at radius + 10pt, 6pt long and 1.6pt wide (every fifth 11pt × 2.2pt), round caps, white for the lit range (start → current value) and `#5A5A5F` for the rest. Beside a linear object the same ticks run in a straight row with 10pt mono numbers.

A linear object (fader) is a charcoal clay rail — a 24pt-thick capsule, `#6C6C71 → #2E2E31`, with a 5pt dark groove along it — and a red thumb crossing it: 50 × 88pt, corner radius 18pt, cap 80% × 88%, three pressed grip lines (26 × 3.6pt, 7pt apart). The rail spans the tile width minus 18pt each side; the thumb sits at the current value.

### Inverted Tile
- Fill `#FFFFFF`, same radii and padding as any tile, text `#191919` / `#5C5C61`. Exactly one per screen.
- Typical contents: a mono label (On Inverse 2), a Tile Title or numeral lockup in `#191919`, and a control row at the bottom.
- When it is the screen's largest tile (a "current item" in a list, ≈228pt tall), it may hold the sculpted object (110–120pt, left) beside a title + numeral lockup, with a Cell Strip along its bottom.
- Good for: the current/active/selected item, the primary action, the best/record value. On a read-only screen with nothing current and no action, invert the tile with the most noteworthy secondary reading (the best, the next, the one to act on). Not for: warnings, ads, the hero tile.

### Numeral Lockup
- Compressed numeral + two-line stacked unit, baseline-aligned, never wrapping. Colour Text 1 (On Inverse on the white tile). Sizes per the hierarchy table.
- Good for: counts, durations, amounts, percentages, temperatures, scores — up to five characters (`24:35`, `1,280`, `98%`). Not for: words, dates, long currency amounts (use ≤ 5 characters and move the rest into the unit or a label).

### Leader Row
- One line, 32–36pt tall: mono label (left, Text 2) — 10pt gap — a 1pt Divider hairline that fills the space — 10pt gap — value in Condensed Bold 17pt Text 1 (or a small control).
- An optional 14pt white line glyph may precede the label. Stacked directly, no separators between rows. Inside a tile they sit under a header line (mono label left, mono label right, 6pt below).
- A leader row may also sit *between* tiles on the bare canvas (inset 16pt, 14pt tall, label Text 3, value 15pt Text 2) to mark something minor between two items — a gap, a subtotal, a date change.
- Good for: label → value facts, schedules, settings summaries, short "up next" lists (2–7 rows). Not for: tappable rich items with a title and metadata (use Row Tiles), or more than ~7 rows (split into tiles).

### Row Tile (list item)
- Each list item is its own tile: radius 22pt, 16pt horizontal padding, 62pt tall (compact) or 84pt (rich), 12pt apart. No dividers, no chevrons.
- Leading: a **Geo Tag** — a flat grey geometric shape in a 34pt box (rotated rounded square, triangle, half-disc, three stacked bars, circle; Text 2 grey, or Text 3 when finished). It identifies the category. A 20pt white line icon may replace it when shapes carry no meaning.
- Middle (14pt after the tag): Row Title 20pt Heavy, 6pt, a mono label line (may contain one scaled-down Alert Capsule).
- Trailing: a Row Numeral lockup (52pt + 13pt unit), or a status (`✓ DONE` — 12pt heavy check + mono label, Text 2).
- States: finished = title 18pt in Text 2, labels Text 3, 62pt tall; upcoming = full contrast, 84pt; current = becomes the Inverted Tile.
- Good for: queues, recent items, transactions, sessions, days. Not for: 20+ dense rows (then use one tile of Leader Rows).

### Stat Tiles (pairs and plates)
- **Pair**: two equal tiles side by side, 12pt gap, 128–152pt tall. Each: mono label top, Tile numeral lockup (68–84pt) centre, footer row (two mono labels, or a Segment Strip + labels). One of the pair is often the Inverted Tile.
- **Plates**: three equal tiles, 116pt tall, padding 13×14pt: 10pt mono caption, Plate numeral (60pt) with unit, 10pt mono hint. As a choice set, the selected plate is the Inverted Tile (`IN USE`) and the others say `TAP TO USE` in Text 3; as three read-only readings, the bottom line is a sub-reading and at most one plate is inverted.
- Good for: secondary readings, presets, modes. Not for: more than three across.

### Charts & Data Marks
- **Bar chart** (in its own full-width tile): header line (mono label left; mono Text 1 callout right, e.g. `PEAK 10 AM`), then a 98pt plot. Bars flat Signal Cyan, width 62% of the slot, top radius 3pt. Three horizontal gridlines (1pt Divider) with 10pt mono Text 3 values at the left; 10pt mono category labels beneath (Text 3; the highlighted one Text 1). Annotate only the max and min bars with a 10pt mono Text 1 value above. 7–12 bars; the value axis need not start at zero. A 14pt white line glyph may sit under a category label when each column needs an icon.
- **Segment Strip**: N equal capsules in a row, 5–6pt tall, 4pt gaps. Done = Cyan, current = Text 1 (white), remaining = Mute. Sits under the Screen Header (full width) or in a stat tile's footer with a `2 OF 6` label under it.
- **Cell Strip**: many (≈25) tiny capsules, 5pt tall, 3pt gaps, filled = on-colour 100%, empty = 14%. A fine-grained progress line along the bottom of the Inverted Tile.
- **Proportion Bar**: one row of flat segments, 20pt tall, radius 4pt, 3pt gaps, widths proportional to value; ordinary spans Mute, the special spans Cyan.
- **Mini Bars**: 6pt-wide monochrome bars (radius 2pt, 3pt gaps, max ≈36pt tall, Text 1; zero = a 3pt Mute stub), bottom-aligned beside a numeral.
- Cyan appears in only one chart family per tile. No line charts with glows, no rings, no pie charts, no area gradients. A needed line chart is a 2pt cyan polyline with square joins and no fill.

### Alert Capsule
- Height 26pt, 10pt horizontal padding, Amber `#F8A808`, full radius; 10pt bold glyph + 5pt + mono Bold 11pt caps in `#191919`.
- One per screen: in the header, or inline in a row's meta line at 0.86 scale.
- Good for: the one thing the user should notice (a deadline, a muted state, an anomaly). Not for: categories, counts, decoration.

### Buttons
- **Round Key**: 38pt circle. Primary = Inverse fill with an ink glyph (14pt, bold); secondary = Raised fill (on the white tile: `#191919` at 10%) with a Text 1 glyph. A mono Semibold label may sit 9pt to its right (`PAUSE`).
- **Primary Button** (when the product needs a full-width action): Inverse capsule, 52pt tall, full radius, label mono Bold 13pt caps tracked +6% (or PingFang SC Semibold 16pt) in ink, optional 16pt glyph. Flat. If the screen already has its Inverted Tile, put the action *inside* that tile instead; if it cannot go there, use a Raised capsule with a white label.
- **Secondary Button / Chip**: Raised capsule `#3A3A3D`, 36pt tall, 14pt padding, mono Medium 11pt caps Text 1. Selected chip = Inverse fill, ink text.
- **Quick-action keys**: a row of 3–4 square Raised keys on a tile (or directly on the canvas as small tiles), 64–72pt, radius 20pt, a 22pt white line glyph centred with a 10pt mono label under it.
- Pressed: scale 0.97, no colour change. No red, cyan or gradient buttons; no outlined buttons.

### Navigation
- **Tab bar** (the reference screens have one): a floating capsule, 62pt tall, inset 24pt from the screen sides and ≈22pt above the bottom edge, fill Tile `#2B2B2D` (it may be slightly translucent over scrolling content — the only allowed blur). 3–5 tabs; each a 22pt white glyph (filled SF Symbols; with a line-icon library use 2.2pt strokes, not fills) over a 10pt Semibold white label, selected and unselected alike. The selected tab sits on a Raised `#3A3A3D` capsule (≈84 × 50pt). Monochrome — no signal colour. Give scroll content ≈100pt of bottom padding.
- **Floating action button** (not in the reference; when needed): a 56pt Inverse circle with a 24pt ink glyph, flat (no shadow, or at most `0 4px 12px rgba(0,0,0,0.4)`), 16pt from the right edge and 12pt above the tab bar. Do not make it red.
- **Segmented control**: a Tile-coloured capsule track 40pt tall on the canvas; segments are mono 11pt caps; the selected segment is an Inverse capsule with ink text.
- **Sheets**: Tile fill, top corners 26pt, a 36 × 5pt Mute grabber; same tile/leader vocabulary inside.

### Input Fields
- A Raised `#3A3A3D` field, 48pt tall, radius 16pt; text SF Pro 16pt Semibold Text 1, placeholder Text 3, a 10pt mono caption above; focus = 1.5pt white outline. Toggles: 52 × 32pt, Mute off / white on.

## 5. Layout Principles

### Spacing System
- Base unit 4pt. Common steps: 4, 6, 8, 10, 12, 14, 16, 18, 20, 26.
- Page margin 16pt; tile gap 12pt horizontally and vertically, everywhere.
- Tile padding 16pt (18pt horizontal on full-width tiles); hero captions at 20pt.
- Content starts 4pt under the status bar; the header is ≈58pt tall, then 12pt to the first tile.

### Grid
- One column of full-width tiles (361pt on a 393pt screen), splitting into halves (174.5pt) or thirds (≈112pt). No carousels, no masonry, no tiles of uneven width in one row.
- Heights are chosen, not content-hugged: hero 330–360, current-item 228, stat pair 128–152, plates 116, row tiles 62 / 84, leader tile = 16 + header + 32 × rows + 10.
- A screen is *filled*: the tile stack runs from the header to just above the tab bar. If there is spare height, make the hero tile and its numeral taller rather than leaving a gap; if there is too little, drop the least important tile.

### A Typical Home Screen
For the common brief — a summary number, a small chart, quick actions, a recent list, bottom tabs — stack, top to bottom on a 393 × 852 screen:
1. **Screen Header** — kicker (`PRODUCT · DAY DATE`), 28pt title, and on the right the Alert Capsule (if there is something to flag) or two mono summary lines.
2. **Hero Tile**, 300–330pt — captions top-left, the sculpted object top-right (150–166pt, with a printed scale if it is round), the hero numeral lockup bottom-left at 132–148pt. The summary number lives here.
3. **Stat pair**, 140–152pt — left: the **Inverted Tile** holding the current item or primary action (mono label, 25pt title, a control row of Round Keys — this is where quick actions go when there are one or two); right: a slate tile with a secondary numeral (84pt) and the small chart as a Segment Strip or Mini Bars in its footer. If the product needs a real chart, use a Bar Chart tile (≈160pt) here and put a pair or three Plates (one inverted) below it.
4. **Quick actions** (if three or four) — a row of Quick-action keys, 64–72pt tall, directly on the canvas with 12pt gaps.
5. **Recent list** — one tile of 2–4 Leader Rows under a header line (`RECENT` left, a total right) when items are label → value; or 2–3 Row Tiles when items have titles.
6. **Tab bar** floating over the bottom.
If it does not all fit above the tab bar, shorten the hero to 300pt, then reduce the list to two rows; let the list continue under the tab bar rather than shrinking type.

### Other Screen Shapes
- **List / queue**: header + full-width Segment Strip → finished Row Tiles (dim) → the Inverted Tile as the current item (with the object) → canvas Leader Rows between items → upcoming Row Tiles.
- **Stats**: header (+ capsule) → hero tile (340–370pt; with 7 rows the numeral drops to ≈96pt): caption top-left, 5–7 Leader Rows (26pt apart) in the upper-left 55%, the object (the data made physical) on the right, the total as the numeral bottom-left → Bar Chart tile → stat pair (one inverted: the record).
- **Single-value detail / adjust**: header → hero tile with a 160–172pt numeral and a linear object over a printed scale → three Plates (selected one inverted) → a tile with a Proportion Bar and Leader Rows.
- **Settings / forms**: tiles of Leader Rows whose trailing element is a value, toggle or chip. No object needed.

### Border Radius Scale
- 2–4pt chart marks · 16–20pt fields and quick-action keys · 22pt row tiles · 24pt half/third tiles · 26pt full-width tiles and sheets · full for capsules, strips, tab bar, round keys

## 6. Depth & Elevation

- **Plate**: flat fill, no shadow, no border — canvas, every tile, buttons, chips.
- **Printed**: flat marks on a tile — ticks, scales, hairlines, charts.
- **Object**: contact shadow + modelled faces — the sculpted object only.
- **Floating**: Tile fill, optional blur behind — tab bar, sheets, FAB.

**Depth philosophy**: depth is a material property of the one object, not a layout tool. Tiles are told apart from the canvas by tone alone (`#2B2B2D` on `#191919`). Light always comes from the top-left; shadows always fall bottom-right.

## 7. Do's and Don'ts

### Do
- Keep tiles flat, radius 22–26pt, 12pt apart, 16pt from the screen edge, filling the screen from header to tab bar
- Give every main screen one giant compressed numeral lockup, one white tile, and one matte red object tied to the hero value
- Set every small label in mono uppercase grey; brighten only the one that matters
- Use leader rows for facts; cyan only as data fill; amber only as one black-text capsule
- Use PingFang SC for Chinese; keep numerals Latin

### Don't
- Don't put borders, shadows, gradients or glass on tiles or buttons
- Don't use normal-width or rounded numerals for key figures
- Don't use red for text, buttons, badges or chart bars — it is the object's paint
- Don't put two signal colours in one tile, or two amber capsules on a screen
- Don't make the object glossy, glassy, metallic, or a cute illustration; no specular dots
- Don't add a second sculpted object or a second inverted tile to a screen
- Don't use grouped inset "settings" tables with chevrons and separators
- Don't use purple, green, blue links, or pure black `#000000`
- Don't let mono labels wrap or truncate — rewrite them shorter

### What the reference screens happen to do (prefer it; it is not law)
- They show four tabs in a floating capsule tab bar. If the product has no tabs, drop the bar; if it has five, fit five.
- They have no FAB, no search field, no avatar and no full-width button; actions are Round Keys inside the inverted tile. When the product needs those elements, draw them as specified in Section 4 — do not leave the need unmet.
- Every reference screen has a hero tile. A long list or a form does not need one; a home or detail screen should have one.
- Their list rows carry abstract Geo Tags. Line icons are fine when a shape would be meaningless.
- Their copy is English caps. In Chinese products the labels are PingFang SC Medium and the rhythm (short, one line, ` · ` joined) stays.

## 8. Responsive Behavior

### Device Sizes
- 375pt: hero numeral 132pt, object 150pt. 393–402pt (reference): 148pt / 166pt. 430pt+: 160pt. iPad: two columns of tiles, the hero spans both.

### Touch & Safe Area
- Numerals, mono labels and leader values are fixed sizes (they are layout); titles and prose scale with Dynamic Type.
- Round Key 38pt visual / 44pt hit; row tiles, plates and the object are tappable as a whole.
- Canvas runs under the status bar (white content) and home indicator; the last tile may scroll beneath the floating tab bar.

## 9. Agent Prompt Guide

### Quick Color Reference
- Canvas `#191919` · Tile `#2B2B2D` · Raised `#3A3A3D` · Mute `#55555A` · Inverted `#FFFFFF` (text `#191919` / `#5C5C61`)
- Text `#FFFFFF` / `#A8A8AC` / `#6E6E73` · Divider white 12%
- Object red `#F02A3E` · Data cyan `#12B5F5` · Alert amber `#F8A808` with `#191919` text

### Example Component Prompts
- "Build a hero tile: 361 × 340pt, fill `#2B2B2D`, radius 26, no border or shadow. Top-left at 20pt: three mono uppercase 11pt lines, first `#FFFFFF`, the others `#A8A8AC`. Top-right: a 150pt matte red clay dial (skirt `#C01D31`, 80% cap `#F02A3E`, soft black shadow to the bottom-right, an off-white pointer) inside a ring of round-capped ticks, white up to the current value. Bottom-left: the numeral in compressed heavy 148pt white with a two-line condensed 21pt unit on its baseline."

### Iteration Guide
1. Tiles flat `#2B2B2D` on `#191919` — remove any border, shadow or gradient on a tile
2. One giant compressed numeral with a stacked two-line unit; if it looks normal-width, squeeze it
3. Small labels mono, uppercase, 10–11pt, grey; no regular-weight body text
4. Exactly one white tile; exactly one matte red object with a bottom-right shadow; nothing else red
5. Cyan only as bars/segments; amber only as one capsule; never both in one tile
6. Facts are leader rows; list items are their own tiles; no separators or chevrons
7. 16pt margins, 12pt gaps; tiles fill the screen down to the tab bar; chrome is monochrome
8. Chinese in PingFang SC; numerals stay in the Latin faces
