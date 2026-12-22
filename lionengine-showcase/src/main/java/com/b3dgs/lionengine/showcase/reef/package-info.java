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
 * Pearl Puff, a maze chase in a coral reef: a pufferfish eats the pearls of a maze while jellyfish hunt it, or the
 * players are the jellies hunting the puffer of the computer. The actors are objects of an ECS world, with the standard
 * position and collision traits and the game traits and systems of the walk, the players and the computer; the walls
 * are a tile map, the camera shakes, and the menu, the display and the sounds share the helpers of the showcase
 * (ADR-0112).
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the mazes and their generation, the puffers and
 * the jellies with their traits and systems, the computer players and a round. The sub-package {@code app} holds what
 * plays them on a machine: the scenes, the drawing, the sounds, the input and the launcher (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.reef;
