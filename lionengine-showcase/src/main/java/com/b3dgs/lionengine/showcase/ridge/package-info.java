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
 * Windfall Ridge, a turn-based artillery game: two crews of three cannon carts on a ridge of hills throw the crops of
 * the harvest at each other, in a wind that changes at each turn, on a ground that every shot digs. The ground is a
 * tile map written from a seed and auto-tiled; the carts and the shots are objects of an ECS world with the standard
 * traits, the chestnut and the supply crates rigid bodies; the crops are the items of a catalog,
 * held in an inventory by each crew.
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the ground, the carts, the crops and what they do,
 * the wind, the tide, the supply crates and the turns of a match, and the computer that plays a crew: it searches its
 * shots with the predictions of the arcs and gives commands like those of a person. A match depends on its seed, its
 * landscape, its seats and the commands given only.
 * The sub-package {@code app} holds what plays them on a machine (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.ridge;
