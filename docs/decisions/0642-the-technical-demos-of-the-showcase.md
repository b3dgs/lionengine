# ADR-0642 — The technical demos of the showcase

- Status: ACCEPTED
- Date: 2027-01-02
- Decision makers: owner (request of 2027-01-02: a second showcase beside the games, which shows each large technical capability of the engine alone, with simple sprites and textures, and takes Moonlit Colonnade out of the launcher of the games) and agent (the shape)
- Related requirements: `REQ-DOC-001`, `REQ-PLATFORM-009`, `REQ-DEPTH-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0304](0304-moonlit-colonnade-a-depth-demo-in-the-showcase.md) (decision 1, a program of its own) and [ADR-0637](0637-the-depth-demo-on-every-front-end-and-a-launcher-to-drag.md) (decisions 1 and 2, its address, its icon and its keys)

## Context

The games of the showcase use every system of the engine, but each one mixes many of them: a reader who looks for the shadows, the copper bars or the crowds has to know which game holds them, and play up to there. Moonlit Colonnade, which shows the depth alone, stands among games while nobody plays it.

## Decision

1. **The technical demos are one program of the showcase, Tech Demos** (`com.b3dgs.lionengine.showcase.demos`, identifier `tech-demos`): a menu, then one demo at a time. It starts alone on the desktop, in a page (`?arg=tech-demos`) and on Android (an icon of its own), and the launcher of the games offers it as one entry of the kind *demo*.
2. **A demo shows one capability and nothing else.** `DemoEntry` is the one list: 36 demos in six families (backgrounds, effects, sprites, maps and views, movement, system). Each has a name, three lines of explanation that name what the engine does, two actions at most, and up to three figures read from the running scene.
3. **A demo is a `Demo` created from a `DemoKit`**, which gives it the images, the textures, the shapes, the sound, the controls and the report, and releases what it owns when it is left. The demo draws the picture; the frame around it (title, explanation, buttons, figures) belongs to the stage and can be hidden.
4. **Every demo is played the same way**: a stick, the directions or a finger held in the picture, and two actions; the next and the previous demo are one key or one button away, so the whole list is seen without the menu. A demo left alone moves by itself.
5. **The pictures are simple and drawn by a script** (`generate-demos-assets.py`): flat sprites, plain textures. What is looked at is the capability, not the art.
6. **Moonlit Colonnade is the demo *Moonlit walk*** (`demos.colonnade`), its walk, its water and its mist unchanged. It has no program, address or icon of its own.
7. **The demos have their editor launcher**, `TechDemosEditor`, as each game: it tells the editor where the files of the demos are read from, which the sheets of the skeleton need to find their images.

## Options considered

- **One program for each demo.** Rejected: 36 launchers, icons and addresses, and a window closed and opened between two demos that are looked at one after the other.
- **The demos in the strip of the games.** Rejected: the owner asks for a launcher apart, and a strip of 45 pictures finds nothing.
- **The examples of `lionengine-examples` started from a menu.** Rejected: an example is code to read, one class that says how; it has no texts in six languages, no finger, and several examples often make one capability.

## Consequences

- Positive consequences: each capability has one place where it is seen, with its figures, on the three front-ends; a demo is added with a class, a constant of `DemoEntry` and its texts.
- Costs / constraints: a new capability of the engine that is seen or heard gets its demo; the texts of a demo exist in six languages and fit three lines. The address `?arg=moonlit-colonnade` opens the launcher of the games, and the Android application of Moonlit Colonnade is no longer built.
- Impact on modules and APIs: none on the engine modules.
- Impact on tests and documentation: the tests of `demos`, `CatalogGameTest`, the data tests of `showcase-editor`, a device test of the activity; the README, the website and [`engine-features.md`](../engine-features.md).

## Validation

Each demo runs for some seconds without a display with its two actions, leaves no texture behind and allocates nothing in its steps and frames; the two renderers draw the same filters. Every demo looked at with the two desktop renderers, and the menu in the six languages.
