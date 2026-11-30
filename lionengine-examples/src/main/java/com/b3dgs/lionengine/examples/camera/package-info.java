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
 * Examples of the {@code camera} module: a headless camera giving the view of each frame to the render code, starting
 * with translation, interpolation, conversions and the zoom clamp over a tile map, then the follow of an object of
 * the world with its smoothing and snap, then the zoom animated towards an anchor, then the shake and picking without
 * it, then the bounds of a level with a dead zone and a look-ahead offset.
 */
package com.b3dgs.lionengine.examples.camera;
