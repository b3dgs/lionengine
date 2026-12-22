/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
/**
 * Bog and Bone, a real-time strategy game of the showcase (ADR-0272): two factions, the goblins of a bog town and the
 * skeletons of a barrow, on a drowned marsh at dusk. The map is a Tiled map of four tile layers, each over its own
 * tileset (ADR-0296): the ground, the water animated in game time, the crags and the forest, auto-tiled by the rules of
 * each layer (ADR-0275), or a map made from a seed and mirrored by a half turn; the units are objects of an ECS world,
 * their orders applied at a step, their group moves taken around the cell ordered by a cost field and found by budgeted
 * searches in one queue (ADR-0274, ADR-0278), their steering kept apart over a neighbour grid (ADR-0279); the game
 * hides the system cursor and draws its own (ADR-0277). The menu, the settings, the texts in six languages and the
 * sounds share the helpers of the showcase.
 *
 * <p>
 * The rules run headless and never read the view. To read them, start from {@code Match}, which lists the systems of a
 * step by slot, then:
 * </p>
 * <ol>
 * <li>the world: {@code Realm}, {@code Board}, {@code Kind} and {@code Faction}, {@code Unit} with its {@code Chore}
 * and its {@code Fight}, {@code Building};</li>
 * <li>the orders: {@code Order}, {@code Orders}, {@code EconomyOrders};</li>
 * <li>the units: {@code Minds}, then {@code Labor}, {@code Fights} and {@code Posts}, {@code Paths} and
 * {@code Steer};</li>
 * <li>what follows their decisions: {@code Combat}, {@code Economy}, {@code Sight}, {@code Ending};</li>
 * <li>the computer player: {@code Rival}, {@code Phases}, {@code Census}, {@code Army}, {@code Placer};</li>
 * <li>the network play: {@code Wire}, {@code Referee} (the host), {@code Mirror} (the view of a player);</li>
 * <li>the maps: {@code Maps}, {@code RandomMap}, {@code MapCheck}.</li>
 * </ol>
 *
 * <p>
 * The application reads the rules and gives them its orders. To read it, start from {@code Game} and its two scenes,
 * {@code MenuScene} and {@code PlayScene}, then:
 * </p>
 * <ol>
 * <li>the player: {@code Controls}, {@code Selection} with {@code Picking}, {@code Commands}, {@code Gesture} (touch),
 * {@code Scroll} and {@code Lens}, {@code Pointer};</li>
 * <li>the world drawn: {@code View}, {@code Actors}, {@code Effects}, {@code Veil}, {@code Minimap}, the layers and the
 * colors in {@code Paint};</li>
 * <li>the panel: {@code Panel}, with {@code Tally}, {@code Card} and {@code Deck};</li>
 * <li>what answers the events of a step: {@code Reactions}, {@code Soundboard} with {@code Noises} and {@code Music},
 * {@code Hud};</li>
 * <li>the network: {@code Lobby}, {@code Session} and {@code Hosting}, {@code Chat}.</li>
 * </ol>
 */
package com.b3dgs.lionengine.showcase.bog;
