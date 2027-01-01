# Bog and Bone, the real-time strategy showcase game

A real-time strategy game of the showcase: goblins against skeletons on a drowned marsh, against the computer, as a demo of two computers, or over the network, with the mouse and the keyboard or by touch. It is built on the public engine API only.

- State: Available
- Modules: `showcase` (package `bog`), `android/showcase`; the game uses `network` and `multiplayer`
- Requirements: `REQ-PATH-003` to `REQ-PATH-005`, `REQ-STD-021`, `REQ-MAP-004`, `REQ-MAP-011`, `REQ-MAP-016`, `REQ-MAP-017`, `REQ-UI-007`, `REQ-UI-008`, `REQ-UI-009`, `REQ-UI-010`, `REQ-PLATFORM-004`, `REQ-PLATFORM-005`
- Decision records (the reasons, opened by number): ADR-0272, ADR-0283, ADR-0284, ADR-0285, ADR-0286, ADR-0287, ADR-0288, ADR-0290, ADR-0291, ADR-0296, ADR-0305, ADR-0308, ADR-0314, ADR-0580, ADR-0619, ADR-0621

## What it does

Workers cut wood, mine gold and build; barracks train soldiers; the side that loses every building and every worker loses. A match is played on one of two drawn maps or on a random one, under a fog of war, with three levels of the computer, in the six languages of the showcase.

### What it proves of the engine

| In the game | Engine |
|---|---|
| Paths of many units: goal areas, closest reachable cell, a budget per step, cost fields, group destinations | `pathfinding` ([`game-ai.md`](game-ai.md)) |
| Following and separation over a neighbour grid, one state machine for every unit | `traits`, `core` ([`game-ai.md`](game-ai.md)) |
| Four layers with a tileset each, auto-tiled at load and after a change, animated water, cached chunks, the minimap | `tilemap` ([`tile-map-extensions.md`](tile-map-extensions.md)) |
| Image buttons, tooltips, shortcut keys, gauges, a grid, a text field | `ui` ([`ui-widgets.md`](ui-widgets.md)) |
| The pause page read from a page file, laid out in the editor | `ui`, `editor` ([`interface-pages.md`](interface-pages.md)) |
| The hidden system cursor, the hardware keyboard told by the platform | the platforms ([`platform-and-rendering.md`](platform-and-rendering.md)) |
| Replicated objects, reliable orders, a lobby, the discovery on the local network, a chat | `network`, `multiplayer` |
| Team colors baked from templates, packed images, particle files, positional sounds, streamed music | `graphics`, the audio modules |

## Rules

One cell is one meter, 16 pixels, Y up; 60 steps a second; speeds in m/s, times in seconds of the game.

### World, steps and orders

- `Match` holds the rules and an ECS world of its own: units, buildings, mines, shots and bodies are objects with traits. The rules are headless: the view (selection, panel, minimap, cursor, sounds, particles, fog) only reads them.
- Every change to the world is an `Order`, the same path for the player, the computer and a distant player: `MOVE`, `STOP`, `GATHER`, `RETURN`, `BUILD`, `CANCEL_BUILD`, `TRAIN`, `CANCEL_TRAIN`, `RALLY`, `ATTACK`, `ATTACK_MOVE`, `SURRENDER`. It is checked when it is applied, in the order received; a refused one changes nothing and adds a refusal event for its side. An order of units is refused whole when one of them is dead, of the other side or inside a mine; the message tells why when there is a reason to tell.
- Systems of a step, by slot: the orders (500), the computer players (600, their orders applied at the next step), the minds of the units (1100), the paths (1200), the steering (1500), the movement (3000), the collision with the blocked cells (4000), the combat (4500), the economy (4600), the sight (4700), the end of the match (4800).
- The rules depend on the seed of the match, the orders and their steps only: the same ones give the same match. The view has its own random sources.

### Sides, units and buildings

Side `1` is crimson (`0xB02424`), side `2` azure (`0x3070C8`). Both may take the same faction. Goblins are cheaper, faster and frailer, skeletons slower and tougher.

| Unit | Role | Gold | Wood | Train (s) | Health | Armor | Damage | Attack (s) | Range (m) | Speed (m/s) | Sight |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Goblin digger | worker | 40 | 0 | 6.4 | 30 | 0 | 3 | 1.0 | 0.9 | 2.775 | 4 |
| Bone thrall | worker | 50 | 0 | 8 | 40 | 0 | 3 | 1.0 | 0.9 | 2.4 | 4 |
| Goblin raider | close combat | 65 | 15 | 10.4 | 85 | 1 | 9 | 1.0 | 0.9 | 2.4 | 5 |
| Skeleton guard | close combat | 80 | 20 | 12.8 | 120 | 2 | 10 | 1.2 | 0.9 | 1.95 | 5 |
| Goblin slinger | distant | 55 | 30 | 12 | 50 | 0 | 7 | 1.3 | 4.85 | 2.4 | 6 |
| Skeleton archer | distant | 70 | 40 | 14.4 | 70 | 1 | 8 | 1.5 | 5.0 | 1.95 | 6 |

| Building | Cells | Gold | Wood | Build (s) | Health | Armor | Food | Sight | Trains |
|---|---|---|---|---|---|---|---|---|---|
| Great hut, goblin town hall | 3 by 3 | 340 | 170 | 40 | 1,000 | 2 | 5 | 6 | digger |
| Crypt, skeleton town hall | 3 by 3 | 400 | 200 | 48 | 1,200 | 3 | 5 | 6 | thrall |
| Mushroom farm, goblins | 2 by 2 | 85 | 35 | 16 | 320 | 1 | 4 | 3 | |
| Graveyard, skeletons | 2 by 2 | 100 | 40 | 20 | 400 | 2 | 4 | 3 | |
| War camp, goblin barracks | 3 by 3 | 170 | 125 | 30.4 | 720 | 2 | | 4 | raider, slinger |
| Bone keep, skeleton barracks | 3 by 3 | 200 | 150 | 36 | 900 | 3 | | 4 | guard, archer |

- The values are in `Kind`. A test keeps the balance: in 100 seeded skirmishes of armies of equal price, melee, distant and mixed, each faction wins 40 % to 60 %.
- A side starts with its town hall, 4 workers, 500 gold and 300 wood. A tree holds 40 wood; the mine of a start 4,000 gold, a middle mine 6,000.
- Food: a complete town hall gives 5 and a farm 4, at most 80. Each unit alive uses 1, and so does the head of each training queue once its training started.

### Maps

- A map has 64 by 64 cells and is fair by a half turn: the cell `(x, y)` mirrors `(63 - x, 63 - y)`. Each start has a mine 7 to 10 cells from its town hall and at least 60 trees within 12 cells.
- Mire Crossing: starts in two opposite corners, a river with three fords between them. Twin Barrows: starts at the left and right edges, two ridges between them. Both are Tiled maps written by the asset script.
- Four layers, each with its own tileset, its tiles numbered from `0`: `ground` (always full, terrains), `water` (animated, 4 frames of 0.25 s, solid), `mountains` (solid) and `forest` (one tree a cell, solid). A cell holds at most one of the last three. An object layer holds two `start` objects (property `side`) and the `mine` objects (property `gold`), each at its bottom-left cell.
- The last three have 47 border shapes. Every layer is auto-tiled at load from its rules file `levels/<name>.autotile`, which changes nothing on a drawn map.
- A cell is blocked by water, crags, a tree, a building, a site or a mine. A free cell costs `1`, a cell with a post around a building `2`.
- `RANDOM` makes the bottom half of a map from the seed, then mirrors it: the start 6 to 10 cells from the edges in a clearing of 11 by 11, 2 to 4 lakes (12 to 40 cells), 2 or 3 ridges (8 to 20 steps, 2 cells wide), 4 to 7 forests (20 to 80 cells; the first of 66 or more, within 12 cells of the start), the mine of the start and a middle mine within 6 cells of the middle row, each in a clearing of 7 by 7. Pockets out of reach are filled with crags. A map that fails the checks (both starts, every mine and the trees reached) is made again from the next seed, 20 times at most; then Mire Crossing is played and the log says so. The same seed gives the same map on every platform.

### Moves

- A single unit goes to the point ordered. A group of `n` takes the `n` free cells nearest the point by the cost of their path; from the nearest unit to the farthest, each takes the free destination nearest to itself, ties by the lower ID. A point out of reach gives way to the closest reachable cell.
- Path requests wait in one queue; the searches of a step share 3,000 cells and go on at the next step. A unit waits in place for its path, and asks again when its next cell became blocked.
- Units follow the points of their path (reach 0.5 m, slowing 1 m) and keep apart within 0.8 m (weight 1.2, at most 12 m/s² of acceleration), softly: they never block each other. The body, a circle of 0.3 m, is stopped by the blocked cells only. A unit at rest steps aside when pushed.
- A unit has arrived within 0.25 m of its destination, or after 1 s under 0.1 m/s within 2 m of it.

### Economy

- **Wood.** A worker beside a tree takes one wood every 0.48 s and carries 10 home. A felled tree leaves a stump and opens its cell; its worker goes on with the nearest tree with wood, or carries what it has.
- **Gold.** A worker goes into a mine, hidden and out of the selection, and comes out after 1.6 s with 10 gold, on the free cell nearest its way home. There is no limit on the workers inside. An empty mine caves in: the workers inside come out with nothing, and the mine keeps its footprint.
- **Home.** A worker goes home along the cost field of its side, toward the nearest complete town hall, drops its load at once and goes back to its tree or mine. After `RETURN`, it waits. A worker is beside a target within 1 m of it; one whose path ends away from its tree or its home tries again 3 times at most, then waits. A cost field is computed again only when a worker needs it and its sources or the passability changed.
- **Building.** `BUILD` needs a price the side can pay, taken at the order, and a footprint inside the map, free, explored, and not within 1 cell of a mine. Once a worker stands beside it, the units of the side on it are sent off, and the site starts when nobody stands on it; after 10 s of waiting the order is cancelled and the price given back. It is cancelled the same way, without a message, when no worker is sent to it any more.
- A site starts with 10 % of its health and gains health with the work. Each worker on it strikes every 0.8 s and adds as much work: two build twice as fast. `CANCEL_BUILD` gives back 75 % of the price; a site destroyed gives nothing.
- **Training.** A queue holds 5 units, each paid when ordered; `CANCEL_TRAIN` gives the whole price back. The head waits while the food does not allow it, told once. The unit comes out on the free cell beside the building nearest the rally point, by default below its middle, and walks to the point when one is set.

### Combat

- An attack lasts the attack time of the unit. At 40 % of it, a blow lands if the target is within the range plus 0.3 m, or a shot leaves: an arrow at 8 m/s, a sling stone at 9 m/s. A shot follows its target and always hits it; when the target is gone, it falls where the target was.
- A unit walks straight to a target nearer than 3 m, else along a path, asked again when the target moved 1.5 m, at most every 0.5 s.
- A blow or a shot takes `max(1, damage - armor)` health, for a building too.
- A soldier at rest looks every 6 steps for the nearest enemy it sees, units before buildings, ties by the ID. A unit at rest that is hurt answers, a worker too unless it works. `MOVE` ignores the enemies; `ATTACK_MOVE` fights on the way, then goes on. A target the unit chose itself is chased up to twice its sight, then the unit goes back; a target given by an order is chased without limit.
- A close combat unit holds a post of its own around its target: 5 posts at 0.8 m around a unit, then 12 waiting posts at 1.6 m; around a building, the cells beside its sides, then its corners and the cells one further. Ordered to attack, it walks to its post and strikes from it, and does not step aside there. On a target it chose, it strikes as soon as it is within its range, steps aside when pushed, and turns to another enemy with a free first post when it has none (ADR-0308). Paths walk round the cells of the posts around a building.
- A dead unit leaves the world at once and a body takes its place for 8 s. A building at `0` health falls to a rubble, its cells free, its queue lost.

### Fog

- `FOG` is `OFF`, `EXPLORED` (unexplored cells black) or `FULL`, the default (also a veil over the explored cells no unit sees, under which the units of the other side are hidden).
- Every 6 steps, a side sees the cells whose center is within the sight of its units, or of its complete buildings from their footprint; a site sees 2 cells, a worker in a mine nothing. A cell seen stays explored, and a building seen stays drawn under the veil.
- An attack names a unit the side sees, or a building it knows. The start of the other side is marked on the minimap from the beginning.
- The shroud (black) and the veil (half opacity) are two tile layers built in code, auto-tiled from `levels/fog.autotile`.

### End of a match

- A side without a building, a site or a worker, or that surrendered, is defeated, and its last units die. Both in the same step is a draw.
- The banner gives the result, the time and the statistics of both sides. Any key, click or touch goes back to the menu after 3 s.

### The computer player

It gives orders through the same queue, reads only what its side sees and has explored, gets no resource beyond the rules, and draws from the random source of the match.

| Value | Easy | Normal (default) | Hard |
|---|---|---|---|
| Time between two decisions | 2.0 s | 1.0 s | 0.5 s |
| Workers kept | 8 | 12 | 16 |
| Barracks at most | 1 | 2 | 3 |
| First attack: soldiers, not before | 4, 8:00 | 6, 5:30 | 8, 4:00 |
| Next attacks: every, soldiers more | 3:00, 2 | 2:30, 3 | 2:00, 4 |
| A second town hall near a middle mine | never | own mine under 1,000 gold | own mine under 1,500 gold |

- Its phases are a state machine: opening, growing, massing, attacking, defending. At each decision it manages, in this order: a town hall when it has none, workers, a farm when 2 food or less are free, the second town hall, barracks (the first at 6 workers, the others when it keeps 100 gold), then its idle workers: 40 % of the gatherers to wood, the others to gold. It plans one building a decision. An enemy to repel comes before an attack, which waits meanwhile.
- Its soldiers are 60 % of close combat, at most 2 waiting in each queue. An attack sends all its idle soldiers by `ATTACK_MOVE` to the nearest building it knows, else to the other start, then over the mines and the map. When an enemy it sees hurts a building or a worker, the soldiers within 20 m that are free go there, until 15 s after the last blow.
- A building goes on the first footprint of squares 4 to 12 cells around the town hall, with a free ring of cells around it, reachable, and out of the lane between the town hall and its mine.

### The demo

- `DEMO` is a battle of two computers of the level chosen, the factions drawn, on a random map, without fog: each side has its town hall, 4 workers, barracks, 2 farms and an army of the same value, 30 to 40 units, 60 % of the value in close combat (ADR-0314). Both armies are sent at once, and every 3 s their soldiers at rest are sent again at the other army. Everything is drawn from the seed. The top bar shows both sides.
- The battle is over 4 s after the last soldier of a side fell, or after 180 s; the next one follows. After a match won by the rules, the next starts 10 s later. Any key, click or touch goes back to the menu.
- Once a second the camera chooses the mean place of the blows and shots of the last 2 s, else the middle of the larger army; it changes its point only for one more than 8 m away, after 6 s.

### Selection and orders

- A left click selects the unit within 0.45 m of the pointer, else the building or the mine; the ground empties the selection. A drag of more than 4 pixels draws a box: the own units in it, else the first own building. `SHIFT` and a click adds a unit or removes it; `SHIFT` and a box adds. A double click (within 0.35 s and 4 pixels) selects every own unit of the kind in view. The number of units is not limited; a building, a mine or an enemy is selected alone. What dies, goes into a mine or is not seen any more leaves the selection.
- `CTRL` and a digit `1` to `9` keeps a group, the digit selects it, twice within 0.4 s centers the view on it.
- The right button gives the order of what is under the pointer: attack an enemy, gather from a tree or a mine, bring a load home, help a site, else move; the units selected that cannot do it move there. With own barracks or an own town hall selected, it sets the rally point.
- A command of the panel that needs a target takes the next left click; a right click or `ESC` leaves it. A building to place shows its footprint, green or red.
- `ESC` leaves a targeting, else acts on the command bound to it, else empties the selection, else opens the pause page. `P` pauses too, but not in network play. The keys of the scroll (the arrows) and of the pause are chosen in the options; the command keys are fixed.

### Display

- The logical frame is 640 by 360 pixels. The top bar is 12 pixels high, the side panel 128 wide; the world is drawn at `(128, 12)`, 512 by 348 pixels, 32 m wide. The view scrolls at 20 m/s by the arrow keys and at 3 pixels from the edges of the frame, bounded by the map.
- Drawn from the back: the ground, the water, the mountains, the forest, the selection marks, the buildings, units and bodies from the farthest to the nearest by the `y` of their base, the shots, the particles, the fog, the health bars and the selection box, the minimap and the panel, the cursor.
- A mark is green under an own object, red under one of the other side, yellow under a mine. A health bar shows over what is selected, hovered or hurt: green above 50 %, yellow above 25 %, else red.
- **Panel.** The resources and the time on the top bar; the selection area (name, icon, health, load, progress, queue; several units: 12 icons and `+n`); the commands in 3 by 3 buttons. The key of a command is the shortcut code of its button, so a key and a click give the same order. A click on an icon of several units selects that unit, on an icon of a queue cancels it. A button is disabled when the price cannot be paid or the queue is full, `RETURN` when no worker selected carries. The pointer over the panel never reaches the world.

| Selection | Commands (key) |
|---|---|
| Units with a worker | move (`M`), stop (`S`), attack (`A`), gather (`G`), return (`R`), build (`B`) |
| Build page | town hall (`H`), farm (`F`), barracks (`K`), back (`ESC`) |
| Soldiers | move (`M`), stop (`S`), attack (`A`), attack-move (`D`) |
| Own town hall | worker (`W`) |
| Own barracks | close combat (`F`), distant (`R`) |
| Own site | cancel (`ESC`) |

- **Minimap.** The map overview at scale 2 under the top bar, updated every 15 steps, with the units, buildings, explored mines, view and alerts over it. A left click or drag centers the view, a right click orders a move.
- **Cursor.** Where the platform can hide the system cursor, the game draws its own, its shape by what the pointer is over; on Android none is drawn.
- Particles follow the events of a step: chips, leaves, glints, dust, blood, bone shards, debris. A building burns under 50 % of its health and also smokes under 25 %.
- Messages of the side show for 3 s, the newest replacing the one before; an attack on the side is told at most every 10 s, with a horn and a ring on the minimap.

### Sounds and music

- At most 4 sounds of the world start a step, the most important first, none again within 0.1 s. They are positional: full within half the width of the view, silent at its width. An order and a selection are answered by the voice of the faction, two variants each.
- The march and its battle layer, two loops of 64 s, start together, the layer silent. It rises in 1.5 s while a fight is in view, and falls in 4 s once 6 s passed without one. At the end both fade in 1 s and a short theme plays.

### Menus and settings

- The main page holds the faction, the computer, the map, then `PLAY`, `DEMO`, `NETWORK`, `OPTIONS` and `QUIT`, and opens on `PLAY`. The options hold the fog, then the standard options of the showcase games. The first gamepad plays the menus only.
- The player is side 1, the computer side 2 with the other faction. The pause page offers to resume, to surrender or to quit; in network play, to leave instead of to quit. Its options, their places and the keys of their texts are in `pages/pause.json`; the code says what each one does, by its id.
- The settings file of the folder `bog` keeps the faction, the computer, the map, the fog, the name (at most 12 characters, `PLAYER` by default), the keys, the volumes and the display. Defaults: goblins, normal, Mire Crossing, full fog, music `6` and effects `8` of `10`.

### Network play

- `HOST` runs the server and the client of the host in one process on `UdpTransport.DEFAULT_PORT`, two players at most, game id `showcase:bog`. `JOIN` lists the games of the local network every 2 s, at most 4; `JOIN BY ADDRESS` takes an IP address, with a port or not. A game of another version or content is refused with its message. A name taken joins again with ` 2` after it.
- The host on the desktop listens on WebSocket too, on the TCP port of the same number; when it is in use, the log tells it and the match is hosted without. In a web page, which cannot host nor search, `JOIN BY ADDRESS` takes the name or the address of the host, or its URL, shown under the options. `JOIN` joins the last one, or the one of the link that opened the page: `?arg=bog-and-bone&arg=wss://<host>`. A page played by touch joins by such a link only, and has no `NETWORK` without one.
- Without scheme, a page read over `http://` joins `ws://` on the port 19880 and one read over `https://` joins `wss://`, which its browser requires: the host then stands behind a proxy or a tunnel that has a certificate and forwards to its port. `localhost` is `ws://` on the port 19880 from both.
- In the lobby each player chooses its faction and its ready flag, checked by the server; the host, side 1, chooses the map (a random one draws a new seed at each choice) and the fog. `START` opens when both are ready; the rules start 30 ticks later.
- The host runs the rules. Units, buildings, mines, shots, bodies and sides are replicated; they are shown 0.1 s behind the server and never predicted. Each view, the host's included, reads its client world with its own fog and selection. Every client receives every unit: the fog does not protect against a modified client.
- An attack of a unit that has left the sight of the side is judged where its player saw it (lag compensation, [`multiplayer.md`](multiplayer.md#lag-compensation)): when the side still sees this place, its units go there by `ATTACK_MOVE`; otherwise the order is refused.
- Messages: `bog:order` (reliable, applied with the side of its sender), `bog:tile` (reliable: a tree felled, a stump, a rubble), `bog:events` (unreliable: sounds and particles, at most 64 a step), `bog:setup` and `bog:start`.
- The chat opens with `ENTER`, at most 60 characters; the last 4 lines show for 8 s; in the lobby, `CHAT` or the first character typed opens it too. The line is a text field: the caret moves, a part is selected, copied and pasted, a line longer than its room scrolls, and the clipboard and the keyboard are those of the platform. It takes the characters of the font, in capitals; one of spaces only is not sent, and a click elsewhere leaves it open. There is no pause: the match runs on under the pause page. A player who leaves loses, the host too.

### Touch play

- A gesture is decided when the finger is lifted. A tap in a targeting gives its order. Else a tap on an own unit (within 10 pixels) selects it, twice its kind; elsewhere with own units selected, it gives the order of a right click. A finger that moves more than 6 pixels before 0.4 s drags the view; held 0.4 s then moved, it draws a box. The minimap takes taps and drags. A press held on a button shows its tooltip and activates nothing.
- While a building is placed, a finger held 0.15 s or moved carries its footprint 40 pixels above it, less near the bottom of the view, scrolls the view near its edges, and places the building when it is lifted; lifted out of the world, the building stays to place. A tap places it under the finger.
- No other edge scroll, no cursor, no page of keys and no rally point. The typed lines (`JOIN BY ADDRESS`, `NAME`, the chat) are offered only while the platform tells that a hardware keyboard is attached, or does not tell.

## API

The game adds no engine API. Its entries are `bog.app.Game` and the desktop launcher `bog.app.BogAndBone`; on Android, the activity `BogAndBoneAndroid`. The rules are in the package `bog`, the view in `bog.app`.

## Files and formats

- The assets are under `lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/bog/`, with a `provenance.json` per folder: the Tiled maps, tilesets and auto-tiling rules, the sheets, the particle files, the sounds, the font, the strings and the pause page.
- One script writes them, but the strings and the pause page, without third-party material and without a generative model: `lionengine-showcase/src/assets/generate-bog-assets.py` (Pillow, ffmpeg with libvorbis). A change of an asset is a change of the script.
- Every text of the player is in the six files `strings/<language>.json`; the name of the game stays in English.

## Lifecycle and threads

- The images, the baked team colors, the maps and every set of layers are created before the start on the thread that owns the image cache, and released after the loop. A match writes into an existing set of layers. The rules of a match that is hosted have a second set, beside the one of the host's view.
- The chunks, the overview, the panel and the shapes are created and closed on the runtime thread, as the network session and the search of games. The music too is opened there: on Android another thread wires the game.
- Nothing is allocated per step and per frame but the orders and the network messages.

## Platforms

Desktop (AWT and LWJGL), Android and a web page, from the same shared code. Desktop and Android players play together, and a player in a page joins a host on the desktop.

## Editor impact

The game adds no parameter and no format. Its maps are Tiled maps. The launcher of the editor gives the theme and the English texts of the pause page, which the editor shows as the game draws it.

## Tests

In `lionengine-showcase`, headless, by package:

- `bog`: the maps and 200 random ones (`MapTest`, `MarshTest`), the moves, the economy, the construction, the training, the orders, the combat, the posts, the balance, the sight, the end, the computer player (a hard one beats an easy one in at least 8 of 10 matches), the codecs.
- `bog.app`: the whole game with its menus, the selection, the panel, the minimap, the pointer, the fog, the music, the settings, the texts, the demo twice with one seed, no allocation in a demo, touch play, and network matches over a loopback network with delay and loss (`NetworkTest`, `LobbyTest`), and a page that joins a computer over WebSocket (`WebLanTest`). `LobbyTest.testChatLine` types, corrects, pastes and sends a line of the chat.
- `ShowcasePagesTest` of `lionengine-showcase-editor`: the pause page shown by the editor.
- `LaunchTest` opens the game on both desktop platforms (`-Pplatform-tests`). `MusicDeviceTest` needs a sound device (`-Paudio-device-tests`). `StepBenchmarkTest` (tag `benchmark`) records the time of a step of a hard demo.
- On an Android device or emulator: `ShowcaseActivityTest` of `android/showcase`, commands in [`android-compatibility.md`](../android-compatibility.md), "Android verification job".

## Not done

- Saving a match, replays, a campaign, more than two sides, a map editor, upgrades, spells, heroes, flying or naval units, walls.
- A gamepad in play, the camera moved by the mouse wheel or a mouse drag.
- Host migration, reconnection, a dedicated server, and a match against the computer over the network.
- An on-screen keyboard for the name and the address on Android and in a page; the line of the chat asks for it, but the chat is offered only with a hardware keyboard.
- A host on Android joined from a page.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 395
-->
