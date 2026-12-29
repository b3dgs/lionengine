# ADR-0599 — Shaders, meshes and textures drawn into in the showcase games

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: open up the renderer, and use it in all showcases, refactored as needed); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-SPRITE-020`, `REQ-SPRITE-021`, `REQ-SPRITE-022`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It replaces the ghosts behind the ball of Neon Rally (ADR-0316) by a ribbon, and the white and colored copies of the pictures of Crimson Fell (ADR-0504) by a shader.

## Context

The engine draws single sprites with a shader, pictures on moving triangles and scenes into textures (ADR-0581, ADR-0582, ADR-0583), and only its examples did. The games got near these effects by other means: copies of pictures recolored while loading, a row of faded ghosts, flags painted stiff in a cell.

## Decision

1. **Three shaders are shared by the games** (`GameShader`): `FLASH` mixes a color into a sprite, `OUTLINE` draws a line of light one pixel around it, `DISSOLVE` eats it grain by grain with a burning edge. Each has a red, a green, a blue and an amount, a file for the graphics card in `common/shaders` and a function of Java for the renderer on the CPU. `ShowcaseGame` registers them, and each launcher gives their files.
2. **Each game uses what shows something in it**:

| Game | Use |
|---|---|
| Star Moth | a foe hit flashes white; a pulsing line around the moth while nothing can hurt it |
| Grim Hollow | whoever is struck flashes; a corpse dissolves at the end of its time |
| Bog and Bone | a line around the unit or building under the pointer: green for its owner, red for the other side, gold for a mine |
| Crimson Fell | the flash of a hit and the glow of a blade by the shader instead of copies of the pictures; the sweep of a blade as one mesh |
| Neon Rally | a ribbon of light behind the ball, one mesh |
| Windfall Ridge | the flags of the carts, meshes which stream in the wind of the match |
| Copper Coast | the body of the roadster leans on its wheels in the bends and shakes on its springs |
| Pearl Puff | the sea behind the maze sways |
| Fox Hop | an iris closes on the fox at the end of a life, and opens on the next one |
| Moonlit Colonnade | the walkers and the columns are drawn into a texture, shown upside down in the wet floor by a mesh whose rows waver |

3. **The wind of Windfall Ridge is read on the flags**, beside its gauge: they hang in a still air and stream on the side of the wind. The pennant leaves the pictures of the carts.
4. **One mesh for each shape of a frame.** A command buffer refers to its meshes until the frame is shown: the six flags are six meshes.
5. **Nothing changes in the rules of a game**, its seeds, its recorded matches or its network play: only the views use the new drawing.

## Options considered

### A shader in each game

Each game would hold its own files for the same three effects.

### The minimap of Bog and Bone drawn into a texture

It would look the same, and its marks would follow the units later than now. The map already draws its ground in one entry.

### A mirror or a haze of heat in Copper Coast

The road is drawn through a line table, which a texture drawn into does not take.

## Consequences

- Positive consequences: Crimson Fell no longer loads two or three copies of each picture of its soldiers; each piece of the engine has a use in a complete game.
- Costs / constraints: a renderer without shaders draws the sprite alone, without the flash, the line or the dissolve. An outline needs an empty border in the picture.
- Impact on modules and APIs: `showcase`, `android/showcase` and `web/showcase`; no engine API, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; nothing the engine does not already ask of Android.

## Validation

`GameShaderTest` (each shader on the CPU, its file), `GameShaderParityTest` (platform test: the same pixels with AWT and OpenGL), and for the games: `GameTest` of `nebula.app`, `hollow.app`, `bog.app`, `rally.app`, `reef.app`, `meadow.app` and `colonnade`, `RoadViewTest`, `FiguresTest`, `FlagsTest`. Captures of every game on software OpenGL.
