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
 * Examples of depth (2.5D): ordinary 2D sprites and layers placed in a world with a third coordinate and drawn in
 * perspective by one shared projection. The projection alone, the place and the scale it gives to the points of a row
 * of pillars; a scene of pillars drawn by a depth layer before mountains whose parallax comes from their distance,
 * walked with the keys, and the same scene behind a 2D game, following its camera with its shake and its zoom; a
 * corridor of pillars built as a world, with a door at its end and a camera moving forward through tweens; objects of
 * a world flying toward the player through a star field; a paved ground that follows a camera moving sideways and
 * pulling back, under its pillars. Each scene played with the keys has its launcher in an AWT window and in a window
 * drawn with OpenGL.
 */
package com.b3dgs.lionengine.examples.depth;
