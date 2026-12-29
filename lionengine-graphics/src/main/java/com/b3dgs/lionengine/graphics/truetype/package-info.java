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
 * Fonts read from TrueType files while the game runs, over the bitmap fonts of the parent package (ADR-0606).
 *
 * <p>
 * A {@link com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader} reads the file, draws the characters asked for at the
 * size asked for into one image, and gives a {@link com.b3dgs.lionengine.graphics.BitmapFont}: everything that draws a
 * text takes it as any other font. The reading and the drawing are plain Java, the same on every platform.
 * </p>
 */
package com.b3dgs.lionengine.graphics.truetype;
