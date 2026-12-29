# ADR-0576 — Windfall Ridge keeps its last match and plays over the local network

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: use the new engine systems in the showcase games); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-DET-002`, `REQ-DET-004`, `REQ-MP-016`, `REQ-MP-017`, `REQ-NET-001`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 11 of [ADR-0575](0575-windfall-ridge-the-artillery-showcase.md) for network play and the replay screen; the rest of that decision holds

## Context

The engine records a run and plays it again ([ADR-0560](0560-a-run-recorded-into-a-file-and-played-again.md)) and runs a match in lockstep ([ADR-0562](0562-a-match-in-lockstep-beside-the-server-authority.md)), and no showcase game does either. Bog and Bone plays over the network with a world the server decides, which suits a strategy game of many units and needs neither. Windfall Ridge is made for both: a match comes from a seed, a landscape, the seats and the commands of its steps, the computer included, and its rules use no clock and no other random number ([ADR-0575](0575-windfall-ridge-the-artillery-showcase.md) decision 3).

## Decision

1. **One description of a match.** `Setup` (landscape, seats, skill) is the text that a replay and a network match carry beside the seed, `Setup.RULES` the version of the rules: it changes with everything that makes the same seed, setup and commands give another match. A replay of another version is not offered, and two machines of different versions do not play together. `Command` writes itself in a few bytes, and `Match.getHash()` gives the state of the match as a hash.
2. **The last match.** Every match that ends, against the computer, at two or over the network, replaces the file `ridge/last-match.replay` of the saves: a match left before its end keeps nothing. The main page offers `WATCH REPLAY` while a readable file exists. The replay shows the match as it was played, four times faster while the fire button is held, paused by the pause button. The hash of each step is compared: a machine that plays the match another way stops and says so.
3. **The network match.** The page `NETWORK MATCH` hosts, or joins one of the four first games found on the local network. The host leads the Russets and the guest the Damsons; the host chooses the landscape and the seed, and offers the next match. The match runs in lockstep: each machine plays all of it and sends only the command of its crew, applied six steps later (0.1 s) on both. A step whose command is late waits, and the screen says it after half a second. The match has no pause; leaving it asks for a confirmation. It ends with its reason on the screen when the other player leaves or stops answering, or when the two machines differ.
4. **One place opens the transport.** `ridge.app.net.Link` gives the endpoints of a room and `Link.LOCAL` those of the local network (UDP). Another transport is another `Link`: nothing else of the game names one. A platform without sockets calls `Game.disableNetwork()`, which removes the page: the web page does.
5. **Packages.** `ridge.app.replay` and `ridge.app.net` are subject packages of the application: neither uses the other nor a class of `ridge.app`.

## Options considered

### A server that decides, as in Bog and Bone

Rejected: it would send the ground, the shots, the rigid bodies and the crates of a match that both machines compute from one command per step, and it would show the showcase nothing new.

### The replay of any match, in a list

Rejected: a list needs names, dates and a way to delete, which is a file manager and not an engine capability. The last match is what a player wants to see again.

### A replay of the match under way, at each shot

Rejected: a replay starts at its first step ([ADR-0560](0560-a-run-recorded-into-a-file-and-played-again.md)), so that the last shot of a long match would need the whole match played again.

## Consequences

- Positive consequences: the run recording, the lockstep match and the discovery of games on a local network have a game that uses them, played by two processes over UDP; a report of a wrong match can hold its replay.
- Costs / constraints: `Setup.RULES` must follow each change of the rules; a match of the network needs two machines whose arithmetic gives the same bits, which the hashes check at every step.
- Impact on modules and APIs: `showcase` only, which already depends on `network` and `multiplayer`; no engine API changes.
- Impact on tests and documentation (including Android/DEX compatibility): `CommandTest`, `ReplaySceneTest` and `DuelSceneTest` (two games over a transport in memory: a match to its end with the same hash on both, a leave, a silence, a refused transport); the six strings files; `REQ-DET-002`, `REQ-MP-016`; the shared code uses only classes other games run on Android.

## Validation

The request is the owner's; the details are reviewed in the pull request.
