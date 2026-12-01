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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.GifWriter;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ImageFormatsExample} on images built in memory (REQ-DOC-001, REQ-SPRITE-009).
 */
final class ImageFormatsExampleTest
{
    /**
     * The PNG, GIF and BMP images load through the one cache, the GIF with its transparent color, and the BMP decodes
     * to its pixels.
     *
     * @throws IOException If an image cannot be written.
     */
    @Test
    void testRun() throws IOException
    {
        final BufferedImage bmp = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        bmp.setRGB(0, 0, 0xFF336699);
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(bmp, "bmp", encoded);
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(ImageFormatsExample.SPRITE))
        {
            output.write(PngWriter.rgba(1, 1, new int[]
            {
                0xFFFFFFFF
            }).write());
        }
        try (OutputStream output = memory.openWrite(ImageFormatsExample.ICON))
        {
            output.write(new GifWriter(2, 1).setGlobalTable(0xFFCC00, 0x000000)
                                            .setTransparent(0)
                                            .setIndexes(0, 1)
                                            .write());
        }
        try (OutputStream output = memory.openWrite(ImageFormatsExample.BACKGROUND))
        {
            output.write(encoded.toByteArray());
        }

        final ImageFormatsExample.Result result = ImageFormatsExample.run(new Resources(memory),
                                                                          new RecordingBackend());

        assertEquals(3, result.width());
        assertEquals(2, result.height());
        assertEquals(0xFF336699, result.topLeft());
        assertEquals(0x00000000, result.iconTopLeft());
        assertEquals(3, result.cached());
    }
}
