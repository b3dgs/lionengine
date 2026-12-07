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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test {@link RasterPaletteLoader}: a palette read from a PNG file, the failures of the resource and of the decoder,
 * and the mistakes of a palette image reported with the file, the row and the column (ADR-0245, REQ-RASTER-003).
 */
final class RasterPaletteLoaderTest
{
    /** Key of the palette image. */
    private static final ResourceKey KEY = new ResourceKey("palettes/water.png");
    /** Opaque alpha, shifted. */
    private static final int OPAQUE = 0xFF000000;
    /** First source color. */
    private static final int GRAY = OPAQUE | 0xC0C0C0;
    /** Second source color. */
    private static final int GREEN = OPAQUE | 0x609040;
    /** Third source color. */
    private static final int DARK = OPAQUE | 0x00000A;
    /** Replacement color. */
    private static final int BLUE = OPAQUE | 0x2040C0;

    /** Provider of the files. */
    private FakeResourceProvider provider;
    /** Resources of the tests. */
    private Resources resources;

    /**
     * Creates the provider and the resources of each test.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        resources = new Resources(provider);
    }

    /**
     * Encodes pixels as a PNG file and stores it under the key.
     *
     * @param width The width.
     * @param height The height.
     * @param argb The pixels, row by row.
     * @return The pixels, as a buffer.
     */
    private PixelBuffer store(int width, int height, int... argb)
    {
        final PixelBuffer pixels = new PixelBuffer(width, height);
        pixels.setPixels(argb);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try
        {
            new PngEncoder().encode(pixels, output);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        provider.put(KEY, output.toByteArray());
        return pixels;
    }

    /**
     * Loads the key and returns the mistake of the palette image.
     *
     * @return The exception thrown.
     */
    private DefinitionException mistake()
    {
        return assertThrows(DefinitionException.class, () -> RasterPaletteLoader.load(resources, KEY));
    }

    /**
     * Checks the place of a mistake.
     *
     * @param exception The exception.
     * @param line The row from 1.
     * @param column The column from 1.
     */
    private static void check(DefinitionException exception, int line, int column)
    {
        assertEquals(KEY.path(), exception.getSource());
        assertEquals(line, exception.getLine());
        assertEquals(column, exception.getColumn());
        assertNull(exception.getPath());
    }

    /**
     * A valid file loads the palette of the same pixels, and the file is closed.
     */
    @Test
    void testLoad()
    {
        final PixelBuffer pixels = store(3, 3, GRAY, GREEN, DARK, BLUE, GRAY, GREEN, GREEN, DARK, BLUE);

        final RasterPalette palette = RasterPaletteLoader.load(resources, KEY);

        assertEquals(RasterPalette.of(pixels), palette);
        assertEquals(3, palette.getColorCount());
        assertEquals(2, palette.getRowCount());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A missing file is a resource exception.
     */
    @Test
    void testMissing()
    {
        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> RasterPaletteLoader.load(resources, KEY));

        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
    }

    /**
     * A file that cannot be read is a resource exception, and nothing is left open.
     */
    @Test
    void testUnreadable()
    {
        provider.put(KEY, new byte[8]);
        provider.failOn(KEY);

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> RasterPaletteLoader.load(resources, KEY));

        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * Bytes that are not a PNG image are an image decoding exception whose message starts with the key.
     */
    @Test
    void testNotPng()
    {
        provider.put(KEY, new byte[]
        {
            1, 2, 3, 4, 5, 6, 7, 8, 9
        });

        final ImageDecodingException exception = assertThrows(ImageDecodingException.class,
                                                              () -> RasterPaletteLoader.load(resources, KEY));

        assertTrue(exception.getMessage().startsWith(KEY.path()), exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * An image wider than 255 pixels is reported at its last column of the first row.
     */
    @Test
    void testTooWide()
    {
        store(256, 2, new int[512]);

        check(mistake(), 1, 256);
    }

    /**
     * An image of one row is reported at the second row.
     */
    @Test
    void testOneRow()
    {
        store(2, 1, GRAY, GREEN);

        check(mistake(), 2, 1);
    }

    /**
     * A pixel that is not opaque is reported with its row and column from 1.
     */
    @Test
    void testNotOpaque()
    {
        store(2, 3, GRAY, GREEN, BLUE, BLUE, BLUE, 0x80000000 | 0x2040C0);

        check(mistake(), 3, 2);
    }

    /**
     * A source color given twice is reported at its second column.
     */
    @Test
    void testSourceTwice()
    {
        store(3, 2, GRAY, GREEN, GRAY, BLUE, BLUE, BLUE);

        check(mistake(), 1, 3);
    }

    /**
     * A file whose bytes cannot be read is a resource exception.
     */
    @Test
    void testReadFailure()
    {
        final ResourceProvider failing = new ResourceProvider()
        {
            @Override
            public boolean has(ResourceKey key)
            {
                return true;
            }

            @Override
            public InputStream open(ResourceKey key)
            {
                return new InputStream()
                {
                    @Override
                    public int read() throws IOException
                    {
                        throw new IOException("Broken");
                    }
                };
            }

            @Override
            public boolean isWritable()
            {
                return false;
            }

            @Override
            public OutputStream openWrite(ResourceKey key)
            {
                throw new IllegalStateException();
            }
        };
        final Resources broken = new Resources(failing);

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> RasterPaletteLoader.load(broken, KEY));

        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
    }

    /**
     * The loader has no instance.
     *
     * @throws ReflectiveOperationException If the constructor cannot be reached.
     */
    @Test
    void testNoInstance() throws ReflectiveOperationException
    {
        final Constructor<RasterPaletteLoader> constructor = RasterPaletteLoader.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final InvocationTargetException error = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(AssertionError.class, error.getCause());
    }

    /**
     * No resources are refused.
     */
    @Test
    void testNullResources()
    {
        assertThrows(IllegalArgumentException.class, () -> RasterPaletteLoader.load(null, KEY));
    }

    /**
     * No key is refused.
     */
    @Test
    void testNullKey()
    {
        assertThrows(IllegalArgumentException.class, () -> RasterPaletteLoader.load(resources, null));
    }
}
