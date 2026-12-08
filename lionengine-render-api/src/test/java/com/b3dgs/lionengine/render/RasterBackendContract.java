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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Contract suite of the raster of an entry: the index maps and the line palettes of a {@link TextureStore} and the
 * pixels of the entries drawn with them (ADR-0245, ADR-0247, REQ-RASTER-001, REQ-RASTER-005).
 *
 * <p>
 * Published in the {@code render-api} test JAR, beside {@link RenderBackendContract}: every backend whose store holds
 * raster resources binds it by extending this class and creating a backend ready to present frames of {@link #WIDTH}
 * by {@link #HEIGHT} pixels on a surface of the same size. The rules of the resources are checked on every binding.
 * The pixels are checked through the capture of the logical frame when the backend draws them ({@link #isDrawn()}):
 * exactly for an opaque texel of an untinted entry at full opacity, and within {@link #getTolerance()} units per
 * channel for a translucent texel, a tint, an alpha or a blend mode, against the formulas of ADR-0196 computed here.
 * </p>
 *
 * <p>
 * The image of the suite has {@value #IMAGE_WIDTH} by {@value #IMAGE_HEIGHT} texels, each of its own color, a few of
 * them transparent. Its <em>art raster</em> gives each texel its own slot and a palette of one line holding the colors
 * of the image: an entry drawn with it shows the image itself, so that its frame tells which texel each pixel shows.
 * The suite then draws the same entry with a palette of {@value #COLORS} colors per line, and checks each pixel
 * against the slot of that texel and the line of the pixel.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class RasterBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 64;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 48;
    /** Width of the image of the suite, in texels. */
    private static final int IMAGE_WIDTH = 6;
    /** Height of the image of the suite, in texels. */
    private static final int IMAGE_HEIGHT = 5;
    /** Texels of the image of the suite. */
    private static final int TEXELS = IMAGE_WIDTH * IMAGE_HEIGHT;
    /** Colors per line of the palette of the suite. */
    private static final int COLORS = 3;
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Alpha of an opaque pixel. */
    private static final int OPAQUE = 0xFF000000;
    /** Color of the frame under the entries. */
    private static final int BACKGROUND = 0xFF406080;
    /** Color step from a texel of the image to the next one: no channel overflows over its texels. */
    private static final int TEXEL_STEP = 0x030507;
    /** One texel in this many is transparent. */
    private static final int TRANSPARENT_EVERY = 7;
    /** Rank of the transparent texel among those. */
    private static final int TRANSPARENT_AT = 3;
    /** Half a pixel. */
    private static final float HALF = 0.5F;
    /** Side of a square of the formula checks, in pixels. */
    private static final int SQUARE = 6;
    /** Side of a cell of the formula checks, in pixels. */
    private static final int CELL = 8;
    /** Modes of the formula checks, one per row of cells. */
    private static final BlendMode[] MODES =
    {
        BlendMode.NORMAL, BlendMode.ADDITIVE, BlendMode.MULTIPLY
    };
    /** Texel of each formula check, one per column of cells: its color is replaced, its alpha kept. */
    private static final int[] TEXEL_COLORS =
    {
        0xFF112233, 0x80112233, 0xFF112233, 0xFF112233, 0xFF112233, 0xC0112233
    };
    /** Tint of each formula check. */
    private static final int[] TINTS =
    {
        CommandBuffer.NO_TINT, CommandBuffer.NO_TINT, 0xFF80C040, 0x80FFFFFF, CommandBuffer.NO_TINT, 0xC0FFA060
    };
    /**
     * Placements of the placement check: the fraction of the position on each axis, the scale on each axis, the pivot
     * on each axis.
     */
    private static final float[][] PLACEMENTS =
    {
        {
            0.0F, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F
        },
        {
            0.0F, 0.0F, -1.0F, 1.0F, 0.0F, 0.0F
        },
        {
            0.0F, 0.0F, 1.0F, -1.0F, 0.0F, 0.0F
        },
        {
            0.5F, 0.5F, 1.0F, 1.0F, 0.0F, 0.0F
        },
        {
            0.25F, 0.75F, 1.0F, 1.0F, 0.0F, 0.0F
        },
        {
            0.75F, 0.25F, 1.0F, 1.0F, 1.5F, 0.5F
        },
        {
            0.5F, 0.0F, 1.0F, 1.0F, 0.5F, 2.0F
        },
        {
            0.5F, 0.5F, -1.0F, 1.0F, 0.0F, 0.0F
        },
        {
            0.5F, 0.5F, 1.0F, -1.0F, 0.0F, 0.0F
        },
        {
            0.25F, 0.5F, -1.0F, -1.0F, 0.0F, 0.0F
        },
        {
            0.0F, 0.5F, 1.0F, 1.0F, 3.0F, 2.5F
        },
        {
            0.5F, 0.75F, -1.0F, 1.0F, 0.0F, 0.0F
        }
    };
    /** Alpha of each formula check. */
    private static final float[] ALPHAS =
    {
        1.0F, 1.0F, 1.0F, 1.0F, 0.5F, 0.75F
    };

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same
     * size, without output filter.
     *
     * @return The backend.
     */
    protected abstract RenderBackend createBackend();

    /**
     * Tells whether the frames the backend captures are the pixels its render commands drew. A binding that records
     * its commands, or runs over a fake graphics library, returns {@code false}: the suite checks the rules of the
     * resources, presents its frames, and the checks of the pixels are then reported as skipped.
     *
     * @return {@code true} by default.
     */
    protected boolean isDrawn()
    {
        return true;
    }

    /**
     * Returns the largest difference per channel of a pixel drawn from a translucent texel, with a tint, an alpha or a
     * blend mode other than {@link BlendMode#NORMAL} (ADR-0196).
     *
     * @return {@code 0} by default, for a CPU backend; a GPU backend returns {@code 2}.
     */
    protected int getTolerance()
    {
        return 0;
    }

    /**
     * Tells whether the backend itself chooses the texel of a pixel whose center falls exactly between two texels, as
     * for an entry drawn texel for pixel at a half pixel. A backend that leaves that choice to the rounding of a
     * device, a GPU, returns {@code false}: such a pixel shows either texel, with and without raster, so the suite
     * does not compare the two drawings there; it still checks that the pixel shows one texel whole
     * ({@link #testRasterBetweenTexels()}).
     *
     * @return {@code true} by default.
     */
    protected boolean isExactBetweenTexels()
    {
        return true;
    }

    /**
     * Tells whether a pixel whose center falls exactly between two texels shows one texel whole: its color, its alpha
     * and its slot from the same texel. A backend that leaves the two lookups to the rounding of a device returns
     * {@code false}, and the case is then reported as skipped: the way of the OpenGL renderer for the devices whose
     * fragment stage has medium precision only.
     *
     * @return {@code true} by default.
     */
    protected boolean isWholeBetweenTexels()
    {
        return true;
    }

    /**
     * Tells whether a placement of {@link #PLACEMENTS} puts pixel centers exactly between two texels: a fraction of
     * one half on an axis.
     *
     * @param placement The placement.
     * @return {@code true} if it does.
     */
    private static boolean isBetweenTexels(float[] placement)
    {
        return Float.compare(placement[0], HALF) == 0 || Float.compare(placement[1], HALF) == 0;
    }

    /**
     * Creates the pixels of the image of the suite.
     *
     * @return The pixels: each texel of its own color, one in {@link #TRANSPARENT_EVERY} transparent.
     */
    private static int[] image()
    {
        final int[] argb = new int[TEXELS];
        for (int i = 0; i < TEXELS; i++)
        {
            final int rgb = (i + 1) * TEXEL_STEP;
            argb[i] = i % TRANSPARENT_EVERY == TRANSPARENT_AT ? rgb : OPAQUE | rgb;
        }
        return argb;
    }

    /**
     * Creates the slots of the image of the suite for the palette of {@link #COLORS} colors.
     *
     * @return The slots: {@code 0} to {@link #COLORS} in turn, so that one texel in four keeps its color.
     */
    private static byte[] slots()
    {
        final byte[] slots = new byte[TEXELS];
        for (int i = 0; i < TEXELS; i++)
        {
            slots[i] = (byte) (i % (COLORS + 1));
        }
        return slots;
    }

    /**
     * Creates the colors of a palette of {@link #COLORS} colors per line.
     *
     * @param lines The number of lines.
     * @return The colors, each different from the others, from the image and from the background.
     */
    private static int[] colors(int lines)
    {
        final int[] rgb = new int[lines * COLORS];
        for (int line = 0; line < lines; line++)
        {
            for (int color = 0; color < COLORS; color++)
            {
                rgb[line * COLORS + color] = (line * 4 + 16) << 16 | (color * 60 + 31) << 8 | (255 - line * 3);
            }
        }
        return rgb;
    }

    /**
     * Creates the art raster of the image of the suite: each texel in its own slot, and one line of its own colors.
     *
     * @param store The texture store.
     * @param image The pixels of the image.
     * @return The index-map handle, then the line-palette handle.
     */
    private static int[] art(TextureStore store, int[] image)
    {
        final byte[] slots = new byte[TEXELS];
        final int[] rgb = new int[TEXELS];
        for (int i = 0; i < TEXELS; i++)
        {
            slots[i] = (byte) (i + 1);
            rgb[i] = image[i] & RGB;
        }
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, TEXELS, slots);
        return new int[]
        {
            indexMap, store.createLinePalette(TEXELS, 1, rgb)
        };
    }

    /**
     * Returns the texel of the image of the suite a color belongs to.
     *
     * @param image The pixels of the image.
     * @param rgb The color.
     * @return The index of the texel, {@code -1} for the background.
     */
    private static int texel(int[] image, int rgb)
    {
        int texel = -1;
        if (rgb != (BACKGROUND & RGB))
        {
            texel = rgb / TEXEL_STEP - 1;
            assertTrue(texel >= 0 && texel < TEXELS, () -> "Not a color of the image: " + hex(rgb));
            assertEquals(image[texel] & RGB, rgb, () -> "Not a color of the image: " + hex(rgb));
        }
        return texel;
    }

    /**
     * Adds the color under the entries: the whole frame, at layer {@code 0}.
     *
     * @param store The texture store.
     * @param commands The commands.
     */
    private static void background(TextureStore store, CommandBuffer commands)
    {
        commands.add(store.create(1, 1, new int[]
        {
            BACKGROUND
        }), 0, 0, 1, 1).scale(WIDTH, HEIGHT);
    }

    /**
     * Returns the text of a color, for a message.
     *
     * @param color The color.
     * @return Its hexadecimal text.
     */
    private static String hex(int color)
    {
        return Integer.toHexString(color);
    }

    /**
     * Computes the color of a frame pixel drawn over the background by the formulas of ADR-0196, rounded half up.
     *
     * @param mode The blend mode.
     * @param rgb The color of the texel, after its raster.
     * @param texelAlpha The alpha of the texel, in {@code [0, 255]}.
     * @param tint The tint of the entry.
     * @param alpha The alpha of the entry.
     * @return The color, {@code 0xRRGGBB}.
     */
    private static int blended(BlendMode mode, int rgb, int texelAlpha, int tint, float alpha)
    {
        final double opacity = texelAlpha / 255.0 * ((tint >>> 24) / 255.0) * alpha;
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8)
        {
            final double target = BACKGROUND >> shift & 0xFF;
            final double source = (rgb >> shift & 0xFF) * (tint >> shift & 0xFF) / 255.0;
            final double value = switch (mode)
            {
                case ADDITIVE -> Math.min(255.0, target + source * opacity);
                case MULTIPLY -> target * (1.0 - opacity + opacity * source / 255.0);
                default -> source * opacity + target * (1.0 - opacity);
            };
            result |= (int) (value + 0.5) << shift;
        }
        return result;
    }

    /**
     * Checks a color within a tolerance per channel.
     *
     * @param expected The expected color.
     * @param actual The color read.
     * @param tolerance The largest difference per channel.
     * @param place The place of the pixel, for the message.
     */
    private static void assertColor(int expected, int actual, int tolerance, String place)
    {
        for (int shift = 0; shift <= 16; shift += 8)
        {
            final int difference = Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF));
            assertTrue(difference <= tolerance, () -> place + ": " + hex(actual & RGB) + ", not " + hex(expected));
        }
    }

    /**
     * Presents the commands and captures the logical frame drawn, skipping the rest of the test when the binding does
     * not draw the pixels it captures.
     *
     * @param backend The backend.
     * @param commands The commands.
     * @return The frame, {@link #WIDTH} times {@link #HEIGHT} values.
     */
    private int[] draw(RenderBackend backend, CommandBuffer commands)
    {
        backend.present(commands);
        Assumptions.assumeTrue(isDrawn(), "The backend does not capture the pixels it draws");
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * Draws the image of the suite as one entry over the background, with a raster.
     *
     * @param backend The backend.
     * @param viewport The viewport of the entry, {@code null} for the frame.
     * @param setup The other fields of the entry.
     * @param texture The texture of the image.
     * @param indexMap The index map.
     * @param linePalette The line palette.
     * @return The frame.
     */
    private int[] drawImage(RenderBackend backend,
                            Viewport viewport,
                            UnaryOperator<CommandBuffer> setup,
                            int texture,
                            int indexMap,
                            int linePalette)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2);
        background(backend.getTextureStore(), commands);
        if (viewport != null)
        {
            commands.setViewport(viewport);
        }
        setup.apply(commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).layer(1)).raster(indexMap, linePalette);
        return draw(backend, commands);
    }

    /**
     * Checks the pixels of the image of the suite drawn as one entry with a palette of {@link #COLORS} colors per
     * line: each pixel of the entry shows, for the texel the art raster shows there, the color of its slot on the line
     * of the pixel, or the color of the texel for the slot {@code 0}; the other pixels show the background.
     *
     * @param lines The number of lines of the palette.
     * @param viewport The viewport of the entry, {@code null} for the frame.
     * @param setup The other fields of the entry.
     * @return The number of pixels the entry covers.
     */
    private int assertRaster(int lines, Viewport viewport, UnaryOperator<CommandBuffer> setup)
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] image = image();
        final byte[] slots = slots();
        final int[] colors = colors(lines);
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image);
        final int[] art = art(store, image);
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots);
        final int linePalette = store.createLinePalette(COLORS, lines, colors);

        final int[] placed = drawImage(backend, viewport, setup, texture, art[0], art[1]);
        final int[] rastered = drawImage(backend, viewport, setup, texture, indexMap, linePalette);

        int covered = 0;
        int replaced = 0;
        for (int i = 0; i < placed.length; i++)
        {
            final int texel = texel(image, placed[i] & RGB);
            int expected = BACKGROUND & RGB;
            if (texel >= 0)
            {
                covered++;
                final int slot = slots[texel];
                final int line = Math.min(i / WIDTH, lines - 1);
                expected = slot == 0 ? image[texel] & RGB : colors[line * COLORS + slot - 1];
                replaced += slot == 0 ? 0 : 1;
            }
            final int pixel = i;
            assertEquals(expected,
                         rastered[i] & RGB,
                         () -> "At " + pixel % WIDTH + ',' + pixel / WIDTH + ": " + hex(rastered[pixel] & RGB));
        }
        assertTrue(replaced > 0 && replaced < covered, "Nothing checked: " + covered);
        return covered;
    }

    /**
     * Index maps and line palettes have positive handles, different from each other and from those of the textures;
     * they can be prepared, updated, and released once or more, after which they are no longer alive.
     */
    @Test
    void testResources()
    {
        final TextureStore store = createBackend().getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image());
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());
        final int linePalette = store.createLinePalette(COLORS, HEIGHT, colors(HEIGHT));
        final int other = store.createLinePalette(COLORS, 1, colors(1));

        assertTrue(indexMap > 0 && linePalette > 0 && other > 0, () -> indexMap + ", " + linePalette + ", " + other);
        assertNotEquals(texture, indexMap);
        assertNotEquals(texture, linePalette);
        assertNotEquals(indexMap, linePalette);
        assertNotEquals(linePalette, other);
        assertNotEquals(CommandBuffer.NO_RASTER, indexMap);

        store.prepare(indexMap);
        store.prepare(linePalette);
        store.update(linePalette);
        store.release(indexMap);
        store.release(indexMap);
        store.release(linePalette);
        store.release(linePalette);

        assertThrows(IllegalArgumentException.class, () -> store.prepare(indexMap));
        assertThrows(IllegalArgumentException.class, () -> store.prepare(linePalette));
        assertThrows(IllegalArgumentException.class, () -> store.update(linePalette));
        store.prepare(texture);
        store.update(other);
    }

    /**
     * An index map with a negative edge, a size that is not positive, a number of colors outside 1 to 255, no slots,
     * too few slots or a slot above its number of colors is refused; nothing is created.
     */
    @Test
    void testIndexMapRefused()
    {
        final TextureStore store = createBackend().getTextureStore();
        final byte[] slots = slots();
        final byte[] above = slots();
        above[TEXELS - 1] = (byte) (COLORS + 1);
        final byte[] unsigned = slots();
        unsigned[0] = (byte) 0xFF;

        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(-1, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, -1, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots));
        assertThrows(IllegalArgumentException.class, () -> store.createIndexMap(0, 0, 0, IMAGE_HEIGHT, COLORS, slots));
        assertThrows(IllegalArgumentException.class, () -> store.createIndexMap(0, 0, IMAGE_WIDTH, 0, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, 0, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, 256, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, null));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT + 1, COLORS, slots));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, above));
        assertThrows(IllegalArgumentException.class,
                     () -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, unsigned));
        assertDoesNotThrow(() -> store.createIndexMap(3, 2, IMAGE_WIDTH, IMAGE_HEIGHT, 255, unsigned));
        assertDoesNotThrow(() -> store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT - 1, COLORS, slots));
    }

    /**
     * A line palette with a number of colors outside 1 to 255, a number of lines that is not positive, no colors or
     * too few colors is refused; nothing is created.
     */
    @Test
    void testLinePaletteRefused()
    {
        final TextureStore store = createBackend().getTextureStore();
        final int[] rgb = colors(HEIGHT);

        assertThrows(IllegalArgumentException.class, () -> store.createLinePalette(0, HEIGHT, rgb));
        assertThrows(IllegalArgumentException.class, () -> store.createLinePalette(256, 1, rgb));
        assertThrows(IllegalArgumentException.class, () -> store.createLinePalette(COLORS, 0, rgb));
        assertThrows(IllegalArgumentException.class, () -> store.createLinePalette(COLORS, -1, rgb));
        assertThrows(IllegalArgumentException.class, () -> store.createLinePalette(COLORS, HEIGHT, null));
        assertThrows(IllegalArgumentException.class, () -> store.createLinePalette(COLORS, HEIGHT + 1, rgb));
        assertDoesNotThrow(() -> store.createLinePalette(COLORS, HEIGHT - 1, rgb));
        assertDoesNotThrow(() -> store.createLinePalette(255, 1, new int[255]));
    }

    /**
     * Only a living line palette can be updated: no handle, an unknown handle, a texture and an index map are
     * refused.
     */
    @Test
    void testUpdateRefused()
    {
        final TextureStore store = createBackend().getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image());
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());

        assertThrows(IllegalArgumentException.class, () -> store.update(CommandBuffer.NO_RASTER));
        assertThrows(IllegalArgumentException.class, () -> store.update(Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> store.update(Integer.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> store.update(texture));
        assertThrows(IllegalArgumentException.class, () -> store.update(indexMap));
    }

    /**
     * A frame whose entries name rasters is presented, whether their resources are alive or not, and an entry cannot
     * be drawn from an index map or a line palette: they are not textures.
     */
    @Test
    void testPresent()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image());
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());
        final int linePalette = store.createLinePalette(COLORS, HEIGHT, colors(HEIGHT));
        final int dead = store.createLinePalette(COLORS, HEIGHT, colors(HEIGHT));
        store.release(dead);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(8.0F, 0.0F).raster(indexMap, dead);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(16.0F, 0.0F).raster(Integer.MAX_VALUE, -1);
        commands.add(indexMap, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(24.0F, 0.0F);
        commands.add(linePalette, 0, 0, COLORS, HEIGHT).position(32.0F, 0.0F);

        assertDoesNotThrow(() -> backend.present(commands));
        final int[] frame = draw(backend, commands);

        for (int i = 0; i < frame.length; i++)
        {
            if (i % WIDTH >= 24)
            {
                assertEquals(BACKGROUND & RGB, frame[i] & RGB, "At " + i % WIDTH + ',' + i / WIDTH);
            }
        }
    }

    /**
     * Each pixel of an entry takes the color of the slot of its texel on its own frame line; a texel of slot
     * {@code 0} keeps its color, and a transparent texel stays transparent whatever its slot (REQ-RASTER-001).
     */
    @Test
    void testRasterLines()
    {
        final int covered = assertRaster(HEIGHT, null, entry -> entry.position(10.0F, 7.0F));

        assertEquals(TEXELS - TEXELS / TRANSPARENT_EVERY, covered);
    }

    /**
     * A mirrored or flipped entry reads the slots of the texels it shows, and its lines stay those of the frame.
     */
    @Test
    void testRasterMirrored()
    {
        final int covered = TEXELS - TEXELS / TRANSPARENT_EVERY;

        assertEquals(covered, assertRaster(HEIGHT, null, entry -> entry.position(20.0F, 9.0F).scale(-1.0F, 1.0F)));
        assertEquals(covered, assertRaster(HEIGHT, null, entry -> entry.position(20.0F, 19.0F).scale(1.0F, -1.0F)));
        assertEquals(covered, assertRaster(HEIGHT, null, entry -> entry.position(30.0F, 29.0F).scale(-1.0F, -1.0F)));
    }

    /**
     * A scaled entry takes the palette line of each frame line it covers: the palette follows the screen, not the
     * texture.
     */
    @Test
    void testRasterScaled()
    {
        final int covered = assertRaster(HEIGHT, null, entry -> entry.position(5.0F, 4.0F).scale(3.0F, 4.0F));

        assertEquals((TEXELS - TEXELS / TRANSPARENT_EVERY) * 12, covered);
    }

    /**
     * A rotated entry takes the palette line of each frame line it covers.
     */
    @Test
    void testRasterRotated()
    {
        final int quarter = assertRaster(HEIGHT,
                                         null,
                                         entry -> entry.position(30.5F, 20.0F).pivot(3.0F, 2.5F).rotation(90.0F));

        assertEquals(TEXELS - TEXELS / TRANSPARENT_EVERY, quarter);
        assertTrue(assertRaster(HEIGHT,
                                null,
                                entry -> entry.position(32.0F, 24.0F)
                                              .pivot(3.0F, 2.5F)
                                              .rotation(37.0F)
                                              .scale(4.0F, -5.0F)) > TEXELS * 15);
    }

    /**
     * Inside a viewport an entry is clipped and offset, and its lines stay those of the frame, counted from its top.
     */
    @Test
    void testRasterViewport()
    {
        final Viewport viewport = new Viewport(12, 10, 20, 14);

        final int covered = assertRaster(HEIGHT, viewport, entry -> entry.position(-3.0F, -2.0F).scale(5.0F, 4.0F));

        assertTrue(covered > 200 && covered <= 20 * 14, () -> String.valueOf(covered));
    }

    /**
     * An entry that passes the edges of the frame is clipped to it.
     */
    @Test
    void testRasterClipped()
    {
        assertTrue(assertRaster(HEIGHT, null, entry -> entry.position(-3.0F, -2.0F)) < TEXELS / 2);
        assertTrue(assertRaster(HEIGHT, null, entry -> entry.position(WIDTH - 3.0F, HEIGHT - 2.0F)) < TEXELS / 2);
        assertTrue(assertRaster(HEIGHT, null, entry -> entry.position(WIDTH - 4.0F, -8.0F).scale(-2.0F, 4.0F)) > 0);
    }

    /**
     * A frame line at or beyond the lines of a palette takes its last line.
     */
    @Test
    void testRasterBeyondLines()
    {
        final int covered = assertRaster(10, null, entry -> entry.position(5.0F, 4.0F).scale(3.0F, 4.0F));

        assertEquals((TEXELS - TEXELS / TRANSPARENT_EVERY) * 12, covered);
    }

    /**
     * An entry drawn with the art raster, whose palette holds the colors of its texels, shows the pixels it shows
     * without raster: a raster moves no pixel of an entry drawn texel for pixel, mirrored or flipped, at a whole
     * position, at a quarter, at a half or at three quarters of a pixel, with or without a pivot. The placements at a
     * half pixel are compared only where the backend chooses the texel of a pixel center that falls between two
     * ({@link #isExactBetweenTexels()}).
     */
    @Test
    void testRasterKeepsPlacement()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] image = image();
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image);
        final int[] art = art(store, image);
        final int[] plain = drawPlacements(backend, texture, CommandBuffer.NO_RASTER, CommandBuffer.NO_RASTER);
        final int[] rastered = drawPlacements(backend, texture, art[0], art[1]);

        for (int i = 0; i < plain.length; i++)
        {
            final int pixel = i;
            assertEquals(plain[i] & RGB, rastered[i] & RGB, () -> "At " + pixel % WIDTH + ',' + pixel / WIDTH);
        }
        assertEquals(image[0] & RGB, plain[2 * WIDTH + 2] & RGB);
    }

    /**
     * A pixel whose center falls exactly between two texels, as for an entry at a half pixel, mirrored or not, or
     * drawn at half its height, shows one texel whole: its color, its alpha and its slot are those of the same texel.
     */
    @Test
    void testRasterBetweenTexels()
    {
        Assumptions.assumeTrue(isWholeBetweenTexels(), "The backend leaves both lookups to the rounding of a device");
        assertTrue(assertRaster(HEIGHT, null, entry -> entry.position(10.5F, 7.5F)) > 0);
        assertTrue(assertRaster(HEIGHT, null, entry -> entry.position(20.5F, 9.5F).scale(-1.0F, 1.0F)) > 0);
        assertTrue(assertRaster(HEIGHT, null, entry -> entry.position(7.0F, 5.0F).scale(1.0F, HALF)) > 0);
    }

    /**
     * Returns the color a texel of the image of the suite shows on a frame line with the palette of {@link #COLORS}
     * colors per line of the suite: the background for a transparent texel, its own color for the slot {@code 0}, the
     * color of its slot on that line otherwise.
     *
     * @param image The pixels of the image.
     * @param slots The slots of the image.
     * @param colors The colors of the palette.
     * @param texel The index of the texel.
     * @param line The frame line.
     * @return The color, {@code 0xRRGGBB}.
     */
    private static int shown(int[] image, byte[] slots, int[] colors, int texel, int line)
    {
        int color = BACKGROUND & RGB;
        if (image[texel] >>> 24 != 0)
        {
            color = slots[texel] == 0 ? image[texel] & RGB : colors[line * COLORS + slots[texel] - 1];
        }
        return color;
    }

    /**
     * Two images of different sizes, each with its own index map, the second one over a part of its texture, drawn in
     * one frame, the first one again after the second: each entry shows the colors of its own raster, whatever the
     * entry drawn before it.
     */
    @Test
    void testRasterTwoImages()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] image = image();
        final byte[] slots = slots();
        final int[] colors = colors(HEIGHT);
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image);
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots);
        final int linePalette = store.createLinePalette(COLORS, HEIGHT, colors);
        final int[] small =
        {
            OPAQUE | 0x101010, OPAQUE | 0x202020, OPAQUE | 0x303030, OPAQUE | 0x404040, OPAQUE | 0x505050,
            OPAQUE | 0x606060
        };
        final byte[] smallSlots =
        {
            1, 0, 2, 3
        };
        final int other = store.create(3, 2, small);
        final int otherMap = store.createIndexMap(1, 0, 2, 2, COLORS, smallSlots);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        background(store, commands);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(2.0F, 2.0F).layer(1);
        commands.raster(indexMap, linePalette);
        commands.add(other, 0, 0, 3, 2).position(20.0F, 2.0F).layer(1).raster(otherMap, linePalette);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(2.0F, 20.0F).layer(1);
        commands.raster(indexMap, linePalette);

        final int[] frame = draw(backend, commands);

        for (int i = 0; i < TEXELS; i++)
        {
            final int texel = i;
            final int x = 2 + i % IMAGE_WIDTH;
            final int y = 2 + i / IMAGE_WIDTH;
            assertEquals(shown(image, slots, colors, i, y), frame[y * WIDTH + x] & RGB, () -> "First, texel " + texel);
            assertEquals(shown(image, slots, colors, i, y + 18),
                         frame[(y + 18) * WIDTH + x] & RGB,
                         () -> "Again, texel " + texel);
        }
        for (int i = 0; i < small.length; i++)
        {
            final int texel = i;
            final int line = 2 + i / 3;
            final int slot = i % 3 == 0 ? 0 : smallSlots[i / 3 * 2 + i % 3 - 1];
            final int expected = slot == 0 ? small[i] & RGB : colors[line * COLORS + slot - 1];
            assertEquals(expected, frame[line * WIDTH + 20 + i % 3] & RGB, () -> "Second, texel " + texel);
        }
    }

    /**
     * A palette of 255 colors, the most a palette holds, replaces each of its slots by its own color on each line: an
     * image of 256 texels, one per slot, drawn texel for pixel, shows exactly the color of each slot on the line of
     * its pixel, and its own color for the slot 0.
     */
    @Test
    void testRasterEveryColor()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int side = 16;
        final int[] grey = new int[side * side];
        final byte[] slots = new byte[grey.length];
        for (int i = 0; i < grey.length; i++)
        {
            grey[i] = OPAQUE | TEXEL_STEP;
            slots[i] = (byte) i;
        }
        final int[] colors = new int[HEIGHT * RasterResources.MAX_COLORS];
        for (int i = 0; i < colors.length; i++)
        {
            final int color = i % RasterResources.MAX_COLORS;
            final int line = i / RasterResources.MAX_COLORS;
            final int red = (color * 97 + line * 31) & 0xFF;
            final int green = (color * 59 + 13) & 0xFF;
            colors[i] = red << 16 | green << 8 | ((color * 193 + 7) & 0xFF);
        }
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2);
        background(store, commands);
        commands.add(store.create(side, side, grey), 0, 0, side, side)
                .position(4.0F, 4.0F)
                .layer(1)
                .raster(store.createIndexMap(0, 0, side, side, RasterResources.MAX_COLORS, slots),
                        store.createLinePalette(RasterResources.MAX_COLORS, HEIGHT, colors));

        final int[] frame = draw(backend, commands);

        for (int i = 0; i < grey.length; i++)
        {
            final int slot = i;
            final int line = 4 + i / side;
            final int expected = i == 0 ? TEXEL_STEP : colors[line * RasterResources.MAX_COLORS + i - 1];
            assertEquals(expected, frame[line * WIDTH + 4 + i % side] & RGB, () -> "Slot " + slot);
        }
        assertEquals(BACKGROUND & RGB, frame[4 * WIDTH + 3] & RGB);
    }

    /**
     * Draws the image of the suite at each placement of {@link #PLACEMENTS}, in cells of the frame.
     *
     * @param backend The backend.
     * @param texture The texture of the image.
     * @param indexMap The index map of the entries, {@link CommandBuffer#NO_RASTER} for none.
     * @param linePalette The line palette of the entries, {@link CommandBuffer#NO_RASTER} for none.
     * @return The frame.
     */
    private int[] drawPlacements(RenderBackend backend, int texture, int indexMap, int linePalette)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, PLACEMENTS.length + 1);
        background(backend.getTextureStore(), commands);
        final boolean exact = isExactBetweenTexels();
        for (int i = 0; i < PLACEMENTS.length; i++)
        {
            final float[] placement = PLACEMENTS[i];
            final float mirrored = placement[2] < 0.0F ? IMAGE_WIDTH : 0.0F;
            final float flipped = placement[3] < 0.0F ? IMAGE_HEIGHT : 0.0F;
            if (exact || !isBetweenTexels(placement))
            {
                commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT)
                        .position(i % 4 * 16 + 2 + mirrored + placement[0] + placement[4],
                                  i / 4 * 12 + 2 + flipped + placement[1] + placement[5])
                        .scale(placement[2], placement[3])
                        .pivot(placement[4], placement[5])
                        .layer(1)
                        .raster(indexMap, linePalette);
            }
        }
        return draw(backend, commands);
    }

    /**
     * An index map covers a rectangle of its texture, and its slots are read at the texels of the texture whatever the
     * source rectangle of the entry: a texel outside the rectangle keeps its color.
     */
    @Test
    void testRasterRectangle()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] image = image();
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image);
        final int[] colors = colors(HEIGHT);
        final byte[] slots =
        {
            1, 2, 3, 3, 2, 1
        };
        final int indexMap = store.createIndexMap(2, 1, 3, 2, COLORS, slots);
        final int linePalette = store.createLinePalette(COLORS, HEIGHT, colors);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2);
        background(store, commands);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(4.0F, 6.0F).raster(indexMap, linePalette);
        commands.add(texture, 1, 1, 4, 3).position(20.0F, 9.0F).raster(indexMap, linePalette);

        final int[] frame = draw(backend, commands);

        for (int y = 0; y < IMAGE_HEIGHT; y++)
        {
            for (int x = 0; x < IMAGE_WIDTH; x++)
            {
                final int texel = y * IMAGE_WIDTH + x;
                final boolean inside = x >= 2 && x < 5 && y >= 1 && y < 3;
                final int slot = inside ? slots[(y - 1) * 3 + x - 2] : 0;
                final boolean opaque = image[texel] >>> 24 != 0;
                final int whole = (6 + y) * WIDTH + 4 + x;
                final int part = (9 + y - 1) * WIDTH + 20 + x - 1;
                assertEquals(expected(image[texel], opaque, slot, colors, 6 + y), frame[whole] & RGB, "At " + texel);
                if (x >= 1 && x < 5 && y >= 1 && y < 4)
                {
                    assertEquals(expected(image[texel], opaque, slot, colors, 9 + y - 1),
                                 frame[part] & RGB,
                                 "Part at " + texel);
                }
            }
        }
    }

    /**
     * Returns the color of a pixel drawn texel for pixel from a texel of the image of the suite.
     *
     * @param argb The texel.
     * @param opaque {@code true} if the texel is opaque, {@code false} if it is transparent.
     * @param slot The slot of the texel.
     * @param colors The colors of the palette.
     * @param line The frame line of the pixel.
     * @return The color, {@code 0xRRGGBB}.
     */
    private static int expected(int argb, boolean opaque, int slot, int[] colors, int line)
    {
        int expected = BACKGROUND & RGB;
        if (opaque)
        {
            expected = slot == 0 ? argb & RGB : colors[line * COLORS + slot - 1];
        }
        return expected;
    }

    /**
     * A translucent texel keeps its alpha: its replaced color is laid over the frame by the formula, also for an entry
     * drawn texel for pixel.
     */
    @Test
    void testRasterTranslucent()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] alphas =
        {
            0x00, 0x01, 0x40, 0x80, 0xC0, 0xFE, 0xFF
        };
        final int[] image = new int[alphas.length];
        final byte[] slots = new byte[alphas.length];
        for (int i = 0; i < alphas.length; i++)
        {
            image[i] = alphas[i] << 24 | 0x112233;
            slots[i] = (byte) (i % 2 + 1);
        }
        final int[] colors = new int[HEIGHT * 2];
        for (int line = 0; line < HEIGHT; line++)
        {
            colors[line * 2] = 0xFF0000 | (line * 5) << 8 | 0x10;
            colors[line * 2 + 1] = 0x00FF00 | (255 - line * 5);
        }
        final int texture = store.create(alphas.length, 1, image);
        final int indexMap = store.createIndexMap(0, 0, alphas.length, 1, 2, slots);
        final int linePalette = store.createLinePalette(2, HEIGHT, colors);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, HEIGHT);
        background(store, commands);
        for (int line = 0; line < HEIGHT; line++)
        {
            final float x = line % 2 == 0 ? 3.0F : 20.0F;
            commands.add(texture, 0, 0, alphas.length, 1)
                    .position(x, (float) line)
                    .scale(line % 2 == 0 ? 1.0F : -1.0F, 1.0F)
                    .layer(1)
                    .raster(indexMap, linePalette);
        }

        final int[] frame = draw(backend, commands);

        for (int line = 0; line < HEIGHT; line++)
        {
            for (int i = 0; i < alphas.length; i++)
            {
                final int x = line % 2 == 0 ? 3 + i : 20 - 1 - i;
                final int color = colors[line * 2 + i % 2];
                final int expected = blended(BlendMode.NORMAL, color, alphas[i], CommandBuffer.NO_TINT, 1.0F);
                final int tolerance = alphas[i] == 255 || alphas[i] == 0 ? 0 : getTolerance();
                assertColor(expected, frame[line * WIDTH + x], tolerance, "Alpha " + alphas[i] + " on line " + line);
            }
        }
    }

    /**
     * After the raster, the tint, the alpha and the blend mode of the entry apply by the formulas of ADR-0196, with
     * the replaced color as the color of the texel and the alpha of the texel kept.
     */
    @Test
    void testRasterFormulas()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] colors = new int[HEIGHT];
        for (int line = 0; line < HEIGHT; line++)
        {
            colors[line] = (255 - line * 4) << 16 | 0x8000 | (line * 5 + 3);
        }
        final int indexMap = store.createIndexMap(0, 0, 1, 1, 1, new byte[]
        {
            1
        });
        final int linePalette = store.createLinePalette(1, HEIGHT, colors);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        for (int column = 0; column < TEXEL_COLORS.length; column++)
        {
            final int texture = store.create(1, 1, new int[]
            {
                TEXEL_COLORS[column]
            });
            for (int row = 0; row < MODES.length; row++)
            {
                commands.add(texture, 0, 0, 1, 1)
                        .position(column * CELL + 1.0F, row * CELL + 1.0F)
                        .scale(SQUARE, SQUARE)
                        .layer(1)
                        .tint(TINTS[column])
                        .alpha(ALPHAS[column])
                        .blend(MODES[row])
                        .raster(indexMap, linePalette);
            }
        }

        final int[] frame = draw(backend, commands);

        for (int row = 0; row < MODES.length; row++)
        {
            for (int column = 0; column < TEXEL_COLORS.length; column++)
            {
                assertSquare(frame, colors, column, row);
            }
        }
        assertEquals(BACKGROUND & RGB, frame[0] & RGB);
        assertEquals(BACKGROUND & RGB, frame[(MODES.length * CELL + 1) * WIDTH + 1] & RGB);
    }

    /**
     * Checks the pixels of a square of the formula checks.
     *
     * @param frame The frame.
     * @param colors The colors of the palette, one per line.
     * @param column The column of the cell.
     * @param row The row of the cell.
     */
    private void assertSquare(int[] frame, int[] colors, int column, int row)
    {
        final boolean exact = MODES[row] == BlendMode.NORMAL && column == 0;
        for (int y = row * CELL + 1; y < row * CELL + 1 + SQUARE; y++)
        {
            final int expected = blended(MODES[row],
                                         colors[y],
                                         TEXEL_COLORS[column] >>> 24,
                                         TINTS[column],
                                         ALPHAS[column]);
            for (int x = column * CELL + 1; x < column * CELL + 1 + SQUARE; x++)
            {
                assertColor(expected,
                            frame[y * WIDTH + x],
                            exact ? 0 : getTolerance(),
                            MODES[row] + " of the check " + column + " at " + x + ',' + y);
            }
        }
    }

    /**
     * An entry whose index map or line palette is missing, released, of another kind or unknown, or whose two
     * resources do not have the same number of colors, is drawn without raster (REQ-RASTER-001).
     */
    @Test
    void testRasterNotApplied()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image());
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());
        final int linePalette = store.createLinePalette(COLORS, HEIGHT, colors(HEIGHT));
        final int fewer = store.createLinePalette(COLORS - 1, HEIGHT, colors(HEIGHT));
        final int deadMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());
        final int deadPalette = store.createLinePalette(COLORS, HEIGHT, colors(HEIGHT));
        store.release(deadMap);
        store.release(deadPalette);
        final int[][] rasters =
        {
            {
                CommandBuffer.NO_RASTER, CommandBuffer.NO_RASTER
            },
            {
                indexMap, CommandBuffer.NO_RASTER
            },
            {
                CommandBuffer.NO_RASTER, linePalette
            },
            {
                indexMap, fewer
            },
            {
                deadMap, linePalette
            },
            {
                indexMap, deadPalette
            },
            {
                texture, linePalette
            },
            {
                indexMap, texture
            },
            {
                linePalette, indexMap
            },
            {
                Integer.MAX_VALUE, Integer.MIN_VALUE
            }
        };
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, rasters.length + 1);
        background(store, commands);
        for (int i = 0; i < rasters.length; i++)
        {
            commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT)
                    .position(i % 5 * 10.0F + 2.0F, i / 5 * 10.0F + 3.0F)
                    .layer(1)
                    .raster(rasters[i][0], rasters[i][1]);
        }

        final int[] frame = draw(backend, commands);

        for (int i = 1; i < rasters.length; i++)
        {
            for (int texel = 0; texel < TEXELS; texel++)
            {
                final int x = texel % IMAGE_WIDTH;
                final int y = texel / IMAGE_WIDTH;
                assertEquals(frame[(3 + y) * WIDTH + 2 + x] & RGB,
                             frame[(i / 5 * 10 + 3 + y) * WIDTH + i % 5 * 10 + 2 + x] & RGB,
                             "Entry " + i + " at " + x + ',' + y);
            }
        }
        assertEquals(image()[0] & RGB, frame[3 * WIDTH + 2] & RGB);
    }

    /**
     * The colors written into the array of a line palette are drawn from the present that follows its update.
     */
    @Test
    void testRasterUpdate()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] colors = colors(HEIGHT);
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image());
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());
        final int linePalette = store.createLinePalette(COLORS, HEIGHT, colors);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 2);
        background(store, commands);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(8.0F, 5.0F).raster(indexMap, linePalette);
        final int first = draw(backend, commands)[5 * WIDTH + 9] & RGB;

        colors[5 * COLORS] = 0x123456;
        store.update(linePalette);
        final int second = draw(backend, commands)[5 * WIDTH + 9] & RGB;
        store.update(linePalette);
        final int third = draw(backend, commands)[5 * WIDTH + 9] & RGB;

        assertEquals(colors(HEIGHT)[5 * COLORS], first);
        assertEquals(0x123456, second);
        assertEquals(0x123456, third);
    }

    /**
     * A raster belongs to the entry that names it: two entries of one texture and one index map take the colors of
     * their own line palettes, and an entry without raster between them keeps the colors of its texels.
     */
    @Test
    void testRasterPerEntry()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final int[] image = image();
        final int[] colors = colors(HEIGHT);
        final int[] others = new int[colors.length];
        for (int i = 0; i < others.length; i++)
        {
            others[i] = colors[i] ^ RGB;
        }
        final int texture = store.create(IMAGE_WIDTH, IMAGE_HEIGHT, image);
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, IMAGE_HEIGHT, COLORS, slots());
        final int first = store.createLinePalette(COLORS, HEIGHT, colors);
        final int second = store.createLinePalette(COLORS, HEIGHT, others);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        background(store, commands);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(4.0F, 20.0F).raster(indexMap, first);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(14.0F, 20.0F);
        commands.add(texture, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT).position(24.0F, 20.0F).raster(indexMap, second);

        final int[] frame = draw(backend, commands);

        final int line = 20 * WIDTH;
        assertEquals(colors[20 * COLORS], frame[line + 5] & RGB);
        assertEquals(image[1] & RGB, frame[line + 15] & RGB);
        assertEquals(others[20 * COLORS], frame[line + 25] & RGB);
        assertEquals(image[0] & RGB, frame[line + 4] & RGB);
        assertEquals(image[0] & RGB, frame[line + 24] & RGB);
    }
}
