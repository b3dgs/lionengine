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
import java.io.IOException;
import java.io.UncheckedIOException;

import com.b3dgs.lionengine.graphics.ImageDecoder;
import com.b3dgs.lionengine.graphics.ImageDecoderContract;
import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Binds {@link ImageDecoderContract} on {@link ImageIoDecoder}, with a PNG image that keeps transparency exactly
 * (ADR-0045, REQ-SPRITE-009).
 */
final class ImageIoDecoderContractTest extends ImageDecoderContract
{
    /** Pixels of the image: opaque red, half transparent green, transparent blue, opaque white; then the reverse. */
    private static final int[] PIXELS =
    {
        0xFFFF0000, 0x8000FF00, 0x000000FF, 0xFFFFFFFF, 0xFFFFFFFF, 0x000000FF, 0x8000FF00, 0xFFFF0000
    };
    /** Width of the image. */
    private static final int WIDTH = 4;
    /** Height of the image. */
    private static final int HEIGHT = 2;

    @Override
    protected ImageDecoder createDecoder()
    {
        return new ImageIoDecoder();
    }

    @Override
    protected ImageDecoder createDecoder(int maxPixels)
    {
        return new ImageIoDecoder(maxPixels);
    }

    @Override
    protected byte[] getImage()
    {
        try
        {
            return ImageBytes.encode(ImageBytes.image(BufferedImage.TYPE_INT_ARGB, WIDTH, HEIGHT, PIXELS), "png");
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    protected PixelBuffer getExpected()
    {
        final PixelBuffer expected = new PixelBuffer(WIDTH, HEIGHT);
        expected.setPixels(PIXELS);
        return expected;
    }
}
