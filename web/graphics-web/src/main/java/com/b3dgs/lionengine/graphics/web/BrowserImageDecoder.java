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
package com.b3dgs.lionengine.graphics.web;

import java.io.IOException;
import java.io.InputStream;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.typedarrays.Int8Array;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.ImageDecoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;

/**
 * Optional image decoder of the browser, for the formats that the built-in {@link PngDecoder} does not read: JPEG,
 * WebP, AVIF where the browser has it, and BMP (REQ-SPRITE-009, REQ-PLATFORM-009, ADR-0033, ADR-0054, ADR-0545).
 *
 * <p>
 * The format is recognized from the content of the stream, not from a file name. The game registers the decoder for
 * each extension it wants to load through it, for example
 * {@code imageCache.setDecoder("jpg", new BrowserImageDecoder())}. PNG and GIF stay on the built-in decoders, which
 * give the same pixels on every platform.
 * </p>
 *
 * <p>
 * Pixels: straight-alpha packed {@code 0xAARRGGBB} in the sRGB color space, as stored, an orientation tag of the file
 * being ignored. The browser multiplies the colors by the alpha: a translucent pixel comes back rounded, an opaque one
 * exact. A lossy format is not bit-identical to the other platforms, nor from one browser to another. The stream is
 * read to its end into memory, and is not closed. The calling Java thread waits for the browser, which decodes beside
 * the page. No state: one instance may decode on several threads at once (ADR-0019).
 * </p>
 *
 * @since 11.0.0
 */
public final class BrowserImageDecoder implements ImageDecoder
{
    /**
     * Image decoded by the browser.
     */
    private interface Bitmap extends JSObject
    {
        /**
         * Returns the width.
         *
         * @return The width in pixels.
         */
        @JSProperty
        int getWidth();

        /**
         * Returns the height.
         *
         * @return The height in pixels.
         */
        @JSProperty
        int getHeight();

        /**
         * Frees the image.
         */
        void close();
    }

    /** Error message of an image that the browser rejects. */
    private static final String ERROR_INVALID = "Image format not recognized, or image invalid";
    /** Error message of an image above the size limits. */
    private static final String ERROR_SIZE = "Image too large, width and height: ";

    /**
     * Decodes a file.
     *
     * @param data The content.
     * @return The image, later, {@code null} if the browser rejects it.
     */
    @JSBody(params = "data", script = """
        return createImageBitmap(new Blob([data]), {imageOrientation: 'none', premultiplyAlpha: 'none'})
            .catch(function() { return null; });
        """)
    private static native JSPromise<Bitmap> decode(Int8Array data);

    /**
     * Returns the pixels of an image.
     *
     * @param image The image.
     * @return The pixels, straight-alpha {@code 0xAARRGGBB}, by row from the top.
     */
    @JSBody(params = "image", script = """
        var canvas = document.createElement('canvas');
        canvas.width = image.width;
        canvas.height = image.height;
        var context = canvas.getContext('2d', {willReadFrequently: true});
        context.drawImage(image, 0, 0);
        var bytes = context.getImageData(0, 0, image.width, image.height).data;
        var pixels = new Int32Array(bytes.length / 4);
        for (var i = 0, j = 0; i < pixels.length; i++, j += 4) {
            pixels[i] = bytes[j + 3] << 24 | bytes[j] << 16 | bytes[j + 1] << 8 | bytes[j + 2];
        }
        return pixels;
        """)
    private static native Int32Array read(Bitmap image);

    /** Largest pixel count of a decoded image. */
    private final int maxPixels;

    /**
     * Creates the decoder with the default pixel limit, {@link PngDecoder#DEFAULT_MAX_PIXELS}.
     */
    public BrowserImageDecoder()
    {
        this(PngDecoder.DEFAULT_MAX_PIXELS);
    }

    /**
     * Creates the decoder with a pixel limit (ADR-0054).
     *
     * @param maxPixels The largest pixel count (width times height) of a decoded image (positive).
     * @throws IllegalArgumentException If {@code maxPixels} is not positive.
     */
    public BrowserImageDecoder(int maxPixels)
    {
        super();
        Checks.positive(maxPixels, "Pixel limit");
        this.maxPixels = maxPixels;
    }

    @Override
    public PixelBuffer decode(InputStream input) throws IOException
    {
        Checks.notNull(input, "Input");
        final Bitmap image = decode(Int8Array.copyFromJavaArray(input.readAllBytes())).await();
        if (image == null)
        {
            throw new ImageDecodingException(ERROR_INVALID);
        }
        try
        {
            final int width = image.getWidth();
            final int height = image.getHeight();
            if (width > PngDecoder.MAX_DIMENSION || height > PngDecoder.MAX_DIMENSION
                || (long) width * height > maxPixels)
            {
                throw new ImageDecodingException(ERROR_SIZE + width + " x " + height);
            }
            final PixelBuffer pixels = new PixelBuffer(width, height);
            pixels.setPixels(read(image).copyToJavaArray());
            return pixels;
        }
        finally
        {
            image.close();
        }
    }
}
