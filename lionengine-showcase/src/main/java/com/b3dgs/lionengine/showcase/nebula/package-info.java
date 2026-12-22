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
 * Star Moth, a side-scrolling shooter in a violet nebula: a moth flies to the right through waves of rocks, drones and
 * wasps, shooting them down and taking the sparks that raise its power. Every object is an object of an ECS world with
 * the standard movement, collision layers and lifetime; the sprites and their animations come from sheet definition
 * files, with the wasp and the hit silhouettes baked from the same images; a hit slows the time down and shakes the
 * camera, and the last one zooms on the moth; the menu, the display and the sounds share the helpers of the showcase
 * (ADR-0148).
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the sky and its objects, the foes and their waves,
 * the weapons and a flight. The sub-package {@code app} holds what plays them on a machine: the scenes, the drawing,
 * the sounds, the input and the launcher (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.nebula;
