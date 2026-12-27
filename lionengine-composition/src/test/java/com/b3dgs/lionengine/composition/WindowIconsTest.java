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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests {@link WindowIcons}: the pixels of an image, and what a missing, a broken and an unreadable one give
 * (REQ-PLATFORM-003).
 */
final class WindowIconsTest
{
    /** Key of the icon. */
    private static final ResourceKey KEY = new ResourceKey("icon.png");

    /**
     * Creates the test.
     */
    WindowIconsTest()
    {
        super();
    }

    /**
     * The icon has the size and the pixels of the image, its transparency included.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testLoad() throws IOException
    {
        final int[] pixels =
        {
            0xFF102030, 0x80405060, 0x00000000, 0xFFFFFFFF, 0xFF000000, 0x01FF0000
        };
        final PixelBuffer image = new PixelBuffer(3, 2);
        image.setPixels(pixels);
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(KEY))
        {
            new PngEncoder().encode(image, output);
        }

        final WindowIcon icon = WindowIcons.load(new Resources(memory), KEY);

        assertEquals(3, icon.getWidth());
        assertEquals(2, icon.getHeight());
        assertArrayEquals(pixels, icon.getPixels());
    }

    /**
     * A missing image, a file that is no image and missing arguments are refused.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    void testRefused() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        final Resources resources = new Resources(memory);
        final ResourceException missing = assertThrows(ResourceException.class, () -> WindowIcons.load(resources, KEY));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());

        try (OutputStream output = memory.openWrite(KEY))
        {
            output.write(1);
        }
        assertThrows(ImageDecodingException.class, () -> WindowIcons.load(resources, KEY));
        assertThrows(IllegalArgumentException.class, () -> WindowIcons.load(null, KEY));
        assertThrows(IllegalArgumentException.class, () -> WindowIcons.load(resources, null));
    }

    /**
     * A reading that fails on the way is told with its cause.
     */
    @Test
    void testUnreadable()
    {
        final IOException failure = new IOException();
        final Resources resources = new Resources(new BrokenProvider(failure));

        final UncheckedIOException error = assertThrows(UncheckedIOException.class,
                                                        () -> WindowIcons.load(resources, KEY));

        assertSame(failure, error.getCause());
    }

    /**
     * A provider whose streams fail.
     */
    private static final class BrokenProvider implements ResourceProvider
    {
        /** The failure. */
        private final IOException failure;

        /**
         * Creates the provider.
         *
         * @param failure The failure of each read.
         */
        BrokenProvider(IOException failure)
        {
            this.failure = failure;
        }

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
                    throw failure;
                }
            };
        }
    }
}
