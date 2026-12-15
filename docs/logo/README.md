# Logo

**Status: chosen by the owner on 2026-12-02, plate and lion head redrawn on 2026-12-06.** The main logo is the vector form of the project's logo; two compact marks made from its lion head serve where the full logo does not fit. The earlier proposals (twenty over five rounds, then ten for the middle of the plate) are in the git history of this folder.

| File | Preview | Use |
|---|---|---|
| [`lionengine-vector.svg`](lionengine-vector.svg) | <img src="lionengine-vector.svg" height="170" alt="LionEngine logo: a lion head in profile with a flame mane, the name in white and orange on a dark plate with a grey gear ring, orange and blue speed lines"/> | The main logo: the README, banners, print, at any size |
| [`lionengine-icon.svg`](lionengine-icon.svg) | <img src="lionengine-icon.svg" height="120" alt="The lion head on a dark rounded square, a grey gear ring behind it"/> | Minimal use: application icon, avatar, favicon |
| [`lionengine-badge.svg`](lionengine-badge.svg) | <img src="lionengine-badge.svg" height="120" alt="The lion head on a dark disc with an orange ring, a grey gear ring behind the head, the mane crossing the ring"/> | Minimal use: stickers, a "made with" mark on a game's title screen |

All three are plain SVG: shapes and gradients only, no font, no embedded image, no external file. The lettering is drawn as shapes, so it looks the same on every machine.

## How they were made

The plate, the lettering and the speed lines are traced from `logo.png`, the painted logo, which was at the repository root until 2026-12-15 and stays in the git history as the source: each pixel was given the nearest of ten flat colors, and the outline of each color was followed and smoothed into paths. The orange lettering and the speed lines were then given a gradient as in the painting.

The middle of the plate (2026-12-06) is drawn, not traced: the grey pixel blocks of the painting were removed and replaced by a gear ring inside the rim, for the "engine" half of the name. The lion and the lettering pass in front of it. The icon and the badge have the same gear ring, round, behind the head.

The lion head (2026-12-06) is traced from a second painting of the head, supplied by the owner, with more detail than the first. The head was cut out of it by color, each pixel was given the nearest of four flat colors (cream, yellow, orange, brown), the borders between colors were smoothed, the smallest patches were dropped, and the outline of each color was followed into paths. A dark shape behind the head gives it its outline. The same head is in the three files; in the main logo the name passes in front of the mane.

A final pass (2026-12-06) redrew every outline: each part (dark shape, lettering, speed lines, rim highlights, head) was reduced to its contour, the contour was simplified to remove the small waves left by the tracing, and smooth curves were fitted through it, keeping the sharp corners. Stray specks, seams and hairline gaps between the parts were removed; the speed lines now tuck under the dark shape.

## Provenance and license

Derived from the project's own painted logo (`logo.png`, in the git history) and from a painting of the lion head supplied by the owner, by an AI agent (Claude Code, 2026-12-02 and 2026-12-06) with scripts written for it, without any other asset. They are that logo in another form, so they have its origin and its rights; same license as the repository ([`../../LICENSE`](../../LICENSE)).
