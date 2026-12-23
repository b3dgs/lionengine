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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of the passes of the filters of {@link GlRenderBackend} over a fake binding: the targets and their sizes, the
 * inputs and the uniforms of each pass, the engine and libretro formats, the orientation of the libretro images
 * (ADR-0135, REQ-FILTER-007, REQ-FILTER-008).
 */
final class GlPassFilterTest
{
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 240;
    /** Scaling filter of engine passes. */
    private static final OutputFilter ENGINE = new OutputFilter("game:engine-passes", FilterKind.SCALING);
    /** Post filter of libretro passes. */
    private static final OutputFilter LIBRETRO = new OutputFilter("game:libretro-passes", FilterKind.POST);
    /** Parameter of the libretro filter. */
    private static final FilterParameter STRENGTH = new FilterParameter("strength", 0.5F, 0.0F, 1.0F);
    /** Tolerance of a float value. */
    private static final float EPSILON = 1.0E-6F;
    /** Allocation tolerance of a steady-state round, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Modulo of the frame count of the second engine pass. */
    private static final int ENGINE_MODULO = 3;
    /** Frames presented by the tests. */
    private static final int FRAMES = 5;
    /** First vertex of the flipped quad: clip position, then texture coordinate. */
    private static final float[] FLIPPED_VERTEX =
    {
        -1.0F, -1.0F, 0.0F, 1.0F
    };
    /** First vertex of the libretro quad: position, texture coordinate, color. */
    private static final float[] LIBRETRO_VERTEX =
    {
        0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F
    };
    /** First vertex of the flipped libretro quad: position, texture coordinate, color. */
    private static final float[] LIBRETRO_FLIPPED_VERTEX =
    {
        0.0F, 1.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, 1.0F
    };
    /** Projection of the libretro quad, column after column. */
    private static final float[] PROJECTION =
    {
        2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, -1.0F, -1.0F, 0.0F, 1.0F
    };

    /**
     * Creates a pass of the engine format.
     *
     * @param shader The fragment shader.
     * @param scale The scale.
     * @param linear The sampling of the source.
     * @param modulo The modulo of the frame count.
     * @return The pass.
     */
    private static FilterPass engine(ResourceKey shader, PassScale scale, boolean linear, int modulo)
    {
        return new FilterPass(FilterPass.Format.ENGINE, shader, null, scale, linear, modulo, null);
    }

    /**
     * Creates a pass of the libretro format reading the file of the fixtures.
     *
     * @param scale The scale.
     * @param linear The sampling of the source.
     * @param modulo The modulo of the frame count.
     * @param alias The alias, {@code null} for none.
     * @return The pass.
     */
    private static FilterPass libretro(PassScale scale, boolean linear, int modulo, String alias)
    {
        return new FilterPass(FilterPass.Format.LIBRETRO,
                              GlFixtures.CONTRACT_LIBRETRO,
                              null,
                              scale,
                              linear,
                              modulo,
                              alias);
    }

    /**
     * Returns the first values of the vertices of a draw.
     *
     * @param draw The draw.
     * @param count The number of values.
     * @return The values.
     */
    private static float[] first(FakeGl.Draw draw, int count)
    {
        return Arrays.copyOf(draw.vertices(), count);
    }

    /** Context of the test. */
    private final FakeGlContext context = new FakeGlContext();
    /** Binding of the test. */
    private final FakeGl gl = context.getFakeGl();
    /** Commands of the test. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

    /**
     * Creates a backend with a filter of passes, attached to a platform requesting a chain.
     *
     * @param filter The filter.
     * @param chain The requested chain.
     * @return The backend.
     */
    private GlRenderBackend backend(CustomFilter filter, List<OutputFilter> chain)
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context, chain);
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(filter);
        platform.attach(backend);
        assertEquals(chain, platform.getEffectiveResult().effective().filters());
        return backend;
    }

    /**
     * Presents frames, keeping the draws of the last one.
     *
     * @param backend The backend.
     * @param frames The number of frames.
     */
    private void present(GlRenderBackend backend, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            gl.clearDraws();
            backend.present(commands);
        }
    }

    /**
     * Presents frames through a post filter of two libretro passes, the first named {@code First} at the size of its
     * source with linear filtering, the second at the output size with a modulo of 2, its parameter set to 0.75.
     *
     * @return The draws of the last frame.
     */
    private List<FakeGl.Draw> presentLibretro()
    {
        final List<FilterPass> passes = List.of(libretro(PassScale.SOURCE_SIZE, true, 0, "First"),
                                                libretro(PassScale.OUTPUT_SIZE, false, 2, null));
        final GlRenderBackend backend = backend(new PassFilter(LIBRETRO, passes, List.of(STRENGTH)), List.of(LIBRETRO));
        backend.setParameter(LIBRETRO, STRENGTH.name(), 0.75F);
        present(backend, FRAMES);
        return gl.getDraws();
    }

    /**
     * The preparation of a filter of several passes makes the program of each: its first frame compiles nothing more,
     * and a shader the driver refuses is told, in the libretro format too, its pass named in the log (ADR-0479,
     * ADR-0490, REQ-FILTER-007).
     */
    @Test
    void testPrepare()
    {
        final List<FilterPass> passes = List.of(libretro(PassScale.SOURCE_SIZE, false, 0, "First"),
                                                libretro(PassScale.OUTPUT_SIZE, false, 0, null));
        final GlRenderBackend backend = backend(new PassFilter(LIBRETRO, passes, List.of(STRENGTH)), List.of());
        backend.present(commands);
        gl.setLinkError("bad link");
        assertFalse(backend.prepare(LIBRETRO));
        assertEquals(List.of("WARNING: Output filter " + LIBRETRO.id()
                             + " refused by the graphics driver, pass 1: Program not linked: bad link"),
                     context.getMessages());

        gl.setLinkError(null);
        assertTrue(backend.prepare(LIBRETRO));

        gl.setCompileError("bad shader");
        commands.effect(0, LIBRETRO);
        gl.clearDraws();
        backend.present(commands);
        final long programs = gl.getDraws()
                                .stream()
                                .mapToInt(FakeGl.Draw::program)
                                .distinct()
                                .filter(program -> gl.getFragmentSource(program).contains("#define FRAGMENT"))
                                .count();
        assertEquals(2L, programs);
    }

    /**
     * Two engine passes of a scaling filter: the first draws the logical frame into a target of twice its size with
     * linear filtering, the second draws the result straight into the target of the geometry size, with the original
     * frame on the texture unit 1 and the frame count reduced by its modulo.
     */
    @Test
    void testEnginePasses()
    {
        final GlRenderBackend backend = backend(new PassFilter(ENGINE,
                                                               List.of(engine(GlFixtures.ORIGINAL_SHADER,
                                                                              PassScale.source(2.0F),
                                                                              true,
                                                                              0),
                                                                       engine(GlFixtures.GLOW_SHADER,
                                                                              PassScale.OUTPUT_SIZE,
                                                                              false,
                                                                              ENGINE_MODULO)),
                                                               List.of()),
                                                List.of(ENGINE));

        present(backend, FRAMES);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(3, draws.size());
        final FakeGl.Draw first = draws.get(0);
        final FakeGl.Draw second = draws.get(1);
        assertArrayEquals(new int[]
        {
            0, 0, 2 * WIDTH, 2 * HEIGHT
        }, first.viewport());
        assertEquals(GlValues.LINEAR, first.filter());
        assertEquals(first.texture(), first.texture1());
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(first.program(), GlShaders.SOURCE_SIZE), EPSILON);
        assertArrayEquals(new float[]
        {
            2 * WIDTH, 2 * HEIGHT
        }, gl.getUniform(first.program(), GlShaders.OUTPUT_SIZE), EPSILON);
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(first.program(), GlShaders.ORIGINAL_SIZE), EPSILON);
        assertEquals(1.0F, gl.getUniform(first.program(), GlShaders.ORIGINAL)[0], EPSILON);
        assertEquals(0.0F, gl.getUniform(first.program(), GlShaders.SOURCE)[0], EPSILON);
        assertEquals(FRAMES - 1.0F, gl.getUniform(first.program(), GlShaders.FRAME_COUNT)[0], EPSILON);
        assertTrue(gl.getFragmentSource(first.program()).endsWith(GlFixtures.ORIGINAL));

        assertNotEquals(first.framebuffer(), second.framebuffer());
        assertNotEquals(0, second.framebuffer());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, second.viewport());
        assertEquals(GlValues.NEAREST, second.filter());
        assertEquals(first.texture1(), second.texture1());
        assertNotEquals(first.texture(), second.texture());
        assertArrayEquals(new float[]
        {
            2 * WIDTH, 2 * HEIGHT
        }, gl.getUniform(second.program(), GlShaders.SOURCE_SIZE), EPSILON);
        assertArrayEquals(new float[]
        {
            WIDTH, HEIGHT
        }, gl.getUniform(second.program(), GlShaders.OUTPUT_SIZE), EPSILON);
        assertEquals((FRAMES - 1) % ENGINE_MODULO,
                     gl.getUniform(second.program(), GlShaders.FRAME_COUNT)[0],
                     EPSILON);
        assertEquals(0, draws.get(2).framebuffer());
    }

    /**
     * Two libretro passes of a post filter: the input is copied upside down, each pass reads the libretro uniforms
     * naming the source, the previous pass and the original frame, and the last one draws into the output with the
     * vertical position flipped.
     */
    @Test
    void testLibretroPasses()
    {
        final List<FakeGl.Draw> draws = presentLibretro();

        assertEquals(5, draws.size());
        final FakeGl.Draw scale = draws.get(0);
        final FakeGl.Draw copy = draws.get(1);
        final FakeGl.Draw first = draws.get(2);
        final FakeGl.Draw second = draws.get(3);
        assertEquals(scale.program(), copy.program());
        assertArrayEquals(FLIPPED_VERTEX, first(copy, FLIPPED_VERTEX.length), EPSILON);
        assertNotEquals(copy.texture(), first.texture());
        assertNotEquals(0, copy.framebuffer());
        assertEquals(first.texture(), first.texture1());
        assertEquals(GlValues.LINEAR, first.filter());
        assertArrayEquals(LIBRETRO_VERTEX, first(first, LIBRETRO_VERTEX.length), EPSILON);
        assertEquals(4 * 8, first.vertices().length);
        assertArrayEquals(LIBRETRO_FLIPPED_VERTEX, first(second, LIBRETRO_FLIPPED_VERTEX.length), EPSILON);
        assertEquals(first.texture1(), second.texture1());
        assertEquals(GlValues.NEAREST, second.filter());
        assertNotEquals(scale.framebuffer(), second.framebuffer());
        assertEquals(0, draws.get(4).framebuffer());
    }

    /**
     * The libretro passes read the libretro uniforms: the projection, the source, the previous pass and the original
     * frame under each of their names, the sizes, the frame count with its modulo, the direction and the parameter;
     * their attributes are bound to the indices of the libretro quad.
     */
    @Test
    void testLibretroUniforms()
    {
        final List<FakeGl.Draw> draws = presentLibretro();

        final FakeGl.Draw first = draws.get(2);
        final FakeGl.Draw second = draws.get(3);
        final int pass = second.program();
        assertArrayEquals(PROJECTION, gl.getUniform(pass, GlLibretroProgram.MVP_MATRIX), EPSILON);
        for (final String sampler : List.of("Texture", "PassPrev1Texture", "Pass1Texture", "FirstTexture"))
        {
            assertEquals(0.0F, gl.getUniform(pass, sampler)[0], EPSILON, sampler);
        }
        for (final String sampler : List.of("OrigTexture", "PassPrev2Texture"))
        {
            assertEquals(1.0F, gl.getUniform(pass, sampler)[0], EPSILON, sampler);
        }
        for (final String size : List.of("TextureSize", "InputSize", "OutputSize", "OrigTextureSize", "FirstInputSize"))
        {
            assertArrayEquals(new float[]
            {
                WIDTH, HEIGHT
            }, gl.getUniform(pass, size), EPSILON);
        }
        assertEquals(1.0F, gl.getUniform(pass, GlLibretroProgram.FRAME_DIRECTION)[0], EPSILON);
        assertEquals((FRAMES - 1) % 2, gl.getUniform(pass, GlLibretroProgram.FRAME_COUNT)[0], EPSILON);
        assertEquals(FRAMES - 1.0F, gl.getUniform(first.program(), GlLibretroProgram.FRAME_COUNT)[0], EPSILON);
        assertEquals(0.75F, gl.getUniform(pass, STRENGTH.name())[0], EPSILON);
        assertEquals(1.0F, gl.getUniform(first.program(), "PassPrev1Texture")[0], EPSILON);

        assertEquals(0, gl.getAttribute(pass, GlLibretroProgram.VERTEX_COORD));
        assertEquals(1, gl.getAttribute(pass, GlLibretroProgram.TEX_COORD));
        assertEquals(2, gl.getAttribute(pass, GlLibretroProgram.COLOR));
        assertEquals(3, gl.getAttribute(pass, "OrigTexCoord"));
        assertEquals(3, gl.getAttribute(pass, "PassPrev2TexCoord"));
        assertEquals(4, gl.getAttribute(pass, "PassPrev1TexCoord"));
        assertEquals(4, gl.getAttribute(pass, "Pass1TexCoord"));
        assertEquals(4, gl.getAttribute(pass, "FirstTexCoord"));
        assertEquals(3, gl.getAttribute(first.program(), "PassPrev1TexCoord"));
        assertEquals(-1, gl.getAttribute(first.program(), "Pass0TexCoord"));
    }

    /**
     * The two stages of a libretro file are the file after the header of the context and the defines of the stage, its
     * version line and its precision statements replaced by empty lines.
     */
    @Test
    void testLibretroSources()
    {
        final FakeGlContext desktop = new FakeGlContext(GlShaders.DESKTOP_120);
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, desktop, List.of(LIBRETRO));
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        backend.register(new PassFilter(LIBRETRO, List.of(libretro(PassScale.OUTPUT_SIZE, false, 0, null)), List.of()));
        platform.attach(backend);

        backend.present(commands);

        final FakeGl desktopGl = desktop.getFakeGl();
        final int program = desktopGl.getDraws().get(2).program();
        final String body = GlLibretroProgram.strip(GlFixtures.LIBRETRO);
        assertEquals("#version 120\n#define VERTEX\n#define PARAMETER_UNIFORM\n" + body,
                     desktopGl.getVertexSource(program));
        assertEquals("#version 120\n#define FRAGMENT\n#define PARAMETER_UNIFORM\n" + body,
                     desktopGl.getFragmentSource(program));
        assertTrue(body.startsWith("\n// Test shader"));
        assertFalse(body.contains("#version"));
        assertFalse(body.contains("precision"));
        assertEquals(GlFixtures.LIBRETRO.split("\n", -1).length, body.split("\n", -1).length);
    }

    /**
     * Only the version lines and the lone default precision statements are left out; every line is kept.
     */
    @Test
    void testStrip()
    {
        final String file = """
            #version 120
            precision mediump float;
              precision highp int;\s
            float x; precision mediump float;
            precision highp
            void main() {}""";

        assertEquals("\n\n\nfloat x; precision mediump float;\nprecision highp\nvoid main() {}",
                     GlLibretroProgram.strip(file));
        assertEquals("", GlLibretroProgram.strip(""));
        assertEquals("\n", GlLibretroProgram.strip("#version 130 // comment\n"));
    }

    /**
     * A last pass whose size is not the output size draws into its own target, then into the output nearest-neighbor;
     * upside down for the libretro format.
     */
    @Test
    void testLastPassSize()
    {
        final GlRenderBackend engineBackend = backend(new PassFilter(ENGINE,
                                                                     List.of(engine(GlFixtures.GLOW_SHADER,
                                                                                    PassScale.absolute(100, 50),
                                                                                    true,
                                                                                    0)),
                                                                     List.of()),
                                                      List.of(ENGINE));
        present(engineBackend, 1);

        List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(3, draws.size());
        assertArrayEquals(new int[]
        {
            0, 0, 100, 50
        }, draws.get(0).viewport());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, draws.get(1).viewport());
        assertEquals(GlValues.NEAREST, draws.get(1).filter());
        assertEquals(draws.get(2).program(), draws.get(1).program());
        assertArrayEquals(new float[]
        {
            -1.0F, -1.0F, 0.0F, 0.0F
        }, first(draws.get(1), 4), EPSILON);

        final GlRenderBackend libretroBackend = backend(new PassFilter(LIBRETRO,
                                                                       List.of(libretro(PassScale.source(0.5F),
                                                                                        false,
                                                                                        0,
                                                                                        null)),
                                                                       List.of()),
                                                        List.of(LIBRETRO));
        present(libretroBackend, 1);

        draws = gl.getDraws();
        assertEquals(5, draws.size());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH / 2, HEIGHT / 2
        }, draws.get(2).viewport());
        assertArrayEquals(LIBRETRO_VERTEX, first(draws.get(2), LIBRETRO_VERTEX.length), EPSILON);
        assertArrayEquals(FLIPPED_VERTEX, first(draws.get(3), FLIPPED_VERTEX.length), EPSILON);
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, draws.get(3).viewport());
    }

    /**
     * A filter of passes runs after a context loss, its programs and targets made again.
     */
    @Test
    void testContextLoss()
    {
        final GlRenderBackend backend = backend(new PassFilter(LIBRETRO,
                                                               List.of(libretro(PassScale.source(2.0F), true, 0, null),
                                                                       libretro(PassScale.OUTPUT_SIZE, false, 0, null)),
                                                               List.of()),
                                                List.of(LIBRETRO));
        present(backend, 1);
        final int before = gl.getDraws().get(2).program();

        context.lose();
        present(backend, 1);

        final List<FakeGl.Draw> draws = gl.getDraws();
        assertEquals(5, draws.size());
        assertNotEquals(before, draws.get(2).program());
        assertFalse(gl.isGone(draws.get(2).program()));
        assertFalse(gl.isGone(draws.get(3).texture()));
    }

    /**
     * A pass whose shader is missing fails the registration, which registers nothing.
     */
    @Test
    void testMissingShader()
    {
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context, Collections.emptyList());
        final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
        final CustomFilter missing = new PassFilter(ENGINE,
                                                    List.of(engine(GlFixtures.GLOW_SHADER,
                                                                   PassScale.OUTPUT_SIZE,
                                                                   false,
                                                                   0),
                                                            engine(new ResourceKey("shaders/missing.frag"),
                                                                   PassScale.OUTPUT_SIZE,
                                                                   false,
                                                                   0)),
                                                    List.of(STRENGTH));

        assertThrows(ResourceException.class, () -> backend.register(missing));
        assertFalse(backend.isSupported(ENGINE));
        assertEquals(Collections.emptyList(), backend.getParameters(ENGINE));
    }

    /**
     * A shader file of at most 1 MiB is read; a larger one fails the registration, which registers nothing (ADR-0163).
     */
    @Test
    void testShaderSize()
    {
        final ResourceKey largest = new ResourceKey("shaders/largest.frag");
        final ResourceKey large = new ResourceKey("shaders/large.frag");
        final byte[] source = GlFixtures.GLOW.getBytes(StandardCharsets.UTF_8);
        final byte[] padded = new byte[GlFilters.MAX_SHADER_SIZE];
        Arrays.fill(padded, (byte) ' ');
        System.arraycopy(source, 0, padded, 0, source.length);
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(largest, padded);
        provider.put(large, Arrays.copyOf(padded, GlFilters.MAX_SHADER_SIZE + 1));
        final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context, Collections.emptyList());
        final GlRenderBackend backend = new GlRenderBackend(platform, new Resources(provider));
        final OutputFilter other = new OutputFilter("game:large-passes", FilterKind.SCALING);
        final CustomFilter refused = new PassFilter(other,
                                                    List.of(engine(large, PassScale.OUTPUT_SIZE, false, 0)),
                                                    List.of(STRENGTH));

        backend.register(new PassFilter(ENGINE,
                                        List.of(engine(largest, PassScale.OUTPUT_SIZE, false, 0)),
                                        List.of(STRENGTH)));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                 () -> backend.register(refused));

        assertTrue(backend.isSupported(ENGINE));
        assertEquals("Shader larger than 1048576 bytes: shaders/large.frag", exception.getMessage());
        assertFalse(backend.isSupported(other));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A steady frame of a filter of libretro passes allocates nothing (ADR-0030).
     */
    @Test
    void testAllocation()
    {
        final GlRenderBackend backend = backend(new PassFilter(LIBRETRO,
                                                               List.of(libretro(PassScale.source(2.0F), true, 0, "A"),
                                                                       libretro(PassScale.absolute(64, 64),
                                                                                false,
                                                                                2,
                                                                                null)),
                                                               List.of(STRENGTH)),
                                                List.of(LIBRETRO));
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

    /**
     * Filter of passes of the tests, without CPU implementation.
     *
     * @param filter The identifier.
     * @param passes The passes.
     * @param parameters The parameters.
     */
    private record PassFilter(OutputFilter filter, List<FilterPass> passes, List<FilterParameter> parameters)
        implements CustomFilter
    {
        @Override
        public OutputFilter getFilter()
        {
            return filter;
        }

        @Override
        public List<FilterPass> getPasses()
        {
            return passes;
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return parameters;
        }
    }
}
