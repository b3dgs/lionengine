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
package com.b3dgs.lionengine.examples.raster;

import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.ThemeGenerator;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A theme file generated from four key colors for the tiles of the raster effects example (REQ-RASTER-007, REQ-DOC-001,
 * ADR-0441, features/themes.md "The generator"), the starting point the editor gives a designer in the generator
 * dialog of its theme tab, here headless.
 *
 * <p>
 * {@link #generate(Resources)} gives the text of a {@code lionengine.theme} file in 4 bits per component: a sky from a
 * deep blue at the top of the frame to a pale blue at its horizon; each source color of the tiles palette
 * {@link #PALETTE} moved toward a warm light at the top of the level and toward a violet shade at its bottom, with a
 * contrast of {@value #CONTRAST}; no tint. The same arguments give the same bytes. Written under a key the file is read
 * by {@code ThemeLoader.load} like a hand-written theme, such as {@code raster/theme/day.json} of
 * {@link ThemeFadeExample}; the editor merges it into the document of a theme as one undoable change.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeGenerateExample
{
    /** Key of the raster palette image of the tiles, whose source colors the generated theme changes. */
    public static final ResourceKey PALETTE = new ResourceKey("raster/tiles-palette.png");
    /** Contrast of the generated theme. */
    public static final double CONTRAST = 0.6;
    /** Bits per component of the generated theme. */
    public static final int DEPTH = 4;
    /** Color of the top of the sky. */
    public static final int SKY_TOP = 0x1C3C8C;
    /** Color of the horizon of the sky. */
    public static final int SKY_HORIZON = 0xC8E0F0;
    /** Color the tiles move toward at the top of the level. */
    public static final int LIGHT = 0xFFF0C0;
    /** Color the tiles move toward at the bottom of the level. */
    public static final int SHADE = 0x302848;

    /**
     * Generates the theme file of the tiles.
     *
     * @param resources The resources of the palette image, the folder of the examples (never {@code null}).
     * @return The theme file, in UTF-8: the sky over the {@value ThemeFadeExample#HEIGHT} lines of the frame, the
     *         gradation over the {@value RasterTiles#HEIGHT} lines of the level.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the palette image is missing.
     * @throws com.b3dgs.lionengine.DefinitionException If the image is not a raster palette.
     */
    public static byte[] generate(Resources resources)
    {
        // #region theme-generate
        final ThemeGenerator generator = new ThemeGenerator(SKY_TOP, SKY_HORIZON, LIGHT, SHADE, CONTRAST, DEPTH);
        final byte[] file = generator.generate(PALETTE,
                                               RasterPaletteLoader.load(resources, PALETTE),
                                               ThemeFadeExample.HEIGHT,
                                               RasterTiles.HEIGHT);
        // #endregion theme-generate
        return file;
    }

    /**
     * Private constructor.
     */
    private ThemeGenerateExample()
    {
        throw new UnsupportedOperationException();
    }
}
