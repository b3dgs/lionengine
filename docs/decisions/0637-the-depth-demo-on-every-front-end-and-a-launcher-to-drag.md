# ADR-0637 — The depth demo on every front-end, and a launcher to drag

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: owner (request of 2027-01-01: the titles of Grim Hollow and Bog and Bone in the style of the others, a strip of games easy to scroll sideways in a browser, Moonlit Colonnade on the other platforms, a mark that opens the project) and agent (the shape)
- Related requirements: `REQ-DOC-001`, `REQ-PLATFORM-009`, `REQ-DEPTH-002`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0304](0304-moonlit-colonnade-a-depth-demo-in-the-showcase.md) (decision 2, keys only and no Android activity) and [ADR-0634](0634-one-launcher-for-the-showcase-games.md) (decision 5, the demo not offered in the page)

## Context

The depth demo is the one program of the showcase that only a desktop runs: it reads keys alone, and neither Android nor the web page holds it. In the launcher, the strip of games moves with the choice only: with a mouse or a finger, a game at the far end is reached by many clicks. Two games draw their title as a picture of their own, unlike the seven others.

## Decision

1. **Moonlit Colonnade runs wherever the showcase runs**: the desktop, the web page (`?arg=moonlit-colonnade`, offered by the launcher) and Android (an activity and an icon of its own, a choice of the workflow `showcase-android`). There is no application of the showcase on iOS.
2. **The demo is played with a pointer and a gamepad too.** The mouse button or a finger held steers as a stick would, by its distance from where it was put: nothing under 6 pixels, the most at 70; sideways moves across the walk, up walks faster, down slower. The left stick and the directional pad do the same; `B` and the back key of a device end the demo. It draws no button: it stays a picture to look at.
3. **The strip of the launcher slides under the pointer that drags it**, between its two ends, and glides on for a moment once let go. Dragging chooses no game: the chosen game stays, as a strip that changed the picture under each game passed would flicker.
4. **A click counts when the button or the finger is lifted where it was put**, within 6 pixels, everywhere in the launcher. A drag that starts on a picture does not choose it, and a browser lets a page open a tab on that event.
5. **The mark and the text beside it open `https://github.com/b3dgs/lionengine`**; the text shows the address under the pointer. The launcher is given what opens a page by its front-end (`Game.setBrowser`): the command of the system on the desktop, a new tab in a page. The engine has no such service, and no game needs one.
6. **Every title is written with the font of the showcase**, in the colors of its game, one for each word: Grim Hollow in bone and blood, Bog and Bone in moss and bone. The moons of the two menus stand to the right of the title.

## Options considered

- **Arrows at the two ends of the strip.** Rejected: small targets for a finger, and the drag is what a strip on a touch screen is expected to do.
- **`java.awt.Desktop` to open the page.** Rejected: it starts AWT beside the window of GLFW, which macOS refuses.
- **Virtual buttons over the demo on a touch screen.** Rejected: they would cover the picture, which goes on by itself without them.

## Consequences

- Positive consequences: one list of ten programs on the desktop and in the page, one title style.
- Costs / constraints: a click in the launcher answers at the release of the button.
- Impact on modules and APIs: none on the engine modules.
- Impact on tests and documentation: `SteeringTest`, `DesktopBrowserTest`, the tests of the demo and of the launcher, a device test of the activity; the README, the website, [`engine-features.md`](../engine-features.md) and the pages of the two front-ends.

## Validation

In Chromium, in WebAssembly with the mouse and in JavaScript with a finger: the strip dragged to its end, the mark opening the page in a tab, the demo started and steered. On the desktop, the launcher and the two menus looked at.
