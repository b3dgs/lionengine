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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.content.res.AssetManager;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecoder;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.graphics.android.BitmapFactoryDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;

/**
 * Runs the image decoder of {@code graphics-android} on Android API 26 (ADR-0054, ADR-0116): the cases of the JVM
 * contract {@code ImageDecoderContract} of the {@code graphics} test JAR, replicated in JUnit 4 on a BMP image (a new
 * buffer per call, the stream left open, read failures as {@link IOException}, invalid content as
 * {@link ImageDecodingException}, the pixel limit, two threads at once), then each format with its expected pixels:
 * JPEG and lossy WebP within a few units per channel, lossless WebP with alpha, BMP and the first frame of an animated
 * GIF exactly; the size limits read from the header before any pixel exists; the registration on the image cache, where
 * GIF stays on the built-in decoder. The
 * images are packaged in the assets of the test application ({@code src/androidTest/assets/images}, written by
 * {@code generate-test-assets.py} with the same colors).
 */
@RunWith(AndroidJUnit4.class)
public final class BitmapFactoryDecoderTest
{
    /** Folder of the images in the test assets. */
    private static final String FOLDER = "images";
    /** Red of the images. */
    private static final int RED = 0xFFE03020;
    /** Blue of the images. */
    private static final int BLUE = 0xFF2040E0;
    /** Green of the images. */
    private static final int GREEN = 0xFF30C840;
    /** White. */
    private static final int WHITE = 0xFFFFFFFF;
    /** Black. */
    private static final int BLACK = 0xFF000000;
    /** Yellow of the images. */
    private static final int YELLOW = 0xFFF0DC28;
    /** Pure red at half opacity, straight alpha. */
    private static final int HALF_RED = 0x80FF0000;
    /** Transparent pixel. */
    private static final int CLEAR = 0x00000000;
    /** Largest difference per channel of a lossy format. */
    private static final int TOLERANCE = 8;
    /** Width of the blocks images. */
    private static final int BLOCKS_WIDTH = 32;
    /** Height of the blocks images. */
    private static final int BLOCKS_HEIGHT = 16;
    /** Center of the left block of the blocks images. */
    private static final int LEFT = 8;
    /** Center of the right block of the blocks images. */
    private static final int RIGHT = 24;
    /** Number of threads of the concurrency test. */
    private static final int THREADS = 2;
    /** Number of decodings per thread in the concurrency test. */
    private static final int DECODINGS = 50;
    /** Time limit of the concurrency test, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;

    /**
     * Returns the asset manager of the test application, which holds the test images.
     *
     * @return The asset manager.
     */
    private static AssetManager assets()
    {
        return InstrumentationRegistry.getInstrumentation().getContext().getAssets();
    }

    /**
     * Reads a test image.
     *
     * @param name The file name in the image folder.
     * @return The bytes of the file.
     * @throws IOException If reading fails.
     */
    private static byte[] image(String name) throws IOException
    {
        try (InputStream input = assets().open(FOLDER + "/" + name))
        {
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            final byte[] buffer = new byte[1024];
            int read = input.read(buffer);
            while (read >= 0)
            {
                output.write(buffer, 0, read);
                read = input.read(buffer);
            }
            return output.toByteArray();
        }
    }

    /**
     * Decodes a test image with a new decoder of the default limit.
     *
     * @param name The file name in the image folder.
     * @return The pixels.
     * @throws IOException If reading fails.
     */
    private static PixelBuffer decode(String name) throws IOException
    {
        return new BitmapFactoryDecoder().decode(new ByteArrayInputStream(image(name)));
    }

    /**
     * Returns the pixels of the BMP image, exact.
     *
     * @return The expected pixels, 3 by 2.
     */
    private static PixelBuffer expectedBmp()
    {
        final PixelBuffer pixels = new PixelBuffer(3, 2);
        pixels.setPixels(new int[]
        {
            RED, GREEN, BLUE, WHITE, BLACK, YELLOW
        });
        return pixels;
    }

    /**
     * Checks that a buffer holds exactly the expected pixels.
     *
     * @param expected The expected pixels.
     * @param pixels The buffer.
     */
    private static void assertPixels(PixelBuffer expected, PixelBuffer pixels)
    {
        assertEquals(expected.getWidth(), pixels.getWidth());
        assertEquals(expected.getHeight(), pixels.getHeight());
        assertArrayEquals(expected.copyPixels(), pixels.copyPixels());
    }

    /**
     * Checks that a pixel is within the tolerance of the expected color on every channel.
     *
     * @param expected The expected pixel, packed {@code 0xAARRGGBB}.
     * @param actual The actual pixel.
     */
    private static void assertClose(int expected, int actual)
    {
        for (int shift = 0; shift < Integer.SIZE; shift += Byte.SIZE)
        {
            final int difference = Math.abs((expected >>> shift & 0xFF) - (actual >>> shift & 0xFF));
            assertTrue(Integer.toHexString(actual) + " instead of " + Integer.toHexString(expected),
                       difference <= TOLERANCE);
        }
    }

    /**
     * Checks an image of two flat blocks, red then blue, decoded from a lossy format.
     *
     * @param pixels The decoded pixels.
     */
    private static void assertBlocks(PixelBuffer pixels)
    {
        assertEquals(BLOCKS_WIDTH, pixels.getWidth());
        assertEquals(BLOCKS_HEIGHT, pixels.getHeight());
        assertClose(RED, pixels.getPixel(LEFT, LEFT));
        assertClose(BLUE, pixels.getPixel(RIGHT, LEFT));
        for (final int pixel : pixels.copyPixels())
        {
            assertEquals(0xFF, pixel >>> 24);
        }
    }

    /**
     * The contract image decodes to the expected pixels.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testDecode() throws IOException
    {
        assertPixels(expectedBmp(), decode("colors.bmp"));
    }

    /**
     * A decoder decodes an image of exactly its pixel limit, and refuses it with one pixel less (ADR-0054).
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testPixelLimit() throws IOException
    {
        final byte[] image = image("colors.bmp");
        final ImageDecoder below = new BitmapFactoryDecoder(5);
        final InputStream input = new ByteArrayInputStream(image);

        assertPixels(expectedBmp(), new BitmapFactoryDecoder(6).decode(new ByteArrayInputStream(image)));
        assertThrows(ImageDecodingException.class, () -> below.decode(input));
    }

    /**
     * Each call returns a new buffer, owned by the caller: changing it changes nothing in the next decoding.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testNewBuffer() throws IOException
    {
        final ImageDecoder decoder = new BitmapFactoryDecoder();
        final byte[] image = image("colors.bmp");
        final PixelBuffer first = decoder.decode(new ByteArrayInputStream(image));
        first.setPixel(0, 0, ~first.getPixel(0, 0));
        final PixelBuffer second = decoder.decode(new ByteArrayInputStream(image));

        assertNotSame(first, second);
        assertPixels(expectedBmp(), second);
    }

    /**
     * The decoder reads the stream but does not close it: the caller does.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testStreamLeftOpen() throws IOException
    {
        final CloseSpy input = new CloseSpy(image("colors.bmp"));
        new BitmapFactoryDecoder().decode(input);

        assertFalse(input.closed);
    }

    /**
     * A failure of the stream, at the start or after the header, is an {@link IOException}, not a decoding error.
     *
     * @throws IOException If reading the test image fails.
     */
    @Test
    public void testReadFailure() throws IOException
    {
        final ImageDecoder decoder = new BitmapFactoryDecoder();
        final InputStream start = new FailingStream(new byte[0]);
        final byte[] header = new byte[20];
        System.arraycopy(image("blocks.jpg"), 0, header, 0, header.length);
        final InputStream later = new FailingStream(header);

        assertThrows(IOException.class, () -> decoder.decode(start));
        assertThrows(IOException.class, () -> decoder.decode(later));
    }

    /**
     * An empty stream and content that is not an image are decoding errors.
     */
    @Test
    public void testNotAnImage()
    {
        final ImageDecoder decoder = new BitmapFactoryDecoder();
        final InputStream empty = new ByteArrayInputStream(new byte[0]);
        final InputStream text = new ByteArrayInputStream("Not an image, only text.".getBytes(StandardCharsets.UTF_8));

        assertThrows(ImageDecodingException.class, () -> decoder.decode(empty));
        assertThrows(ImageDecodingException.class, () -> decoder.decode(text));
    }

    /**
     * A {@code null} stream and a pixel limit that is not positive are rejected.
     */
    @Test
    public void testInvalidArguments()
    {
        final ImageDecoder decoder = new BitmapFactoryDecoder();

        assertThrows(IllegalArgumentException.class, () -> decoder.decode(null));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFactoryDecoder(0));
        assertThrows(IllegalArgumentException.class, () -> new BitmapFactoryDecoder(-1));
    }

    /**
     * One decoder decodes on two threads at once, as loading workers do (ADR-0019).
     *
     * @throws IOException If reading the test image fails.
     * @throws InterruptedException If interrupted.
     * @throws ExecutionException If a decoding fails.
     * @throws TimeoutException If the decodings take too long.
     */
    @Test
    public void testConcurrent() throws IOException, InterruptedException, ExecutionException, TimeoutException
    {
        final ImageDecoder decoder = new BitmapFactoryDecoder();
        final byte[] image = image("colors.bmp");
        final Callable<List<PixelBuffer>> task = () ->
        {
            final List<PixelBuffer> results = new ArrayList<>();
            for (int i = 0; i < DECODINGS; i++)
            {
                results.add(decoder.decode(new ByteArrayInputStream(image)));
            }
            return results;
        };
        final ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try
        {
            final List<Future<List<PixelBuffer>>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++)
            {
                futures.add(executor.submit(task));
            }
            for (final Future<List<PixelBuffer>> future : futures)
            {
                for (final PixelBuffer pixels : future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS))
                {
                    assertPixels(expectedBmp(), pixels);
                }
            }
        }
        finally
        {
            executor.shutdownNow();
        }
    }

    /**
     * JPEG decodes to its blocks within a few units per channel, opaque.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testJpeg() throws IOException
    {
        assertBlocks(decode("blocks.jpg"));
    }

    /**
     * Lossy WebP decodes to its blocks within a few units per channel, opaque.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testWebpLossy() throws IOException
    {
        assertBlocks(decode("blocks.webp"));
    }

    /**
     * A PNG file written by {@code PngEncoder}, opaque (RGB color type) then translucent (RGBA), decodes to exactly the
     * pixels written, with straight alpha (REQ-FE-004).
     *
     * @throws IOException If writing or reading fails.
     */
    @Test
    public void testPngEncoder() throws IOException
    {
        final PixelBuffer opaque = new PixelBuffer(3, 2);
        opaque.setPixels(new int[]
        {
            RED, GREEN, BLUE, WHITE, BLACK, YELLOW
        });
        final PixelBuffer translucent = new PixelBuffer(4, 2);
        translucent.setPixels(new int[]
        {
            RED, GREEN, HALF_RED, CLEAR, BLUE, WHITE, BLACK, YELLOW
        });

        assertPixels(opaque, new BitmapFactoryDecoder().decode(new ByteArrayInputStream(encodePng(opaque))));
        assertPixels(translucent, new BitmapFactoryDecoder().decode(new ByteArrayInputStream(encodePng(translucent))));
    }

    /**
     * Encodes pixels as a PNG file.
     *
     * @param pixels The pixels.
     * @return The bytes of the file.
     * @throws IOException If writing fails.
     */
    private static byte[] encodePng(PixelBuffer pixels) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        PngEncoder.encode(pixels, output);
        return output.toByteArray();
    }

    /**
     * Lossless WebP decodes exactly, with straight alpha: opaque, translucent and transparent pixels.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testWebpLossless() throws IOException
    {
        final PixelBuffer expected = new PixelBuffer(4, 2);
        expected.setPixels(new int[]
        {
            RED, GREEN, HALF_RED, CLEAR, BLUE, WHITE, BLACK, YELLOW
        });

        assertPixels(expected, decode("alpha.webp"));
    }

    /**
     * A 24-bit BMP with padded rows decodes exactly, opaque.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testBmp() throws IOException
    {
        assertPixels(expectedBmp(), decode("colors.bmp"));
    }

    /**
     * An animated GIF gives its first frame, its transparent color as a transparent pixel.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testGifFirstFrame() throws IOException
    {
        final PixelBuffer expected = new PixelBuffer(4, 2);
        expected.setPixels(new int[]
        {
            RED, GREEN, BLUE, CLEAR, WHITE, BLACK, YELLOW, CLEAR
        });

        assertPixels(expected, decode("animated.gif"));
    }

    /**
     * Images whose header declares a size above the limits are refused before their pixels exist (ADR-0054): a JPEG
     * of 60,000 by 60,000 pixels, whose pixels would not fit in the memory of the device, and a BMP of 1,000,001 by 1
     * pixels, above the dimension limit, whatever the pixel limit.
     */
    @Test
    public void testLimitsFromHeader()
    {
        final ImageDecoder decoder = new BitmapFactoryDecoder();
        final ImageDecoder largest = new BitmapFactoryDecoder(Integer.MAX_VALUE);

        for (final String name : new String[]
        {
            "huge.jpg", "wide.bmp"
        })
        {
            assertThrows(name, ImageDecodingException.class, () -> decoder.decode(new ByteArrayInputStream(image(name))));
            assertThrows(name, ImageDecodingException.class, () -> largest.decode(new ByteArrayInputStream(image(name))));
        }
    }

    /**
     * The decoder registered per extension on the image cache loads the platform formats through the asset provider,
     * while PNG and GIF stay on the built-in decoders (ADR-0120): the GIF keeps its transparency on every API level.
     */
    @Test
    public void testImageCache()
    {
        final Textures textures = new Textures();
        final ImageCache cache = new ImageCache(new Resources(new AssetProvider(assets(), FOLDER)), textures);
        final BitmapFactoryDecoder decoder = new BitmapFactoryDecoder();
        for (final String extension : new String[]
        {
            "jpg", "bmp", "webp"
        })
        {
            cache.setDecoder(extension, decoder);
        }

        final Image jpeg = cache.load(new ResourceKey("blocks.jpg"));
        final Image webp = cache.load(new ResourceKey("alpha.webp"));
        final Image gif = cache.load(new ResourceKey("animated.gif"));
        final Image bmp = cache.load(new ResourceKey("colors.bmp"));

        assertEquals(BLOCKS_WIDTH, jpeg.getWidth());
        assertClose(BLUE, jpeg.getPixel(RIGHT, LEFT));
        assertEquals(HALF_RED, webp.getPixel(2, 0));
        assertEquals(CLEAR, gif.getPixel(3, 1));
        assertEquals(YELLOW, bmp.getPixel(2, 1));
        assertEquals(4, cache.size());
        assertEquals(4, textures.alive.size());

        for (final Image image : new Image[]
        {
            jpeg, webp, gif, bmp
        })
        {
            image.release();
        }
        assertEquals(0, cache.size());
        assertTrue(textures.alive.isEmpty());
    }

    /**
     * Stream that records whether it was closed.
     */
    private static final class CloseSpy extends ByteArrayInputStream
    {
        /** {@code true} once closed. */
        private boolean closed;

        /**
         * Creates the stream.
         *
         * @param bytes The content.
         */
        CloseSpy(byte[] bytes)
        {
            super(bytes);
        }

        @Override
        public void close() throws IOException
        {
            closed = true;
            super.close();
        }
    }

    /**
     * Stream that gives its bytes, then fails.
     */
    private static final class FailingStream extends InputStream
    {
        /** Bytes given before the failure. */
        private final byte[] bytes;
        /** Next byte to give. */
        private int next;

        /**
         * Creates the stream.
         *
         * @param bytes The bytes given before the failure.
         */
        FailingStream(byte[] bytes)
        {
            super();

            this.bytes = bytes;
        }

        @Override
        public int read() throws IOException
        {
            if (next < bytes.length)
            {
                return bytes[next++] & 0xFF;
            }
            throw new IOException("Read failure");
        }
    }

    /**
     * Texture store that only counts the textures alive.
     */
    private static final class Textures implements TextureStore
    {
        /** Textures created and not released. */
        private final Set<Integer> alive = new HashSet<>();
        /** Next texture handle. */
        private int next = 1;

        /**
         * Creates the store.
         */
        Textures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            final int texture = next++;
            alive.add(Integer.valueOf(texture));
            return texture;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to upload.
        }

        @Override
        public void release(int texture)
        {
            alive.remove(Integer.valueOf(texture));
        }
    }
}
