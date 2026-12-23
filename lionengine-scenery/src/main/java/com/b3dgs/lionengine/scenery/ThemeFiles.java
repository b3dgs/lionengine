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
package com.b3dgs.lionengine.scenery;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The files a theme file names, read by their own loaders (ADR-0439): the palette of its gradation, its background
 * and its water. A test gives its own.
 */
interface ThemeFiles
{
    /**
     * Reads a raster palette image.
     *
     * @param key The key of the image (never {@code null}).
     * @return The palette.
     * @throws ResourceException If the image is missing or cannot be read.
     * @throws DefinitionException If the image is not a palette.
     */
    RasterPalette palette(ResourceKey key);

    /**
     * Reads a background file.
     *
     * @param key The key of the file (never {@code null}).
     * @return The definition.
     * @throws ResourceException If the file is missing or cannot be read.
     * @throws DefinitionException If the file is not valid.
     */
    BackgroundDefinition background(ResourceKey key);

    /**
     * Reads a water file.
     *
     * @param key The key of the file (never {@code null}).
     * @return The definition.
     * @throws ResourceException If the file is missing or cannot be read.
     * @throws DefinitionException If the file is not valid.
     */
    WaterDefinition water(ResourceKey key);
}
