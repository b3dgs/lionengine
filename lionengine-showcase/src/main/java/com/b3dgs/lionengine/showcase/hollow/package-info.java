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
 * Grim Hollow, a small hack and slash seen from above: a soldier walks a ruined hollow of grass, trees, rocks and
 * cliffs, slays the skeletons and the goblins that wander in it, and picks up what they leave. The hollow is a Tiled
 * map of three tile layers, the ground, the things standing on it and their tops, its water shimmering as animated
 * tiles in game time and half of its cliff crests mirrored tiles (ADR-0268); the fighters are objects of an ECS
 * world with the standard movement and collision against the tiles, animated from sheet definition files, the monsters
 * finding their way to the soldier with the distances of the pathfinding; the backpack, the things worn and the belt
 * of the soldier are an inventory, an equipment and the inventory screen of the engine, played with the mouse; the
 * menu, the display and the sounds share the helpers of the showcase (ADR-0183).
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the field and the levels, drawn or generated, the
 * soldier and the monsters with their minds, the weapons, the bag and the loot, a battle and a stage. The sub-package
 * {@code app} holds what plays them on a machine: the scenes, the drawing, the sounds, the input and the launcher
 * (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.hollow;
