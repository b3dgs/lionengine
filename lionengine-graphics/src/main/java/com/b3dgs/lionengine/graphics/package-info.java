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
 * Graphics, from the pixels of a file to the render commands of a frame.
 *
 * <p>
 * The types, by group:
 * </p>
 *
 * <ul>
 * <li>pixels: the pixel buffer, the PNG and GIF decoders, the PNG encoder, the image cache and its atlases;</li>
 * <li>sprites: sprite sheets of a grid or of trimmed frames, their definition files and Aseprite exports, animations,
 * sprites;</li>
 * <li>colors: color transforms and mappings, normal maps, index maps, raster palettes and line programs;</li>
 * <li>text: bitmap fonts, text styles and text boxes;</li>
 * <li>effects: particle emitters and screen flashes.</li>
 * </ul>
 *
 * <p>
 * The figures made of parts that move by their joints are in the package
 * {@code com.b3dgs.lionengine.graphics.skeleton}, over this one (ADR-0501).
 * </p>
 *
 * <p>
 * The fonts read from TrueType files are in the package {@code com.b3dgs.lionengine.graphics.truetype}, over this one
 * (ADR-0606).
 * </p>
 *
 * <p>
 * The scenery of a level (backgrounds, parallax, waters, themes) is in the package {@code com.b3dgs.lionengine.scenery}
 * of its own module, over this one (ADR-0483).
 * </p>
 */
package com.b3dgs.lionengine.graphics;
