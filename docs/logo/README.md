# Logo

**Status: chosen by the owner on 2026-12-02.** The main logo is the vector form of the project's logo; two compact marks made from its lion head serve where the full logo does not fit. The earlier proposals (twenty over five rounds) are in the git history of this folder.

| File | Preview | Use |
|---|---|---|
| [`lionengine-vector.svg`](lionengine-vector.svg) | <img src="lionengine-vector.svg" height="170" alt="LionEngine logo: a lion head in profile with a flame mane, the name in white and orange on a dark plate with pixel blocks, orange and blue speed lines"/> | The main logo: the README, banners, print, at any size |
| [`lionengine-icon.svg`](lionengine-icon.svg) | <img src="lionengine-icon.svg" height="120" alt="The lion head on a dark rounded square"/> | Minimal use: application icon, avatar, favicon |
| [`lionengine-badge.svg`](lionengine-badge.svg) | <img src="lionengine-badge.svg" height="120" alt="The lion head on a dark disc with an orange ring, the mane crossing the ring"/> | Minimal use: stickers, a "made with" mark on a game's title screen |

All three are plain SVG: shapes and gradients only, no font, no embedded image, no external file. The lettering is drawn as shapes, so it looks the same on every machine.

Ten proposals for a cleaner middle of the plate of the main logo are in [`proposals/`](proposals/README.md), waiting for the owner's choice.

## How they were made

The plate, the lettering and the speed lines are traced from [`../../logo.png`](../../logo.png), the painted logo, which stays in the repository as the source: each pixel was given the nearest of ten flat colors, and the outline of each color was followed and smoothed into paths. The pixel blocks of the plate were then set on a grid of 4 pixels, and the orange lettering and the speed lines were given a gradient as in the painting.

The lion head (2026-12-06) is traced from a second painting of the head, supplied by the owner, with more detail than the first: the head was cut out of it by color, and its shades were followed into about 130 flat-colored paths, from cream to dark brown. A dark shape behind the head gives it its outline. The same head is in the three files; in the main logo the name passes in front of the mane.

## Provenance and license

Derived from the repository's own `logo.png` and from a painting of the lion head supplied by the owner, by an AI agent (Claude Code, 2026-12-02 and 2026-12-06) with scripts written for it, without any other asset. They are that logo in another form, so they have its origin and its rights; same license as the repository ([`../../LICENSE`](../../LICENSE)).
