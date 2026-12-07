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
package com.b3dgs.lionengine.graphics;

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads raster palettes from palette images (ADR-0245, REQ-RASTER-003).
 *
 * <p>
 * A palette image is a small PNG file, read with the built-in {@link PngDecoder} and its default limits (ADR-0054):
 * its width is the number of source colors, at most {@link RasterPalette#MAX_COLORS}; its first row holds the source
 * colors as they appear in the art, all different; each next row holds the colors that replace them, so the image has
 * at least two rows; every pixel is opaque. The image is not cached and gets no texture: only the palette is kept.
 * </p>
 *
 * <p>
 * Threads: any thread; the loader keeps no state and returns an immutable palette.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterPaletteLoader
{
    /** Separator of the key of a file and the message of its decoder. */
    private static final String COLON = ": ";

    /**
     * Loads a palette from its image.
     *
     * @param resources The resources the image is read from (never {@code null}).
     * @param key The resource key of the palette image, a PNG file (never {@code null}).
     * @return The palette.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws ImageDecodingException If the file is not a valid PNG image; the message starts with the key.
     * @throws DefinitionException If the image is not a palette: wider than {@link RasterPalette#MAX_COLORS} pixels,
     *             lower than two rows, with a pixel that is not opaque or a source color given twice; it gives the key
     *             of the file, the row of the mistake as its line and its column, both from {@code 1}, and no path.
     */
    public static RasterPalette load(Resources resources, ResourceKey key)
    {
        ImageCache.checkNotNull(resources, "Resources");
        ImageCache.checkNotNull(key, "Key");
        final PixelBuffer pixels;
        try (InputStream input = resources.open(key))
        {
            pixels = new PngDecoder().decode(input);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        catch (final ImageDecodingException exception)
        {
            throw new ImageDecodingException(key + COLON + exception.getMessage(), exception);
        }
        return RasterPalette.read(pixels, key.path());
    }

    /**
     * Private constructor.
     */
    private RasterPaletteLoader()
    {
        throw new AssertionError();
    }
}
