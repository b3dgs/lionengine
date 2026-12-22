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
 * Fox Hop, a platform game in a sunny meadow: a fox runs from left to right across one crafted level to its den,
 * jumping over pits, stomping hedgehogs, beetles, bees and bats, taking coins and hitting bonus blocks. The fox and the
 * monsters are objects of an ECS world with the standard jump, gravity, movement and collision against the solid tiles,
 * the one-way planks and the slopes of a tile map, a hill of slope tiles rising before the first pit, its descent the
 * tiles of its rise placed mirrored (ADR-0268); the camera follows the fox and shakes on a hit, and a moving plank over
 * a pit, a lift and a crate use the platform, solid and pushable collision roles of the engine (ADR-0210). The
 * background goes away in perspective, a plain that ends in a river and a ceiling of clouds scrolling with the view;
 * the colors of the tiles change line by line, and a water tints and waves the bottom of the level (ADR-0301). In an
 * optional stretch the fox meets rigid bodies of the dynamics module, read from definition files the level places: a
 * column of light crates it knocks over into a pit, and a tall post that topples across the next pit, a bridge to
 * cross on (REQ-DYN-005, ADR-0266). The menu, the display and the sounds share the helpers of the showcase (ADR-0132,
 * ADR-0133).
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the level and its kinds, the fox, the monsters,
 * the items and the props with their systems, the physics of the rigid bodies and a stage. The sub-package {@code app}
 * holds what plays them on a machine: the scenes, the drawing, the sounds, the input and the launcher (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.meadow;
