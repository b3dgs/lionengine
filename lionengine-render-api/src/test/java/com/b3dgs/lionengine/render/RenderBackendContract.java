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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Contract suite of {@link RenderBackend} and its {@link TextureStore} (ADR-0026, ADR-0045, ADR-0047, ADR-0064,
 * ADR-0131, ADR-0135, ADR-0196, ADR-0197, ADR-0199, ADR-0209, REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-015,
 * REQ-SPRITE-016, REQ-SPRITE-017, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-006, REQ-FILTER-007, REQ-FILTER-009, REQ-FE-004).
 *
 * <p>
 * Published in the {@code render-api} test JAR: every backend binds it by extending this class and creating a backend
 * ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same size. What a backend
 * draws is checked by its own tests; this suite checks what every backend shares, the rules of the frame capture
 * (ADR-0199), and the pixels of the blend modes, of the drawn primitives of {@link Shapes} and of the effect and
 * lighting stages and of the normal maps (ADR-0209) read through the capture when the backend draws pixels ({@link #isCaptured()}, {@link #isDrawn()}). A GPU
 * backend reads the shaders of the suite, {@link #FRAGMENT_SHADER} (an opaque white), {@link #INVERT_SHADER},
 * {@link #VERTEX_SHADER} and {@link #LIBRETRO_SHADER}, from the resources it is created with.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class RenderBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Fragment shader of the custom filters of the suite. */
    protected static final ResourceKey FRAGMENT_SHADER = new ResourceKey("shaders/test.frag");
    /** Vertex shader of the custom filters of the suite. */
    protected static final ResourceKey VERTEX_SHADER = new ResourceKey("shaders/test.vert");
    /** Libretro GLSL file of the passes of the suite, holding both stages. */
    protected static final ResourceKey LIBRETRO_SHADER = new ResourceKey("shaders/test.glsl");
    /**
     * Fragment shader of the effect checks: the colors of {@code u_source} at {@code v_texCoord} inverted, opaque,
     * {@code gl_FragColor = vec4(vec3(1.0) - texture2D(u_source, v_texCoord).rgb, 1.0)}.
     */
    protected static final ResourceKey INVERT_SHADER = new ResourceKey("shaders/invert.frag");
    /** Parameter of the custom filters of the suite. */
    private static final FilterParameter STRENGTH = new FilterParameter("strength", 0.5F, 0.0F, 1.0F);
    /** Second parameter of the custom filters of the suite. */
    private static final FilterParameter OFFSET = new FilterParameter("offset", 0.0F, -2.0F, 2.0F);
    /** Mask of the color channels of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Side of a cell of the blend checks, in pixels: an entry of {@link #SQUARE} pixels in its middle. */
    private static final int CELL = 16;
    /** Textures made one after the other. */
    private static final int ROUNDS = 100;
    /** Side of an entry of the blend checks, in pixels. */
    private static final int SQUARE = 8;
    /** Color of the frame under the entries of the blend checks. */
    private static final int DESTINATION = 0xFF406080;
    /** Mid-grey, opaque. */
    private static final int GREY = 0xFF808080;
    /** Half-transparent orange. */
    private static final int HALF_ORANGE = 0x80FF8000;
    /** Opaque red, at the top-left corner of the layout check. */
    private static final int RED = 0xFFFF0000;
    /** Opaque sky blue, at the bottom-right corner of the layout check. */
    private static final int SKY = 0xFF0080FF;
    /** Opaque black, the color of a cleared frame. */
    private static final int BLACK = 0xFF000000;
    /** {@link #DESTINATION} inverted. */
    private static final int INVERTED = 0xBF9F7F;
    /** Opaque white, the output of {@link #FRAGMENT_SHADER}. */
    private static final int WHITE = 0xFFFFFF;
    /** Value a capture must not write. */
    private static final int SENTINEL = 0x12345678;
    /** Modes of the blend checks, one per row. */
    private static final BlendMode[] MODES =
    {
        BlendMode.NORMAL, BlendMode.ADDITIVE, BlendMode.MULTIPLY
    };
    /** Sources of the blend checks, one per column: white, mid-grey, half-transparent orange, mid-grey faded. */
    private static final int[] SOURCES =
    {
        0xFFFFFFFF, GREY, HALF_ORANGE, GREY
    };
    /** Alpha of the entry of each source. */
    private static final float[] SOURCE_ALPHAS =
    {
        1.0F, 1.0F, 1.0F, 0.5F
    };
    /**
     * Frame colors of each mode (row) and source (column) over {@link #DESTINATION}, by the formulas of
     * {@link BlendMode} rounded half up (ADR-0196).
     */
    private static final int[][] BLENDED =
    {
        {
            0xFFFFFF, 0x808080, 0xA07040, 0x607080
        },
        {
            0xFFFFFF, 0xC0E0FF, 0xC0A080, 0x80A0C0
        },
        {
            0x406080, 0x203040, 0x404840, 0x304860
        }
    };

    /** Largest difference per channel of a lit pixel on a GPU backend (ADR-0209, the tolerance of ADR-0196). */
    private static final int GPU_LIGHT_TOLERANCE = 2;
    /** Ambient color of the lighting checks. */
    private static final int AMBIENT = 0x404040;
    /**
     * Lights of the formula check, in logical-frame pixels: x, y, radius, color, intensity. A white light, a light of
     * intensity 2, and two lights at the same place whose sum is clamped in red and green, not in blue.
     */
    private static final double[][] LIGHTS =
    {
        {
            40.5, 40.5, 16.0, 0xFF8040, 1.0
        },
        {
            120.5, 40.5, 16.0, 0x604020, 2.0
        },
        {
            200.5, 40.5, 16.0, 0xC0C020, 1.0
        },
        {
            200.5, 40.5, 16.0, 0x80FF30, 1.0
        }
    };
    /** Flat normal: toward the viewer. */
    private static final int NORMAL_FLAT = 0xFF8080FF;
    /** Normal facing the right of the image. */
    private static final int NORMAL_RIGHT = 0xFFFF8080;
    /** Side of the normal-mapped entries, in pixels. */
    private static final int MAPPED = 64;
    /** Radius of the lights of the normal-map checks. */
    private static final float NORMAL_RADIUS = 24.0F;
    /** Height of the lights of the normal-map checks: half their radius, the default. */
    private static final double NORMAL_HEIGHT = 12.0;
    /** Pixels of the formula check: centers of the lights, at half a radius, beyond a radius, far from every light. */
    private static final int[][] LIT_PIXELS =
    {
        {
            40, 40
        },
        {
            48, 40
        },
        {
            40, 44
        },
        {
            40, 60
        },
        {
            120, 40
        },
        {
            200, 40
        },
        {
            205, 37
        },
        {
            300, 200
        }
    };

    /** Color of the shapes checked: opaque green, whose channels every tint keeps exactly. */
    private static final int SHAPE = 0xFF00FF00;
    /** Translucent color of the shapes checked. */
    private static final int HALF_SHAPE = 0x8020C0FF;
    /** Filled rectangle checked: x, y, width, height. */
    private static final double[] FILLED_RECTANGLE =
    {
        10.0, 10.0, 12.0, 8.0
    };
    /** Rectangle outline checked: x, y, width, height, line width. */
    private static final double[] OUTLINE =
    {
        30.25, 10.6, 14.5, 11.2, 2.0
    };
    /** Filled circle checked: x, y, radius. */
    private static final double[] DISC =
    {
        70.0, 20.0, 9.5
    };
    /** Circle outline checked: x, y, radius, line width. */
    private static final double[] RING =
    {
        100.5, 20.5, 10.0, 2.5
    };
    /** Lines checked, horizontal, vertical and diagonal: x1, y1, x2, y2, width. */
    private static final double[][] LINES =
    {
        {
            120.0, 15.5, 150.0, 15.5, 1.0
        },
        {
            160.3, 8.0, 160.3, 30.0, 3.0
        },
        {
            180.2, 30.3, 215.7, 9.1, 2.2
        },
        {
            230.6, 6.4, 241.9, 33.3, 1.0
        }
    };

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same
     * size, without output filter.
     *
     * @return The backend.
     */
    protected abstract RenderBackend createBackend();

    /**
     * Tells which implementation of a custom filter the backend runs (ADR-0064).
     *
     * @return {@code true} for a GPU backend, which needs the fragment shader; {@code false} for a CPU backend, which
     *         needs the {@link CpuFilter}.
     */
    protected abstract boolean isGpu();

    /**
     * Tells whether the backend implements {@link RenderBackend#capture(FrameSource, int[])} (ADR-0199). A backend that
     * draws no pixel keeps the default method, which throws {@link UnsupportedOperationException}: its binding returns
     * {@code false}, the suite checks that refusal, and the checks of the pixels are then reported as skipped.
     *
     * @return {@code true} by default.
     */
    protected boolean isCaptured()
    {
        return true;
    }

    /**
     * Tells whether the backend counts its draw calls ({@link RenderBackend#getDrawCalls()}, ADR-0215). A backend that
     * draws nothing keeps the default method, which returns {@code -1}: its binding returns {@code false}, and the
     * suite checks that value.
     *
     * @return {@code true} by default.
     */
    protected boolean isCounted()
    {
        return true;
    }

    /**
     * Tells whether the frames the backend captures are the pixels its render commands drew. A binding over a fake
     * graphics library, which captures without drawing, returns {@code false}: the suite checks the rules of the
     * capture, and the checks of the pixels are then reported as skipped.
     *
     * @return {@code true} by default.
     */
    protected boolean isDrawn()
    {
        return true;
    }

    /**
     * Presents the commands and captures the logical frame drawn, skipping the rest of the test when the binding does
     * not capture drawn pixels.
     *
     * @param backend The backend.
     * @param commands The commands.
     * @return The frame, {@link #WIDTH} times {@link #HEIGHT} values.
     */
    private int[] presentAndRead(RenderBackend backend, CommandBuffer commands)
    {
        backend.present(commands);
        Assumptions.assumeTrue(isCaptured() && isDrawn(), "The backend does not capture the pixels it draws");
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * Creates a texture of one pixel.
     *
     * @param store The texture store.
     * @param argb The pixel.
     * @return The texture handle.
     */
    private static int texture(TextureStore store, int argb)
    {
        return store.create(1, 1, new int[]
        {
            argb
        });
    }

    /**
     * Adds the color under the blend checks: the whole frame, at layer {@code 0}.
     *
     * @param store The texture store.
     * @param commands The commands.
     */
    private static void background(TextureStore store, CommandBuffer commands)
    {
        commands.add(texture(store, DESTINATION), 0, 0, 1, 1).scale(WIDTH, HEIGHT);
    }

    /**
     * Adds an entry of {@link #SQUARE} pixels in the middle of a cell, at layer {@code 1}.
     *
     * @param commands The commands.
     * @param texture The texture of one pixel.
     * @param column The column of the cell.
     * @param row The row of the cell.
     * @return The commands, to set the other fields of the entry.
     */
    private static CommandBuffer square(CommandBuffer commands, int texture, int column, int row)
    {
        final int margin = (CELL - SQUARE) / 2;
        final int x = column * CELL + margin;
        final int y = row * CELL + margin;
        return commands.add(texture, 0, 0, 1, 1).position((float) x, (float) y).scale(SQUARE, SQUARE).layer(1);
    }

    /**
     * Returns the color at the center of a cell.
     *
     * @param frame The frame.
     * @param column The column of the cell.
     * @param row The row of the cell.
     * @return The color, {@code 0xRRGGBB}.
     */
    private static int pixel(int[] frame, int column, int row)
    {
        final int half = CELL / 2;
        return frame[(row * CELL + half) * WIDTH + column * CELL + half] & RGB;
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
     * Creates the pixels of a texture.
     *
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @return Opaque pixels, each a different color.
     */
    private static int[] pixels(int width, int height)
    {
        final int[] argb = new int[width * height];
        for (int i = 0; i < argb.length; i++)
        {
            argb[i] = 0xFF000000 | i;
        }
        return argb;
    }

    /**
     * Created textures have distinct positive handles, never {@link CommandBuffer#NO_NORMAL_MAP}; they can be prepared,
     * and released once or more.
     */
    @Test
    void testTextures()
    {
        final TextureStore store = createBackend().getTextureStore();
        assertNotNull(store);

        final int first = store.create(2, 3, pixels(2, 3));
        final int second = store.create(1, 1, pixels(1, 1));
        assertNotEquals(first, second);
        assertTrue(first > 0 && second > 0, () -> first + ", " + second);

        store.prepare(first);
        store.release(first);
        store.release(first);
        assertThrows(IllegalArgumentException.class, () -> store.prepare(first));
        store.prepare(second);
    }

    /**
     * A released handle stays dead: it is not given again to the next textures, and releasing it again leaves them
     * alive (ADR-0641).
     */
    @Test
    void testReleasedHandles()
    {
        final TextureStore store = createBackend().getTextureStore();
        final int[] one = numbered(1, 1);
        final Set<Integer> given = new HashSet<>();
        for (int i = 0; i < ROUNDS; i++)
        {
            final int texture = store.create(1, 1, one);
            assertTrue(given.add(Integer.valueOf(texture)), () -> "Given twice: " + texture);
            store.release(texture);
        }
        final int last = store.create(1, 1, one);

        for (final Integer released : given)
        {
            store.release(released.intValue());
        }

        assertFalse(given.contains(Integer.valueOf(last)));
        assertDoesNotThrow(() -> store.prepare(last));
    }

    /**
     * A texture made from a source is a texture as any other, and invalid sizes, sources and pixels are refused
     * (ADR-0641, REQ-SPRITE-024).
     */
    @Test
    void testTextureFromSource()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final Source source = new Source(new int[]
        {
            RED
        });

        final int texture = store.createFrom(1, 1, source);
        store.prepare(texture);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        commands.add(texture, 0, 0, 1, 1);
        backend.present(commands);

        assertTrue(source.reads > 0, "The pixels were never asked");
        if (isCaptured() && isDrawn())
        {
            final int[] frame = new int[WIDTH * HEIGHT];
            backend.capture(FrameSource.LOGICAL, frame);
            assertEquals(RED, frame[0], () -> hex(frame[0]));
        }
        store.release(texture);
        assertThrows(IllegalArgumentException.class, () -> store.prepare(texture));
        assertThrows(IllegalArgumentException.class, () -> store.createFrom(0, 1, source));
        assertThrows(IllegalArgumentException.class, () -> store.createFrom(1, 0, source));
        assertThrows(IllegalArgumentException.class, () -> store.createFrom(1, 1, null));
    }

    /**
     * A texture larger than what a backend gives at once to a graphics card shows each of its rows at its place
     * (ADR-0641): one pixel of each of its columns and rows drawn is its own color.
     */
    @Test
    void testLargeTexture()
    {
        Assumptions.assumeTrue(isCaptured() && isDrawn(), "The backend draws no pixel");
        final RenderBackend backend = createBackend();
        final int side = 1030;
        final int texture = backend.getTextureStore().create(side, side, numbered(side, side));
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, HEIGHT);
        for (int y = 0; y < HEIGHT; y++)
        {
            commands.add(texture, side - WIDTH, row(y, side), WIDTH, 1).position(0.0F, (float) y);
        }

        backend.present(commands);

        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        for (int i = 0; i < frame.length; i++)
        {
            final int expected = BLACK | row(i / WIDTH, side) * side + side - WIDTH + i % WIDTH;
            assertEquals(expected, frame[i], "Pixel " + i);
        }
    }

    /**
     * Returns opaque pixels whose color is their index.
     *
     * @param width The width.
     * @param height The height.
     * @return The pixels.
     */
    private static int[] numbered(int width, int height)
    {
        final int[] pixels = new int[width * height];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = BLACK | i;
        }
        return pixels;
    }

    /**
     * Returns the row of the large texture drawn on a line of the frame, spread over its whole height.
     *
     * @param line The line.
     * @param side The height of the texture.
     * @return The row.
     */
    private static int row(int line, int side)
    {
        return line * (side - 1) / (HEIGHT - 1);
    }

    /**
     * Source of a texture, which counts how often its pixels are asked.
     */
    private static final class Source implements PixelSource
    {
        /** The pixels. */
        private final int[] pixels;
        /** Number of times the pixels were asked. */
        private int reads;

        /**
         * Creates the source.
         *
         * @param pixels The pixels.
         */
        private Source(int[] pixels)
        {
            this.pixels = pixels;
        }

        @Override
        public int[] getPixels()
        {
            reads++;
            return pixels;
        }

        @Override
        public void dropPixels()
        {
            // They are constant here.
        }
    }

    /**
     * Invalid texture data and unknown handles are rejected; releasing an unknown handle has no effect.
     */
    @Test
    void testInvalidTextures()
    {
        final TextureStore store = createBackend().getTextureStore();
        final int[] one = pixels(1, 1);
        final int[] tooShort = pixels(1, 3);

        assertThrows(IllegalArgumentException.class, () -> store.create(0, 1, one));
        assertThrows(IllegalArgumentException.class, () -> store.create(1, 0, one));
        assertThrows(IllegalArgumentException.class, () -> store.create(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> store.create(2, 2, tooShort));
        assertThrows(IllegalArgumentException.class, () -> store.prepare(Integer.MIN_VALUE));
        assertDoesNotThrow(() -> store.release(Integer.MIN_VALUE));
    }

    /**
     * {@code NONE} is always implemented; a {@code null} filter is rejected.
     */
    @Test
    void testFilters()
    {
        final RenderBackend backend = createBackend();

        assertTrue(backend.isSupported(OutputFilter.NONE));
        assertThrows(IllegalArgumentException.class, () -> backend.isSupported(null));
    }

    /**
     * A custom filter is refused when it is {@code null}, has no identifier, a standard identifier, or the identifier
     * of a filter already registered (ADR-0064).
     */
    @Test
    void testRegisterRefused()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter glow = new OutputFilter("game:glow", FilterKind.POST);
        final TestFilter first = new TestFilter(glow, true, true);
        final TestFilter same = new TestFilter(new OutputFilter("game:glow", FilterKind.SCALING), true, true);
        final TestFilter anonymous = new TestFilter(null, true, true);
        final TestFilter standard = new TestFilter(OutputFilter.CRT, true, true);
        final TestFilter engineId = new TestFilter(new OutputFilter("lionengine:crt", FilterKind.SCALING), true, true);
        backend.register(first);

        assertThrows(IllegalArgumentException.class, () -> backend.register(null));
        assertThrows(IllegalArgumentException.class, () -> backend.register(anonymous));
        assertThrows(IllegalArgumentException.class, () -> backend.register(standard));
        assertThrows(IllegalArgumentException.class, () -> backend.register(engineId));
        assertThrows(IllegalArgumentException.class, () -> backend.register(same));
        assertThrows(IllegalArgumentException.class, () -> backend.register(first));
    }

    /**
     * A registered custom filter is supported only with the implementation the backend runs; an unregistered one
     * never is (ADR-0033, ADR-0064, REQ-FILTER-003).
     */
    @Test
    void testRegisteredImplementations()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter cpu = new OutputFilter("game:cpu", FilterKind.POST);
        final OutputFilter gpu = new OutputFilter("game:gpu", FilterKind.POST);
        final OutputFilter both = new OutputFilter("game:both", FilterKind.SCALING);
        assertFalse(backend.isSupported(cpu));

        backend.register(new TestFilter(cpu, false, true));
        backend.register(new TestFilter(gpu, true, false));
        backend.register(new TestFilter(both, true, true));

        assertEquals(!isGpu(), backend.isSupported(cpu));
        assertEquals(isGpu(), backend.isSupported(gpu));
        assertTrue(backend.isSupported(both));
        assertFalse(backend.isSupported(new OutputFilter("game:unknown", FilterKind.POST)));
    }

    /**
     * A custom filter without any implementation is refused and not registered: neither a fragment shader, nor passes,
     * nor a {@link CpuFilter}, a vertex shader alone being none (ADR-0460).
     */
    @Test
    void testRegisterWithoutImplementation()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter neither = new OutputFilter("game:neither", FilterKind.POST);
        final TestFilter none = new TestFilter(neither, false, false);
        final TestFilter vertexOnly = new TestFilter(neither, null, VERTEX_SHADER, null, List.of(STRENGTH));

        assertThrows(IllegalArgumentException.class, () -> backend.register(none));
        assertThrows(IllegalArgumentException.class, () -> backend.register(vertexOnly));
        assertFalse(backend.isSupported(neither));
        assertEquals(Collections.emptyList(), backend.getParameters(neither));

        backend.register(new TestFilter(neither, true, true));

        assertTrue(backend.isSupported(neither));
    }

    /**
     * A vertex shader is used with the fragment shader on a GPU backend; a CPU backend runs the {@link CpuFilter} only
     * and skips a filter without one, whatever its shaders (ADR-0131, REQ-FILTER-006).
     */
    @Test
    void testVertexStage()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter shaders = new OutputFilter("game:shaders", FilterKind.POST);
        final OutputFilter all = new OutputFilter("game:all", FilterKind.SCALING);

        backend.register(new TestFilter(shaders, FRAGMENT_SHADER, VERTEX_SHADER, null, List.of()));
        backend.register(new TestFilter(all, FRAGMENT_SHADER, VERTEX_SHADER, TestFilter::copy, List.of()));

        assertEquals(isGpu(), backend.isSupported(shaders));
        assertTrue(backend.isSupported(all));
    }

    /**
     * The standard CRT declares its parameters on every backend, each at its default until set; a value is kept, and a
     * value outside the range, {@code NaN}, an unknown name or a filter without that parameter is refused without
     * change (ADR-0131, REQ-FILTER-005).
     */
    @Test
    void testStandardParameters()
    {
        final RenderBackend backend = createBackend();
        final String scanline = FilterParameter.CRT_SCANLINE.name();

        assertEquals(FilterParameter.standard(OutputFilter.CRT), backend.getParameters(OutputFilter.CRT));
        for (final FilterParameter parameter : backend.getParameters(OutputFilter.CRT))
        {
            assertEquals(parameter.defaultValue(), backend.getParameter(OutputFilter.CRT, parameter.name()));
        }
        backend.setParameter(OutputFilter.CRT, scanline, 0.75F);
        backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name(), 1.0F);

        assertEquals(0.75F, backend.getParameter(OutputFilter.CRT, scanline));
        assertEquals(1.0F, backend.getParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name()));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(OutputFilter.CRT, scanline, 1.5F));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(OutputFilter.CRT, scanline, -0.1F));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(OutputFilter.CRT, scanline, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(OutputFilter.CRT, "unknown", 0.0F));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(null, scanline, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(OutputFilter.NONE, scanline, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> backend.getParameter(OutputFilter.CRT, "unknown"));
        assertThrows(IllegalArgumentException.class, () -> backend.getParameter(null, scanline));
        assertThrows(IllegalArgumentException.class, () -> backend.getParameters(null));
        assertEquals(0.75F, backend.getParameter(OutputFilter.CRT, scanline));
        assertEquals(Collections.emptyList(), backend.getParameters(OutputFilter.NONE));
        assertEquals(Collections.emptyList(), backend.getParameters(OutputFilter.BILINEAR));
    }

    /**
     * A registered custom filter declares its parameters whatever its implementations, under its identifier and kind;
     * a CPU backend gives the values to the {@link CpuFilter}, each default at the registration then each change
     * (ADR-0131, REQ-FILTER-005).
     */
    @Test
    void testCustomParameters()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter glow = new OutputFilter("game:glow", FilterKind.POST);
        final OutputFilter gpuOnly = new OutputFilter("game:gpu-only", FilterKind.POST);
        final List<String> received = new ArrayList<>();
        final CpuFilter cpu = new CpuFilter()
        {
            @Override
            public void apply(int[] source, int sw, int sh, int[] target, int tw, int th)
            {
                TestFilter.copy(source, sw, sh, target, tw, th);
            }

            @Override
            public void setParameter(String name, float value)
            {
                received.add(name + "=" + value);
            }
        };
        assertEquals(Collections.emptyList(), backend.getParameters(glow));

        backend.register(new TestFilter(glow, FRAGMENT_SHADER, null, cpu, List.of(STRENGTH, OFFSET)));
        backend.register(new TestFilter(gpuOnly, FRAGMENT_SHADER, VERTEX_SHADER, null, List.of(STRENGTH)));

        assertEquals(List.of(STRENGTH, OFFSET), backend.getParameters(glow));
        assertEquals(List.of(STRENGTH), backend.getParameters(gpuOnly));
        assertEquals(Collections.emptyList(),
                     backend.getParameters(new OutputFilter("game:glow", FilterKind.SCALING)));
        assertEquals(0.5F, backend.getParameter(glow, "strength"));
        assertEquals(0.0F, backend.getParameter(glow, "offset"));

        backend.setParameter(glow, "offset", -2.0F);
        backend.setParameter(gpuOnly, "strength", 1.0F);

        assertEquals(-2.0F, backend.getParameter(glow, "offset"));
        assertEquals(0.5F, backend.getParameter(glow, "strength"));
        assertEquals(1.0F, backend.getParameter(gpuOnly, "strength"));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(glow, "offset", 2.5F));
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(glow, "scanline", 0.0F));
        assertEquals(-2.0F, backend.getParameter(glow, "offset"));
        if (!isGpu())
        {
            assertEquals(List.of("strength=0.5", "offset=0.0", "offset=-2.0"), received);
        }
    }

    /**
     * A custom filter whose parameters are {@code null}, hold {@code null} or two of the same name is refused and not
     * registered (ADR-0131).
     */
    @Test
    void testParametersRefused()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter glow = new OutputFilter("game:glow", FilterKind.POST);
        final TestFilter none = new TestFilter(glow, FRAGMENT_SHADER, null, TestFilter::copy, null);
        final TestFilter nullParameter = new TestFilter(glow,
                                                        FRAGMENT_SHADER,
                                                        null,
                                                        TestFilter::copy,
                                                        Arrays.asList(STRENGTH, null));
        final TestFilter twice = new TestFilter(glow,
                                                FRAGMENT_SHADER,
                                                null,
                                                TestFilter::copy,
                                                List.of(STRENGTH, new FilterParameter("strength", 0.0F, 0.0F, 0.0F)));

        assertThrows(IllegalArgumentException.class, () -> backend.register(none));
        assertThrows(IllegalArgumentException.class, () -> backend.register(nullParameter));
        assertThrows(IllegalArgumentException.class, () -> backend.register(twice));
        assertFalse(backend.isSupported(glow));
        assertEquals(Collections.emptyList(), backend.getParameters(glow));

        backend.register(new TestFilter(glow, FRAGMENT_SHADER, null, TestFilter::copy, List.of(STRENGTH)));

        assertTrue(backend.isSupported(glow));
        assertEquals(List.of(STRENGTH), backend.getParameters(glow));
    }

    /**
     * A filter of passes is a GPU implementation in either format: supported on a GPU backend, skipped on a CPU backend
     * unless it also has a {@link CpuFilter}; its parameters are declared on every backend (ADR-0135,
     * REQ-FILTER-007).
     */
    @Test
    void testPasses()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter engine = new OutputFilter("game:engine-passes", FilterKind.SCALING);
        final OutputFilter libretro = new OutputFilter("game:libretro-passes", FilterKind.POST);
        final OutputFilter both = new OutputFilter("game:passes-cpu", FilterKind.POST);
        final FilterPass first = new FilterPass(FilterPass.Format.ENGINE,
                                                FRAGMENT_SHADER,
                                                VERTEX_SHADER,
                                                PassScale.source(2.0F),
                                                true,
                                                0,
                                                null);
        final FilterPass second = new FilterPass(FilterPass.Format.ENGINE,
                                                 FRAGMENT_SHADER,
                                                 null,
                                                 PassScale.OUTPUT_SIZE,
                                                 false,
                                                 2,
                                                 null);
        final FilterPass retro = new FilterPass(FilterPass.Format.LIBRETRO,
                                                LIBRETRO_SHADER,
                                                null,
                                                PassScale.SOURCE_SIZE,
                                                false,
                                                0,
                                                "First");

        backend.register(new TestFilter(engine, List.of(first, second), null, List.of(STRENGTH)));
        backend.register(new TestFilter(libretro, List.of(retro, retro), null, List.of()));
        backend.register(new TestFilter(both, List.of(first), TestFilter::copy, List.of(STRENGTH, OFFSET)));

        assertEquals(isGpu(), backend.isSupported(engine));
        assertEquals(isGpu(), backend.isSupported(libretro));
        assertTrue(backend.isSupported(both));
        assertFalse(backend.isSupported(new OutputFilter("game:engine-passes", FilterKind.POST)));
        assertEquals(List.of(STRENGTH), backend.getParameters(engine));
        assertEquals(List.of(STRENGTH, OFFSET), backend.getParameters(both));

        backend.setParameter(engine, "strength", 0.25F);

        assertEquals(0.25F, backend.getParameter(engine, "strength"));
    }

    /**
     * Passes that are {@code null}, hold {@code null} or two formats, or come with a fragment shader of the filter,
     * refuse the registration and nothing is registered (ADR-0135).
     */
    @Test
    void testPassesRefused()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter glow = new OutputFilter("game:glow", FilterKind.POST);
        final FilterPass engine = FilterPass.engine(FRAGMENT_SHADER, PassScale.OUTPUT_SIZE);
        final FilterPass retro = new FilterPass(FilterPass.Format.LIBRETRO,
                                                LIBRETRO_SHADER,
                                                null,
                                                PassScale.OUTPUT_SIZE,
                                                false,
                                                0,
                                                null);
        final TestFilter none = new TestFilter(glow, null, TestFilter::copy, List.of(STRENGTH));
        final TestFilter nullPass = new TestFilter(glow, Arrays.asList(engine, null), TestFilter::copy, List.of());
        final TestFilter mixed = new TestFilter(glow, List.of(engine, retro), TestFilter::copy, List.of());
        final TestFilter shader = new TestFilter(glow,
                                                 FRAGMENT_SHADER,
                                                 null,
                                                 TestFilter::copy,
                                                 List.of(),
                                                 List.of(retro));

        assertThrows(IllegalArgumentException.class, () -> backend.register(none));
        assertThrows(IllegalArgumentException.class, () -> backend.register(nullPass));
        assertThrows(IllegalArgumentException.class, () -> backend.register(mixed));
        assertThrows(IllegalArgumentException.class, () -> backend.register(shader));
        assertFalse(backend.isSupported(glow));
        assertEquals(Collections.emptyList(), backend.getParameters(glow));

        backend.register(new TestFilter(glow, List.of(retro), TestFilter::copy, List.of(STRENGTH)));

        assertTrue(backend.isSupported(glow));
        assertEquals(List.of(STRENGTH), backend.getParameters(glow));
    }

    /**
     * The preparation of a filter tells whether it can run, as often as asked: every filter the backend implements can
     * here, a filter it does not implement or does not know cannot, {@code null} is rejected. It changes neither what
     * is supported, nor the parameters, nor the frame presented after it (ADR-0479, REQ-FILTER-003).
     */
    @Test
    void testPrepareFilter()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter cpu = new OutputFilter("game:cpu", FilterKind.POST);
        final OutputFilter gpu = new OutputFilter("game:gpu", FilterKind.SCALING);
        final OutputFilter retro = new OutputFilter("game:retro", FilterKind.POST);
        final FilterPass pass = new FilterPass(FilterPass.Format.LIBRETRO,
                                               LIBRETRO_SHADER,
                                               null,
                                               PassScale.SOURCE_SIZE,
                                               false,
                                               0,
                                               null);
        backend.register(new TestFilter(cpu, false, true));
        backend.register(new TestFilter(gpu, FRAGMENT_SHADER, VERTEX_SHADER, null, List.of(STRENGTH)));
        backend.register(new TestFilter(retro, List.of(pass, pass), null, List.of()));
        backend.setParameter(gpu, "strength", 0.25F);

        assertTrue(backend.prepare(OutputFilter.NONE));
        for (final OutputFilter filter : List.of(OutputFilter.BILINEAR,
                                                 OutputFilter.HQ2X,
                                                 OutputFilter.HQ3X,
                                                 OutputFilter.CRT,
                                                 cpu,
                                                 gpu,
                                                 retro))
        {
            final boolean supported = backend.isSupported(filter);
            assertEquals(supported, backend.prepare(filter), filter.id());
            assertEquals(supported, backend.prepare(filter), filter.id());
            assertEquals(supported, backend.isSupported(filter), filter.id());
        }
        assertEquals(isGpu(), backend.prepare(gpu));
        assertEquals(!isGpu(), backend.prepare(cpu));
        assertFalse(backend.prepare(new OutputFilter("game:unknown", FilterKind.POST)));
        assertThrows(IllegalArgumentException.class, () -> backend.prepare(null));
        assertEquals(0.25F, backend.getParameter(gpu, "strength"));

        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands);
        final int[] frame = presentAndRead(backend, commands);
        assertEquals(DESTINATION & RGB, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
    }

    /**
     * {@code HQ2X} and {@code HQ3X} are not supported before their rules are registered, once and never {@code null},
     * then they are, and their preparation succeeds (ADR-0567, REQ-FILTER-001, REQ-FILTER-004).
     */
    @Test
    void testRegisterHqx()
    {
        final RenderBackend backend = createBackend();
        for (final OutputFilter filter : List.of(OutputFilter.HQ2X, OutputFilter.HQ3X))
        {
            assertFalse(backend.isSupported(filter), filter.id());
            assertFalse(backend.prepare(filter), filter.id());
        }
        assertThrows(IllegalArgumentException.class, () -> backend.registerHqx(null));
        assertFalse(backend.isSupported(OutputFilter.HQ2X));

        final HqxRules rules = new TestHqxRules();
        backend.registerHqx(rules);

        for (final OutputFilter filter : List.of(OutputFilter.HQ2X, OutputFilter.HQ3X))
        {
            assertTrue(backend.isSupported(filter), filter.id());
            assertTrue(backend.prepare(filter), filter.id());
        }
        assertThrows(IllegalArgumentException.class, () -> backend.registerHqx(rules));
    }

    /**
     * Every backend applies the tint and the opacity of an entry, alone and together: a tint multiplies the colors
     * and the opacity of the texture, the opacity multiplies the latter (ADR-0479, REQ-SPRITE-004).
     */
    @Test
    void testTintAndAlpha()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final int white = texture(store, SOURCES[0]);
        background(store, commands);
        square(commands, white, 0, 0).tint(GREY);
        square(commands, white, 1, 0).tint(HALF_ORANGE);
        square(commands, texture(store, GREY), 2, 0).alpha(0.5F);
        square(commands, white, 3, 0).tint(GREY).alpha(0.5F);

        final int[] frame = presentAndRead(backend, commands);

        for (int column = 0; column < BLENDED[0].length - 1; column++)
        {
            final int actual = pixel(frame, column, 0);
            assertEquals(BLENDED[0][column + 1], actual, "Column " + column + ": " + hex(actual));
        }
        assertEquals(pixel(frame, 2, 0), pixel(frame, 3, 0), () -> hex(pixel(frame, 3, 0)));
    }

    /**
     * Frames are presented without modifying the buffer, empty or not, with viewports and every field set.
     */
    @Test
    void testPresent()
    {
        final RenderBackend backend = createBackend();
        final int texture = backend.getTextureStore().create(4, 4, pixels(4, 4));
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);

        backend.present(commands);

        commands.add(texture, 0, 0, 4, 4).position(10.0F, 20.0F).layer(1);
        commands.setViewport(new Viewport(-8, -8, WIDTH, HEIGHT));
        commands.add(texture, 1, 1, 2, 2)
                .position(WIDTH, HEIGHT)
                .scale(-2.0F, 3.0F)
                .rotation(45.0F)
                .pivot(1.0F, 1.0F)
                .tint(0x8000FF00)
                .alpha(0.25F);
        backend.present(commands);
        backend.present(commands);

        assertEquals(2, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.read(0, command);
        assertEquals(WIDTH, command.getX());
        commands.readEntry(0, command);
        assertEquals(10.0F, command.getX());
        assertThrows(IllegalArgumentException.class, () -> backend.present(null));
    }

    /**
     * The draw calls of the last present: {@code 0} before the first present and for an empty frame, between one and
     * the number of entries for a frame of one texture, {@code 0} for entries whose texture is released; {@code -1}
     * at any time for a backend that does not count them (ADR-0215, REQ-DEBUG-002).
     */
    @Test
    void testDrawCalls()
    {
        final RenderBackend backend = createBackend();
        final int none = isCounted() ? 0 : -1;
        assertEquals(none, backend.getDrawCalls());
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);

        backend.present(commands);
        assertEquals(none, backend.getDrawCalls());

        final TextureStore store = backend.getTextureStore();
        final int texture = texture(store, DESTINATION);
        commands.add(texture, 0, 0, 1, 1).position(1.0F, 1.0F);
        commands.add(texture, 0, 0, 1, 1).position(3.0F, 1.0F);
        commands.add(texture, 0, 0, 1, 1).position(5.0F, 1.0F);
        backend.present(commands);
        final int calls = backend.getDrawCalls();
        if (isCounted())
        {
            assertTrue(calls >= 1 && calls <= commands.size(), "Draw calls: " + calls);
        }
        else
        {
            assertEquals(-1, calls);
        }

        store.release(texture);
        backend.present(commands);
        assertEquals(none, backend.getDrawCalls());
    }

    /**
     * Every blend mode gives the pixels its formula gives, rounded half up, for a white, a mid-grey, a half-transparent
     * and a faded source over a known color; the frame stays opaque (ADR-0196, REQ-SPRITE-014).
     */
    @Test
    void testBlendModes()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        for (int column = 0; column < SOURCES.length; column++)
        {
            final int source = texture(store, SOURCES[column]);
            for (int row = 0; row < MODES.length; row++)
            {
                square(commands, source, column, row).alpha(SOURCE_ALPHAS[column]).blend(MODES[row]);
            }
        }

        final int[] frame = presentAndRead(backend, commands);

        for (int row = 0; row < MODES.length; row++)
        {
            for (int column = 0; column < SOURCES.length; column++)
            {
                final int expected = BLENDED[row][column];
                final int actual = pixel(frame, column, row);
                assertEquals(expected, actual, MODES[row] + " of " + hex(SOURCES[column]) + ": " + hex(actual));
            }
        }
        assertEquals(DESTINATION & RGB, pixel(frame, SOURCES.length, 0));
    }

    /**
     * Entries of different blend modes keep the drawing order: by ascending layer, then submission order, the result
     * of an addition then a multiplication differing from the reverse (ADR-0196).
     */
    @Test
    void testBlendOrder()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final int grey = texture(store, GREY);
        background(store, commands);
        square(commands, grey, 0, 0).layer(3).blend(BlendMode.MULTIPLY);
        square(commands, grey, 0, 0).layer(2).blend(BlendMode.ADDITIVE);
        square(commands, grey, 1, 0).layer(2).blend(BlendMode.MULTIPLY);
        square(commands, grey, 1, 0).layer(2).blend(BlendMode.ADDITIVE);
        square(commands, grey, 2, 0).layer(2).blend(BlendMode.ADDITIVE);
        square(commands, texture(store, HALF_ORANGE), 2, 0).layer(2);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(0x607080, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
        assertEquals(0xA0B0C0, pixel(frame, 1, 0), () -> hex(pixel(frame, 1, 0)));
        assertEquals(0xE0B07F, pixel(frame, 2, 0), () -> hex(pixel(frame, 2, 0)));
    }

    /**
     * An entry whose blend mode was not set is drawn as {@link BlendMode#NORMAL} (ADR-0196).
     */
    @Test
    void testBlendDefault()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final int half = texture(store, HALF_ORANGE);
        background(store, commands);
        square(commands, half, 0, 0);
        square(commands, half, 1, 0).blend(BlendMode.NORMAL);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(pixel(frame, 1, 0), pixel(frame, 0, 0));
        assertEquals(BLENDED[0][2], pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
    }

    /**
     * Captures a source into a new array of {@link #WIDTH} times {@link #HEIGHT} values.
     *
     * @param backend The backend, after a present.
     * @param source The source.
     * @return The pixels.
     */
    private static int[] capture(RenderBackend backend, FrameSource source)
    {
        final int[] pixels = new int[WIDTH * HEIGHT];
        backend.capture(source, pixels);
        return pixels;
    }

    /**
     * Checks that a capture wrote nothing into an array.
     *
     * @param pixels The array, filled with {@link #SENTINEL} before.
     */
    private static void assertUntouched(int[] pixels)
    {
        for (int i = 0; i < pixels.length; i++)
        {
            assertEquals(SENTINEL, pixels[i], "Written at " + i);
        }
    }

    /**
     * A backend that draws no pixel refuses to capture. Otherwise a capture before the first present, of a
     * {@code null} source or into a {@code null} array or an array shorter than the source is refused, and writes
     * nothing (ADR-0199, REQ-FE-004).
     */
    @Test
    void testCaptureRefused()
    {
        final RenderBackend backend = createBackend();
        final int[] target = new int[WIDTH * HEIGHT];
        final int[] shorter = new int[WIDTH * HEIGHT - 1];
        Arrays.fill(target, SENTINEL);
        Arrays.fill(shorter, SENTINEL);
        if (isCaptured())
        {
            for (final FrameSource source : FrameSource.values())
            {
                assertThrows(IllegalStateException.class, () -> backend.capture(source, target));
            }
            backend.present(new CommandBuffer(WIDTH, HEIGHT, 1));
            assertThrows(IllegalArgumentException.class, () -> backend.capture(null, target));
            for (final FrameSource source : FrameSource.values())
            {
                assertThrows(IllegalArgumentException.class, () -> backend.capture(source, null));
                assertThrows(IllegalArgumentException.class, () -> backend.capture(source, shorter));
            }
            assertUntouched(target);
            assertUntouched(shorter);
        }
        else
        {
            backend.present(new CommandBuffer(WIDTH, HEIGHT, 1));
            assertThrows(UnsupportedOperationException.class, () -> backend.capture(FrameSource.LOGICAL, target));
        }
    }

    /**
     * A capture of each source writes width times height values, opaque, and leaves the values after them; the pixels
     * are those drawn, row-major from the top-left corner, and the surface of the suite, of the logical size without
     * filter, is the logical frame (ADR-0199, REQ-FE-004).
     */
    @Test
    void testCaptureLayout()
    {
        Assumptions.assumeTrue(isCaptured(), "The backend draws no pixel");
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        commands.add(texture(store, RED), 0, 0, 1, 1);
        commands.add(texture(store, SKY), 0, 0, 1, 1).position(WIDTH - 1.0F, HEIGHT - 1.0F);
        backend.present(commands);
        final int count = WIDTH * HEIGHT;
        final int[] logical = new int[count + 1];
        final int[] surface = new int[count + 1];
        logical[count] = SENTINEL;
        surface[count] = SENTINEL;

        backend.capture(FrameSource.LOGICAL, logical);
        backend.capture(FrameSource.SURFACE, surface);

        assertEquals(SENTINEL, logical[count]);
        assertEquals(SENTINEL, surface[count]);
        for (int i = 0; i < count; i++)
        {
            assertEquals(0xFF, logical[i] >>> 24, "Alpha of the logical frame at " + i);
            assertEquals(0xFF, surface[i] >>> 24, "Alpha of the surface at " + i);
        }
        if (isDrawn())
        {
            assertEquals(RED, logical[0], () -> hex(logical[0]));
            assertEquals(BLACK, logical[1], () -> hex(logical[1]));
            assertEquals(BLACK, logical[WIDTH], () -> hex(logical[WIDTH]));
            assertEquals(SKY, logical[count - 1], () -> hex(logical[count - 1]));
            assertTrue(Arrays.equals(logical, surface), "The surface differs from the logical frame");
        }
    }

    /**
     * A capture changes nothing: two captures of a frame are equal, and the frame presented again after them is
     * captured the same (ADR-0199, REQ-FE-004).
     */
    @Test
    void testCaptureChangesNothing()
    {
        Assumptions.assumeTrue(isCaptured(), "The backend draws no pixel");
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        square(commands, texture(store, HALF_ORANGE), 1, 1).blend(BlendMode.ADDITIVE);
        backend.present(commands);

        final int[] logical = capture(backend, FrameSource.LOGICAL);
        final int[] surface = capture(backend, FrameSource.SURFACE);

        assertTrue(Arrays.equals(logical, capture(backend, FrameSource.LOGICAL)));
        assertTrue(Arrays.equals(surface, capture(backend, FrameSource.SURFACE)));
        backend.present(commands);
        assertTrue(Arrays.equals(logical, capture(backend, FrameSource.LOGICAL)));
        assertTrue(Arrays.equals(surface, capture(backend, FrameSource.SURFACE)));
    }

    /**
     * Registers the filters of the effect checks: one inverting the colors, one writing white.
     *
     * @param backend The backend.
     * @param invert The identifier of the inverting filter.
     * @param white The identifier of the white filter.
     */
    private static void registerEffects(RenderBackend backend, OutputFilter invert, OutputFilter white)
    {
        backend.register(new TestFilter(invert, INVERT_SHADER, null, TestFilter::invert, List.of()));
        backend.register(new TestFilter(white, FRAGMENT_SHADER, null, TestFilter::white, List.of()));
    }

    /**
     * An effect runs after the entries of its layer and below, on the frame drawn so far, and the entries of the higher
     * layers are drawn over its result unchanged; an effect at a layer above every entry runs after the last one
     * (ADR-0209, REQ-FILTER-009).
     */
    @Test
    void testEffectAfterLayer()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter invert = new OutputFilter("game:invert", FilterKind.POST);
        registerEffects(backend, invert, new OutputFilter("game:white", FilterKind.POST));
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        square(commands, texture(store, GREY), 0, 0);
        commands.effect(0, invert);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(GREY & RGB, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
        assertEquals(INVERTED, pixel(frame, 1, 0), () -> hex(pixel(frame, 1, 0)));

        commands.effect(5, invert);
        final int[] next = presentAndRead(backend, commands);

        assertEquals(~GREY & RGB, pixel(next, 0, 0), () -> hex(pixel(next, 0, 0)));
        assertEquals(DESTINATION & RGB, pixel(next, 1, 0), () -> hex(pixel(next, 1, 0)));
    }

    /**
     * An effect writes inside the viewport current when it was added, clipped to the frame, and leaves the other pixels
     * unchanged (ADR-0209, REQ-FILTER-009).
     */
    @Test
    void testEffectViewport()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter invert = new OutputFilter("game:invert", FilterKind.POST);
        registerEffects(backend, invert, new OutputFilter("game:white", FilterKind.POST));
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands);
        commands.setViewport(new Viewport(CELL, 0, CELL, CELL));
        commands.effect(0, invert);
        commands.setViewport(new Viewport(-CELL, CELL, 2 * CELL, CELL));
        commands.effect(0, invert);
        commands.resetViewport();

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(DESTINATION & RGB, pixel(frame, 0, 0));
        assertEquals(INVERTED, pixel(frame, 1, 0), () -> hex(pixel(frame, 1, 0)));
        assertEquals(DESTINATION & RGB, pixel(frame, 2, 0));
        assertEquals(INVERTED, pixel(frame, 0, 1), () -> hex(pixel(frame, 0, 1)));
        assertEquals(DESTINATION & RGB, pixel(frame, 1, 1));
        assertEquals(INVERTED, frame[CELL * WIDTH + CELL - 1] & RGB);
        assertEquals(DESTINATION & RGB, frame[CELL * WIDTH + CELL] & RGB);
    }

    /**
     * A viewport that goes as far as the largest coordinate draws up to the right and bottom edges of the frame, the
     * guard band that moves it right included: its entries, blended or not, its effects and its lightings (ADR-0452,
     * ADR-0460).
     */
    @Test
    void testViewportToTheLargestEdge()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter invert = new OutputFilter("game:invert", FilterKind.POST);
        registerEffects(backend, invert, new OutputFilter("game:white", FilterKind.POST));
        final TextureStore store = backend.getTextureStore();
        final int grey = texture(store, GREY);
        final Viewport largest = new Viewport(CELL, 0, Integer.MAX_VALUE - CELL, Integer.MAX_VALUE);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        commands.setGuard(CELL);
        background(store, commands);
        commands.setViewport(largest);
        commands.effect(0, invert);
        square(commands, grey, 0, 0);
        square(commands, grey, 1, 0).blend(BlendMode.ADDITIVE);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(DESTINATION & RGB, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
        assertEquals(GREY & RGB, pixel(frame, 1, 0), () -> hex(pixel(frame, 1, 0)));
        assertEquals(WHITE, pixel(frame, 2, 0), () -> hex(pixel(frame, 2, 0)));
        assertEquals(INVERTED, frame[CELL] & RGB, () -> hex(frame[CELL]));
        assertEquals(INVERTED, frame[frame.length - 1] & RGB, () -> hex(frame[frame.length - 1]));

        commands.clear();
        background(store, commands);
        commands.setViewport(largest);
        commands.lighting(0, 0x000000);
        final int[] lit = presentAndRead(backend, commands);

        assertEquals(DESTINATION & RGB, pixel(lit, 0, 0), () -> hex(pixel(lit, 0, 0)));
        assertEquals(0, pixel(lit, 1, 0), () -> hex(pixel(lit, 1, 0)));
        assertEquals(0, lit[lit.length - 1] & RGB, () -> hex(lit[lit.length - 1]));
    }

    /**
     * The effects of one layer run in the order they were added, and an effect of a layer below the first entries runs
     * before them (ADR-0209, REQ-FILTER-009).
     */
    @Test
    void testEffectOrder()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter invert = new OutputFilter("game:invert", FilterKind.POST);
        final OutputFilter white = new OutputFilter("game:white", FilterKind.POST);
        registerEffects(backend, invert, white);
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Viewport first = new Viewport(0, 0, CELL, CELL);
        final Viewport second = new Viewport(CELL, 0, CELL, CELL);
        commands.setViewport(first);
        commands.effect(0, white);
        commands.setViewport(second);
        commands.effect(0, invert);
        commands.setViewport(first);
        commands.effect(0, invert);
        commands.setViewport(second);
        commands.effect(0, white);
        commands.resetViewport();
        commands.effect(-1, white);
        background(backend.getTextureStore(), commands);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(0, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
        assertEquals(WHITE, pixel(frame, 1, 0), () -> hex(pixel(frame, 1, 0)));
        assertEquals(DESTINATION & RGB, pixel(frame, 2, 0), () -> hex(pixel(frame, 2, 0)));
    }

    /**
     * An effect whose filter is not registered, or has no implementation the backend runs, is skipped at the present
     * without an exception (ADR-0209, REQ-FILTER-009).
     */
    @Test
    void testEffectSkipped()
    {
        final RenderBackend backend = createBackend();
        final OutputFilter other = new OutputFilter("game:other", FilterKind.POST);
        backend.register(new TestFilter(other, !isGpu(), isGpu()));
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands);
        commands.effect(0, new OutputFilter("game:unknown", FilterKind.POST));
        commands.effect(0, other);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(DESTINATION & RGB, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
        assertEquals(2, commands.getStageCount());
    }

    /**
     * Returns the color of a pixel of the frame lit by the formula of ADR-0209: the light map is the ambient color plus
     * each light {@code round(C * I * (1 - t) * (1 - t))} below a distance of one radius {@code t}, clamped to
     * {@code 255}, and multiplies the color under it, rounded half up.
     *
     * @param destination The color under the lighting, {@code 0xRRGGBB}.
     * @param ambient The ambient color.
     * @param lights The lights: x, y, radius, color, intensity, in logical-frame pixels.
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return The lit color, {@code 0xRRGGBB}.
     */
    private static int lit(int destination, int ambient, double[][] lights, int i, int j)
    {
        int color = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            int light = ambient >> shift & 0xFF;
            for (final double[] source : lights)
            {
                final double t = Math.hypot(i + 0.5 - source[0], j + 0.5 - source[1]) / source[2];
                if (t < 1.0)
                {
                    final double channel = ((int) source[3] >> shift & 0xFF) * source[4];
                    light += (int) Math.floor(channel * (1.0 - t) * (1.0 - t) + 0.5);
                }
            }
            final int channel = destination >> shift & 0xFF;
            color |= (channel * Math.min(light, 255) + 127) / 255 << shift;
        }
        return color;
    }

    /**
     * Checks a lit pixel: exactly on a CPU backend, within {@value #GPU_LIGHT_TOLERANCE} per channel on a GPU backend.
     *
     * @param expected The expected color, {@code 0xRRGGBB}.
     * @param frame The frame.
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     */
    private void assertLit(int expected, int[] frame, int i, int j)
    {
        final int actual = frame[j * WIDTH + i] & RGB;
        int largest = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            largest = Math.max(largest, Math.abs((expected >> shift & 0xFF) - (actual >> shift & 0xFF)));
        }
        final int tolerance = isGpu() ? GPU_LIGHT_TOLERANCE : 0;
        assertTrue(largest <= tolerance, () -> i + "," + j + ": " + hex(actual) + " not " + hex(expected));
    }

    /**
     * A lighting multiplies the frame drawn so far by its light map: the ambient color alone far from the lights and
     * beyond their radius, the color of a light at its center, a quarter of it at half its radius, twice it at an
     * intensity of 2, the sum of two lights clamped to 255 in a channel and not in another (ADR-0209, REQ-SPRITE-016).
     */
    @Test
    void testLightingFormula()
    {
        final RenderBackend backend = createBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands);
        commands.lighting(0, 0xFF000000 | AMBIENT);
        for (final double[] light : LIGHTS)
        {
            commands.light((float) light[0], (float) light[1], (float) light[2], (int) light[3], (float) light[4]);
        }

        final int[] frame = presentAndRead(backend, commands);

        for (final int[] pixel : LIT_PIXELS)
        {
            assertLit(lit(DESTINATION, AMBIENT, LIGHTS, pixel[0], pixel[1]), frame, pixel[0], pixel[1]);
        }
        assertEquals(0x404840, lit(DESTINATION, AMBIENT, LIGHTS, 40, 40));
        assertEquals(0x202428, lit(DESTINATION, AMBIENT, LIGHTS, 48, 40));
        assertEquals(0x404840, lit(DESTINATION, AMBIENT, LIGHTS, 120, 40));
        assertEquals(0x406048, lit(DESTINATION, AMBIENT, LIGHTS, 200, 40));
        assertEquals(0x101820, lit(DESTINATION, AMBIENT, LIGHTS, 300, 200));
    }

    /**
     * The entries of a layer above a lighting are drawn unlit over its result, and a lighting at a layer above every
     * entry runs after the last one (ADR-0209, REQ-SPRITE-016).
     */
    @Test
    void testLightingAfterLayer()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        square(commands, texture(store, GREY), 0, 0);
        commands.lighting(0, 0x000000);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(GREY & RGB, pixel(frame, 0, 0), () -> hex(pixel(frame, 0, 0)));
        assertEquals(0, pixel(frame, 1, 0), () -> hex(pixel(frame, 1, 0)));

        commands.clear();
        background(store, commands);
        square(commands, texture(store, GREY), 0, 0);
        commands.lighting(5, 0x808080);
        final int[] next = presentAndRead(backend, commands);

        assertLit(0x404040, next, CELL / 2, CELL / 2);
        assertLit(0x203040, next, CELL + CELL / 2, CELL / 2);
    }

    /**
     * A lighting multiplies the frame inside the viewport current when it was added, clipped to the frame, its lights
     * placed relative to the viewport, and leaves the other pixels unchanged, a light near an edge included (ADR-0209,
     * REQ-SPRITE-016).
     */
    @Test
    void testLightingViewport()
    {
        final RenderBackend backend = createBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands);
        commands.setViewport(new Viewport(CELL, 0, CELL, CELL));
        commands.lighting(0, 0x000000);
        commands.light(8.5F, 8.5F, 4.0F, 0xFFFFFF, 1.0F);
        commands.setViewport(new Viewport(-CELL, CELL, 2 * CELL, CELL));
        commands.lighting(0, 0x000000);
        commands.light(2.0F * CELL, CELL / 2.0F, 8.0F, 0xFFFFFF, 1.0F);
        commands.resetViewport();

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(DESTINATION & RGB, pixel(frame, 0, 0));
        assertEquals(DESTINATION & RGB, frame[CELL / 2 * WIDTH + CELL - 1] & RGB);
        assertEquals(0, frame[CELL / 2 * WIDTH + CELL] & RGB);
        assertEquals(DESTINATION & RGB, frame[CELL / 2 * WIDTH + CELL + 8] & RGB);
        assertEquals(0, frame[CELL / 2 * WIDTH + CELL + 13] & RGB);
        assertEquals(DESTINATION & RGB, frame[CELL / 2 * WIDTH + 2 * CELL] & RGB);
        final double[][] edge =
        {
            {
                CELL, CELL + CELL / 2.0, 8.0, 0xFFFFFF, 1.0
            }
        };
        assertLit(lit(DESTINATION, 0, edge, CELL - 1, CELL + CELL / 2), frame, CELL - 1, CELL + CELL / 2);
        assertEquals(0, frame[(CELL + CELL / 2) * WIDTH] & RGB);
        assertEquals(DESTINATION & RGB, frame[(CELL + CELL / 2) * WIDTH + CELL] & RGB);
        assertEquals(DESTINATION & RGB, frame[(2 * CELL) * WIDTH + CELL / 2] & RGB);
    }

    /**
     * Each lighting has its own lights and its own light map: a light added after a second lighting does not light the
     * first one (ADR-0209, REQ-SPRITE-016).
     */
    @Test
    void testLightingStages()
    {
        final RenderBackend backend = createBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(backend.getTextureStore(), commands);
        commands.lighting(0, 0x808080);
        commands.light(CELL / 2.0F, CELL / 2.0F, 4.0F, 0xFFFFFF, 1.0F);
        commands.lighting(0, 0xFFFFFF);
        commands.light(CELL + CELL / 2.0F, CELL / 2.0F, 4.0F, 0xFFFFFF, 1.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertLit(DESTINATION & RGB, frame, CELL / 2, CELL / 2);
        assertLit(0x203040, frame, CELL + CELL / 2, CELL / 2);
        assertLit(0x203040, frame, 3 * CELL, 3 * CELL);
        assertEquals(2, commands.getStageCount());
    }

    /**
     * Returns a normal as the backends keep it: a texel of a normal map decoded, rotated and flipped with its entry,
     * then stored with 8 bits per component and decoded again (ADR-0209, REQ-SPRITE-017).
     *
     * @param texel The texel of the normal map, {@code 0xAARRGGBB}.
     * @param degrees The rotation of the entry, counter-clockwise on screen.
     * @param flipX {@code true} for a negative horizontal scale.
     * @param flipY {@code true} for a negative vertical scale.
     * @return The normal, normalized, {@code y} up.
     */
    private static double[] normal(int texel, double degrees, boolean flipX, boolean flipY)
    {
        final double[] decoded = decode(texel >> 16 & 0xFF, texel >> 8 & 0xFF, texel & 0xFF);
        final double x = flipX ? -decoded[0] : decoded[0];
        final double y = flipY ? -decoded[1] : decoded[1];
        final double cos = Math.cos(Math.toRadians(degrees));
        final double sin = Math.sin(Math.toRadians(degrees));
        final double[] turned =
        {
            x * cos - y * sin, x * sin + y * cos, decoded[2]
        };
        final int[] stored = new int[3];
        for (int c = 0; c < 3; c++)
        {
            stored[c] = (int) Math.floor((turned[c] + 1.0) * 127.5 + 0.5);
        }
        return decode(stored[0], stored[1], stored[2]);
    }

    /**
     * Decodes a normal of the file convention: {@code normalize(2 * c / 255 - 1)}.
     *
     * @param red The red component.
     * @param green The green component.
     * @param blue The blue component.
     * @return The normal, normalized.
     */
    private static double[] decode(int red, int green, int blue)
    {
        final double x = 2.0 * red / 255.0 - 1.0;
        final double y = 2.0 * green / 255.0 - 1.0;
        final double z = 2.0 * blue / 255.0 - 1.0;
        final double length = Math.sqrt(x * x + y * y + z * z);
        return new double[]
        {
            x / length, y / length, z / length
        };
    }

    /**
     * Returns the expected color of a pixel lit at a normal, by the formula of the feature: the light map of
     * {@link #lit(int, int, double[][], int, int)} with each light multiplied by its diffuse factor
     * {@code max(0, n . normalize(x - p_x, p_y - y, h))} (ADR-0209, REQ-SPRITE-017).
     *
     * @param destination The color of the frame before the lighting.
     * @param ambient The ambient color.
     * @param lights The lights: x, y, radius, color, intensity, height, in logical-frame pixels.
     * @param n The normal at the pixel, {@code null} for none.
     * @param i The column of the pixel.
     * @param j The row of the pixel.
     * @return The lit color, {@code 0xRRGGBB}.
     */
    private static int litNormal(int destination, int ambient, double[][] lights, double[] n, int i, int j)
    {
        int color = 0;
        for (int shift = 0; shift < 24; shift += 8)
        {
            int light = ambient >> shift & 0xFF;
            for (final double[] source : lights)
            {
                final double dx = source[0] - (i + 0.5);
                final double dy = j + 0.5 - source[1];
                final double t = Math.hypot(dx, dy) / source[2];
                if (t < 1.0)
                {
                    double diffuse = 1.0;
                    if (n != null)
                    {
                        final double length = Math.sqrt(dx * dx + dy * dy + source[5] * source[5]);
                        diffuse = Math.max(0.0, (n[0] * dx + n[1] * dy + n[2] * source[5]) / length);
                    }
                    final double channel = ((int) source[3] >> shift & 0xFF) * source[4];
                    light += (int) Math.floor(channel * (1.0 - t) * (1.0 - t) * diffuse + 0.5);
                }
            }
            final int channel = destination >> shift & 0xFF;
            color |= (channel * Math.min(light, 255) + 127) / 255 << shift;
        }
        return color;
    }

    /**
     * Adds a normal-mapped entry of {@link #MAPPED} pixels square centered on a point, at layer {@code 1}: a grey
     * texture of one pixel and a normal map of one texel, scaled about their center.
     *
     * @param store The texture store.
     * @param commands The commands.
     * @param normal The texel of the normal map, {@code 0} for no normal map.
     * @param x The horizontal center.
     * @param y The vertical center.
     * @return The commands, to set the other fields of the entry.
     */
    private static CommandBuffer mapped(TextureStore store, CommandBuffer commands, int normal, int x, int y)
    {
        commands.add(texture(store, GREY), 0, 0, 1, 1)
                .position((float) x, (float) y)
                .pivot(0.5F, 0.5F)
                .scale(MAPPED, MAPPED)
                .layer(1);
        if (normal != 0)
        {
            commands.normalMap(texture(store, normal));
        }
        return commands;
    }

    /**
     * Returns a light of the normal-map checks, white, of intensity 1 and of the default height.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return The light: x, y, radius, color, intensity, height.
     */
    private static double[] whiteLight(double x, double y)
    {
        return new double[]
        {
            x, y, NORMAL_RADIUS, WHITE, 1.0, NORMAL_HEIGHT
        };
    }

    /**
     * Adds a lighting at layer {@code 1} with the ambient color of the checks and lights.
     *
     * @param commands The commands.
     * @param lights The lights: x, y, radius, color, intensity; their heights are the default.
     */
    private static void lighting(CommandBuffer commands, double[]... lights)
    {
        commands.lighting(1, AMBIENT);
        for (final double[] light : lights)
        {
            commands.light((float) light[0], (float) light[1], (float) light[2], (int) light[3], (float) light[4]);
        }
    }

    /**
     * A flat normal map, toward the viewer, lights its entry by the height of the light: fully under it, less away
     * from it; the background without normal is lit as without normal maps (ADR-0209, REQ-SPRITE-017).
     */
    @Test
    void testNormalMapFlat()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        mapped(store, commands, NORMAL_FLAT, 64, 64);
        final double[][] lights =
        {
            whiteLight(64.5, 64.5), whiteLight(192.5, 64.5)
        };
        lighting(commands, lights);

        final int[] frame = presentAndRead(backend, commands);

        final double[] flat = normal(NORMAL_FLAT, 0.0, false, false);
        for (final int[] pixel : new int[][]
        {
            {
                64, 64
            },
            {
                72, 64
            },
            {
                64, 48
            },
            {
                50, 70
            }
        })
        {
            assertLit(litNormal(GREY, AMBIENT, lights, flat, pixel[0], pixel[1]), frame, pixel[0], pixel[1]);
        }
        assertLit(litNormal(DESTINATION, AMBIENT, lights, null, 200, 64), frame, 200, 64);
        assertLit(lit(DESTINATION, AMBIENT, lights, 200, 64), frame, 200, 64);
        assertNotEquals(litNormal(GREY, AMBIENT, lights, null, 72, 64), litNormal(GREY, AMBIENT, lights, flat, 72, 64));
    }

    /**
     * A normal facing the light lights its pixels by the angle, and a normal facing away from it leaves them in the
     * ambient color; the height set on a light changes the angle (ADR-0209, REQ-SPRITE-017).
     */
    @Test
    void testNormalMapFacing()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        mapped(store, commands, NORMAL_RIGHT, 64, 64);
        mapped(store, commands, NORMAL_RIGHT, 192, 64);
        commands.lighting(1, AMBIENT);
        commands.light(64.5F, 64.5F, NORMAL_RADIUS, WHITE, 1.0F);
        commands.light(192.5F, 64.5F, NORMAL_RADIUS, WHITE, 1.0F).lightHeight(2.0F);

        final int[] frame = presentAndRead(backend, commands);

        final double[] right = normal(NORMAL_RIGHT, 0.0, false, false);
        final double[][] first =
        {
            whiteLight(64.5, 64.5)
        };
        final double[][] second =
        {
            {
                192.5, 64.5, NORMAL_RADIUS, WHITE, 1.0, 2.0
            }
        };
        final int unlit = litNormal(GREY, AMBIENT, new double[0][], null, 0, 0);
        final int facing = litNormal(GREY, AMBIENT, first, right, 56, 64);
        assertLit(facing, frame, 56, 64);
        assertNotEquals(unlit, facing);
        assertNotEquals(litNormal(GREY, AMBIENT, first, null, 56, 64), facing);
        assertEquals(unlit, litNormal(GREY, AMBIENT, first, right, 72, 64));
        assertLit(unlit, frame, 72, 64);
        final int grazing = litNormal(GREY, AMBIENT, second, right, 184, 64);
        assertLit(grazing, frame, 184, 64);
        assertNotEquals(facing, grazing);
    }

    /**
     * The normals follow their entry: rotated with it, counter-clockwise on screen, and negated on an axis of negative
     * scale (ADR-0209, REQ-SPRITE-017).
     */
    @Test
    void testNormalMapRotatedAndFlipped()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        mapped(store, commands, NORMAL_RIGHT, 64, 64).rotation(90.0F);
        mapped(store, commands, NORMAL_RIGHT, 192, 64).scale(-MAPPED, MAPPED);
        mapped(store, commands, NORMAL_RIGHT, 64, 160).rotation(30.0F).scale(MAPPED, -MAPPED);
        final double[][] lights =
        {
            whiteLight(64.5, 64.5), whiteLight(192.5, 64.5), whiteLight(64.5, 160.5)
        };
        lighting(commands, lights);

        final int[] frame = presentAndRead(backend, commands);

        final double[] up = normal(NORMAL_RIGHT, 90.0, false, false);
        final double[] left = normal(NORMAL_RIGHT, 0.0, true, false);
        final double[] turned = normal(NORMAL_RIGHT, 30.0, false, true);
        final int unlit = litNormal(GREY, AMBIENT, new double[0][], null, 0, 0);
        assertLit(litNormal(GREY, AMBIENT, lights, up, 64, 72), frame, 64, 72);
        assertLit(unlit, frame, 64, 56);
        assertLit(litNormal(GREY, AMBIENT, lights, left, 200, 64), frame, 200, 64);
        assertLit(unlit, frame, 184, 64);
        for (final int[] pixel : new int[][]
        {
            {
                56, 166
            },
            {
                72, 152
            },
            {
                66, 150
            }
        })
        {
            assertLit(litNormal(GREY, AMBIENT, lights, turned, pixel[0], pixel[1]), frame, pixel[0], pixel[1]);
        }
    }

    /**
     * An entry without normal map over a normal-mapped one writes no normal, its pixels lit as without normal maps;
     * an {@code ADDITIVE} entry writes no normal, the normal under it kept (ADR-0209, REQ-SPRITE-017).
     */
    @Test
    void testNormalMapOverlap()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        mapped(store, commands, NORMAL_RIGHT, 64, 64);
        mapped(store, commands, NORMAL_RIGHT, 192, 64);
        mapped(store, commands, 0, 192, 64).layer(2);
        commands.add(texture(store, BLACK), 0, 0, 1, 1)
                .position(32.0F, 32.0F)
                .scale(MAPPED, MAPPED)
                .layer(2)
                .blend(BlendMode.ADDITIVE);
        final double[][] lights =
        {
            whiteLight(40.5, 64.5), whiteLight(184.5, 64.5)
        };
        commands.lighting(2, AMBIENT);
        for (final double[] light : lights)
        {
            commands.light((float) light[0], (float) light[1], (float) light[2], (int) light[3], (float) light[4]);
        }

        final int[] frame = presentAndRead(backend, commands);

        final int unlit = litNormal(GREY, AMBIENT, new double[0][], null, 0, 0);
        assertEquals(unlit, litNormal(GREY, AMBIENT, lights, normal(NORMAL_RIGHT, 0.0, false, false), 48, 64));
        assertLit(unlit, frame, 48, 64);
        final int flat = litNormal(GREY, AMBIENT, lights, null, 192, 64);
        assertNotEquals(unlit, flat);
        assertLit(flat, frame, 192, 64);
    }

    /**
     * Each shape covers the pixels of the pixel-center rule, exactly, with its color; the other pixels keep the color
     * under them; a pixel whose center lies on an edge of a diagonal line may go either way (ADR-0197, REQ-SPRITE-015).
     */
    @Test
    void testShapePixels()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        background(store, commands);
        try (Shapes shapes = new Shapes(store))
        {
            shapes.color(SHAPE).layer(1);
            shapes.fillRectangle(commands,
                                 (float) FILLED_RECTANGLE[0],
                                 (float) FILLED_RECTANGLE[1],
                                 (float) FILLED_RECTANGLE[2],
                                 (float) FILLED_RECTANGLE[3]);
            shapes.width((float) OUTLINE[4])
                  .rectangle(commands, (float) OUTLINE[0], (float) OUTLINE[1], (float) OUTLINE[2], (float) OUTLINE[3]);
            shapes.fillCircle(commands, (float) DISC[0], (float) DISC[1], (float) DISC[2]);
            shapes.width((float) RING[3]).circle(commands, (float) RING[0], (float) RING[1], (float) RING[2]);
            for (final double[] line : LINES)
            {
                shapes.width((float) line[4])
                      .line(commands, (float) line[0], (float) line[1], (float) line[2], (float) line[3]);
            }

            final int[] frame = presentAndRead(backend, commands);

            final List<String> mismatches = new ArrayList<>();
            for (int j = 0; j < HEIGHT; j++)
            {
                for (int i = 0; i < WIDTH; i++)
                {
                    checkShapePixel(frame, i, j, mismatches);
                }
            }
            assertEquals(List.of(), mismatches);
        }
    }

    /**
     * Checks one pixel of {@link #testShapePixels()}.
     *
     * @param frame The frame.
     * @param i The column.
     * @param j The row.
     * @param mismatches Receives the first mismatches.
     */
    private static void checkShapePixel(int[] frame, int i, int j, List<String> mismatches)
    {
        boolean tie = false;
        boolean covered = ShapeReference.inRectangle(i,
                                                     j,
                                                     FILLED_RECTANGLE[0],
                                                     FILLED_RECTANGLE[1],
                                                     FILLED_RECTANGLE[2],
                                                     FILLED_RECTANGLE[3]);
        covered |= ShapeReference.inOutline(i, j, OUTLINE);
        covered |= ShapeReference.inCircle(i, j, DISC[0], DISC[1], DISC[2]);
        covered |= ShapeReference.inRing(i, j, RING);
        for (final double[] line : LINES)
        {
            covered |= ShapeReference.inLine(i, j, line);
            tie |= ShapeReference.isTie(i, j, line);
        }
        final int expected = (covered ? SHAPE : DESTINATION) & RGB;
        final int actual = frame[j * WIDTH + i] & RGB;
        if (!tie && expected != actual && mismatches.size() < 10)
        {
            mismatches.add(i + "," + j + ": " + hex(actual) + " not " + hex(expected));
        }
    }

    /**
     * A translucent or blended shape draws each pixel it covers once: every pixel of a disc, a rectangle outline and a
     * circle outline shows the color of a square of one entry drawn with the same color and blend mode (ADR-0197).
     */
    @Test
    void testShapesDrawEachPixelOnce()
    {
        final RenderBackend backend = createBackend();
        final TextureStore store = backend.getTextureStore();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final int white = texture(store, 0xFFFFFFFF);
        background(store, commands);
        final BlendMode[] modes =
        {
            BlendMode.NORMAL, BlendMode.ADDITIVE
        };
        try (Shapes shapes = new Shapes(store))
        {
            for (int row = 0; row < modes.length; row++)
            {
                final float top = 40.0F * row;
                shapes.color(HALF_SHAPE).width(3.0F).layer(1).blend(modes[row]);
                shapes.fillCircle(commands, 20.0F, top + 20.0F, 15.0F);
                shapes.rectangle(commands, 50.0F, top + 5.0F, 30.0F, 30.0F);
                shapes.circle(commands, 110.0F, top + 20.0F, 15.0F);
                square(commands, white, 9, 0).position(150.0F, top + 10.0F).tint(HALF_SHAPE).blend(modes[row]);
            }

            final int[] frame = presentAndRead(backend, commands);

            for (int row = 0; row < modes.length; row++)
            {
                final int top = 40 * row;
                final int reference = frame[(top + 14) * WIDTH + 154] & RGB;
                assertNotEquals(DESTINATION & RGB, reference);
                final int[][] points =
                {
                    {
                        20, top + 20
                    },
                    {
                        20, top + 6
                    },
                    {
                        51, top + 20
                    },
                    {
                        51, top + 6
                    },
                    {
                        65, top + 33
                    },
                    {
                        96, top + 20
                    },
                    {
                        110, top + 6
                    }
                };
                for (final int[] point : points)
                {
                    final int actual = frame[point[1] * WIDTH + point[0]] & RGB;
                    assertEquals(reference, actual, () -> point[0] + "," + point[1] + ": " + hex(actual));
                }
                assertEquals(DESTINATION & RGB, frame[(top + 20) * WIDTH + 110] & RGB);
            }
        }
    }

    /**
     * Custom filter of the suite, copying its source when its CPU implementation is asked for.
     */
    private static final class TestFilter implements CustomFilter
    {
        /**
         * Copies the source into the target, of the same size.
         *
         * @param source The source.
         * @param sourceWidth The source width.
         * @param sourceHeight The source height.
         * @param target The target.
         * @param targetWidth The target width.
         * @param targetHeight The target height.
         */
        static void copy(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight)
        {
            System.arraycopy(source, 0, target, 0, targetWidth * targetHeight);
        }

        /**
         * Writes the source inverted into the target, of the same size, opaque.
         *
         * @param source The source.
         * @param sourceWidth The source width.
         * @param sourceHeight The source height.
         * @param target The target.
         * @param targetWidth The target width.
         * @param targetHeight The target height.
         */
        static void invert(int[] source,
                           int sourceWidth,
                           int sourceHeight,
                           int[] target,
                           int targetWidth,
                           int targetHeight)
        {
            for (int i = 0; i < targetWidth * targetHeight; i++)
            {
                target[i] = BLACK | (~source[i] & RGB);
            }
        }

        /**
         * Writes opaque white into the target.
         *
         * @param source The source.
         * @param sourceWidth The source width.
         * @param sourceHeight The source height.
         * @param target The target.
         * @param targetWidth The target width.
         * @param targetHeight The target height.
         */
        static void white(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int targetHeight)
        {
            Arrays.fill(target, 0, targetWidth * targetHeight, BLACK | WHITE);
        }

        /** Identifier, {@code null} to test the refusal. */
        private final OutputFilter filter;
        /** Fragment shader, {@code null} if none. */
        private final ResourceKey shader;
        /** Vertex shader, {@code null} if none. */
        private final ResourceKey vertex;
        /** CPU implementation, {@code null} if none. */
        private final CpuFilter cpu;
        /** Parameters, {@code null} to test the refusal. */
        private final List<FilterParameter> parameters;
        /** Passes, {@code null} to test the refusal. */
        private final List<FilterPass> passes;

        /**
         * Creates a filter without vertex shader and parameters.
         *
         * @param filter The identifier.
         * @param shader {@code true} to provide a fragment shader.
         * @param cpu {@code true} to provide a CPU implementation.
         */
        TestFilter(OutputFilter filter, boolean shader, boolean cpu)
        {
            this(filter, shader ? FRAGMENT_SHADER : null, null, cpu ? TestFilter::copy : null, List.of());
        }

        /**
         * Creates a filter.
         *
         * @param filter The identifier.
         * @param shader The fragment shader, {@code null} for none.
         * @param vertex The vertex shader, {@code null} for none.
         * @param cpu The CPU implementation, {@code null} for none.
         * @param parameters The parameters.
         */
        TestFilter(OutputFilter filter,
                   ResourceKey shader,
                   ResourceKey vertex,
                   CpuFilter cpu,
                   List<FilterParameter> parameters)
        {
            this(filter, shader, vertex, cpu, parameters, List.of());
        }

        /**
         * Creates a filter of passes, without shader of its own.
         *
         * @param filter The identifier.
         * @param passes The passes.
         * @param cpu The CPU implementation, {@code null} for none.
         * @param parameters The parameters.
         */
        TestFilter(OutputFilter filter, List<FilterPass> passes, CpuFilter cpu, List<FilterParameter> parameters)
        {
            this(filter, null, null, cpu, parameters, passes);
        }

        /**
         * Creates a filter.
         *
         * @param filter The identifier.
         * @param shader The fragment shader, {@code null} for none.
         * @param vertex The vertex shader, {@code null} for none.
         * @param cpu The CPU implementation, {@code null} for none.
         * @param parameters The parameters.
         * @param passes The passes.
         */
        TestFilter(OutputFilter filter,
                   ResourceKey shader,
                   ResourceKey vertex,
                   CpuFilter cpu,
                   List<FilterParameter> parameters,
                   List<FilterPass> passes)
        {
            this.filter = filter;
            this.shader = shader;
            this.vertex = vertex;
            this.cpu = cpu;
            this.parameters = parameters;
            this.passes = passes;
        }

        @Override
        public OutputFilter getFilter()
        {
            return filter;
        }

        @Override
        public ResourceKey getFragmentShader()
        {
            return shader;
        }

        @Override
        public ResourceKey getVertexShader()
        {
            return vertex;
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return parameters;
        }

        @Override
        public List<FilterPass> getPasses()
        {
            return passes;
        }

        @Override
        public CpuFilter getCpuFilter()
        {
            return cpu;
        }
    }
}
