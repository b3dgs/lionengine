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
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.AnimatorState;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ColorMapping;
import com.b3dgs.lionengine.graphics.ColorMatrix;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.GifDecoder;
import com.b3dgs.lionengine.graphics.GlyphLine;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextBox;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.graphics.VerticalAlign;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonDefinition;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ParallaxLayer;
import com.b3dgs.lionengine.text.TextDirection;

/**
 * Runs {@code graphics} on Android API 26 (ADR-0044): the pixel buffer, the PNG decoder with its size limits
 * (ADR-0054), whose {@code java.util.zip.Inflater} and {@code CRC32} are verified by the probes, the GIF decoder
 * (ADR-0120), the image cache over the memory provider, the sheets, the animations, the sprites, the skeleton figures,
 * the color transforms and the template color variants. The PNG images are written here with streams and arrays only,
 * as the JVM fixture {@code PngWriter} writes them, and the GIF image is a file written by Pillow; expected values are
 * the ones of the JVM tests (PixelBufferTest, PngDecoderTest, PngDecoderContractTest, GifDecoderTest, ImageCacheTest,
 * SpriteTest, SkeletonTest, ColorTransformTest, ColorMappingTest, TemplateVariantTest, AnimationTest, AnimatorTest,
 * AnimatedSpriteTest).
 */
@RunWith(AndroidJUnit4.class)
public final class GraphicsTest
{
    /** Color type of grayscale images. */
    private static final int GRAY = 0;
    /** Color type of RGB images. */
    private static final int RGB = 2;
    /** Color type of palette images. */
    private static final int PALETTE = 3;
    /** Color type of RGBA images. */
    private static final int RGBA = 6;
    /** Number of filter types; row {@code y} uses the filter type {@code y % FILTERS}. */
    private static final int FILTERS = 5;
    /** The font file of the tests of the desktop: a square, a glyph made of two parts and a round one. */
    private static final String SQUARE_FONT = "AAEAAAAHAAAAAAAAY21hcAAAAAAAAAB8AAAAOmdseWYAAAAAAAAAtgAAAFBoZWFkAAAA"
                                              + "AAAAAQYAAAA2aGhlYQAAAAAAAAE8AAAAJGhtdHgAAAAAAAABYAAAABRsb2NhAAAAAAAA"
                                              + "AXQAAAAMbWF4cAAAAAAAAAGAAAAABgAAAAEAAwABAAAADAAEADAAAAAGAAAAAAAAACAA"
                                              + "Q///AAAAIABB////4QAAAAEAAAAEAAAAAgADAAQAAQAKAAAAMgAoAAMAAAkDAAoAAAAo"
                                              + "AAAAAAAoAAD/2P//AAoAAABLACgAIgACAAAACwACADIACiAAAAEAAAAAACgAKAADAAAw"
                                              + "MjQiKCgoAAAAAAAAAAAAAAAAAAAAAAAAAABkAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
                                              + "AAAAAAAAAAAAAAABAAAAUP/sAAoAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAABQAyAAAA"
                                              + "HgAAADwACgBQAAoAKAAAAAAAAAAAABAAHQAoAAEAAAAF";
    /** The Arabic letter beh of Noto Sans Arabic (Copyright 2022 The Noto Project Authors, OFL-1.1) with its forms. */
    private static final String ARABIC_FONT = "AAEAAAAIAIAAAwAAR1NVQgkV+0AAAANkAAAA3GNtYXAMQfp6AAADKAAAADxnbHlmsZJ3+AAA"
                                              + "AIwAAAHsaGVhZFAWcKwAAAKsAAAANmhoZWEqKh9VAAADBAAAACRobXR4EccA0gAAAuQAAAAg"
                                              + "bG9jYQJOAdgAAAKYAAAAEm1heHAAWQUsAAACeAAAACAAAgAe/+sDrwGTABIAJgAABTcyPgI1"
                                              + "NCYnNx4CFRQOAiMiLgI1NDY2NxcOAhUUFhYzFwGGGnWpbTUcFk0NFxA2ftWgWYdaLggNB0sE"
                                              + "Cgc1hHcUFVIMGy8iJmQ5GyBJRx47UzQYFzBNNxk1NhkTDykqETQ/HTIAAAIAHv/rBHcBUwAd"
                                              + "ADEAAAU3Mj4CNxcGBhUUFhYzMhYVFAYjIiYmNxcOAyMiLgI1NDY2NxcOAhUUFhYzFwGGGj2I"
                                              + "h3ouPwkGFj04FRMcFkBhLwgSKG+HmVJZh1ouCA0HSwQKBzWEdxQVUg8nRDQlFxsLDxsSFxAQ"
                                              + "Gxs7LwYkNSQSFzBNNxk1NhkTDykqETQ/HTIAAQAA//sBiQEbAB4AABU3Mj4CNxcOAhUUFhYz"
                                              + "MhYVFAYjIiYmJxcOAwoqMBkSDU4ECgcSPD4VExwWQUoiBh4QJSw6BVIPK1JCDxIsKxAUIBIX"
                                              + "EBAbFy8iAiAoFggAAAEAAP/7ANsBkwATAAAVNzI2NjU0JiYnNx4CFRQOAwoxOhoQGg9RDRcQ"
                                              + "ESI1RgVSDCUlGUVOJh4gUlAeKD0rGw0AAAEAGv9EAH3/pwALAAAXIiY1NDYzMhYVFAZMFR0d"
                                              + "FRQdHbwdFBQeHhQUHQD//wAe/y0DrwGTAiYAAgAAAAcABgGa/+kAAQAAAAgEHwA6AQsADgAB"
                                              + "AAAAAAAAAAAAAAAAAAgAAQAAAAAAAAA7AIQAswDUAOoA9gAAAAEAAAACAxLhOUSWXw889QgD"
                                              + "A+gAAAAA3NuVeQAAAADnWZPL/rb93CYTBZcAAAAGAAIAAAAAAAACWABeAQQAAAPhAB4ERQAe"
                                              + "AVcAAAENAAAAAAAaA+EAHgABAAAFXv0eAAAmM/62+/smEwABAAAAAAAAAAAAAAAAAAAACAAA"
                                              + "AAIAAAADAAAAFAADAAEAAAAUAAQAKAAAAAYABAABAAIAIAYo//8AAAAgBij////h+d8AAQAA"
                                              + "AAAAAAABAAAALgAUAAoABABKAFIAWgBiAARjY21wAGBmaW5hAGZpbml0AGxtZWRpAHIABkRG"
                                              + "TFQAXmFyYWIAXmN5cmwAXmRldjIAXmdyZWsAXmxhdG4AXgACAAAAAQA8AAIAAAABADwAAgAA"
                                              + "AAEAPAACAAAAAQA8AAAAAQAAAAAAAQADAAAAAQABAAAAAQACACQAAAABADoAAQBAAAEAPgAB"
                                              + "ACYAAQA2AAEAIgABAC4AAQAeAAD//wAEAAAAAQACAAMAAQAFAAEABAABAAMAAQABAAcAAgAC"
                                              + "AAYAAQABAAI=";
    /** Signature of a PNG stream. */
    private static final byte[] SIGNATURE =
    {
        (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'
    };

    /**
     * Returns the number of samples of a pixel.
     *
     * @param colorType The color type.
     * @return The number of samples.
     */
    private static int samplesPerPixel(int colorType)
    {
        if (colorType == RGB)
        {
            return 3;
        }
        return colorType == RGBA ? 4 : 1;
    }

    /**
     * Writes a whole chunk.
     *
     * @param output The output.
     * @param type The four letters of the type.
     * @param data The data.
     */
    private static void chunk(ByteArrayOutputStream output, String type, byte[] data)
    {
        final byte[] name = type.getBytes(StandardCharsets.ISO_8859_1);
        final CRC32 crc = new CRC32();
        crc.update(name, 0, name.length);
        crc.update(data, 0, data.length);
        writeInt(output, data.length);
        output.write(name, 0, name.length);
        output.write(data, 0, data.length);
        writeInt(output, (int) crc.getValue());
    }

    /**
     * Writes a big-endian integer.
     *
     * @param output The output.
     * @param value The integer.
     */
    private static void writeInt(ByteArrayOutputStream output, int value)
    {
        output.write(value >>> 24);
        output.write(value >>> 16);
        output.write(value >>> 8);
        output.write(value);
    }

    /**
     * Packs the samples of a row at the bit depth, most significant bits first.
     *
     * @param samples The samples of the image.
     * @param first The index of the first sample of the row.
     * @param count The number of samples of the row.
     * @param depth The bit depth.
     * @param rowBytes The number of bytes of the row.
     * @return The bytes of the row.
     */
    private static byte[] pack(int[] samples, int first, int count, int depth, int rowBytes)
    {
        final byte[] raw = new byte[rowBytes];
        for (int i = 0; i < count; i++)
        {
            final int sample = samples[first + i];
            if (depth == 16)
            {
                raw[2 * i] = (byte) (sample >>> 8);
                raw[2 * i + 1] = (byte) sample;
            }
            else
            {
                final int bit = i * depth;
                raw[bit / 8] |= (byte) (sample << 8 - depth - bit % 8);
            }
        }
        return raw;
    }

    /**
     * Returns the predictor of a filter type.
     *
     * @param type The filter type.
     * @param left The byte on the left.
     * @param up The byte above.
     * @param upLeft The byte above on the left.
     * @return The predictor.
     */
    private static int predictor(int type, int left, int up, int upLeft)
    {
        if (type == 1)
        {
            return left;
        }
        if (type == 2)
        {
            return up;
        }
        if (type == 3)
        {
            return (left + up) / 2;
        }
        if (type == 4)
        {
            final int estimate = left + up - upLeft;
            final int toLeft = Math.abs(estimate - left);
            final int toUp = Math.abs(estimate - up);
            final int toUpLeft = Math.abs(estimate - upLeft);
            if (toLeft <= toUp && toLeft <= toUpLeft)
            {
                return left;
            }
            return toUp <= toUpLeft ? up : upLeft;
        }
        return 0;
    }

    /**
     * Filters the rows, row {@code y} with the filter type {@code y % 5}, and compresses them.
     *
     * @param width The width.
     * @param height The height.
     * @param depth The bit depth.
     * @param colorType The color type.
     * @param samples The samples.
     * @return The zlib stream of the image data.
     */
    private static byte[] imageData(int width, int height, int depth, int colorType, int[] samples)
    {
        final int perRow = width * samplesPerPixel(colorType);
        final int rowBytes = (perRow * depth + 7) / 8;
        final int stride = Math.max(1, samplesPerPixel(colorType) * depth / 8);
        final byte[] rows = new byte[height * (rowBytes + 1)];
        byte[] previous = new byte[rowBytes];
        for (int y = 0; y < height; y++)
        {
            final byte[] raw = pack(samples, y * perRow, perRow, depth, rowBytes);
            final int type = y % FILTERS;
            final int start = y * (rowBytes + 1);
            rows[start] = (byte) type;
            for (int i = 0; i < rowBytes; i++)
            {
                final int left = i >= stride ? raw[i - stride] & 0xFF : 0;
                final int upLeft = i >= stride ? previous[i - stride] & 0xFF : 0;
                rows[start + 1 + i] = (byte) (raw[i] - predictor(type, left, previous[i] & 0xFF, upLeft));
            }
            previous = raw;
        }
        final Deflater deflater = new Deflater();
        deflater.setInput(rows);
        deflater.finish();
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[256];
        while (!deflater.finished())
        {
            output.write(buffer, 0, deflater.deflate(buffer));
        }
        deflater.end();
        return output.toByteArray();
    }

    /**
     * Writes a PNG image.
     *
     * @param width The width.
     * @param height The height.
     * @param depth The bit depth.
     * @param colorType The color type.
     * @param interlace The interlace method.
     * @param palette The palette entries {@code 0xRRGGBB}, {@code null} for none.
     * @param transparency The data of the {@code tRNS} chunk, {@code null} for none.
     * @param samples The samples.
     * @return The bytes of the image.
     */
    private static byte[] png(int width,
                              int height,
                              int depth,
                              int colorType,
                              int interlace,
                              int[] palette,
                              int[] transparency,
                              int... samples)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        output.write(SIGNATURE, 0, SIGNATURE.length);
        final ByteArrayOutputStream header = new ByteArrayOutputStream();
        writeInt(header, width);
        writeInt(header, height);
        header.write(depth);
        header.write(colorType);
        header.write(0);
        header.write(0);
        header.write(interlace);
        chunk(output, "IHDR", header.toByteArray());
        if (palette != null)
        {
            final byte[] entries = new byte[palette.length * 3];
            for (int i = 0; i < palette.length; i++)
            {
                entries[i * 3] = (byte) (palette[i] >>> 16);
                entries[i * 3 + 1] = (byte) (palette[i] >>> 8);
                entries[i * 3 + 2] = (byte) palette[i];
            }
            chunk(output, "PLTE", entries);
        }
        if (transparency != null)
        {
            final byte[] data = new byte[transparency.length];
            for (int i = 0; i < data.length; i++)
            {
                data[i] = (byte) transparency[i];
            }
            chunk(output, "tRNS", data);
        }
        chunk(output, "IDAT", imageData(width, height, depth, colorType, samples));
        chunk(output, "IEND", new byte[0]);
        return output.toByteArray();
    }

    /**
     * Decodes bytes.
     *
     * @param bytes The bytes.
     * @return The pixels.
     * @throws IOException If reading fails.
     */
    private static PixelBuffer decode(byte[] bytes) throws IOException
    {
        return new PngDecoder().decode(new ByteArrayInputStream(bytes));
    }

    /**
     * Checks that bytes are rejected with a decoding error.
     *
     * @param bytes The bytes.
     * @return The message of the error.
     */
    private static String assertRejected(byte[] bytes)
    {
        final PngDecoder decoder = new PngDecoder();
        final ImageDecodingException exception = assertThrows(ImageDecodingException.class,
                                                              () -> decoder.decode(new ByteArrayInputStream(bytes)));
        return exception.getMessage();
    }

    /**
     * Creates the test.
     */
    public GraphicsTest()
    {
        super();
    }

    /**
     * A pixel buffer is transparent black, row-major, never shares its arrays, and rejects pixels outside it.
     */
    @Test
    public void testPixelBuffer()
    {
        final PixelBuffer buffer = new PixelBuffer(3, 2);
        buffer.setPixel(0, 0, 0x80112233);
        buffer.setPixel(2, 0, 0xFF445566);
        buffer.setPixel(1, 1, 0x00778899);
        final int[] copy = buffer.copyPixels();
        copy[1] = 8;

        assertArrayEquals(new int[]
        {
            0x80112233, 0, 0xFF445566, 0, 0x00778899, 0
        }, buffer.copyPixels());
        assertThrows(IndexOutOfBoundsException.class, () -> buffer.getPixel(3, 0));
        assertThrows(IllegalArgumentException.class, () -> new PixelBuffer(65536, 32768));
    }

    /**
     * An RGBA image with every filter type decodes to its pixels.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testFilters() throws IOException
    {
        final int width = 4;
        final int height = 6;
        final int[] argb = new int[width * height];
        final int[] samples = new int[argb.length * 4];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = i * 0x01234567 ^ 0x80F0E0D0;
            samples[i * 4] = argb[i] >>> 16 & 0xFF;
            samples[i * 4 + 1] = argb[i] >>> 8 & 0xFF;
            samples[i * 4 + 2] = argb[i] & 0xFF;
            samples[i * 4 + 3] = argb[i] >>> 24;
        }

        assertArrayEquals(argb, decode(png(width, height, 8, RGBA, 0, null, null, samples)).copyPixels());
    }

    /**
     * Samples below 8 bits are scaled so that the largest is 255, and 16-bit samples keep their most significant
     * byte.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testSampleScaling() throws IOException
    {
        assertArrayEquals(new int[]
        {
            0xFF000000, 0xFFFFFFFF
        }, decode(png(2, 1, 1, GRAY, 0, null, null, 0, 1)).copyPixels());
        assertArrayEquals(new int[]
        {
            0xFF000000, 0xFF555555, 0xFFAAAAAA, 0xFFFFFFFF
        }, decode(png(4, 1, 2, GRAY, 0, null, null, 0, 1, 2, 3)).copyPixels());
        assertArrayEquals(new int[]
        {
            0xFF000000, 0xFF555555, 0xFFFFFFFF
        }, decode(png(3, 1, 4, GRAY, 0, null, null, 0, 5, 15)).copyPixels());
        assertArrayEquals(new int[]
        {
            0xFF121212, 0xFFFFFFFF, 0xFF000000
        }, decode(png(3, 1, 16, GRAY, 0, null, null, 0x12AB, 0xFF00, 0x00FF)).copyPixels());
        assertArrayEquals(new int[]
        {
            0x80123456
        }, decode(png(1, 1, 16, RGBA, 0, null, null, 0x12FF, 0x3400, 0x56AB, 0x80FF)).copyPixels());
    }

    /**
     * Palette alpha and transparent colors of {@code tRNS}, compared at 16 bits before the reduction.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testTransparency() throws IOException
    {
        final int[] palette =
        {
            0x112233, 0x445566, 0x778899, 0xAABBCC
        };
        assertArrayEquals(new int[]
        {
            0x00112233, 0x80445566, 0xFF778899, 0xFFAABBCC
        }, decode(png(4, 1, 2, PALETTE, 0, palette, new int[]
        {
            0x00, 0x80
        }, 0, 1, 2, 3)).copyPixels());
        assertArrayEquals(new int[]
        {
            0xFF121212, 0x00121212
        }, decode(png(2, 1, 16, GRAY, 0, null, new int[]
        {
            0x12, 0xFF
        }, 0x1200, 0x12FF)).copyPixels());
        assertArrayEquals(new int[]
        {
            0xFF123456, 0x00123456
        }, decode(png(2, 1, 16, RGB, 0, null, new int[]
        {
            0x12, 0x00, 0x34, 0x00, 0x56, 0xFF
        }, 0x1200, 0x3400, 0x5600, 0x1200, 0x3400, 0x56FF)).copyPixels());
    }

    /**
     * Interlaced images, other content and every truncation of an image are rejected.
     */
    @Test
    public void testRejected()
    {
        final byte[] image = png(2, 2, 8, GRAY, 0, null, null, 1, 2, 3, 4);

        assertTrue(assertRejected(png(2, 2, 8, GRAY, 1, null, null, 1, 2, 3, 4)).contains("Interlaced"));
        assertTrue(assertRejected("Not an image".getBytes(StandardCharsets.UTF_8)).contains("signature"));
        for (int length = 0; length < image.length; length++)
        {
            assertEquals(String.valueOf(length), ImageDecodingException.class.getName(), rejectedName(image, length));
        }
    }

    /**
     * The size limits of ADR-0054: a width above 1,000,000 pixels, and more pixels than the limit of the decoder, are
     * refused from the header.
     *
     * @throws IOException If reading fails.
     */
    @Test
    public void testSizeLimits() throws IOException
    {
        final byte[] image = png(2, 2, 8, GRAY, 0, null, null, 1, 2, 3, 4);
        final PngDecoder belowLimit = new PngDecoder(3);
        final ByteArrayOutputStream wide = new ByteArrayOutputStream();
        wide.write(SIGNATURE, 0, SIGNATURE.length);
        final ByteArrayOutputStream header = new ByteArrayOutputStream();
        writeInt(header, PngDecoder.MAX_DIMENSION + 1);
        writeInt(header, 1);
        header.write(8);
        header.write(GRAY);
        header.write(0);
        header.write(0);
        header.write(0);
        chunk(wide, "IHDR", header.toByteArray());

        assertEquals(1_000_000, PngDecoder.MAX_DIMENSION);
        assertEquals(89_478_485, PngDecoder.DEFAULT_MAX_PIXELS);
        assertEquals(2, new PngDecoder(4).decode(new ByteArrayInputStream(image)).getWidth());
        assertThrows(ImageDecodingException.class, () -> belowLimit.decode(new ByteArrayInputStream(image)));
        assertTrue(assertRejected(wide.toByteArray()).contains("limits"));
    }

    /**
     * The image cache decodes an image once, shares its texture between handles, keeps a derived copy apart, and
     * releases each texture with the last handle of its image.
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testImageCache() throws IOException
    {
        final ResourceKey key = new ResourceKey("sprites/hero.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(2, 2, 8, GRAY, 0, null, null, 0, 85, 170, 255));
        }
        final Textures textures = new Textures();
        final ImageCache cache = new ImageCache(new Resources(memory), textures);

        final Image first = cache.load(key);
        final Image second = cache.load(key);
        final PixelBuffer copy = first.copyToBuffer();
        copy.setPixel(0, 0, 0xFFFF0000);
        final Image red = cache.add(key, "red", copy);

        assertEquals(first.getTexture(), second.getTexture());
        assertEquals(0xFF555555, first.getPixel(1, 0));
        assertEquals(0xFF000000, first.getPixel(0, 0));
        assertEquals(0xFFFF0000, red.getPixel(0, 0));
        assertEquals(2, cache.size());
        first.release();
        first.release();
        assertTrue(textures.alive.contains(Integer.valueOf(second.getTexture())));
        second.release();
        red.release();
        assertEquals(0, cache.size());
        assertTrue(textures.alive.isEmpty());
    }

    /**
     * The built-in GIF decoder, registered for {@code gif} by default, decodes a GIF image written by another encoder
     * (Pillow) with its transparent color, the same pixels as on the JVM, where the platform decoder of API 21 and 22
     * lost the transparency (ADR-0120).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testGifDecoder() throws IOException
    {
        final byte[] gif =
        {
            71, 73, 70, 56, 57, 97, 4, 0, 3, 0, -127, 0, 0, -32, 48, 32, 48, -56, 64, 32, 64, -32, 0, 0, 0, 33, -7, 4,
            1, 0, 0, 3, 0, 44, 0, 0, 0, 0, 4, 0, 3, 0, 0, 8, 14, 0, 1, 4, 16, 48, 96, -128, -128, 0, 2, 3, 24, 12, 8,
            0, 59
        };
        final int red = 0xFFE03020;
        final int green = 0xFF30C840;
        final int blue = 0xFF2040E0;
        final int[] expected =
        {
            red, green, blue, 0, 0, blue, green, red, green, green, 0, blue
        };
        final ResourceKey key = new ResourceKey("sprites/hero.gif");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(gif);
        }
        final ImageCache cache = new ImageCache(new Resources(memory), new Textures());

        assertArrayEquals(expected, new GifDecoder().decode(new ByteArrayInputStream(gif)).copyPixels());
        final Image image = cache.load(key);
        assertArrayEquals(expected, image.copyToBuffer().copyPixels());
        image.release();
        assertThrows(ImageDecodingException.class, () -> new GifDecoder(11).decode(new ByteArrayInputStream(gif)));
    }

    /**
     * The image cache counts its memory, refuses an image above its limit, and reloads a changed image (ADR-0055).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testImageCacheLimitAndReload() throws IOException
    {
        final ResourceKey key = new ResourceKey("sprites/hero.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(2, 2, 8, GRAY, 0, null, null, 0, 85, 170, 255));
        }
        final Textures textures = new Textures();
        final ImageCache cache = new ImageCache(new Resources(memory), textures, 20L);

        final Image hero = cache.load(key);
        final int previous = hero.getTexture();
        assertEquals(16L, cache.getUsedBytes());
        assertThrows(IllegalStateException.class, () -> cache.add(key, "red", new PixelBuffer(2, 1)));
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(1, 1, 8, GRAY, 0, null, null, 255));
        }
        cache.reload(key);

        assertEquals(1, hero.getWidth());
        assertEquals(0xFFFFFFFF, hero.getPixel(0, 0));
        assertFalse(textures.alive.contains(Integer.valueOf(previous)));
        assertEquals(4L, cache.getUsedBytes());
        hero.release();
        assertTrue(textures.alive.isEmpty());
    }

    /**
     * A sheet group cuts an image into cells, refuses a duplicate and an unknown id, and releases the image of every
     * sheet with its last handle (REQ-SHEET-001, REQ-SHEET-002).
     *
     * @throws IOException If the image cannot be written.
     */
    @Test
    public void testSpriteSheet() throws IOException
    {
        final ResourceKey key = new ResourceKey("tiles/forest.png");
        final ResourceKey id = new ResourceKey("tiles/forest.tsj");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(5, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final Textures textures = new Textures();
        final ImageCache cache = new ImageCache(new Resources(memory), textures);
        final SheetGroup group = new SheetGroup(cache);

        final SpriteSheet sheet = group.add(id, key, new SheetGrid(2, 2, SheetGrid.DERIVED, SheetGrid.DERIVED, 0, 1));
        final SheetGroup map = group.acquire();

        assertEquals(2, sheet.getColumns());
        assertEquals(1, sheet.getRows());
        assertEquals(3, sheet.getCellX(1));
        assertThrows(IndexOutOfBoundsException.class, () -> sheet.getCellX(2));
        assertThrows(IllegalStateException.class, () -> group.add(id, key, new SheetGrid(1, 1)));
        assertThrows(IllegalStateException.class, () -> group.get(key));
        group.release();
        assertEquals(1, cache.size());
        map.release();
        assertEquals(0, cache.size());
        assertTrue(textures.alive.isEmpty());
    }

    /**
     * A sprite over a sheet cell emits one command with its frame, transform, pivot and layer, and cannot be drawn
     * once its group is released (REQ-SPRITE-003, REQ-SPRITE-006, REQ-SPRITE-007).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testSprite() throws IOException
    {
        final ResourceKey key = new ResourceKey("tiles/forest.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(5, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final ImageCache cache = new ImageCache(new Resources(memory), new Textures());
        final SheetGroup group = new SheetGroup(cache);
        final SheetGrid grid = new SheetGrid(2, 2, SheetGrid.DERIVED, SheetGrid.DERIVED, 0, 1);
        final Sprite sprite = new Sprite(group.add(new ResourceKey("tiles/forest.tsj"), key, grid));
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);

        sprite.setFrame(1);
        sprite.setScale(-2.0, 1.0);
        sprite.setRotation(-450.0);
        sprite.setLayer(2);
        sprite.render(commands, 4.5, 6.0);

        assertEquals(1, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(3, command.getSourceX());
        assertEquals(2, command.getSourceWidth());
        assertEquals(4.5F, command.getX(), 0.0F);
        assertEquals(-2.0F, command.getScaleX(), 0.0F);
        assertEquals(-450.0F, command.getRotation(), 0.0F);
        assertEquals(1.0F, command.getPivotX(), 0.0F);
        assertEquals(2, command.getLayer());
        assertThrows(IndexOutOfBoundsException.class, () -> sprite.setFrame(2));
        group.release();
        assertThrows(IllegalStateException.class, () -> sprite.render(commands));
        assertEquals(1, commands.size());
    }

    /**
     * A bitmap font draws one command per character from its cell, aligned and scaled, a lower-case letter as its
     * upper-case glyph and a space as nothing (REQ-SPRITE-011).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testBitmapFont() throws IOException
    {
        final ResourceKey key = new ResourceKey("tiles/forest.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(5, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final ImageCache cache = new ImageCache(new Resources(memory), new Textures());
        final SheetGroup group = new SheetGroup(cache);
        final SheetGrid grid = new SheetGrid(2, 2, SheetGrid.DERIVED, SheetGrid.DERIVED, 0, 1);
        final BitmapFont font = new BitmapFont(group.add(new ResourceKey("fonts/tiny"), key, grid), "AB", 3);
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);

        font.draw(commands, "b a", 12.0, 1.0, new TextStyle().align(TextAlign.RIGHT).scale(2).layer(4));

        assertEquals(18, font.getWidth("b a", 2));
        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(3, command.getSourceX());
        assertEquals(-6.0F, command.getX(), 0.0F);
        commands.readEntry(1, command);
        assertEquals(6.0F, command.getX(), 0.0F);
        commands.readEntry(0, command);
        assertEquals(2.0F, command.getScaleX(), 0.0F);
        commands.readEntry(1, command);
        assertEquals(4, command.getLayer());
        group.release();
    }

    /**
     * A TrueType font read from a small file gives the pixels and the measures of the desktop: a square of half a pixel
     * at each side (REQ-TEXT-005, TrueTypeLoaderTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testTrueTypeFont() throws IOException
    {
        final ResourceKey file = new ResourceKey("fonts/square.ttf");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(file))
        {
            output.write(Base64.getDecoder().decode(SQUARE_FONT));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final BitmapFont font = new TrueTypeLoader(resources).load(group,
                                                                   new ResourceKey("fonts/square-5"),
                                                                   file,
                                                                   new TrueTypeSettings(5, TrueTypeSettings.LATIN));

        assertEquals(3 + 2, font.getWidth("A ", 1));
        assertTrue(font.has('A'));
        assertFalse(font.has('D'));
        final CommandBuffer commands = new CommandBuffer(32, 16, 1);
        font.draw(commands, "A", 0.0, 0.0, new TextStyle());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(3, command.getSourceWidth());
        final Image image = font.getSheet().getImage();
        assertEquals(0x80FFFFFF, image.getPixel(command.getSourceX(), command.getSourceY()));
        assertEquals(0xFFFFFFFF, image.getPixel(command.getSourceX() + 1, command.getSourceY()));
        group.release();
    }

    /**
     * Three Arabic letters read from a small file join as on the desktop: narrower than apart, from right to left, the
     * carets between them (REQ-TEXT-007, REQ-TEXT-009, TextShapingTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testArabicFont() throws IOException
    {
        final ResourceKey file = new ResourceKey("fonts/arabic.ttf");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(file))
        {
            output.write(Base64.getDecoder().decode(ARABIC_FONT));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final String letter = String.valueOf((char) 0x0628);
        final BitmapFont font = new TrueTypeLoader(resources).load(group,
                                                                   file,
                                                                   file,
                                                                   new TrueTypeSettings(20, letter));
        final GlyphLine line = new GlyphLine();

        line.layout(font, letter + letter + letter, TextDirection.AUTO);

        assertEquals(20, font.getWidth(letter, 1));
        assertEquals(34, line.getWidth());
        assertTrue(line.isRightToLeft());
        assertEquals(29, line.getCaretX(1));
        assertEquals(22, line.getCaretX(2));
        final CommandBuffer commands = new CommandBuffer(64, 48, 1);
        line.draw(commands, 0.0, 0.0, new TextStyle());
        assertEquals(6, commands.size());
        group.release();
    }

    /**
     * A font read from its BMFont text file, with CRLF lines, draws each glyph from its rectangle at its offset and
     * advance, kerning applied, and a refused file names its line, column and path (REQ-TEXT-002, FontLoaderTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testFontFile() throws IOException
    {
        final ResourceKey image = new ResourceKey("fonts/page.png");
        final ResourceKey key = new ResourceKey("fonts/tiny.fnt");
        final ResourceKey broken = new ResourceKey("fonts/broken.fnt");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(image))
        {
            output.write(png(8, 4, 8, GRAY, 0, null, null, new int[8 * 4]));
        }
        final String header = "info face=\"Tiny\" size=5\r\n"
                              + "common lineHeight=5 base=4 scaleW=8 scaleH=4 pages=1\r\n"
                              + "page id=0 file=\"page.png\"\r\n"
                              + "char id=32 x=0 y=0 width=0 height=0 xoffset=0 yoffset=0 xadvance=2\r\n";
        try (OutputStream output = memory.openWrite(key))
        {
            output.write((header + "char id=65 x=0 y=0 width=3 height=4 xoffset=0 yoffset=1 xadvance=4\r\n"
                          + "char id=86 x=3 y=0 width=3 height=4 xoffset=-1 yoffset=1 xadvance=4\r\n"
                          + "kerning first=65 second=86 amount=-1\r\n").getBytes(StandardCharsets.UTF_8));
        }
        try (OutputStream output = memory.openWrite(broken))
        {
            final String text = header + "char id=65 x=6 y=0 width=3 height=4 xoffset=0 yoffset=1 xadvance=4\r\n";
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final FontLoader loader = new FontLoader(resources);
        final CommandBuffer commands = new CommandBuffer(32, 16, 1);

        final BitmapFont font = loader.load(group, key);
        font.draw(commands, "AV A", 1.0, 2.0, new TextStyle().scale(2));
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(group, broken));

        assertEquals(26, font.getWidth("AV A", 2));
        assertEquals(5, font.getLineHeight());
        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(1.0F, command.getX(), 0.0F);
        assertEquals(4.0F, command.getY(), 0.0F);
        commands.readEntry(1, command);
        assertEquals(3, command.getSourceX());
        assertEquals(5.0F, command.getX(), 0.0F);
        commands.readEntry(2, command);
        assertEquals(19.0F, command.getX(), 0.0F);
        assertEquals("char.width", error.getPath());
        assertEquals(5, error.getLine());
        assertEquals(26, error.getColumn());
        assertEquals(1, group.size());
        group.release();
    }

    /**
     * A text box over a font read from its file wraps a text at its spaces, kerning inside a line only, keeps the lines
     * that fit its height, aligns them to the right and the bottom, and pages to the end of the text (REQ-TEXT-003,
     * TextBoxTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testTextBox() throws IOException
    {
        final ResourceKey image = new ResourceKey("fonts/page.png");
        final ResourceKey key = new ResourceKey("fonts/tiny.fnt");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(image))
        {
            output.write(png(8, 4, 8, GRAY, 0, null, null, new int[8 * 4]));
        }
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(("info face=\"Tiny\" size=5\n"
                          + "common lineHeight=5 base=4 scaleW=8 scaleH=4 pages=1\n"
                          + "page id=0 file=\"page.png\"\n"
                          + "char id=32 x=0 y=0 width=0 height=0 xoffset=0 yoffset=0 xadvance=2\n"
                          + "char id=65 x=0 y=0 width=3 height=4 xoffset=0 yoffset=1 xadvance=4\n"
                          + "char id=86 x=3 y=0 width=3 height=4 xoffset=-1 yoffset=1 xadvance=4\n"
                          + "kerning first=65 second=86 amount=-1\n").getBytes(StandardCharsets.UTF_8));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final BitmapFont font = new FontLoader(resources).load(group, key);
        final TextBox box = new TextBox(font, 9, 11, 4);
        box.setSpacing(1);
        box.setAlign(TextAlign.RIGHT);
        box.setVerticalAlign(VerticalAlign.BOTTOM);
        final CommandBuffer commands = new CommandBuffer(32, 16, 1);
        final String text = "AV A AV";

        box.draw(commands, text, 0, 1.0, 2.0);

        assertEquals(2, box.getLineCount());
        assertEquals(7, box.getTextWidth());
        assertEquals(11, box.getTextHeight());
        assertEquals(5, box.getEnd());
        assertEquals(3, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(3.0F, command.getX(), 0.0F);
        assertEquals(3.0F, command.getY(), 0.0F);
        commands.readEntry(1, command);
        assertEquals(5.0F, command.getX(), 0.0F);
        commands.readEntry(2, command);
        assertEquals(6.0F, command.getX(), 0.0F);
        assertEquals(9.0F, command.getY(), 0.0F);

        box.measure(text, box.getEnd());

        assertEquals(1, box.getLineCount());
        assertEquals(7, box.getTextWidth());
        assertEquals(text.length(), box.getEnd());
        group.release();
    }

    /**
     * A parallax layer repeats its image to cover the frame at a fraction of the scroll, and drifts (REQ-SPRITE-012,
     * ADR-0136, ParallaxLayerTest).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testParallaxLayer() throws IOException
    {
        final ResourceKey key = new ResourceKey("images/hills.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(5, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final ImageCache cache = new ImageCache(new Resources(memory), new Textures());
        final Image image = cache.load(key);
        final ParallaxLayer layer = new ParallaxLayer(image);
        layer.setFactor(0.5, 0.0);
        layer.setLayer(2);
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);

        layer.render(commands, 7.0, 0.0, 16, 16);

        assertEquals(4, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-4.0F, command.getX(), 0.0F);
        commands.readEntry(3, command);
        assertEquals(11.0F, command.getX(), 0.0F);
        commands.readEntry(0, command);
        assertEquals(2, command.getLayer());

        commands.clear();
        layer.setDrift(2.0, 0.0);
        layer.update(1.5);
        layer.render(commands, 7.0, 0.0, 16, 16);
        commands.readEntry(0, command);
        assertEquals(-1.0F, command.getX(), 0.0F);
        image.release();
    }

    /**
     * Sprites over two handles of one cached image draw one texture; a modified copy is a source of its own; the
     * texture leaves with the last handle (REQ-SPRITE-002, REQ-SPR-001).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testSpriteSharing() throws IOException
    {
        final ResourceKey key = new ResourceKey("sprites/coin.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(2, 1, 8, GRAY, 0, null, null, 0, 0));
        }
        final Textures textures = new Textures();
        final ImageCache cache = new ImageCache(new Resources(memory), textures);
        final Image level = cache.load(key);
        final Image display = cache.load(key);
        final PixelBuffer pixels = level.copyToBuffer();
        pixels.setPixel(0, 0, 0xFFFF0000);
        final Image damaged = cache.add(key, "damaged", pixels);
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);

        new Sprite(level).render(commands);
        new Sprite(display).render(commands);
        new Sprite(damaged).render(commands);
        level.release();
        final Sprite icon = new Sprite(display);
        icon.render(commands);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        final RenderCommand other = new RenderCommand();
        commands.readEntry(1, other);
        assertEquals(command.getTexture(), other.getTexture());
        commands.readEntry(3, other);
        assertEquals(command.getTexture(), other.getTexture());
        commands.readEntry(2, other);
        assertTrue(command.getTexture() != other.getTexture());
        assertEquals(0xFF000000, display.getPixel(0, 0));
        assertEquals(2, cache.size());
        display.release();
        damaged.release();
        assertEquals(0, cache.size());
        assertTrue(textures.alive.isEmpty());
        assertThrows(IllegalStateException.class, () -> icon.render(commands));
    }

    /**
     * Color transforms give the JVM values: grading, mask, tint and alpha on the CPU, the split into a baked and a
     * per-frame part, and a variant baked into the cache (REQ-SPRITE-004, ADR-0056, ADR-0479).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testColorTransform() throws IOException
    {
        final ResourceKey key = new ResourceKey("sprites/hero.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(1, 1, 8, GRAY, 0, null, null, 0));
        }
        final ImageCache cache = new ImageCache(new Resources(memory), new Textures());
        final Image hero = cache.load(key);
        final ColorTransform hit = ColorTransform.NONE.withMask(0xFFFFFF, 1.0).withTint(0x80FF0000).withAlpha(0.5);

        assertEquals(0x80363636, ColorTransform.NONE.withGrading(ColorMatrix.saturation(0.0)).apply(0x80FF0000));
        assertEquals(0xFF800000, ColorTransform.NONE.withMask(0xFF0000, 0.5).apply(0xFF000000));
        assertEquals(0x40FF0000, ColorTransform.NONE.withTint(0x80FF0000).withAlpha(0.5).apply(0xFFFFFFFF));
        assertEquals(ColorTransform.NONE.withMask(0xFFFFFF, 1.0), hit.getBakedPart());
        assertEquals(ColorTransform.NONE.withTint(0x80FF0000).withAlpha(0.5), hit.getFramePart());
        final Image variant = cache.bake(hero, hit);
        assertEquals(0x40FF0000, variant.getPixel(0, 0));
        assertEquals("+mask(#FFFFFF,1.0),tint(#80FF0000),alpha(0.5)", variant.getDiscriminator());
        assertEquals(2, cache.size());
        variant.release();
        hero.release();
        assertEquals(0, cache.size());
    }

    /**
     * The animations of a sheet definition become animation values, frame durations overriding the frame duration;
     * an animation built in code checks its values (REQ-ANIM-001).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testAnimation() throws IOException
    {
        final ResourceKey image = new ResourceKey("sprites/hero.png");
        final ResourceKey key = new ResourceKey("sheets/hero.json");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(image))
        {
            output.write(png(4, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final String definition = "{\"format\": \"lionengine.sheet\", \"version\": 1, "
                                  + "\"image\": \"sprites/hero.png\", \"cellWidth\": 2, \"cellHeight\": 2, "
                                  + "\"animations\": {\"walk\": {\"frames\": [0, 1], \"frameDuration\": 0.1, "
                                  + "\"loop\": \"loop\"}, \"hit\": {\"frames\": [1, 0], \"frameDuration\": 0.1, "
                                  + "\"frameDurations\": [0.05, 0.3], \"loop\": \"once\"}}}";
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(definition.getBytes(StandardCharsets.UTF_8));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final SpriteSheet sheet = new SheetLoader(resources).load(group, key);

        assertEquals(Arrays.asList("walk", "hit"), sheet.getAnimationNames());
        assertEquals(new Animation(new int[]
        {
            0, 1
        }, 0.1, AnimationLoop.LOOP), sheet.getAnimation("walk"));
        final Animation hit = sheet.getAnimation("hit");
        assertEquals(1, hit.getFrame(0));
        assertEquals(0.05, hit.getFrameDuration(0), 0.0);
        assertEquals(0.3, hit.getFrameDuration(1), 0.0);
        assertEquals(AnimationLoop.ONCE, hit.getLoop());
        assertEquals("Animation[frames=[1, 0], durations=[0.05, 0.3], loop=once]", hit.toString());
        assertThrows(IllegalArgumentException.class, () -> new Animation(new int[0], 0.1, AnimationLoop.LOOP));
        assertThrows(IllegalArgumentException.class, () -> new Animation(new int[]
        {
            0
        }, Double.NaN, AnimationLoop.LOOP));
        group.release();
    }

    /**
     * The animator plays each loop mode with the time carried into the next frame, finishes a {@code once} animation
     * on its last frame, and refuses calls out of their state (REQ-ANIM-002, REQ-ANIM-003, ADR-0058).
     */
    @Test
    public void testAnimator()
    {
        final int[] cells =
        {
            10, 11, 12
        };
        final Animator animator = new Animator();
        assertEquals(AnimatorState.STOPPED, animator.getState());
        assertThrows(IllegalStateException.class, animator::pause);

        animator.play(new Animation(cells, 0.25, AnimationLoop.PING_PONG));
        final int[] pingPong = new int[6];
        for (int i = 0; i < pingPong.length; i++)
        {
            animator.update(0.25);
            pingPong[i] = animator.getFrameIndex();
        }
        assertArrayEquals(new int[]
        {
            1, 2, 1, 0, 1, 2
        }, pingPong);

        animator.play(new Animation(cells, 0.25, AnimationLoop.LOOP));
        animator.update(0.375);
        assertEquals(11, animator.getFrame());
        assertEquals(0.125, animator.getFrameTime(), 0.0);
        animator.pause();
        animator.update(1.0);
        assertThrows(IllegalStateException.class, animator::pause);
        animator.resume();
        assertThrows(IllegalStateException.class, animator::resume);
        animator.update(1.125);
        assertEquals(0, animator.getFrameIndex());
        assertEquals(0.0, animator.getFrameTime(), 0.0);

        animator.play(new Animation(cells, new double[]
        {
            0.25, 0.5, 0.25
        }, AnimationLoop.ONCE));
        animator.update(1.5);
        assertEquals(AnimatorState.FINISHED, animator.getState());
        assertEquals(12, animator.getFrame());
        animator.stop();
        assertEquals(10, animator.getFrame());
        assertThrows(IllegalArgumentException.class, () -> animator.update(-0.1));
    }

    /**
     * An animated sprite draws the cell of its animation, advanced by the update step only; rendering only reads, and
     * a frame outside the sheet is refused (REQ-ANIM-003).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testAnimatedSprite() throws IOException
    {
        final ResourceKey key = new ResourceKey("sprites/hero.png");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(png(4, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final SheetGroup group = new SheetGroup(new ImageCache(new Resources(memory), new Textures()));
        final SpriteSheet sheet = group.add(new ResourceKey("sheets/hero"), key, new SheetGrid(2, 2));
        final AnimatedSprite hero = new AnimatedSprite(sheet);
        final CommandBuffer commands = new CommandBuffer(16, 16, 1);

        hero.play(new Animation(new int[]
        {
            0, 1
        }, 0.25, AnimationLoop.LOOP));
        hero.update(0.375);
        assertEquals(1, hero.getSprite().getFrame());
        for (int i = 0; i < 5; i++)
        {
            hero.render(commands, i, 0.0);
        }
        assertEquals(0.125, hero.getFrameTime(), 0.0);
        assertEquals(1, hero.getSprite().getFrame());
        hero.update(0.125);
        assertEquals(0, hero.getSprite().getFrame());
        assertThrows(IllegalArgumentException.class, () -> hero.play(new Animation(new int[]
        {
            2
        }, 0.25, AnimationLoop.ONCE)));
        group.release();
    }

    /**
     * The templates of a sheet definition become color mappings, matched exactly on the four channels in one pass,
     * and baked into variants shared by mapping, whatever the template name (REQ-SPRITE-005, ADR-0057).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testTemplateVariant() throws IOException
    {
        final ResourceKey image = new ResourceKey("sprites/soldier.png");
        final ResourceKey key = new ResourceKey("sheets/soldier.json");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(image))
        {
            output.write(png(2, 1, 8, RGBA, 0, null, null, 255, 0, 255, 255, 255, 0, 255, 128));
        }
        final String definition = "{\"format\": \"lionengine.sheet\", \"version\": 1, "
                                  + "\"image\": \"sprites/soldier.png\", \"cellWidth\": 1, \"cellHeight\": 1, "
                                  + "\"templates\": {"
                                  + "\"red\": {\"#FF00FF\": \"#FF0000\", \"#80FF00FF\": \"#80FF0000\"}, "
                                  + "\"blue\": {\"#FF00FF\": \"#0000FF\"}, "
                                  + "\"crimson\": {\"#80ff00ff\": \"#80ff0000\", \"#FFFF00FF\": \"#FFFF0000\"}}}";
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(definition.getBytes(StandardCharsets.UTF_8));
        }
        final Resources resources = new Resources(memory);
        final ImageCache cache = new ImageCache(resources, new Textures());
        final SheetGroup group = new SheetGroup(cache);
        final SpriteSheet sheet = new SheetLoader(resources).load(group, key);
        final ColorMapping red = sheet.getTemplate("red");
        final ColorMapping swap = ColorMapping.NONE.with(0xFFFF0000, 0xFF0000FF).with(0xFF0000FF, 0xFFFF0000);

        assertEquals(Arrays.asList("red", "blue", "crimson"), sheet.getTemplateNames());
        assertEquals(red, sheet.getTemplate("crimson"));
        assertEquals(0xFFFF0000, red.apply(0xFFFF00FF));
        assertEquals(0x7FFF00FF, red.apply(0x7FFF00FF));
        assertEquals(0xFF0000FF, swap.apply(0xFFFF0000));
        assertEquals(0xFFFF0000, swap.apply(0xFF0000FF));
        assertEquals("mapping(#80FF00FF=#80FF0000,#FFFF00FF=#FFFF0000)", red.toString());
        final Image redVariant = cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(red));
        final ColorTransform crimsonColors = ColorTransform.NONE.withMapping(sheet.getTemplate("crimson"));
        final Image crimson = cache.bake(sheet.getImage(), crimsonColors);
        final Image blue = cache.bake(sheet.getImage(), ColorTransform.NONE.withMapping(sheet.getTemplate("blue")));
        assertEquals(0xFFFF0000, redVariant.getPixel(0, 0));
        assertEquals(0x80FF0000, redVariant.getPixel(1, 0));
        assertEquals(0xFF0000FF, blue.getPixel(0, 0));
        assertEquals(0x80FF00FF, blue.getPixel(1, 0));
        assertEquals(redVariant.getTexture(), crimson.getTexture());
        assertEquals(0xFF363636,
                     ColorTransform.NONE.withMapping(red).withGrading(ColorMatrix.saturation(0.0)).apply(0xFFFF00FF));
        assertEquals(2, new Sprite(sheet, blue).getFrameCount());
        assertEquals(3, cache.size());
        redVariant.release();
        crimson.release();
        blue.release();
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * The sheet loader reads a definition into a group, and refuses a frame outside the sheet with its position
     * (REQ-SHEET-003).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testSheetLoader() throws IOException
    {
        final ResourceKey image = new ResourceKey("tiles/forest.png");
        final ResourceKey key = new ResourceKey("sheets/forest.json");
        final ResourceKey broken = new ResourceKey("sheets/broken.json");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(image))
        {
            output.write(png(4, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final String header = "{\"format\": \"lionengine.sheet\", \"version\": 1, \"image\": \"tiles/forest.png\", "
                              + "\"cellWidth\": 2, \"cellHeight\": 2, ";
        try (OutputStream output = memory.openWrite(key))
        {
            output.write((header + "\"pivotY\": 2, \"animations\": {\"wave\": {\"frames\": [0, 1], "
                          + "\"frameDuration\": 0.5, \"loop\": \"ping-pong\"}}}").getBytes(StandardCharsets.UTF_8));
        }
        try (OutputStream output = memory.openWrite(broken))
        {
            output.write((header + "\"animations\": {\"wave\": {\"frames\": [2], \"frameDuration\": 0.5, "
                          + "\"loop\": \"loop\"}}}").getBytes(StandardCharsets.UTF_8));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final SheetLoader loader = new SheetLoader(resources);

        final SpriteSheet sheet = loader.load(group, key);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(group, broken));

        assertEquals(2, sheet.getColumns());
        assertEquals(2.0, sheet.getPivotY(), 0.0);
        assertEquals("$.animations.wave.frames[0]", error.getPath());
        assertEquals(1, group.size());
        group.release();
    }

    /**
     * A skeleton read from its file is posed, blended, mirrored and drawn at the places computed by hand for the JVM
     * tests (SkeletonTest, SkeletonPlayerTest), and a bone that is not declared is refused with its position
     * (REQ-SKEL-001 to REQ-SKEL-007).
     *
     * @throws IOException If a resource cannot be written.
     */
    @Test
    public void testSkeleton() throws IOException
    {
        final ResourceKey image = new ResourceKey("images/parts.png");
        final ResourceKey key = new ResourceKey("skeletons/chain.json");
        final ResourceKey broken = new ResourceKey("skeletons/broken.json");
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(image))
        {
            output.write(png(4, 2, 8, GRAY, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0));
        }
        final String bones = "{\"format\": \"lionengine.skeleton\", \"version\": 1, \"sheet\": \"sheets/parts\", "
                             + "\"bones\": [{\"name\": \"a\", \"x\": 10, \"rotation\": 90}, "
                             + "{\"name\": \"b\", \"parent\": \"a\", \"x\": 20, \"rotation\": -90}, "
                             + "{\"name\": \"c\", \"parent\": \"b\", \"y\": 30, \"rotation\": 45}], ";
        try (OutputStream output = memory.openWrite(key))
        {
            output.write((bones + "\"slots\": [{\"name\": \"back\", \"bone\": \"c\", "
                          + "\"attachments\": {\"p\": {\"frame\": 1}}}, "
                          + "{\"name\": \"front\", \"bone\": \"b\", \"attachments\": {\"p\": {\"frame\": 0}}}], "
                          + "\"animations\": {\"turn\": {\"duration\": 0.5, \"loop\": \"once\", "
                          + "\"bones\": {\"b\": [{\"time\": 0}, {\"time\": 0.5, \"rotation\": 90}]}}}}")
                                  .getBytes(StandardCharsets.UTF_8));
        }
        try (OutputStream output = memory.openWrite(broken))
        {
            output.write((bones + "\"slots\": [{\"name\": \"s\", \"bone\": \"d\", "
                          + "\"attachments\": {\"p\": {\"frame\": 0}}}]}").getBytes(StandardCharsets.UTF_8));
        }
        final Resources resources = new Resources(memory);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new Textures()));
        final SkeletonLoader loader = new SkeletonLoader(resources);
        final SkeletonDefinition definition = loader.load(key);
        group.add(definition.getSheets().get(0), image, new SheetGrid(2, 2));
        final Skeleton figure = new Skeleton(definition, group);
        final CommandBuffer commands = new CommandBuffer(320, 180, 4);
        final RenderCommand command = new RenderCommand();
        final DefinitionException error = assertThrows(DefinitionException.class, () -> loader.load(broken));

        figure.setPosition(100.0, 50.0);
        figure.setScale(2.0);
        figure.setMirrored(true);
        assertEquals(80.0, figure.getBoneX("c"), 1.0e-9);
        assertEquals(70.0, figure.getBoneY("c"), 1.0e-9);
        assertEquals(-45.0, figure.getBoneRotation("c"), 1.0e-9);

        figure.getBase().play("turn", 0.25);
        for (int i = 0; i < 30; i++)
        {
            figure.update(1.0 / 60.0);
        }
        figure.render(commands);
        commands.read(0, command);

        assertTrue(figure.getBase().isFinished());
        assertFalse(figure.getBase().isBlending());
        assertEquals(20.0, figure.getBoneX("c"), 1.0e-9);
        assertEquals(10.0, figure.getBoneY("c"), 1.0e-9);
        assertEquals(2, commands.size());
        assertEquals(20.0F, command.getX(), 1.0e-4F);
        assertEquals(10.0F, command.getY(), 1.0e-4F);
        assertEquals(-135.0F, command.getRotation(), 1.0e-4F);
        assertEquals(-2.0F, command.getScaleX(), 0.0F);
        assertEquals(2, command.getSourceX());
        assertEquals("$.slots[0].bone", error.getPath());

        figure.setBoneVisible("b", false);
        commands.clear();
        figure.render(commands);
        assertEquals(0, commands.size());
        group.release();
    }

    /**
     * Returns the class name of the error raised by a truncated image.
     *
     * @param image The image.
     * @param length The length kept.
     * @return The class name of the error, or {@code "none"}.
     */
    private static String rejectedName(byte[] image, int length)
    {
        try
        {
            decode(Arrays.copyOf(image, length));
            return "none";
        }
        catch (final ImageDecodingException | IOException exception)
        {
            return exception.getClass().getName();
        }
    }

    /**
     * Texture store that records the textures alive.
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
