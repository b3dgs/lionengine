# Logo

**Status: VALIDATED — chosen by the owner.** The main logo is the vector form of the project's logo; two compact marks made from its lion head serve where the full logo does not fit.

| File | Preview | Use |
|---|---|---|
| [`lionengine-vector.svg`](lionengine-vector.svg) | <img src="lionengine-vector.svg" height="170" alt="LionEngine logo: a lion head in profile with a flame mane, the name in white and orange on a dark plate with a grey gear ring, orange and blue speed lines"/> | The main logo: the README, banners, print, at any size |
| [`lionengine-icon.svg`](lionengine-icon.svg) | <img src="lionengine-icon.svg" height="120" alt="The lion head on a dark rounded square, a grey gear ring behind it"/> | Minimal use: application icon, avatar, favicon |
| [`lionengine-badge.svg`](lionengine-badge.svg) | <img src="lionengine-badge.svg" height="120" alt="The lion head on a dark disc with an orange ring, a grey gear ring behind the head, the mane crossing the ring"/> | Minimal use: stickers, a "made with" mark on a game's title screen |

All three are plain SVG: shapes and gradients only, no font, no embedded image, no external file. The lettering is drawn as shapes, so it looks the same on every machine.

## How they are made

- **Plate, lettering, speed lines**: traced from `logo.png`, the painted logo, kept in the git history as the source: each pixel takes the nearest of ten flat colors, and the outline of each color becomes a path. The orange lettering and the speed lines have the gradient of the painting.
- **Middle of the plate**: drawn, not traced, a gear ring inside the rim, for the "engine" half of the name. The lion and the lettering pass in front of it. The icon and the badge have the same ring, round, behind the head.
- **Lion head**: traced from a second painting of the head, supplied by the owner, with four flat colors (cream, yellow, orange, brown) and smoothed borders. A dark shape behind the head gives it its outline. The same head is in the three files; in the main logo the name passes in front of the mane.
- **Outlines**: each part is a contour simplified and fitted with smooth curves, the sharp corners kept. The speed lines tuck under the dark shape.

## Provenance and license

Derived from the project's own painted logo (`logo.png`, in the git history) and from a painting of the lion head supplied by the owner, by an AI agent (Claude Code) with scripts written for it, without any other asset. They are that logo in another form, so they have its origin and its rights; same license as the repository ([`../../LICENSE`](../../LICENSE)).
