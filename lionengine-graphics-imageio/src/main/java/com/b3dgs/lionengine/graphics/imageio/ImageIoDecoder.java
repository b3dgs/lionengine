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
import java.io.InputStream;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.b3dgs.lionengine.graphics.ImageDecoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Optional desktop image decoder on {@code javax.imageio}, for the formats that the built-in {@link PngDecoder} does
 * not read (ADR-0026, ADR-0033, ADR-0105, REQ-SPRITE-009).
 *
 * <p>
 * The decoder reads every format for which the running JDK has an ImageIO reader: JPEG, GIF, BMP, WBMP, TIFF and PNG
 * on a standard JDK, plus the formats of any reader plug-in on the class path. The format is recognized from the
 * content of the stream, not from a file name. The application registers the decoder explicitly, for each extension
 * that it wants to load through it, for example {@code imageCache.setDecoder("jpg", new ImageIoDecoder())}; nothing is
 * registered or discovered by the engine (ADR-0020). PNG and GIF stay on {@link PngDecoder} and
 * {@link com.b3dgs.lionengine.graphics.GifDecoder}, registered by default (ADR-0120), which give the same pixels on
 * every platform; ImageIO may differ from them in color handling.
 * </p>
 *
 * <p>
 * Pixels: straight-alpha packed {@code 0xAARRGGBB} in the sRGB color space, as {@link PixelBuffer} defines them. An
 * image without transparency decodes with alpha {@code 255}. A lossy format such as JPEG gives the pixels of the
 * JDK reader, which are not bit-identical across JDK versions. For an image with several frames or pages (animated
 * GIF, multi-page TIFF), only the first one is decoded.
 * </p>
 *
 * <p>
 * Errors: a stream that no reader recognizes, or that a reader rejects (truncated, corrupted, unsupported variant), is
 * an {@link ImageDecodingException}; a failure of the stream itself is the {@link IOException} that the stream threw.
 * Size limits (ADR-0054): the size is read from the header of the image, and an image whose width or height is above
 * {@link PngDecoder#MAX_DIMENSION}, or whose pixel count is above the limit of the decoder
 * ({@link PngDecoder#DEFAULT_MAX_PIXELS} by default), is refused before any pixel is allocated. A decoded image
 * temporarily exists twice in memory, in the ImageIO image and in the {@link PixelBuffer}.
 * </p>
 *
 * <p>
 * The decoder reads the stream and does not close it; it may read beyond the end of the image, so the position of the
 * stream afterwards is not defined. It uses no temporary file and no global ImageIO setting, and keeps no state: one
 * instance may decode on several threads at once (ADR-0019). Desktop only: not part of the Android build, where the
 * Android decoder module takes its place (ADR-0033).
 * </p>
 *
 * @since 11.0.0
 */
public final class ImageIoDecoder implements ImageDecoder
{
    /** Error message of a {@code null} stream. */
    private static final String ERROR_INPUT = "Input must not be null";
    /** Error message of an invalid pixel limit. */
    private static final String ERROR_LIMIT = "Pixel limit not positive: ";
    /** Error message of a format that no reader recognizes. */
    private static final String ERROR_FORMAT = "Image format not recognized";
    /** Error message of an image that a reader rejects. */
    private static final String ERROR_INVALID = "Image invalid or unsupported";
    /** Error message of an image above the size limits. */
    private static final String ERROR_SIZE = "Image too large, width and height: ";
    /** Separator of the width and the height in a message. */
    private static final String TIMES = " x ";

    /** Largest pixel count of a decoded image. */
    private final int maxPixels;

    /**
     * Creates the decoder with the default pixel limit, {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    public ImageIoDecoder()
    {
        this(PngDecoder.DEFAULT_MAX_PIXELS);
    }

    /**
     * Creates the decoder with a pixel limit (ADR-0054).
     *
     * @param maxPixels The largest pixel count (width times height) of a decoded image (positive); a game that loads
     *            untrusted images, or that targets devices with little memory, sets it below
     *            {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     * @throws IllegalArgumentException If {@code maxPixels} is not positive.
     */
    public ImageIoDecoder(int maxPixels)
    {
        if (maxPixels <= 0)
        {
            throw new IllegalArgumentException(ERROR_LIMIT + maxPixels);
        }
        super();

        this.maxPixels = maxPixels;
    }

    @Override
    public PixelBuffer decode(InputStream input) throws IOException
    {
        if (input == null)
        {
            throw new IllegalArgumentException(ERROR_INPUT);
        }
        final FailureSpy source = new FailureSpy(input);
        try (ImageInputStream stream = new MemoryCacheImageInputStream(source))
        {
            return read(stream);
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final IOException | RuntimeException exception)
        {
            // ImageIO hides the failures of the stream behind its own exceptions: the original one comes first.
            if (source.failure != null)
            {
                throw source.failure;
            }
            if (exception instanceof final ImageDecodingException decoding)
            {
                throw decoding;
            }
            throw new ImageDecodingException(ERROR_INVALID, exception);
        }
    }

    /**
     * Decodes the first image of a stream.
     *
     * @param stream The stream, at its first byte.
     * @return The pixels.
     * @throws IOException If a reader fails.
     * @throws ImageDecodingException If no reader recognizes the format, or the image is above the size limits.
     */
    private PixelBuffer read(ImageInputStream stream) throws IOException
    {
        final Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
        if (!readers.hasNext())
        {
            throw new ImageDecodingException(ERROR_FORMAT);
        }
        final ImageReader reader = readers.next();
        try
        {
            reader.setInput(stream, true, true);
            checkSize(reader.getWidth(0), reader.getHeight(0));
            return toPixels(reader.read(0));
        }
        finally
        {
            reader.dispose();
        }
    }

    /**
     * Checks the size of an image against the limits, before its pixels exist.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @throws ImageDecodingException If the width or the height is above {@link PngDecoder#MAX_DIMENSION}, or the
     *             pixel count is above the limit of the decoder.
     */
    private void checkSize(int width, int height)
    {
        if (width > PngDecoder.MAX_DIMENSION || height > PngDecoder.MAX_DIMENSION
            || (long) width * height > maxPixels)
        {
            throw new ImageDecodingException(ERROR_SIZE + width + TIMES + height);
        }
    }

    /**
     * Copies an ImageIO image into a new pixel buffer.
     *
     * @param image The image.
     * @return The pixels, as straight-alpha {@code 0xAARRGGBB} in sRGB.
     */
    private static PixelBuffer toPixels(BufferedImage image)
    {
        final int width = image.getWidth();
        final int height = image.getHeight();
        final PixelBuffer pixels = new PixelBuffer(width, height);
        pixels.setPixels(image.getRGB(0, 0, width, height, null, 0, width));
        return pixels;
    }

    /**
     * Stream that remembers the {@link IOException} of the source: ImageIO swallows them while it looks for a reader.
     */
    private static final class FailureSpy extends InputStream
    {
        /** Source, not closed by this stream. */
        private final InputStream source;
        /** First failure of the source, {@code null} if none. */
        private IOException failure;

        /**
         * Creates the stream.
         *
         * @param source The source.
         */
        FailureSpy(InputStream source)
        {
            super();

            this.source = source;
        }

        @Override
        public int read() throws IOException
        {
            final byte[] single = new byte[1];
            return read(single, 0, 1) < 0 ? -1 : single[0] & 0xFF;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException
        {
            try
            {
                return source.read(buffer, offset, length);
            }
            catch (final IOException exception)
            {
                failure = failure == null ? exception : failure;
                throw exception;
            }
        }
    }
}
