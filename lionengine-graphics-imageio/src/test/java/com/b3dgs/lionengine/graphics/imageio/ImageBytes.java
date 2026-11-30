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
package com.b3dgs.lionengine.graphics.imageio;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

/**
 * Encodes test images with ImageIO, in memory.
 */
final class ImageBytes
{
    /**
     * Creates an image from packed pixels.
     *
     * @param type The {@link BufferedImage} type.
     * @param width The width.
     * @param height The height.
     * @param argb The pixels, row by row, straight-alpha {@code 0xAARRGGBB}.
     * @return The image.
     */
    static BufferedImage image(int type, int width, int height, int[] argb)
    {
        final BufferedImage image = new BufferedImage(width, height, type);
        image.setRGB(0, 0, width, height, argb, 0, width);
        return image;
    }

    /**
     * Encodes an image.
     *
     * @param image The image.
     * @param format The ImageIO format name.
     * @return The bytes of the encoded image.
     * @throws IOException If no writer exists for the format.
     */
    static byte[] encode(BufferedImage image, String format) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(image, format, output))
        {
            throw new IOException("No writer for " + format);
        }
        return output.toByteArray();
    }

    /**
     * Private constructor.
     */
    private ImageBytes()
    {
        throw new UnsupportedOperationException();
    }
}
