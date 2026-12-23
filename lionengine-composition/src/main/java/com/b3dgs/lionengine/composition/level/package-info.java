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
 * Level of a ready-made scene: its objects built from the kinds of the game
 * ({@link com.b3dgs.lionengine.composition.level.LevelObjects}), the change of a level over several steps
 * ({@link com.b3dgs.lionengine.composition.level.LevelChange}), its offset in the world and the progress of the player
 * in it (ADR-0485). It uses nothing of the parent package, nor of its sibling
 * {@code com.b3dgs.lionengine.composition.view}, and neither depends on it.
 */
package com.b3dgs.lionengine.composition.level;
