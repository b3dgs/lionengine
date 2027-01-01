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
package com.b3dgs.lionengine.render.opengl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.ManualLoopDriver;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.TestHqxRules;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of {@link GlRenderBackend} over a fake binding: the sprite pass, the presentation, the filters, the context
 * loss and the failures (ADR-0006, ADR-0047, ADR-0064, ADR-0114, ADR-0127, ADR-0131, REQ-SPRITE-010,
 * REQ-PLATFORM-002, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-006, REQ-SPRITE-016).
 */
final class GlRenderBackendTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Custom post filter of the tests. */
    private static final OutputFilter GLOW = new OutputFilter("game:glow", FilterKind.POST);
    /** Custom scaling filter of the tests. */
    private static final OutputFilter SHARP = new OutputFilter("game:sharp", FilterKind.SCALING);
    /** Custom post filter of the tests with a vertex shader and a parameter. */
    private static final OutputFilter WAVE = new OutputFilter("game:wave", FilterKind.POST);
    /** Parameter of {@link #WAVE}. */
    private static final FilterParameter AMPLITUDE = new FilterParameter("amplitude", 0.25F, 0.0F, 1.0F);
    /** Tolerance of a float value. */
    private static final float EPSILON = 1.0E-6F;
    /** Allocation tolerance of a steady-state round, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates a custom filter with a fragment shader.
     *
     * @param filter The identifier.
     * @param shader The fragment shader.
     * @return The custom filter.
     */
    private static CustomFilter custom(OutputFilter filter, ResourceKey shader)
    {
        return new CustomFilter()
        {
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
        };
    }

    /**
     * Creates a custom filter with a fragment shader, a vertex shader and parameters.
     *
     * @param filter The identifier.
     * @param fragment The fragment shader.
     * @param vertex The vertex shader.
     * @param parameters The parameters.
     * @return The custom filter.
     */
    private static CustomFilter custom(OutputFilter filter,
                                       ResourceKey fragment,
                                       ResourceKey vertex,
                                       List<FilterParameter> parameters)
    {
        return new CustomFilter()
        {
            @Override
            public OutputFilter getFilter()
            {
                return filter;
            }

            @Override
            public ResourceKey getFragmentShader()
            {
                return fragment;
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
        };
    }

    /**
     * Returns the draws of a framebuffer.
     *
     * @param draws The draws.
     * @param framebuffer The framebuffer, {@code 0} for the surface.
     * @return The draws on it, in order.
     */
    private static List<FakeGl.Draw> on(List<FakeGl.Draw> draws, int framebuffer)
    {
        return draws.stream().filter(draw -> draw.framebuffer() == framebuffer).toList();
    }

    /** Context of the test. */
    private final FakeGlContext context = new FakeGlContext();
    /** Binding of the test. */
    private final FakeGl gl = context.getFakeGl();
    /** Commands of the test. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

    /**
     * Creates a backend attached to a platform requesting a filter chain.
     *
     * @param filters The requested chain.
     * @return The platform.
     */
    private HeadlessPlatform attach(List<OutputFilter> filters)
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context, filters);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));
        backend.register(custom(SHARP, GlFixtures.GLOW_SHADER));
        platform.attach(backend);
        return platform;
    }

    /**
     * Presents the commands with the backend of a platform.
     *
     * @param platform The platform with the backend.
     * @param backend The backend.
     */
    private void present(HeadlessPlatform platform, GlRenderBackend backend)
    {
        platform.attach(backend);
        backend.present(commands);
    }

    /**
     * Arguments are checked: a platform, resources and a GL context are required.
     */
    @Test
    void testArguments()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final HeadlessPlatform withoutContext = new HeadlessPlatform(WIDTH,
                                                                     HEIGHT,
                                                                     GlFixtures.request(Collections.emptyList()),
                                                                     GlFixtures.SINK);

        final Resources resources = GlFixtures.resources();
        assertThrows(IllegalArgumentException.class, () -> new GlRenderBackend(null, resources));
        assertThrows(IllegalArgumentException.class, () -> new GlRenderBackend(platform, null));
        assertThrows(IllegalArgumentException.class, () -> new GlRenderBackend(withoutContext, resources));
        final GlRenderBackend backend = new GlRenderBackend(platform, resources);
        assertTrue(backend.isSupported(OutputFilter.BILINEAR));
        assertFalse(backend.isSupported(OutputFilter.HQ2X));
        assertFalse(backend.isSupported(OutputFilter.HQ3X));
        backend.registerHqx(new TestHqxRules());
        assertTrue(backend.isSupported(OutputFilter.HQ2X));
        assertTrue(backend.isSupported(OutputFilter.HQ3X));
        assertTrue(backend.isSupported(OutputFilter.CRT));
    }

    /**
     * The shaders carry the header of the shading language version of the context: {@code #version 100} with the
     * fragment precision on OpenGL ES 2.0, {@code #version 120} without precision qualifier on desktop OpenGL 2.1;
     * another version is refused (ADR-0033, ADR-0124).
     */
    @Test
    void testShadingLanguageVersion()
    {
        final FakeGlContext desktop = new FakeGlContext(GlShaders.DESKTOP_120);
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH,
                                                              HEIGHT,
                                                              desktop,
                                                              List.of(OutputFilter.NONE, GLOW));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));
        commands.add(backend.getTextureStore().create(1, 1, new int[1]), 0, 0, 1, 1);

        present(platform, backend);

        final FakeGl desktopGl = desktop.getFakeGl();
        final List<FakeGl.Draw> draws = desktopGl.getDraws();
        assertEquals(4, draws.size());
        for (final FakeGl.Draw draw : draws)
        {
            final String fragment = desktopGl.getFragmentSource(draw.program());
            assertTrue(fragment.startsWith("#version 120\n"), fragment);
            assertFalse(fragment.contains("precision"), fragment);
        }
        assertTrue(desktopGl.getFragmentSource(draws.get(2).program()).endsWith(GlFixtures.GLOW));
        assertEquals("#version 100\n", GlShaders.vertexHeader(GlShaders.ES_100));
        assertTrue(GlShaders.fragmentHeader(GlShaders.ES_100).contains("precision mediump float;"));

        final HeadlessPlatform other = GlFixtures.platform(WIDTH, HEIGHT, new FakeGlContext(130));
        final Resources resources = GlFixtures.resources();
        assertThrows(IllegalArgumentException.class, () -> new GlRenderBackend(other, resources));
    }

    /**
     * A backend made without resources draws the entries and implements the standard filters; a custom filter with a
     * shader is refused, its file being missing, and a platform without context as by the other constructor (ADR-0460).
     */
    @Test
    void testWithoutResources()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform);
        commands.add(backend.getTextureStore().create(1, 1, new int[1]), 0, 0, 1, 1);

        present(platform, backend);

        assertEquals(1, backend.getDrawCalls());
        assertTrue(backend.isSupported(OutputFilter.CRT));
        final CustomFilter glow = custom(GLOW, GlFixtures.GLOW_SHADER);
        assertThrows(ResourceException.class, () -> backend.register(glow));
        assertFalse(backend.isSupported(GLOW));
        assertThrows(IllegalArgumentException.class, () -> new GlRenderBackend(null));
    }

    /**
     * Without a current context nothing is drawn.
     */
    @Test
    void testWithoutContext()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        commands.add(backend.getTextureStore().create(1, 1, new int[1]), 0, 0, 1, 1);
        context.setCurrent(false);

        present(platform, backend);

        assertTrue(gl.getDraws().isEmpty());
        assertEquals(0, gl.getClears());
        assertEquals(0, backend.getDrawCalls());
    }

    /**
     * The entries are drawn on the logical frame in batches sharing a texture, with the uniforms of the frame; the
     * frame is then drawn opaque over the whole surface with nearest-neighbor sampling; the batches are the draw calls
     * of the frame (ADR-0215).
     */
    @Test
    void testFrame()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final int first = backend.getTextureStore().create(2, 2, new int[4]);
        final int second = backend.getTextureStore().create(1, 1, new int[1]);
        commands.add(first, 0, 0, 2, 2);
        commands.add(first, 0, 0, 2, 2).position(4.0F, 0.0F);
        commands.add(second, 0, 0, 1, 1).layer(1);
        commands.add(first, 0, 0, 2, 2).layer(2);
        commands.add(backend.getTextureStore().create(1, 1, new int[1]), 5, 5, 1, 1);

        present(platform, backend);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(4, draws.size());
        assertEquals(3, backend.getDrawCalls());
        final FakeGl.Draw batch = draws.get(0);
        assertNotEquals(0, batch.framebuffer());
        assertEquals(12, batch.count());
        assertEquals(GlValues.TRIANGLES, batch.mode());
        assertTrue(batch.blend());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, batch.viewport());
        assertEquals(6, draws.get(1).count());
        assertNotEquals(batch.texture(), draws.get(1).texture());
        assertEquals(batch.texture(), draws.get(2).texture());
        assertArrayEquals(new float[]
        {
            2.0F / WIDTH, 2.0F / HEIGHT
        }, gl.getUniform(batch.program(), GlShaders.FRAME), EPSILON);
        assertArrayEquals(new float[]
        {
            0.0F, 0.0F, 0.0F, 1.0F
        }, gl.getClearColor(), EPSILON);

        final FakeGl.Draw frame = draws.get(3);
        assertEquals(0, frame.framebuffer());
        assertEquals(GlValues.TRIANGLE_STRIP, frame.mode());
        assertFalse(frame.blend());
        assertNull(frame.scissor());
        assertEquals(GlValues.NEAREST, frame.filter());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, frame.viewport());
        assertEquals(2, gl.getClears());
    }

    /**
     * Each viewport clips its entries with the scissor box, in rows from the bottom, limited to the frame.
     */
    @Test
    void testViewport()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final int texture = backend.getTextureStore().create(1, 1, new int[1]);
        commands.add(texture, 0, 0, 1, 1);
        commands.setViewport(new Viewport(10, 20, 100, 50));
        commands.add(texture, 0, 0, 1, 1);
        commands.setViewport(new Viewport(-8, -8, WIDTH, HEIGHT));
        commands.add(texture, 0, 0, 1, 1);

        present(platform, backend);

        final List<FakeGl.Draw> sprites = on(gl.getDraws(), gl.getDraws().get(0).framebuffer());
        assertEquals(3, sprites.size());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, sprites.get(0).scissor());
        assertArrayEquals(new int[]
        {
            10, HEIGHT - 70, 100, 50
        }, sprites.get(1).scissor());
        assertArrayEquals(new int[]
        {
            0, 8, WIDTH - 8, HEIGHT - 8
        }, sprites.get(2).scissor());
    }

    /**
     * A viewport that goes as far as the largest coordinate clips its entries and its lights to the right and bottom
     * edges of the target, the guard band that moves it right included (ADR-0452, ADR-0460).
     */
    @Test
    void testViewportToTheLargestEdge()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(1, 1, new int[1]);
        commands.setGuard(8);
        commands.setViewport(new Viewport(10, 20, Integer.MAX_VALUE - 10, Integer.MAX_VALUE - 20));
        commands.add(texture, 0, 0, 1, 1).normalMap(texture);
        commands.lighting(0, 0x804020);
        commands.light(5.0F, 6.0F, 8.0F, 0xFF8000, 2.0F);

        backend.present(commands);

        final int[] scissor =
        {
            18, 0, WIDTH - 2, HEIGHT - 20
        };
        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(6, draws.size());
        for (int i = 0; i < 4; i++)
        {
            assertArrayEquals(scissor, draws.get(i).scissor(), "draw " + i);
        }
    }

    /**
     * The frame is drawn into the presentation geometry of the platform, in rows from the bottom of the surface.
     */
    @Test
    void testGeometry()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        platform.attach(backend);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        platform.resize(640, 601);
        inbox.deliverAll();

        backend.present(commands);

        final FakeGl.Draw frame = gl.getDraws().get(0);
        assertEquals(0, frame.framebuffer());
        assertArrayEquals(new int[]
        {
            0, 61, 640, 480
        }, frame.viewport());
    }

    /**
     * {@code BILINEAR} draws the frame with bilinear filtering.
     */
    @Test
    void testBilinear()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.BILINEAR));
        assertEquals(List.of(OutputFilter.BILINEAR), platform.getEffectiveResult().effective().filters());
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        present(platform, backend);

        assertEquals(GlValues.LINEAR, gl.getDraws().get(0).filter());
    }

    /**
     * Presents the commands with the backend of a platform whose surface is resized first.
     *
     * @param filters The requested chain.
     * @param width The surface width.
     * @param height The surface height.
     * @return The draws.
     */
    private List<FakeGl.Draw> presentResized(List<OutputFilter> filters, int width, int height)
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context, filters);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.registerHqx(new TestHqxRules());
        platform.attach(backend);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        platform.resize(width, height);
        inbox.deliverAll();
        assertEquals(filters, platform.getEffectiveResult().effective().filters());
        backend.present(commands);
        return gl.getDraws();
    }

    /**
     * Asserts that a draw is an hqx pass: the program of the scale compiled with the header of the context, the source
     * size, and the texture of the rules on unit 2, {@value Hqx#PATTERNS} texels wide and one row per edge state and
     * pixel, whose texels hold the rules of {@link Hqx}.
     *
     * @param draw The draw.
     * @param scale The scale of hqx.
     */
    private void assertHqx(FakeGl.Draw draw, int scale)
    {
        assertNotEquals(0, draw.framebuffer());
        assertEquals(GlValues.NEAREST, draw.filter());
        assertEquals(GlShaders.fragmentHeader(GlShaders.ES_100) + GlShaders.hqxFragment(scale),
                     gl.getFragmentSource(draw.program()));
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(draw.program(), GlShaders.SOURCE_SIZE), EPSILON);
        assertEquals(2.0F, gl.getUniform(draw.program(), GlShaders.RULES)[0], EPSILON);
        assertNotEquals(0, draw.texture2());
        assertEquals(Hqx.PATTERNS, gl.getWidth(draw.texture2()));
        assertEquals(Hqx.EDGE_STATES * scale * scale, gl.getHeight(draw.texture2()));
        final byte[] texels = gl.getImage(draw.texture2());
        final Hqx hqx = new Hqx(scale, new TestHqxRules());
        final int pixels = scale * scale;
        for (int row = 0; row < Hqx.EDGE_STATES * pixels; row++)
        {
            for (int pattern = 0; pattern < Hqx.PATTERNS; pattern++)
            {
                final int index = (row * Hqx.PATTERNS + pattern) * 4;
                final int rule = hqx.getRule(pattern, row / pixels, row % pixels);
                assertEquals(rule & 0xFF, texels[index] & 0xFF);
                assertEquals(rule >> 8 & 0xFF, texels[index + 1] & 0xFF);
                assertEquals(rule >> 16 & 0xFF, texels[index + 2] & 0xFF);
                assertEquals(0xFF, texels[index + 3] & 0xFF);
            }
        }
    }

    /**
     * At a presentation scale of 2, {@code HQ2X} is kept and drawn by the hqx program of a scale of 2 (ADR-0169): the
     * frame is doubled, with the rules on texture unit 2, into a target of twice its size, which here is the geometry
     * size, then drawn to the surface nearest-neighbor; the rules are uploaded once.
     */
    @Test
    void testHq2x()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context, List.of(OutputFilter.HQ2X));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.registerHqx(new TestHqxRules());
        platform.attach(backend);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        platform.resize(2 * WIDTH, 2 * HEIGHT);
        inbox.deliverAll();
        backend.present(commands);
        final List<FakeGl.Draw> draws = List.copyOf(gl.getDraws());

        assertEquals(2, draws.size());
        final FakeGl.Draw doubled = draws.get(0);
        final FakeGl.Draw result = draws.get(1);
        assertHqx(doubled, 2);
        assertArrayEquals(new int[]
        {
            0, 0, 2 * WIDTH, 2 * HEIGHT
        }, doubled.viewport());
        assertEquals(0, result.framebuffer());
        assertEquals(GlValues.NEAREST, result.filter());
        assertArrayEquals(new int[]
        {
            0, 0, 2 * WIDTH, 2 * HEIGHT
        }, result.viewport());

        final int uploads = gl.getUploads();
        gl.getDraws().clear();
        backend.present(commands);
        assertEquals(doubled.texture2(), gl.getDraws().get(0).texture2());
        assertEquals(uploads, gl.getUploads());
    }

    /**
     * At a presentation scale of 3, {@code HQ3X} is kept and drawn by the hqx program of a scale of 3, its target of
     * three times the frame being the geometry size; at a scale of 2 it is drawn by the program of {@code HQ2X}, below
     * 2 as {@code NONE} (ADR-0169).
     */
    @Test
    void testHq3x()
    {
        List<FakeGl.Draw> draws = presentResized(List.of(OutputFilter.HQ3X), 3 * WIDTH, 3 * HEIGHT);
        assertEquals(2, draws.size());
        assertHqx(draws.get(0), 3);
        assertArrayEquals(new int[]
        {
            0, 0, 3 * WIDTH, 3 * HEIGHT
        }, draws.get(0).viewport());
        assertEquals(0, draws.get(1).framebuffer());

        gl.getDraws().clear();
        draws = presentResized(List.of(OutputFilter.HQ3X), 2 * WIDTH, 2 * HEIGHT);
        assertEquals(2, draws.size());
        assertHqx(draws.get(0), 2);

        gl.getDraws().clear();
        draws = presentResized(List.of(OutputFilter.HQ3X), 2 * WIDTH - 1, 2 * HEIGHT);
        assertEquals(1, draws.size());
        assertEquals(0, draws.get(0).framebuffer());
        assertEquals(GlValues.NEAREST, draws.get(0).filter());
    }

    /**
     * At a scale above 2 the doubled frame is drawn to the geometry size nearest-neighbor; with a post filter it is the
     * input of the post filter; below 2 {@code HQ2X} draws the frame as {@code NONE} (ADR-0169).
     */
    @Test
    void testHq2xScales()
    {
        List<FakeGl.Draw> draws = presentResized(List.of(OutputFilter.HQ2X), 3 * WIDTH, 3 * HEIGHT);
        assertEquals(3, draws.size());
        assertTrue(gl.getFragmentSource(draws.get(0).program()).endsWith(GlShaders.hqxFragment(2)));
        assertArrayEquals(new int[]
        {
            0, 0, 2 * WIDTH, 2 * HEIGHT
        }, draws.get(0).viewport());
        assertArrayEquals(new int[]
        {
            0, 0, 3 * WIDTH, 3 * HEIGHT
        }, draws.get(1).viewport());
        assertEquals(GlValues.NEAREST, draws.get(1).filter());
        assertEquals(0, draws.get(2).framebuffer());

        gl.getDraws().clear();
        draws = presentResized(List.of(OutputFilter.HQ2X, OutputFilter.CRT), 2 * WIDTH, 2 * HEIGHT);
        assertEquals(3, draws.size());
        assertTrue(gl.getFragmentSource(draws.get(0).program()).endsWith(GlShaders.hqxFragment(2)));
        assertTrue(gl.getFragmentSource(draws.get(1).program()).endsWith(GlShaders.CRT_FRAGMENT));
        assertNotEquals(0, draws.get(0).framebuffer());
        assertNotEquals(0, draws.get(1).framebuffer());
        assertNotEquals(draws.get(0).framebuffer(), draws.get(1).framebuffer());
        assertEquals(0, draws.get(2).framebuffer());

        gl.getDraws().clear();
        draws = presentResized(List.of(OutputFilter.HQ2X), 2 * WIDTH - 1, 2 * HEIGHT);
        assertEquals(1, draws.size());
        assertEquals(0, draws.get(0).framebuffer());
        assertEquals(GlValues.NEAREST, draws.get(0).filter());
    }

    /**
     * The hqx shaders carry no header, declare their scale, read their rules and use the thresholds of hqx; they compile
     * as {@code #version 120} on desktop OpenGL (ADR-0169).
     */
    @Test
    void testHqxShader()
    {
        for (int scale = Hqx.MIN_SCALE; scale <= Hqx.MAX_SCALE; scale++)
        {
            final String shader = GlShaders.hqxFragment(scale);
            assertFalse(shader.contains("#version"));
            assertFalse(shader.contains("precision"));
            assertTrue(shader.startsWith("const float SCALE = " + scale + ".0;\n"));
            assertTrue(shader.contains("uniform sampler2D u_rules;"));
            assertTrue(shader.contains("difference.x > 48.0 || difference.y > 7.0 || difference.z > 6.0"));
        }

        final FakeGlContext desktop = new FakeGlContext(GlShaders.DESKTOP_120);
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, desktop, List.of(OutputFilter.HQ3X));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.registerHqx(new TestHqxRules());
        platform.attach(backend);
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        platform.resize(3 * WIDTH, 3 * HEIGHT);
        inbox.deliverAll();
        backend.present(commands);
        final FakeGl desktopGl = desktop.getFakeGl();
        final int program = desktopGl.getDraws().get(0).program();
        assertEquals("#version 120\n" + GlShaders.hqxFragment(3), desktopGl.getFragmentSource(program));
    }

    /**
     * A chain with a custom post filter scales the frame into a target of the geometry size, runs the filter into the
     * other target with its uniforms, and draws the result without scaling.
     */
    @Test
    void testPostFilter()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.BILINEAR, GLOW));
        assertEquals(List.of(OutputFilter.BILINEAR, GLOW), platform.getEffectiveResult().effective().filters());
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));

        present(platform, backend);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(3, draws.size());
        final FakeGl.Draw scale = draws.get(0);
        final FakeGl.Draw glow = draws.get(1);
        final FakeGl.Draw result = draws.get(2);
        assertNotEquals(0, scale.framebuffer());
        assertEquals(GlValues.LINEAR, scale.filter());
        assertNotEquals(scale.framebuffer(), glow.framebuffer());
        assertNotEquals(0, glow.framebuffer());
        assertTrue(gl.getFragmentSource(glow.program()).startsWith(GlShaders.fragmentHeader(GlShaders.ES_100)));
        assertTrue(gl.getFragmentSource(glow.program()).endsWith(GlFixtures.GLOW));
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(glow.program(), GlShaders.SOURCE_SIZE), EPSILON);
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(glow.program(), GlShaders.OUTPUT_SIZE), EPSILON);
        assertTrue(gl.getUniform(glow.program(), GlShaders.TIME)[0] >= 0.0F);
        assertEquals(0, result.framebuffer());
        assertEquals(GlValues.NEAREST, result.filter());
        assertNotEquals(scale.program(), glow.program());
        assertEquals(scale.program(), result.program());
    }

    /**
     * The standard CRT runs as a post filter on the frame scaled to the geometry size, with its shader compiled with the
     * header of the context, the standard uniforms and the logical frame size; the result is drawn without scaling
     * (ADR-0127).
     */
    @Test
    void testCrt()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.NONE, OutputFilter.CRT));
        assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());
        assertFalse(platform.getEffectiveResult().degraded());
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());

        present(platform, backend);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(3, draws.size());
        final FakeGl.Draw scale = draws.get(0);
        final FakeGl.Draw crt = draws.get(1);
        final FakeGl.Draw result = draws.get(2);
        assertNotEquals(0, scale.framebuffer());
        assertEquals(GlValues.NEAREST, scale.filter());
        assertNotEquals(0, crt.framebuffer());
        assertNotEquals(scale.framebuffer(), crt.framebuffer());
        assertEquals(GlValues.NEAREST, crt.filter());
        assertEquals(GlShaders.fragmentHeader(GlShaders.ES_100) + GlShaders.CRT_FRAGMENT,
                     gl.getFragmentSource(crt.program()));
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(crt.program(), GlShaders.FRAME_SIZE), EPSILON);
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(crt.program(), GlShaders.OUTPUT_SIZE), EPSILON);
        assertEquals(0, result.framebuffer());
        assertEquals(scale.program(), result.program());
    }

    /**
     * A switch of the logical frame size of the platform is followed at the next present: the sprites are drawn into a
     * frame of the new size, the frame uniform and the frame size of the CRT follow it, and the presentation scales it
     * to the same surface (ADR-0451, REQ-DISPLAY-012).
     */
    @Test
    void testLogicalSizeSwitch()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.CRT));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final int texture = backend.getTextureStore().create(1, 1, new int[1]);
        commands.add(texture, 0, 0, 1, 1);
        present(platform, backend);
        gl.clearDraws();

        final LogicalSize half = new LogicalSize(WIDTH / 2, HEIGHT / 2);
        assertEquals(half, platform.setLogicalSize(half));
        final CommandBuffer small = new CommandBuffer(half.width(), half.height(), 1);
        small.add(texture, 0, 0, 1, 1);
        backend.present(small);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(4, draws.size());
        final FakeGl.Draw sprites = draws.get(0);
        assertArrayEquals(new int[]
        {
            0, 0, half.width(), half.height()
        }, sprites.viewport());
        assertArrayEquals(new float[]
        {
            2.0F / half.width(), 2.0F / half.height()
        }, gl.getUniform(sprites.program(), GlShaders.FRAME), EPSILON);
        final FakeGl.Draw crt = draws.get(2);
        assertArrayEquals(new float[]
        {
            half.width(), half.height()
        }, gl.getUniform(crt.program(), GlShaders.FRAME_SIZE), EPSILON);
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, draws.get(3).viewport());

        assertEquals(new LogicalSize(WIDTH, HEIGHT), platform.setLogicalSize(new LogicalSize(WIDTH, HEIGHT)));
        gl.clearDraws();
        backend.present(commands);
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, gl.getDraws().get(0).viewport());
    }

    /**
     * The CRT follows the chain order: after the scaling, before a custom post filter placed after it, each pass reading
     * the output of the previous one; the custom programs get no frame size.
     */
    @Test
    void testCrtChainOrder()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.BILINEAR, OutputFilter.CRT, GLOW));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));

        present(platform, backend);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(4, draws.size());
        assertEquals(GlValues.LINEAR, draws.get(0).filter());
        assertTrue(gl.getFragmentSource(draws.get(1).program()).endsWith(GlShaders.CRT_FRAGMENT));
        assertTrue(gl.getFragmentSource(draws.get(2).program()).endsWith(GlFixtures.GLOW));
        assertEquals(draws.get(0).framebuffer(), draws.get(2).framebuffer());
        assertNotEquals(draws.get(1).framebuffer(), draws.get(2).framebuffer());
        assertNull(gl.getUniform(draws.get(2).program(), GlShaders.FRAME_SIZE));
        assertEquals(0, draws.get(3).framebuffer());
    }

    /**
     * The CRT shader carries no header, reads its source with the curved coordinate and declares a uniform per
     * standard parameter; it is compiled with the header of the context; the fragment header of version 100 gives the
     * highest precision of the device to {@code float} and {@code int} (ADR-0127, ADR-0131).
     */
    @Test
    void testCrtShader()
    {
        assertFalse(GlShaders.CRT_FRAGMENT.contains("#version"));
        assertFalse(GlShaders.CRT_FRAGMENT.contains("precision"));
        assertTrue(GlShaders.CRT_FRAGMENT.contains("texture2D(u_source, uv)"));
        assertTrue(GlShaders.CRT_FRAGMENT.contains("gl_FragColor"));
        for (final FilterParameter parameter : FilterParameter.standard(OutputFilter.CRT))
        {
            assertTrue(GlShaders.CRT_FRAGMENT.contains("uniform float " + parameter.name() + ";\n"),
                       parameter::name);
        }
        final String header = GlShaders.fragmentHeader(GlShaders.ES_100);
        assertTrue(header.contains("precision highp int;"));
        assertTrue(header.contains("precision mediump int;"));
        assertEquals(header, GlShaders.filterVertexHeader(GlShaders.ES_100));
        assertEquals("#version 120\n", GlShaders.filterVertexHeader(GlShaders.DESKTOP_120));

        final FakeGlContext desktop = new FakeGlContext(GlShaders.DESKTOP_120);
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, desktop, List.of(OutputFilter.CRT));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        present(platform, backend);
        final FakeGl desktopGl = desktop.getFakeGl();
        final int program = desktopGl.getDraws().get(1).program();
        assertEquals("#version 120\n" + GlShaders.CRT_FRAGMENT, desktopGl.getFragmentSource(program));
        assertEquals("#version 120\n" + GlShaders.PRESENT_VERTEX, desktopGl.getVertexSource(program));
    }

    /**
     * The CRT program gets the defaults of its parameters, then from the next frame the values the game sets; a value
     * outside the range is refused without change (ADR-0131, REQ-FILTER-005).
     */
    @Test
    void testCrtParameters()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.CRT));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());

        present(platform, backend);

        final int program = gl.getDraws().get(1).program();
        for (final FilterParameter parameter : FilterParameter.standard(OutputFilter.CRT))
        {
            assertEquals(parameter.defaultValue(), gl.getUniform(program, parameter.name())[0], EPSILON);
        }
        final String curvature = FilterParameter.CRT_CURVATURE.name();
        backend.setParameter(OutputFilter.CRT, FilterParameter.CRT_MASK.name(), 0.5F);
        backend.setParameter(OutputFilter.CRT, curvature, 0.25F);
        assertThrows(IllegalArgumentException.class, () -> backend.setParameter(OutputFilter.CRT, curvature, 0.3F));
        assertEquals(0.0F, gl.getUniform(program, FilterParameter.CRT_MASK.name())[0], EPSILON);

        backend.present(commands);

        assertEquals(0.5F, gl.getUniform(program, FilterParameter.CRT_MASK.name())[0], EPSILON);
        assertEquals(0.25F, gl.getUniform(program, FilterParameter.CRT_CURVATURE.name())[0], EPSILON);
        assertEquals(FilterParameter.CRT_SCANLINE.defaultValue(),
                     gl.getUniform(program, FilterParameter.CRT_SCANLINE.name())[0],
                     EPSILON);
    }

    /**
     * A custom filter with a vertex shader is compiled with it, after the fragment header of the context, and gets
     * its parameters and the frame count, which counts the presented frames from {@code 0}; the time does not go back
     * (ADR-0131, REQ-FILTER-005, REQ-FILTER-006).
     */
    @Test
    void testVertexStage()
    {
        final HeadlessPlatform platform = attach(List.of(OutputFilter.NONE, WAVE));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(WAVE, GlFixtures.GLOW_SHADER, GlFixtures.WAVE_VERTEX, List.of(AMPLITUDE)));
        assertTrue(backend.isSupported(WAVE));

        present(platform, backend);

        final FakeGl.Draw wave = gl.getDraws().get(1);
        final String header = GlShaders.fragmentHeader(GlShaders.ES_100);
        assertEquals(header + GlFixtures.WAVE, gl.getVertexSource(wave.program()));
        assertEquals(header + GlFixtures.GLOW, gl.getFragmentSource(wave.program()));
        assertEquals(0.25F, gl.getUniform(wave.program(), AMPLITUDE.name())[0], EPSILON);
        assertEquals(0.0F, gl.getUniform(wave.program(), GlShaders.FRAME_COUNT)[0], EPSILON);
        final float first = gl.getUniform(wave.program(), GlShaders.TIME)[0];

        backend.setParameter(WAVE, AMPLITUDE.name(), 1.0F);
        backend.present(commands);
        backend.present(commands);

        assertEquals(1.0F, gl.getUniform(wave.program(), AMPLITUDE.name())[0], EPSILON);
        assertEquals(2.0F, gl.getUniform(wave.program(), GlShaders.FRAME_COUNT)[0], EPSILON);
        assertTrue(gl.getUniform(wave.program(), GlShaders.TIME)[0] >= first);
        assertEquals(List.of(AMPLITUDE), backend.getParameters(WAVE));
        assertEquals(1.0F, backend.getParameter(WAVE, AMPLITUDE.name()));
    }

    /**
     * The frame count is given to the custom scaling filter too, and counts the frames presented without filter pass;
     * a custom filter without parameter gets the frame count and no parameter uniform (ADR-0131).
     */
    @Test
    void testFrameCount()
    {
        final HeadlessPlatform platform = attach(List.of());
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(SHARP, GlFixtures.GLOW_SHADER));
        present(platform, backend);
        backend.present(commands);
        platform.apply(GlFixtures.request(List.of(SHARP)));
        final InboxSpy inbox = new InboxSpy();
        platform.start(new ManualLoopDriver(), inbox);
        platform.iterate();
        gl.clearDraws();

        backend.present(commands);

        final FakeGl.Draw sharp = gl.getDraws().get(0);
        assertEquals(2.0F, gl.getUniform(sharp.program(), GlShaders.FRAME_COUNT)[0], EPSILON);
        assertNull(gl.getUniform(sharp.program(), AMPLITUDE.name()));
    }

    /**
     * A filter with a vertex shader alone has no implementation and is refused (ADR-0460); a missing vertex shader
     * fails the registration. Both register nothing (ADR-0131).
     */
    @Test
    void testVertexShaderAlone()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final ResourceKey missing = new ResourceKey("shaders/missing.vert");
        final CustomFilter broken = custom(WAVE, GlFixtures.GLOW_SHADER, missing, List.of(AMPLITUDE));

        final CustomFilter alone = custom(GLOW, null, GlFixtures.WAVE_VERTEX, List.of(AMPLITUDE));
        assertThrows(IllegalArgumentException.class, () -> backend.register(alone));
        assertThrows(ResourceException.class, () -> backend.register(broken));

        assertFalse(backend.isSupported(GLOW));
        assertEquals(Collections.emptyList(), backend.getParameters(GLOW));
        assertFalse(backend.isSupported(WAVE));
        assertEquals(Collections.emptyList(), backend.getParameters(WAVE));
        backend.register(custom(WAVE, GlFixtures.GLOW_SHADER, GlFixtures.WAVE_VERTEX, List.of()));
        assertTrue(backend.isSupported(WAVE));
    }

    /**
     * A custom scaling filter runs first, from the logical frame to the geometry size.
     */
    @Test
    void testScalingFilter()
    {
        final HeadlessPlatform platform = attach(List.of(SHARP, GLOW));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(SHARP, GlFixtures.GLOW_SHADER));
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));

        present(platform, backend);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(3, draws.size());
        final int sharp = draws.get(0).program();
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(sharp, GlShaders.SOURCE_SIZE), EPSILON);
        assertNotEquals(sharp, draws.get(1).program());
        assertEquals(0, draws.get(2).framebuffer());
    }

    /**
     * After a context loss the programs, buffers, targets and textures are made again in the new context.
     */
    @Test
    void testContextLoss()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        commands.add(backend.getTextureStore().create(1, 1, new int[1]), 0, 0, 1, 1);
        present(platform, backend);
        final FakeGl.Draw before = gl.getDraws().get(0);
        context.lose();
        gl.clearDraws();

        backend.present(commands);

        final FakeGl.Draw after = gl.getDraws().get(0);
        assertEquals(2, gl.getUploads());
        assertNotEquals(before.program(), after.program());
        assertNotEquals(before.framebuffer(), after.framebuffer());
        assertNotEquals(before.texture(), after.texture());
        assertFalse(gl.isGone(after.program()));
        assertTrue(gl.isGone(before.program()));
    }

    /**
     * A shader that does not compile, a program that does not link and an incomplete framebuffer fail the
     * presentation with the log of the driver; a missing shader fails the registration.
     */
    @Test
    void testFailures()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());

        gl.setCompileError("bad shader");
        assertEquals("Vertex shader not compiled: bad shader",
                     assertThrows(IllegalStateException.class, () -> backend.present(commands)).getMessage());
        gl.setCompileError(null);
        gl.setLinkError("bad link");
        assertEquals("Program not linked: bad link",
                     assertThrows(IllegalStateException.class, () -> backend.present(commands)).getMessage());

        final GlRenderBackend incomplete = new GlRenderBackend(platform, GlFixtures.resources());
        gl.setLinkError(null);
        gl.setFramebufferStatus(0);
        assertThrows(IllegalStateException.class, () -> incomplete.present(commands));

        final CustomFilter missing = custom(GLOW, new ResourceKey("shaders/missing.frag"));
        assertThrows(ResourceException.class, () -> backend.register(missing));
    }

    /**
     * A filter whose shader the driver refuses, at the compilation or at the link, is told by its preparation instead
     * of ending the next present: the frames go on, the filter stays supported, and it can be prepared again. A filter
     * prepared has nothing left to compile when it is shown, until the context is lost (ADR-0479).
     */
    @Test
    void testPrepareRefused()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));
        present(platform, backend);

        gl.setCompileError("bad shader");
        assertFalse(backend.prepare(GLOW));
        assertTrue(backend.isSupported(GLOW));
        backend.present(commands);
        gl.setCompileError(null);
        gl.setLinkError("bad link");
        assertFalse(backend.prepare(GLOW));
        gl.setLinkError(null);
        assertTrue(backend.prepare(GLOW));

        gl.setCompileError("bad shader");
        assertTrue(backend.prepare(GLOW));
        commands.effect(0, GLOW);
        gl.clearDraws();
        backend.present(commands);
        assertTrue(gl.getFragmentSource(gl.getDraws().get(0).program()).endsWith(GlFixtures.GLOW));

        context.lose();
        assertFalse(backend.prepare(GLOW));
    }

    /**
     * The error of the driver is written to the log with the filter and the stage it refuses, once for an error however
     * often the filter is prepared, and an accepted filter writes nothing; the filters without a program of their own
     * either. {@code HQ3X} names {@code HQ2X}, the first it needs (ADR-0490).
     */
    @Test
    void testPrepareLog()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.registerHqx(new TestHqxRules());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));
        final String refused = "WARNING: Output filter " + GLOW.id() + " refused by the graphics driver: ";

        gl.setCompileError("0:3: syntax error\n", GlValues.FRAGMENT_SHADER);
        assertFalse(backend.prepare(GLOW));
        assertFalse(backend.prepare(GLOW));
        assertEquals(List.of(refused + "Fragment shader not compiled: 0:3: syntax error"), context.getMessages());

        gl.setCompileError("bad shader", GlValues.VERTEX_SHADER);
        assertFalse(backend.prepare(GLOW));
        gl.setCompileError(null);
        gl.setLinkError("bad link");
        assertFalse(backend.prepare(GLOW));
        assertFalse(backend.prepare(OutputFilter.HQ3X));
        final List<String> messages = context.getMessages();
        assertEquals(List.of(refused + "Vertex shader not compiled: bad shader",
                             refused + "Program not linked: bad link",
                             "WARNING: Output filter " + OutputFilter.HQ2X.id()
                                                                      + " refused by the graphics driver: Program not "
                                                                      + "linked: bad link"),
                     messages.subList(1, messages.size()));

        gl.setLinkError(null);
        assertTrue(backend.prepare(GLOW));
        assertTrue(backend.prepare(OutputFilter.NONE));
        assertEquals(messages, context.getMessages());
    }

    /**
     * Without a current context, the preparation compiles nothing and tells what is implemented; with one, the
     * filters drawn without a program of their own need nothing, and {@code HQ3X} is ready for the scales where it is
     * drawn as {@code HQ2X} too (ADR-0479, ADR-0169).
     */
    @Test
    void testPrepareStandard()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.registerHqx(new TestHqxRules());
        gl.setCompileError("bad shader");
        context.setCurrent(false);
        assertTrue(backend.prepare(OutputFilter.CRT));
        assertFalse(backend.prepare(GLOW));

        context.setCurrent(true);
        assertTrue(backend.prepare(OutputFilter.NONE));
        assertTrue(backend.prepare(OutputFilter.BILINEAR));
        assertFalse(backend.prepare(OutputFilter.CRT));
        assertFalse(backend.prepare(OutputFilter.HQ2X));
        assertFalse(backend.prepare(OutputFilter.HQ3X));

        gl.setCompileError(null);
        assertTrue(backend.prepare(OutputFilter.HQ3X));
        gl.setCompileError("bad shader");
        assertTrue(backend.prepare(OutputFilter.HQ2X));
    }

    /**
     * Returns the expected call writing quads in the sprite vertex buffer.
     *
     * @param buffer The vertex buffer.
     * @param quad The rank of the first quad in the buffer.
     * @param quads The number of quads.
     * @return The call.
     */
    private static FakeGl.BufferCall write(int buffer, int quad, int quads)
    {
        final int bytes = GlQuads.VERTEX_BYTES * GlQuads.VERTICES_PER_QUAD;
        return new FakeGl.BufferCall(GlValues.ARRAY_BUFFER, buffer, false, quad * bytes, quads * bytes, true);
    }

    /**
     * Returns the expected orphaning of the sprite vertex buffer.
     *
     * @param buffer The vertex buffer.
     * @return The call.
     */
    private static FakeGl.BufferCall orphan(int buffer)
    {
        final int bytes = GlSprites.FRAME_QUADS * GlQuads.VERTEX_BYTES * GlQuads.VERTICES_PER_QUAD;
        return new FakeGl.BufferCall(GlValues.ARRAY_BUFFER, buffer, true, 0, bytes, false);
    }

    /**
     * Each frame orphans the sprite vertex buffer once, then writes each batch after the previous one and draws it
     * from there: every draw reads its own quads, with the color as normalized bytes (REQ-PERF-002).
     */
    @Test
    void testBufferCallsPerFrame()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final int first = backend.getTextureStore().create(2, 2, new int[4]);
        final int second = backend.getTextureStore().create(1, 1, new int[1]);
        commands.add(first, 0, 0, 2, 2);
        commands.add(first, 0, 0, 2, 2).position(4.0F, 0.0F);
        commands.add(second, 0, 0, 1, 1).position(8.0F, 6.0F).tint(0xFF336699).alpha(0.5F).layer(1);
        commands.add(first, 0, 0, 2, 2).position(10.0F, 12.0F).layer(2);
        present(platform, backend);
        gl.clearDraws();

        backend.present(commands);

        final List<FakeGl.BufferCall> calls = gl.getBufferCalls();
        assertEquals(4, calls.size());
        final int buffer = calls.get(0).buffer();
        assertEquals(List.of(orphan(buffer), write(buffer, 0, 2), write(buffer, 2, 1), write(buffer, 3, 1)), calls);
        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(12, draws.get(0).count());
        assertArrayEquals(new float[]
        {
            4.0F, 0.0F
        }, Arrays.copyOfRange(draws.get(0).vertices(), 4 * 8, 4 * 8 + 2), EPSILON);
        assertArrayEquals(new float[]
        {
            8.0F, 6.0F, 0.0F, 0.0F, 0x33 / 255.0F, 0x66 / 255.0F, 0x99 / 255.0F, 128 / 255.0F
        }, Arrays.copyOf(draws.get(1).vertices(), 8), EPSILON);
        assertArrayEquals(new float[]
        {
            10.0F, 12.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F
        }, Arrays.copyOf(draws.get(2).vertices(), 8), EPSILON);
    }

    /**
     * A frame of more quads than the vertex buffer holds orphans it again when it is full and writes the next batch
     * from its start.
     */
    @Test
    void testBufferOrphanedWhenFull()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final int texture = backend.getTextureStore().create(1, 1, new int[1]);
        final int count = GlSprites.FRAME_QUADS + 10;
        for (int i = 0; i < count; i++)
        {
            final int x = i % WIDTH;
            final int y = i / WIDTH;
            commands.add(texture, 0, 0, 1, 1).position((float) x, (float) y);
        }
        present(platform, backend);
        gl.clearDraws();

        backend.present(commands);

        final List<FakeGl.BufferCall> calls = gl.getBufferCalls();
        final int buffer = calls.get(0).buffer();
        final int batch = GlSprites.BATCH_QUADS;
        assertEquals(List.of(orphan(buffer),
                             write(buffer, 0, batch),
                             write(buffer, batch, batch),
                             write(buffer, 2 * batch, batch),
                             write(buffer, 3 * batch, batch),
                             orphan(buffer),
                             write(buffer, 0, 10)),
                     calls);
        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(6, draws.size());
        assertEquals(10 * 6, draws.get(4).count());
        final int lastX = GlSprites.FRAME_QUADS % WIDTH;
        final int lastY = GlSprites.FRAME_QUADS / WIDTH;
        assertArrayEquals(new float[]
        {
            lastX, lastY
        }, Arrays.copyOf(draws.get(4).vertices(), 2), EPSILON);
        final int fourthX = 3 * batch % WIDTH;
        final int fourthY = 3 * batch / WIDTH;
        assertArrayEquals(new float[]
        {
            fourthX, fourthY
        }, Arrays.copyOf(draws.get(3).vertices(), 2), EPSILON);
    }

    /**
     * An effect stage draws the batch before it, runs the passes of its filter from the logical frame into a target of
     * the logical size, copies the result into the frame inside its viewport with the scissor test and without
     * blending, then the sprite program draws the next layers with blending again; an effect whose filter is not
     * registered draws nothing (ADR-0209, REQ-FILTER-009).
     */
    @Test
    void testEffect()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(4, 4, new int[16]);
        commands.add(texture, 0, 0, 4, 4);
        commands.add(texture, 0, 0, 4, 4).layer(1);
        commands.effect(1, new OutputFilter("game:unknown", FilterKind.POST));
        commands.setViewport(new Viewport(10, 20, 30, 40));
        commands.effect(0, GLOW);

        backend.present(commands);

        final List<FakeGl.Draw> draws = gl.getDraws();
        final int sprites = draws.get(0).framebuffer();
        assertEquals(GlValues.TRIANGLES, draws.get(0).mode());
        final FakeGl.Draw pass = draws.get(1);
        assertEquals(GlValues.TRIANGLE_STRIP, pass.mode());
        assertNotEquals(sprites, pass.framebuffer());
        assertNull(pass.scissor());
        assertFalse(pass.blend());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, pass.viewport());
        final FakeGl.Draw copy = draws.get(2);
        assertEquals(sprites, copy.framebuffer());
        assertEquals(gl.getAttachment(pass.framebuffer()), copy.texture());
        assertArrayEquals(new int[]
        {
            10, HEIGHT - 60, 30, 40
        }, copy.scissor());
        GlFixtures.assertCut(copy, WIDTH, HEIGHT);
        assertFalse(copy.blend());
        final FakeGl.Draw next = draws.get(3);
        assertEquals(GlValues.TRIANGLES, next.mode());
        assertEquals(sprites, next.framebuffer());
        assertTrue(next.blend());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, next.scissor());
        assertEquals(GlValues.TRIANGLE_STRIP, draws.get(4).mode());
        assertEquals(0, draws.get(4).framebuffer());
        assertEquals(5, draws.size());
    }

    /**
     * A lighting stage draws the batch before it, clears the light map inside its viewport, draws each light inside it
     * as one quad of its bounding square clipped to the viewport with the blend function {@code (ONE, ONE)}, a light
     * outside the viewport drawing nothing, then multiplies the frame by the light map inside the viewport with
     * {@code (DST_COLOR, ZERO)}, the alpha kept; the sprite program then draws the next layers with its own blending.
     * Each light gives its height in radius units, half by default; a frame without normal map draws no normal image
     * and lights by the program without normals (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017).
     */
    @Test
    void testLighting()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(4, 4, new int[16]);
        commands.add(texture, 0, 0, 4, 4);
        commands.add(texture, 0, 0, 4, 4).layer(1);
        commands.setViewport(new Viewport(10, 20, 30, 40));
        commands.lighting(0, 0x804020);
        commands.light(5.0F, 6.0F, 8.0F, 0xFF8000, 2.0F);
        commands.light(1000.0F, 6.0F, 8.0F, 0xFFFFFF, 1.0F);
        commands.resetViewport();
        final int clears = gl.getClears();

        backend.present(commands);

        assertEquals(clears + 3, gl.getClears());
        final List<FakeGl.Draw> draws = gl.getDraws();
        final int sprites = draws.get(0).framebuffer();
        final int[] scissor =
        {
            10, HEIGHT - 60, 30, 40
        };
        final FakeGl.Draw lights = draws.get(1);
        assertEquals(GlValues.TRIANGLES, lights.mode());
        assertEquals(6, lights.count());
        assertNotEquals(sprites, lights.framebuffer());
        assertArrayEquals(scissor, lights.scissor());
        assertTrue(lights.blend());
        assertArrayEquals(new int[]
        {
            GlValues.ONE, GlValues.ONE, GlValues.ZERO, GlValues.ONE
        }, lights.factors());
        assertArrayEquals(new float[]
        {
            10.0F, 20.0F, -0.625F, -0.75F, 2.0F, 256.0F / 255.0F, 0.0F, 0.5F, 23.0F, 20.0F, 1.0F, -0.75F
        }, Arrays.copyOf(lights.vertices(), 12), EPSILON);
        assertArrayEquals(new float[]
        {
            10.0F, 34.0F, -0.625F, 1.0F
        }, Arrays.copyOfRange(lights.vertices(), 40, 44), EPSILON);
        assertFalse(gl.getFragmentSource(lights.program()).contains(GlShaders.NORMALS));
        final FakeGl.Draw multiply = draws.get(2);
        GlFixtures.assertCut(multiply, WIDTH, HEIGHT);
        assertEquals(sprites, multiply.framebuffer());
        assertEquals(gl.getAttachment(lights.framebuffer()), multiply.texture());
        assertArrayEquals(scissor, multiply.scissor());
        assertTrue(multiply.blend());
        assertArrayEquals(new int[]
        {
            GlValues.DST_COLOR, GlValues.ZERO, GlValues.ZERO, GlValues.ONE
        }, multiply.factors());
        final FakeGl.Draw next = draws.get(3);
        assertEquals(GlValues.TRIANGLES, next.mode());
        assertEquals(sprites, next.framebuffer());
        assertTrue(next.blend());
        assertEquals(GlValues.ONE_MINUS_SRC_ALPHA, next.factors()[1]);
        assertEquals(0, draws.get(4).framebuffer());
        assertEquals(5, draws.size());
    }

    /**
     * The lights are drawn in batches of {@link GlLights#BATCH_LIGHTS}; a lighting without light only multiplies the
     * frame by its ambient color, and a lighting whose viewport is outside the frame draws nothing (ADR-0209,
     * REQ-SPRITE-016).
     */
    @Test
    void testLightingBatches()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        platform.attach(backend);
        commands.lighting(0, 0x808080);
        final int lights = GlLights.BATCH_LIGHTS + 44;
        for (int i = 0; i < lights; i++)
        {
            commands.light((float) i, 10.0F, 4.0F, 0xFFFFFF, 1.0F);
        }
        commands.lighting(0, 0x404040);
        commands.setViewport(new Viewport(WIDTH, 0, 10, 10));
        commands.lighting(0, 0);
        commands.light(1.0F, 1.0F, 4.0F, 0xFFFFFF, 1.0F);

        backend.present(commands);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(6 * GlLights.BATCH_LIGHTS, draws.get(0).count());
        assertEquals(6 * 44, draws.get(1).count());
        assertEquals(GlValues.TRIANGLE_STRIP, draws.get(2).mode());
        assertEquals(GlValues.TRIANGLE_STRIP, draws.get(3).mode());
        assertEquals(draws.get(2).framebuffer(), draws.get(3).framebuffer());
        assertEquals(0, draws.get(4).framebuffer());
        assertEquals(5, draws.size());
    }

    /**
     * In a frame with a lighting and an entry with a normal map, the entries before the lighting are drawn a second
     * time into a normal target, without blending, an entry without normal map writing none and an {@code ADDITIVE}
     * entry skipped, the normal map on unit {@code 1}; the lights are then drawn by the program with normals reading
     * the normal image on unit {@code 0}. The entries after the last lighting are not drawn into it, and a frame whose
     * normal maps are all after its last lighting, or without lighting, draws no normal image (ADR-0209,
     * REQ-SPRITE-017).
     */
    @Test
    void testNormalMaps()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(4, 4, new int[16]);
        final int normalMap = backend.getTextureStore().create(8, 4, new int[32]);
        commands.add(texture, 0, 0, 4, 4).normalMap(normalMap).rotation(90.0F).scale(-1.0F, 1.0F);
        commands.add(texture, 0, 0, 4, 4).blend(BlendMode.ADDITIVE).normalMap(normalMap);
        commands.add(texture, 0, 0, 4, 4).position(8.0F, 0.0F);
        commands.lighting(0, 0x404040);
        commands.light(4.0F, 4.0F, 8.0F, 0xFFFFFF, 1.0F).lightHeight(2.0F);
        commands.add(texture, 0, 0, 4, 4).normalMap(normalMap).layer(1);

        backend.present(commands);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(9, draws.size());
        final int sprites = draws.get(0).framebuffer();
        final FakeGl.Draw mapped = draws.get(3);
        final FakeGl.Draw flat = draws.get(4);
        final int normals = mapped.framebuffer();
        assertNotEquals(sprites, normals);
        assertEquals(normals, flat.framebuffer());
        assertEquals(mapped.program(), flat.program());
        assertTrue(gl.getFragmentSource(mapped.program()).contains(GlShaders.NORMAL_MAP));
        assertFalse(mapped.blend());
        assertFalse(flat.blend());
        assertEquals(6, mapped.count());
        assertEquals(6, flat.count());
        assertEquals(draws.get(0).texture(), mapped.texture());
        assertNotEquals(0, mapped.texture1());
        assertEquals(1.0F, gl.getUniform(mapped.program(), GlShaders.NORMAL_MAP)[0]);
        assertEquals(0.0F, gl.getUniform(mapped.program(), GlShaders.MAPPED)[0]);
        assertArrayEquals(new float[]
        {
            8.0F, 0.0F
        }, Arrays.copyOf(flat.vertices(), 2), EPSILON);
        final FakeGl.Draw lights = draws.get(5);
        assertTrue(gl.getFragmentSource(lights.program()).contains(GlShaders.NORMALS));
        assertEquals(gl.getAttachment(normals), lights.texture());
        assertEquals(0.25F, lights.vertices()[7], EPSILON);
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(lights.program(), GlShaders.FRAME_SIZE), EPSILON);
        assertEquals(sprites, draws.get(6).framebuffer());
        assertEquals(sprites, draws.get(7).framebuffer());
        assertEquals(0, draws.get(8).framebuffer());

        gl.clearDraws();
        commands.clear();
        commands.add(texture, 0, 0, 4, 4).normalMap(normalMap).layer(1);
        commands.lighting(0, 0x404040);
        commands.light(4.0F, 4.0F, 8.0F, 0xFFFFFF, 1.0F);
        backend.present(commands);
        assertEquals(4, gl.getDraws().size());
        assertFalse(gl.getFragmentSource(gl.getDraws().get(0).program()).contains(GlShaders.NORMALS));

        gl.clearDraws();
        commands.clear();
        commands.add(texture, 0, 0, 4, 4).normalMap(normalMap);
        backend.present(commands);
        assertEquals(2, gl.getDraws().size());
    }

    /**
     * A steady frame, effect and lighting stages and normal maps included, allocates nothing (ADR-0030, ADR-0209).
     */
    @Test
    void testAllocation()
    {
        final HeadlessPlatform platform = attach(List.of(GLOW));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(custom(GLOW, GlFixtures.GLOW_SHADER));
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(4, 4, new int[16]);
        for (int i = 0; i < 8; i++)
        {
            commands.add(texture, 0, 0, 4, 4).position((float) i, (float) i).layer(i % 2);
            commands.normalMap(i % 3 == 0 ? texture : CommandBuffer.NO_NORMAL_MAP);
        }
        commands.effect(0, GLOW);
        commands.lighting(1, 0x404040);
        commands.light(4.0F, 4.0F, 8.0F, 0xFFC080, 1.5F);
        commands.light(6.0F, 2.0F, 3.0F, 0x4080FF, 1.0F);
        gl.setRecording(false);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 10; i++)
            {
                backend.present(commands);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated <= ALLOCATION_TOLERANCE, "Allocated " + allocated);
    }
}
