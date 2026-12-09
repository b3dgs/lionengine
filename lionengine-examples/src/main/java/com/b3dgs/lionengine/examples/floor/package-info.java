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
 * Example of a floor and a ceiling in perspective: a looping plane drawn line by line from one image
 * ({@link com.b3dgs.lionengine.graphics.PerspectiveLayer}), with the three values that tune the view. A floor, a
 * ceiling of clouds drifting by itself and an ordinary parallax layer of mountains between them, scrolled with the
 * keys; the values are drawn on screen. The scene has its launcher in an AWT window and in a window drawn with
 * OpenGL.
 */
package com.b3dgs.lionengine.examples.floor;
