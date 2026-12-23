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

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Runs the schema contract on the theme file (REQ-RASTER-006, ADR-0331, ADR-0439): every parameter of
 * {@link ThemeSchema} is the one {@link ThemeLoader} reads. The files the theme names are given by the test: a palette
 * whose source color is the color the contract writes, an empty background and a water of the defaults.
 */
final class ThemeSchemaContractTest extends SchemaContract
{
    /** Id of the file. */
    private static final String THEME = "theme";

    /**
     * The files of the contract.
     */
    private static final class Files implements ThemeFiles
    {
        /**
         * Creates the files.
         */
        Files()
        {
            super();
        }

        @Override
        public RasterPalette palette(ResourceKey key)
        {
            final PixelBuffer pixels = new PixelBuffer(1, 2);
            pixels.setPixel(0, 0, 0xFF000000);
            pixels.setPixel(0, 1, 0xFFFFFFFF);
            return RasterPalette.of(pixels);
        }

        @Override
        public BackgroundDefinition background(ResourceKey key)
        {
            return new BackgroundDefinition(0, List.of(), List.of());
        }

        @Override
        public WaterDefinition water(ResourceKey key)
        {
            final byte[] text = "{\"format\": \"lionengine.water\", \"version\": 1, \"line\": 200}"
                    .getBytes(StandardCharsets.UTF_8);
            return WaterLoader.read(new Configuration(new JsonReader().read(text, key.path()).asObject()));
        }
    }

    /**
     * Creates the test.
     */
    ThemeSchemaContractTest()
    {
        super();
    }

    @Override
    protected List<String> getIds()
    {
        return List.of(THEME);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return ThemeSchema.SCHEMA;
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        ThemeLoader.read(parameters, new Files());
    }
}
