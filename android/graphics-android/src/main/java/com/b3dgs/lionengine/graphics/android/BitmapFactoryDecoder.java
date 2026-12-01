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
package com.b3dgs.lionengine.graphics.android;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.b3dgs.lionengine.graphics.ImageDecoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Optional Android image decoder on {@code android.graphics.BitmapFactory}, for the formats that the built-in
 * {@link PngDecoder} does not read (ADR-0026, ADR-0033, ADR-0054, ADR-0116, REQ-SPRITE-009).
 *
 * <p>
 * The decoder reads every format that the platform decodes: JPEG, GIF, BMP and WebP (lossy, lossless and with alpha)
 * from API 21, plus the formats of later Android versions (HEIF from API 28, for example). The format is recognized
 * from the content of the stream, not from a file name. The application registers the decoder explicitly, for each
 * extension that it wants to load through it, for example {@code imageCache.setDecoder("jpg", new
 * BitmapFactoryDecoder())}; nothing is registered or discovered by the engine (ADR-0020). PNG and GIF stay on
 * {@link PngDecoder} and {@link com.b3dgs.lionengine.graphics.GifDecoder}, registered by default (ADR-0120), which
 * give the same pixels on every platform; registering this decoder for {@code gif} gives the platform pixels instead,
 * without transparency on API 21 and 22.
 * </p>
 *
 * <p>
 * Pixels: straight-alpha packed {@code 0xAARRGGBB}, as {@link PixelBuffer} defines them; the bitmap is decoded
 * unpremultiplied in {@code ARGB_8888}, unscaled, and read with {@code Bitmap.getPixels}, in the sRGB color space from
 * API 26 (an embedded color profile is ignored below). A platform decoder that cannot give unpremultiplied pixels (the
 * palette decoder of the GIF images up to API 23) decodes the image premultiplied instead, which {@code getPixels}
 * turns back into the same straight pixels for its fully opaque and fully transparent colors, the only ones of a GIF
 * image. API 21 and 22 ignore the transparency of a GIF image: its transparent color decodes opaque, with its palette
 * color (a defect of their platform decoder). An image without transparency decodes with alpha {@code 255}.
 * A lossy format such as JPEG gives the pixels of the platform decoder, which are not bit-identical across Android
 * versions and devices. For an animated image, only the first frame is decoded: always for GIF; an animated WebP gives
 * its first frame where the platform decodes it, and is a decoding error where it does not (older versions). A
 * truncated image is refused, or decoded with its missing part filled, as the platform decoder of the device does.
 * </p>
 *
 * <p>
 * Errors: content that the platform does not decode (an empty stream, text, an unsupported or corrupted image) is an
 * {@link ImageDecodingException}; a failure of the stream itself is the {@link IOException} that the stream threw.
 * Size limits (ADR-0054): the size is read from the header of the image first ({@code inJustDecodeBounds}), and an
 * image whose width or height is above {@link PngDecoder#MAX_DIMENSION}, or whose pixel count is above the limit of
 * the decoder ({@link PngDecoder#DEFAULT_MAX_PIXELS} by default), is refused before any pixel is allocated.
 * </p>
 *
 * <p>
 * The decoder reads the stream to its end, into memory, before decoding it (the platform decoder hides the failures of
 * a stream), and does not close it. A decoded image temporarily exists twice in memory, in the Android bitmap and in
 * the {@link PixelBuffer}, besides the encoded bytes. It keeps no state: one instance may decode on several threads at
 * once (ADR-0019). Android only: the desktop uses the ImageIO decoder of {@code graphics-imageio} instead.
 * </p>
 *
 * @since 11.0.0
 */
public final class BitmapFactoryDecoder implements ImageDecoder
{
    /** Error message of a {@code null} stream. */
    private static final String ERROR_INPUT = "Input must not be null";
    /** Error message of an invalid pixel limit. */
    private static final String ERROR_LIMIT = "Pixel limit not positive: ";
    /** Error message of a format that the platform does not recognize. */
    private static final String ERROR_FORMAT = "Image format not recognized";
    /** Error message of an image that the platform rejects. */
    private static final String ERROR_INVALID = "Image invalid or unsupported";
    /** Error message of an image above the size limits. */
    private static final String ERROR_SIZE = "Image too large, width and height: ";
    /** Separator of the width and the height in a message. */
    private static final String TIMES = " x ";
    /** Size of a read from the stream, in bytes. */
    private static final int CHUNK = 8192;

    /**
     * Checks a pixel limit.
     *
     * @param maxPixels The pixel limit.
     * @return The pixel limit.
     * @throws IllegalArgumentException If {@code maxPixels} is not positive.
     */
    private static int checkLimit(int maxPixels)
    {
        if (maxPixels <= 0)
        {
            throw new IllegalArgumentException(ERROR_LIMIT + maxPixels);
        }
        return maxPixels;
    }

    /**
     * Reads a stream to its end.
     *
     * @param input The stream, not closed.
     * @return The bytes read.
     * @throws IOException If reading fails.
     */
    private static Bytes readAll(InputStream input) throws IOException
    {
        final Bytes bytes = new Bytes();
        final byte[] chunk = new byte[CHUNK];
        int read = input.read(chunk, 0, CHUNK);
        while (read >= 0)
        {
            bytes.write(chunk, 0, read);
            read = input.read(chunk, 0, CHUNK);
        }
        return bytes;
    }

    /**
     * Copies a bitmap into a new pixel buffer, one row at a time.
     *
     * @param bitmap The bitmap.
     * @return The pixels, as straight-alpha {@code 0xAARRGGBB}.
     */
    private static PixelBuffer toPixels(Bitmap bitmap)
    {
        final int width = bitmap.getWidth();
        final int height = bitmap.getHeight();
        final PixelBuffer pixels = new PixelBuffer(width, height);
        final int[] row = new int[width];
        for (int y = 0; y < height; y++)
        {
            bitmap.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width; x++)
            {
                pixels.setPixel(x, y, row[x]);
            }
        }
        return pixels;
    }

    /**
     * Decodes the pixels of an image whose bounds are known: unpremultiplied, or premultiplied when the platform
     * decoder cannot give unpremultiplied pixels (the palette decoder of the GIF images up to API 23 refuses them).
     *
     * @param bytes The encoded image.
     * @param options The options of the bounds decoding, reused.
     * @return The bitmap, in {@code ARGB_8888} unless the platform decoder chose another configuration.
     * @throws ImageDecodingException If the platform does not decode the image.
     */
    private static Bitmap decodeBitmap(Bytes bytes, BitmapFactory.Options options)
    {
        options.inJustDecodeBounds = false;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        options.inPremultiplied = false;
        options.inScaled = false;
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes.array(), 0, bytes.size(), options);
        if (bitmap == null)
        {
            options.inPremultiplied = true;
            bitmap = BitmapFactory.decodeByteArray(bytes.array(), 0, bytes.size(), options);
        }
        if (bitmap == null)
        {
            throw new ImageDecodingException(ERROR_INVALID);
        }
        return bitmap;
    }

    /** Largest pixel count of a decoded image. */
    private final int maxPixels;

    /**
     * Creates the decoder with the default pixel limit, {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    public BitmapFactoryDecoder()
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
    public BitmapFactoryDecoder(int maxPixels)
    {
        super();

        this.maxPixels = checkLimit(maxPixels);
    }

    @Override
    public PixelBuffer decode(InputStream input) throws IOException
    {
        if (input == null)
        {
            throw new IllegalArgumentException(ERROR_INPUT);
        }
        final Bytes bytes = readAll(input);
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes.array(), 0, bytes.size(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0)
        {
            throw new ImageDecodingException(ERROR_FORMAT);
        }
        checkSize(options.outWidth, options.outHeight);

        final Bitmap bitmap = decodeBitmap(bytes, options);
        try
        {
            return toPixels(bitmap);
        }
        finally
        {
            bitmap.recycle();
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
     * Growing byte array whose content is read without a copy.
     */
    private static final class Bytes extends ByteArrayOutputStream
    {
        /**
         * Creates an empty array.
         */
        Bytes()
        {
            super(CHUNK);
        }

        /**
         * Returns the internal array, valid up to {@link #size()}.
         *
         * @return The internal array.
         */
        byte[] array()
        {
            return buf;
        }
    }
}
