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
 * Scenery of a level, drawn behind, under and around its tile maps, over the images of
 * {@code com.b3dgs.lionengine.graphics}.
 *
 * <p>
 * The types, by group:
 * </p>
 *
 * <ul>
 * <li>layers: the parallax layer, the perspective layer (a floor or a ceiling), the depth layer, whose objects are
 * drawn from the farthest to the nearest, and the depth floor, the ground under them;</li>
 * <li>backgrounds: the layers of a background file, its loader and its definition;</li>
 * <li>waters: the surface of a level, its tide and its ripple, their loader and their definition;</li>
 * <li>themes: the sky, the gradation, the tints, the background and the water of a level, their loader and the fade
 * from one theme to another;</li>
 * <li>line scrolls: the horizontal offset of each line of an image;</li>
 * <li>precipitations: a rain or a snow that fills what a view shows, over a particle emitter.</li>
 * </ul>
 */
package com.b3dgs.lionengine.scenery;
