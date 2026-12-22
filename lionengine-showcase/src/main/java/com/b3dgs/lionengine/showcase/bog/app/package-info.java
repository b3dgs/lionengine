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
 * Bog and Bone as it is played on a machine: the game and its launcher, the menu and the play scenes, the selection
 * and the commands of the player, the world drawn, the panel, the sounds, the lobby and the session of a network
 * match, the settings file and the input. It plays the rules of {@code com.b3dgs.lionengine.showcase.bog}, which know
 * nothing of it (ADR-0456).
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
package com.b3dgs.lionengine.showcase.bog.app;
