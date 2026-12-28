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
package com.b3dgs.lionengine.graphics.ios;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import org.robovm.apple.coregraphics.CGBitmapContext;
import org.robovm.apple.coregraphics.CGColorSpace;
import org.robovm.apple.coregraphics.CGImage;
import org.robovm.apple.coregraphics.CGImageAlphaInfo;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSData;
import org.robovm.apple.uikit.UIImage;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.ImageDecoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Optional iOS image decoder on Core Graphics, for the formats that the built-in {@link PngDecoder} does not read:
 * JPEG, HEIF, BMP, TIFF and WebP (REQ-SPRITE-009, REQ-PLATFORM-008, ADR-0033, ADR-0054, ADR-0543).
 *
 * <p>
 * The format is recognized from the content of the stream, not from a file name. The game registers the decoder for each
 * extension it wants to load through it, for example {@code imageCache.setDecoder("jpg", new CoreGraphicsDecoder())}.
 * PNG and GIF stay on the built-in decoders, which give the same pixels on every platform.
 * </p>
 *
 * <p>
 * Pixels: straight-alpha packed {@code 0xAARRGGBB} in the sRGB color space, as stored, an orientation tag of the file
 * being ignored. Core Graphics multiplies the colors by the alpha: a translucent pixel comes back rounded, an opaque
 * one exact. A lossy format is not bit-identical to the other platforms. The stream is read to its end into memory, and
 * is not closed. No state: one instance may decode on several threads at once (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class CoreGraphicsDecoder implements ImageDecoder
{
    /** Size of a read from the stream, in bytes. */
    private static final int CHUNK = 8192;
    /** Bytes per pixel. */
    private static final int PIXEL_BYTES = 4;
    /** Bits per component. */
    private static final int BITS = 8;
    /** Error message of an image that the platform rejects. */
    private static final String ERROR_INVALID = "Image format not recognized, or image invalid";
    /** Error message of an image above the size limits. */
    private static final String ERROR_SIZE = "Image too large, width and height: ";

    /**
     * Reads a stream to its end.
     *
     * @param input The stream, not closed.
     * @return The bytes read.
     * @throws IOException If reading fails.
     */
    private static byte[] readAll(InputStream input) throws IOException
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream(CHUNK);
        final byte[] chunk = new byte[CHUNK];
        int read = input.read(chunk, 0, CHUNK);
        while (read >= 0)
        {
            bytes.write(chunk, 0, read);
            read = input.read(chunk, 0, CHUNK);
        }
        return bytes.toByteArray();
    }

    /**
     * Draws an image into an array of bytes: red, green, blue and alpha, the colors multiplied by the alpha.
     *
     * @param image The image.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return The bytes, by row from the top.
     * @throws ImageDecodingException If the platform does not draw it.
     */
    private static byte[] draw(CGImage image, int width, int height)
    {
        final byte[] bytes = new byte[width * height * PIXEL_BYTES];
        try (CGColorSpace space = CGColorSpace.create(CGColorSpace.SRGB());
             CGBitmapContext context = CGBitmapContext.create(bytes,
                                                              width,
                                                              height,
                                                              BITS,
                                                              (long) width * PIXEL_BYTES,
                                                              space,
                                                              CGImageAlphaInfo.PremultipliedLast))
        {
            context.drawImage(new CGRect(0.0, 0.0, width, height), image);
        }
        return bytes;
    }

    /**
     * Opens an image.
     *
     * @param data The bytes of the file.
     * @return The image.
     * @throws ImageDecodingException If the system does not read it.
     */
    private static UIImage open(NSData data) throws ImageDecodingException
    {
        try
        {
            return new UIImage(data);
        }
        // How RoboVM tells that the initialization of an object returned none.
        catch (final RuntimeException exception)
        {
            data.dispose();
            throw new ImageDecodingException(ERROR_INVALID, exception);
        }
    }

    /** Largest pixel count of a decoded image. */
    private final int maxPixels;

    /**
     * Creates the decoder with the default pixel limit, {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    public CoreGraphicsDecoder()
    {
        this(PngDecoder.DEFAULT_MAX_PIXELS);
    }

    /**
     * Creates the decoder with a pixel limit (ADR-0054).
     *
     * @param maxPixels The largest pixel count (width times height) of a decoded image (positive).
     * @throws IllegalArgumentException If {@code maxPixels} is not positive.
     */
    public CoreGraphicsDecoder(int maxPixels)
    {
        super();
        if (maxPixels <= 0)
        {
            throw new IllegalArgumentException("Pixel limit not positive: " + maxPixels);
        }
        this.maxPixels = maxPixels;
    }

    @Override
    public PixelBuffer decode(InputStream input) throws IOException
    {
        Checks.notNull(input, "Input");
        final NSData data = new NSData(readAll(input));
        final UIImage image = open(data);
        try
        {
            final CGImage decoded = image.getCGImage();
            if (decoded == null)
            {
                throw new ImageDecodingException(ERROR_INVALID);
            }
            final long width = decoded.getWidth();
            final long height = decoded.getHeight();
            if (width > PngDecoder.MAX_DIMENSION || height > PngDecoder.MAX_DIMENSION || width * height > maxPixels)
            {
                throw new ImageDecodingException(ERROR_SIZE + width + " x " + height);
            }
            return Premultiplied.toPixels(draw(decoded, (int) width, (int) height), (int) width, (int) height);
        }
        finally
        {
            image.dispose();
            data.dispose();
        }
    }
}
