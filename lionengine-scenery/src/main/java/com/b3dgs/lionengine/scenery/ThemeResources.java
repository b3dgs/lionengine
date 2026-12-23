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

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The files a theme file names, read from the resources of the theme file by their loaders (ADR-0439).
 */
final class ThemeResources implements ThemeFiles
{
    /** The resources of the files. */
    private final Resources resources;
    /** The JSON reader of the files. */
    private final JsonReader reader;

    /**
     * Creates the files of resources.
     *
     * @param resources The resources of the files (never {@code null}).
     * @param reader The JSON reader of the background and water files (never {@code null}).
     */
    ThemeResources(Resources resources, JsonReader reader)
    {
        this.resources = resources;
        this.reader = reader;
    }

    @Override
    public RasterPalette palette(ResourceKey key)
    {
        return new RasterPaletteLoader(resources).load(key);
    }

    @Override
    public BackgroundDefinition background(ResourceKey key)
    {
        return new BackgroundLoader(resources, reader).load(key);
    }

    @Override
    public WaterDefinition water(ResourceKey key)
    {
        return new WaterLoader(resources, reader).load(key);
    }
}
