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
package com.b3dgs.lionengine.render.libretro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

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

/**
 * Test {@link LibretroShaders} on shader files and presets written for the tests: every accepted key, every refused
 * one, malformed lines, and the file and line of each failure (REQ-FILTER-007, REQ-FILTER-008, ADR-0135).
 */
final class LibretroShadersTest
{
    /** Identifier of the loaded filters. */
    private static final OutputFilter FILTER = new OutputFilter("game:crt", FilterKind.SCALING);
    /** The preset of the tests. */
    private static final ResourceKey PRESET = new ResourceKey("presets/crt/test.glslp");
    /** The first shader of the tests. */
    private static final ResourceKey FIRST = new ResourceKey("presets/shaders/first.glsl");
    /** The second shader of the tests. */
    private static final ResourceKey SECOND = new ResourceKey("presets/crt/second.glsl");
    /** The shader whose content a test sets. */
    private static final ResourceKey CUSTOM = new ResourceKey("presets/crt/custom.glsl");
    /** Parameter of the first shader. */
    private static final FilterParameter STRENGTH = new FilterParameter("strength", 0.5F, 0.0F, 1.0F);
    /** Parameter of the second shader. */
    private static final FilterParameter CURVE = new FilterParameter("curve", 1.0F, 0.0F, 2.0F);
    /** Start of a shader file: a version line and a parameter. */
    private static final String HEADER = """
        #version 120
        #pragma parameter strength "Strength" 0.5 0.0 1.0 0.05
        """;
    /** Vertex stage of a shader file. */
    private static final String VERTEX = """
        #if defined(VERTEX)
        attribute vec4 VertexCoord;
        attribute vec4 TexCoord;
        varying vec4 TEX0;
        uniform mat4 MVPMatrix;
        void main()
        {
            gl_Position = MVPMatrix * VertexCoord;
            TEX0 = TexCoord;
        }
        #elif defined(FRAGMENT)
        """;
    /** Fragment stage of a shader file, before its body. */
    private static final String FRAGMENT = """
        uniform sampler2D Texture;
        varying vec4 TEX0;
        #ifdef PARAMETER_UNIFORM
        uniform float strength;
        #endif
        void main()
        {
        """;
    /** End of a shader file. */
    private static final String END = """
        }
        #endif
        """;
    /** The first shader. */
    private static final String FIRST_TEXT = HEADER
                                             + VERTEX
                                             + FRAGMENT
                                             + "    gl_FragColor = texture2D(Texture, TEX0.xy) * strength;\n"
                                             + END;
    /** The second shader: the parameter of the first again, another one, and the inputs it may read. */
    private static final String SECOND_TEXT = """
        // Second pass: Prev1Texture in a comment is not an input.
        #pragma parameter strength "Strength" 0.5 0.0 1.0
        #pragma  parameter  curve  "Curve // weight"  1.0  0.0  2.0  0.1
        """
                                              + VERTEX
                                              + FRAGMENT
                                              + "    /* PassPrev3Texture */ gl_FragColor = "
                                              + "texture2D(PassPrev1Texture, TEX0.xy) + texture2D(Pass1Texture, "
                                              + "TEX0.xy) + texture2D(FirstTexture, TEX0.xy) + texture2D(OrigTexture, "
                                              + "TEX0.xy) + texture2D(PassPrev2Texture, TEX0.xy) * curve;\n"
                                              + END;
    /** A preset with every accepted key. */
    private static final String PRESET_TEXT = """
        # A preset of the tests.
        shaders = 2

        shader0 = "../shaders/./first.glsl"
        filter_linear0 = true
        scale_type0 = source
        scale0 = 2.0
        alias0 = First
        wrap_mode0 = clamp_to_border
        float_framebuffer0 = false
        mipmap_input0 = 0
        shader1 = second.glsl # the second pass
        filter_linear1 = false
        scale_type_x1 = absolute
        scale_x1 = 100
        scale_type_y1 = viewport
        scale_y1 = 0.5
        frame_count_mod1 = 2
        wrap_mode1 = "clamp_to_edge"
        srgb_framebuffer1 = false
        textures = ""
        parameters = "strength;curve;"
        strength = 0.25
        curve = 1.5
        """;

    /**
     * Creates resources holding the shaders of the tests, a preset and a custom shader.
     *
     * @param preset The text of the preset.
     * @param custom The text of the custom shader.
     * @return The resources.
     */
    private static Resources resources(String preset, String custom)
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(FIRST, FIRST_TEXT.getBytes(StandardCharsets.UTF_8));
        provider.put(SECOND, SECOND_TEXT.getBytes(StandardCharsets.UTF_8));
        provider.put(PRESET, preset.getBytes(StandardCharsets.UTF_8));
        provider.put(CUSTOM, custom.getBytes(StandardCharsets.UTF_8));
        return new Resources(provider);
    }

    /**
     * Loads a preset of one pass reading the custom shader.
     *
     * @param custom The text of the custom shader.
     * @return The filter.
     */
    private static CustomFilter loadCustom(String custom)
    {
        return LibretroShaders.loadPreset(resources("shaders = 1\nshader0 = custom.glsl\n", custom), PRESET, FILTER);
    }

    /**
     * Returns the refused presets: the text and the line named.
     *
     * @return The cases.
     */
    static Stream<Arguments> refusedPresets()
    {
        final String pass = "shaders = 1\nshader0 = custom.glsl\n";
        return Stream.of(Arguments.of(pass + "float_framebuffer0 = true\n", 3),
                         Arguments.of(pass + "srgb_framebuffer0 = 1\n", 3),
                         Arguments.of(pass + "mipmap_input0 = true\n", 3),
                         Arguments.of(pass + "wrap_mode0 = repeat\n", 3),
                         Arguments.of(pass + "wrap_mode0 = mirrored_repeat\n", 3),
                         Arguments.of(pass + "textures = \"Lut\"\nLut = lut.png\n", 3),
                         Arguments.of("#reference \"other.glslp\"\n", 1),
                         Arguments.of(pass + "#include \"other.glslp\"\n", 3),
                         Arguments.of(pass + "unknown = 1\n", 3),
                         Arguments.of(pass + "filter_linear1 = true\n", 3),
                         Arguments.of(pass + "shaders = 2\n", 3),
                         Arguments.of("shaders\n", 1),
                         Arguments.of("shaders = \"1\n", 1),
                         Arguments.of("shaders = 1 2\n", 1),
                         Arguments.of("shaders = 0\n", 1),
                         Arguments.of("shaders = one\n", 1),
                         Arguments.of("# no passes\n", 1),
                         Arguments.of("shaders = 1\n", 1),
                         Arguments.of(pass + "filter_linear0 = yes\n", 3),
                         Arguments.of(pass + "scale_type0 = window\n", 3),
                         Arguments.of(pass + "scale_type0 = absolute\n", 3),
                         Arguments.of(pass + "scale_type_y0 = absolute\nscale_y0 = 1.5\n", 4),
                         Arguments.of(pass + "scale_type0 = source\nscale0 = -2\n", 4),
                         Arguments.of(pass + "scale_type0 = source\nscale_x0 = big\n", 4),
                         Arguments.of(pass + "frame_count_mod0 = -1\n", 3),
                         Arguments.of(pass + "alias0 = 1st\n", 3),
                         Arguments.of("shaders = 1\nshader0 = /custom.glsl\n", 2),
                         Arguments.of("shaders = 1\nshader0 = shaders\\custom.glsl\n", 2),
                         Arguments.of("shaders = 1\nshader0 = C:/custom.glsl\n", 2),
                         Arguments.of("shaders = 1\nshader0 = ../../../custom.glsl\n", 2),
                         Arguments.of("shaders = 1\nshader0 = a//custom.glsl\n", 2),
                         Arguments.of(pass + "parameters = strength\n", 3),
                         Arguments.of(pass + "parameters = \"unknown\"\nunknown = 1\n", 4),
                         Arguments.of(pass + "parameters = strength\nstrength = 2\n", 4),
                         Arguments.of(pass + "parameters = strength\nstrength = half\n", 4));
    }

    /**
     * Returns the refused shader files: the text and the line named.
     *
     * @return The cases.
     */
    static Stream<Arguments> refusedShaders()
    {
        final String stages = VERTEX + FRAGMENT;
        final String body = "    gl_FragColor = texture2D(Texture, TEX0.xy);\n" + END;
        return Stream.of(Arguments.of("#version 300 es\n" + stages + body, 1),
                         Arguments.of("#version 330\n" + stages + body, 1),
                         Arguments.of("#version 120 compatibility\n" + stages + body, 1),
                         Arguments.of("#include \"common.inc\"\n" + stages + body, 1),
                         Arguments.of("#pragma parameter strength Strength 0.5 0.0 1.0\n" + stages + body, 1),
                         Arguments.of("#pragma parameter strength \"Strength\" 0.5 0.0\n" + stages + body, 1),
                         Arguments.of("#pragma parameter strength \"Strength\" 0.5 0 1 0.1 2\n" + stages + body, 1),
                         Arguments.of("#pragma parameter strength \"Strength\" 1.5 0.0 1.0\n" + stages + body, 1),
                         Arguments.of("#pragma parameter strength \"Strength\" NaN 0.0 1.0\n" + stages + body, 1),
                         Arguments.of("#pragma parameter u_strength \"Strength\" 0.5 0.0 1.0\n" + stages + body, 1),
                         Arguments.of("#pragma parameter\n" + stages + body, 1),
                         Arguments.of(HEADER + FRAGMENT + END, 11),
                         Arguments.of(stages.replace("FRAGMENT", "OTHER") + body, 21),
                         Arguments.of(stages + "    vec4 c = texture2D(PrevTexture, TEX0.xy);\n" + body, 19),
                         Arguments.of(stages + "    vec4 c = texture2D(Prev6Texture, TEX0.xy);\n" + body, 19),
                         Arguments.of(stages + "    vec2 s = PassPrev2TextureSize;\n" + body, 19),
                         Arguments.of(stages + "    vec4 c = texture2D(Pass1Texture, TEX0.xy);\n" + body, 19),
                         Arguments.of(stages + "    vec4 c = texture2D(Pass0Texture, TEX0.xy);\n" + body, 19),
                         Arguments.of(stages + "    vec2 s = OrigHistory1InputSize;\n" + body, 19),
                         Arguments.of(stages + "    vec4 c = texture2D(PassFeedback0Texture, TEX0.xy);\n" + body, 19),
                         Arguments.of(stages + "    vec4 c = texture2D(PassPrev1234567Texture, TEX0.xy);\n" + body,
                                      19));
    }

    /**
     * A shader file loads as one pass of the output size, sampled nearest-neighbor, with its parameters.
     */
    @Test
    void testLoadShader()
    {
        final CustomFilter filter = LibretroShaders.loadShader(resources("", ""), FIRST, FILTER);

        assertEquals(FILTER, filter.getFilter());
        assertNull(filter.getFragmentShader());
        assertNull(filter.getVertexShader());
        assertNull(filter.getCpuFilter());
        assertEquals(List.of(STRENGTH), filter.getParameters());
        assertEquals(List.of(new FilterPass(FilterPass.Format.LIBRETRO,
                                            FIRST,
                                            null,
                                            PassScale.OUTPUT_SIZE,
                                            false,
                                            0,
                                            null)),
                     filter.getPasses());
        assertEquals(1, FilterPass.check(filter).size());
    }

    /**
     * A preset with every accepted key gives its passes, their paths resolved, their scales, samplings, modulos and
     * aliases, and the parameters of its shaders once each, with its values as defaults.
     */
    @Test
    void testLoadPreset()
    {
        final CustomFilter filter = LibretroShaders.loadPreset(resources(PRESET_TEXT, ""), PRESET, FILTER);

        assertEquals(List.of(new FilterPass(FilterPass.Format.LIBRETRO,
                                            FIRST,
                                            null,
                                            PassScale.source(2.0F),
                                            true,
                                            0,
                                            "First"),
                             new FilterPass(FilterPass.Format.LIBRETRO,
                                            SECOND,
                                            null,
                                            new PassScale(PassScale.Type.ABSOLUTE, 100.0F, PassScale.Type.OUTPUT, 0.5F),
                                            false,
                                            2,
                                            null)),
                     filter.getPasses());
        assertEquals(List.of(new FilterParameter(STRENGTH.name(), 0.25F, STRENGTH.minimum(), STRENGTH.maximum()),
                             new FilterParameter(CURVE.name(), 1.5F, CURVE.minimum(), CURVE.maximum())),
                     filter.getParameters());
        assertEquals(FILTER, filter.getFilter());
        assertNull(filter.getCpuFilter());
        assertEquals(2, FilterPass.check(filter).size());
    }

    /**
     * Without scale type, a pass has the size of its source and the last one the output size; without sampling key a
     * pass reads nearest-neighbor; the scale of both axes wins over the scale of one axis, as the type of both axes.
     */
    @Test
    void testDefaults()
    {
        final String preset = """
            shaders = 3
            shader0 = custom.glsl
            shader1 = custom.glsl
            scale_type1 = viewport
            scale_type_x1 = absolute
            scale1 = 0.5
            scale_x1 = 3
            shader2 = custom.glsl
            """;
        final CustomFilter filter = LibretroShaders.loadPreset(resources(preset, FIRST_TEXT), PRESET, FILTER);

        final List<FilterPass> passes = filter.getPasses();
        assertEquals(PassScale.SOURCE_SIZE, passes.get(0).scale());
        assertEquals(PassScale.output(0.5F), passes.get(1).scale());
        assertEquals(PassScale.OUTPUT_SIZE, passes.get(2).scale());
        assertFalse(passes.get(0).linear());
        assertEquals(0, passes.get(2).frameCountModulo());
        assertEquals(List.of(STRENGTH), filter.getParameters());
    }

    /**
     * A refused preset names its file and line.
     *
     * @param preset The text of the preset.
     * @param line The line named.
     */
    @ParameterizedTest
    @MethodSource("refusedPresets")
    void testRefusedPreset(String preset, int line)
    {
        final Resources resources = resources(preset, FIRST_TEXT);

        final LibretroException exception = assertThrows(LibretroException.class,
                                                         () -> LibretroShaders.loadPreset(resources, PRESET, FILTER));

        assertEquals(PRESET, exception.getFile());
        assertEquals(line, exception.getLine(), exception.getMessage());
        assertTrue(exception.getMessage().endsWith("(" + PRESET + ":" + line + ")"), exception.getMessage());
    }

    /**
     * A refused shader file names its file and line.
     *
     * @param shader The text of the shader.
     * @param line The line named.
     */
    @ParameterizedTest
    @MethodSource("refusedShaders")
    void testRefusedShader(String shader, int line)
    {
        final LibretroException exception = assertThrows(LibretroException.class, () -> loadCustom(shader));

        assertEquals(CUSTOM, exception.getFile());
        assertEquals(line, exception.getLine(), exception.getMessage());
    }

    /**
     * Two aliases of the same name, a pass reading another pass than the previous one by its alias, and a parameter
     * declared again with other values are refused, naming the line.
     */
    @Test
    void testRefusedPasses()
    {
        final String twice = "shaders = 2\nshader0 = custom.glsl\nalias0 = A\nshader1 = custom.glsl\nalias1 = A\n";
        final Resources twiceResources = resources(twice, FIRST_TEXT);
        final LibretroException alias = assertThrows(LibretroException.class,
                                                     () -> LibretroShaders.loadPreset(twiceResources, PRESET, FILTER));
        assertEquals(5, alias.getLine());

        final String own = VERTEX + FRAGMENT + "    gl_FragColor = texture2D(SelfTexture, TEX0.xy);\n" + END;
        final String reading = "shaders = 2\nshader0 = custom.glsl\nalias0 = Self\nshader1 = custom.glsl\n";
        final Resources readingResources = resources(reading, own);
        final LibretroException self = assertThrows(LibretroException.class,
                                                    () -> LibretroShaders.loadPreset(readingResources, PRESET, FILTER));
        assertEquals(CUSTOM, self.getFile());
        assertEquals(19, self.getLine());

        final String other = "#pragma parameter strength \"Strength\" 0.5 0.0 2.0\n" + VERTEX + FRAGMENT + END;
        final String both = "shaders = 2\nshader0 = ../shaders/first.glsl\nshader1 = custom.glsl\n";
        final Resources bothResources = resources(both, other);
        final LibretroException parameter = assertThrows(LibretroException.class,
                                                         () -> LibretroShaders.loadPreset(bothResources,
                                                                                          PRESET,
                                                                                          FILTER));
        assertEquals(CUSTOM, parameter.getFile());
        assertEquals(1, parameter.getLine());
    }

    /**
     * A missing file is a resource failure; arguments are checked.
     */
    @Test
    void testArguments()
    {
        final Resources resources = resources("shaders = 1\nshader0 = missing.glsl\n", "");
        final OutputFilter standard = OutputFilter.CRT;
        final ResourceKey missing = new ResourceKey("missing.glsl");

        assertThrows(ResourceException.class, () -> LibretroShaders.loadPreset(resources, PRESET, FILTER));
        assertThrows(ResourceException.class,
                     () -> LibretroShaders.loadShader(resources, missing, FILTER));
        assertThrows(IllegalArgumentException.class, () -> LibretroShaders.loadShader(null, FIRST, FILTER));
        assertThrows(IllegalArgumentException.class, () -> LibretroShaders.loadShader(resources, null, FILTER));
        assertThrows(IllegalArgumentException.class, () -> LibretroShaders.loadShader(resources, FIRST, null));
        assertThrows(IllegalArgumentException.class, () -> LibretroShaders.loadPreset(resources, PRESET, standard));
    }
}
