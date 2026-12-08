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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.render.FilterPass;
import com.b3dgs.lionengine.render.PassScale;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test {@link LibretroPreset} directly on preset lines: the passes it gives and every refusal of the class and of its
 * entries, with the line named, reached without the shader loader before it (REQ-FILTER-007, REQ-FILTER-008,
 * ADR-0135, review finding Q12).
 */
final class LibretroPresetTest
{
    /** The preset file. */
    private static final ResourceKey FILE = new ResourceKey("presets/crt/test.glslp");
    /** The shader given to the passes. */
    private static final ResourceKey SHADER = new ResourceKey("presets/crt/pass.glsl");
    /** The line of one pass. */
    private static final String ONE_PASS = "shaders = 1";
    /** The line of two passes. */
    private static final String TWO_PASSES = "shaders = 2";

    /**
     * Creates a preset.
     *
     * @param lines The lines.
     * @return The preset.
     */
    private static LibretroPreset preset(String... lines)
    {
        return new LibretroPreset(FILE, List.of(lines));
    }

    /**
     * Asserts that a call is refused with a message, the file and the line.
     *
     * @param message The message, without the file and the line.
     * @param line The line from {@code 1}.
     * @param call The call.
     * @return The error.
     */
    private static LibretroException assertRefused(String message, int line, Executable call)
    {
        final LibretroException exception = assertThrows(LibretroException.class, call);
        assertEquals(message + " (" + FILE + ':' + line + ')', exception.getMessage());
        assertEquals(FILE, exception.getFile());
        assertEquals(line, exception.getLine());
        return exception;
    }

    /**
     * Asserts that the first pass of a preset is refused.
     *
     * @param message The message, without the file and the line.
     * @param line The line from {@code 1}.
     * @param lines The lines of the preset.
     * @return The error.
     */
    private static LibretroException assertPassRefused(String message, int line, String... lines)
    {
        final LibretroPreset preset = preset(lines);
        return assertRefused(message, line, () -> preset.getPass(0, SHADER));
    }

    /**
     * Test the passes, the shader paths and the parameters of a valid preset.
     */
    @Test
    void testValid()
    {
        final LibretroPreset preset = preset("# a comment",
                                             TWO_PASSES,
                                             "shader0 = ../shaders/first.glsl",
                                             "shader1 = \"./second.glsl\"  # quoted",
                                             "filter_linear0 = true",
                                             "scale_type0 = source",
                                             "scale0 = 2.0",
                                             "alias0 = first",
                                             "frame_count_mod1 = 4",
                                             "wrap_mode1 = clamp_to_border",
                                             "float_framebuffer1 = false",
                                             "parameters = \"curve; ; mask\"",
                                             "curve = 0.25",
                                             "mask = 3");

        assertEquals(FILE, preset.getFile());
        assertEquals(2, preset.getCount());
        assertEquals(new ResourceKey("presets/shaders/first.glsl"), preset.getShader(0));
        assertEquals(new ResourceKey("presets/crt/second.glsl"), preset.getShader(1));
        assertEquals(new FilterPass(FilterPass.Format.LIBRETRO, SHADER, null, PassScale.source(2.0F), true, 0, "first"),
                     preset.getPass(0, SHADER));
        assertEquals(new FilterPass(FilterPass.Format.LIBRETRO, SHADER, null, PassScale.OUTPUT_SIZE, false, 4, null),
                     preset.getPass(1, SHADER));
        assertEquals(List.of("curve", "mask"), preset.getParameterNames());
        assertEquals(0.25F, preset.getValue("curve"));
        assertEquals(3.0F, preset.getValue("mask"));
        assertEquals(13, preset.getValueLine("curve"));
        preset.checkAliases();
    }

    /**
     * Test the default scale of a pass without type: the size of its source, the output size for the last pass.
     */
    @Test
    void testDefaultScale()
    {
        final LibretroPreset preset = preset(TWO_PASSES);

        assertEquals(PassScale.SOURCE_SIZE, preset.getPass(0, SHADER).scale());
        assertEquals(PassScale.OUTPUT_SIZE, preset.getPass(1, SHADER).scale());
        assertNull(preset.getAlias(0));
        assertTrue(preset.getParameterNames().isEmpty());
    }

    /**
     * Test a scale of each axis: the type of the other axis is the source, its factor {@code 1}.
     */
    @Test
    void testScaleOfAxes()
    {
        final LibretroPreset preset = preset(TWO_PASSES,
                                             "scale_type_x0 = viewport",
                                             "scale_x0 = 0.5",
                                             "scale_type_y1 = absolute",
                                             "scale_y1 = 240");

        assertEquals(new PassScale(PassScale.Type.OUTPUT, 0.5F, PassScale.Type.SOURCE, 1.0F),
                     preset.getPass(0, SHADER).scale());
        assertEquals(new PassScale(PassScale.Type.SOURCE, 1.0F, PassScale.Type.ABSOLUTE, 240.0F),
                     preset.getPass(1, SHADER).scale());
    }

    /**
     * Test a preset without the number of passes: the error names the last line.
     */
    @Test
    void testShadersMissing()
    {
        assertRefused("Number of passes from 1 expected: shaders = null", 1, LibretroPresetTest::preset);
        assertRefused("Number of passes from 1 expected: shaders = null", 2, () -> preset("", "# none"));
    }

    /**
     * Test a number of passes below {@code 1}.
     */
    @Test
    void testShadersZero()
    {
        assertRefused("Number of passes from 1 expected: shaders = 0", 1, () -> preset("shaders = 0"));
    }

    /**
     * Test a number of passes that is not an integer.
     */
    @Test
    void testShadersNotInteger()
    {
        final LibretroException exception = assertRefused("Integer expected: shaders = two",
                                                          1,
                                                          () -> preset("shaders = two"));

        assertInstanceOf(NumberFormatException.class, exception.getCause());
    }

    /**
     * Test lookup textures.
     */
    @Test
    void testTextures()
    {
        assertRefused("Unsupported feature: textures = lut", 2, () -> preset(ONE_PASS, "textures = lut"));
    }

    /**
     * Test empty lookup textures, accepted.
     */
    @Test
    void testTexturesEmpty()
    {
        assertEquals(1, preset(ONE_PASS, "textures = \" \"").getCount());
    }

    /**
     * Test an unknown key.
     */
    @Test
    void testKeyUnknown()
    {
        assertRefused("Unsupported key: blend0 = true", 2, () -> preset(ONE_PASS, "blend0 = true"));
    }

    /**
     * Test a key of a pass after the last one.
     */
    @Test
    void testKeyAfterLastPass()
    {
        assertRefused("Unsupported key: shader1 = a.glsl", 2, () -> preset(ONE_PASS, "shader1 = a.glsl"));
    }

    /**
     * Test a key of a pass whose number has more than six digits.
     */
    @Test
    void testKeyPassTooLong()
    {
        assertRefused("Unsupported key: shader0000000 = a.glsl",
                      2,
                      () -> preset(ONE_PASS, "shader0000000 = a.glsl"));
    }

    /**
     * Test a value of a name that the parameters do not list.
     */
    @Test
    void testKeyNotParameter()
    {
        assertRefused("Unsupported key: mask = 1", 3, () -> preset(ONE_PASS, "parameters = curve", "mask = 1"));
    }

    /**
     * Test the shader paths refused.
     *
     * @param path The path.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "/abs.glsl", "a\\b.glsl", "c:a.glsl", "../../../a.glsl", "a//b.glsl", "a/", "\"\""
    })
    void testShaderPathInvalid(String path)
    {
        final LibretroPreset preset = preset(ONE_PASS, "shader0 = " + path);
        final String value = path.replace("\"", "");

        assertRefused("Invalid shader path: shader0 = " + value, 2, () -> preset.getShader(0));
    }

    /**
     * Test a shader path that leaves the folder of the preset to the root of the resources.
     */
    @Test
    void testShaderPathToRoot()
    {
        assertEquals(new ResourceKey("a.glsl"), preset(ONE_PASS, "shader0 = ../../a.glsl").getShader(0));
    }

    /**
     * Test a shader path that resolves to nothing.
     */
    @Test
    void testShaderPathEmpty()
    {
        final LibretroPreset preset = preset(ONE_PASS, "shader0 = ../..");

        assertRefused("Invalid shader path: shader0 = ../..", 2, () -> preset.getShader(0));
    }

    /**
     * Test a pass without shader.
     */
    @Test
    void testShaderMissing()
    {
        final LibretroPreset preset = preset(ONE_PASS);

        assertRefused("Missing key: shader0", 1, () -> preset.getShader(0));
    }

    /**
     * Test the refused features of a pass.
     *
     * @param key The key of the feature, without the pass.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "float_framebuffer", "srgb_framebuffer", "mipmap_input"
    })
    void testFeatureRefused(String key)
    {
        assertPassRefused("Unsupported feature: " + key + "0 = 1", 2, ONE_PASS, key + "0 = 1");
    }

    /**
     * Test a wrap mode other than clamping.
     */
    @Test
    void testWrapModeRepeat()
    {
        assertPassRefused("Unsupported feature: wrap_mode0 = repeat", 2, ONE_PASS, "wrap_mode0 = repeat");
    }

    /**
     * Test a boolean that is not one.
     */
    @Test
    void testBooleanInvalid()
    {
        assertPassRefused("Boolean expected, true, false, 1 or 0: filter_linear0 = yes",
                          2,
                          ONE_PASS,
                          "filter_linear0 = yes");
    }

    /**
     * Test a negative frame count modulo.
     */
    @Test
    void testModuloNegative()
    {
        assertPassRefused("Modulo from 0 expected: frame_count_mod0 = -1", 2, ONE_PASS, "frame_count_mod0 = -1");
    }

    /**
     * Test an unknown scale type.
     */
    @Test
    void testScaleTypeUnknown()
    {
        assertPassRefused("Invalid scale: scale_type0 = stretch", 2, ONE_PASS, "scale_type0 = stretch");
    }

    /**
     * Test an absolute scale without its size.
     */
    @Test
    void testAbsoluteWithoutSize()
    {
        assertPassRefused("Absolute scale without size: scale_type_x0 = absolute",
                          2,
                          ONE_PASS,
                          "scale_type_x0 = absolute");
    }

    /**
     * Test a scale of zero.
     */
    @Test
    void testScaleZero()
    {
        final LibretroException exception = assertPassRefused("Invalid scale: scale0 = 0",
                                                              3,
                                                              ONE_PASS,
                                                              "scale_type0 = source",
                                                              "scale0 = 0");

        assertInstanceOf(IllegalArgumentException.class, exception.getCause());
    }

    /**
     * Test an absolute size that is not a whole number of pixels.
     */
    @Test
    void testAbsoluteNotWhole()
    {
        assertPassRefused("Invalid scale: scale_y0 = 1.5",
                          3,
                          ONE_PASS,
                          "scale_type_y0 = absolute",
                          "scale_y0 = 1.5");
    }

    /**
     * Test a scale that is not a number.
     */
    @Test
    void testScaleNotNumber()
    {
        assertPassRefused("Number expected: scale0 = big", 3, ONE_PASS, "scale_type0 = viewport", "scale0 = big");
    }

    /**
     * Test an alias that is not a name.
     */
    @Test
    void testAliasInvalid()
    {
        final LibretroException exception = assertPassRefused("Invalid pass: alias0 = 9pass",
                                                              2,
                                                              ONE_PASS,
                                                              "alias0 = 9pass");

        assertInstanceOf(IllegalArgumentException.class, exception.getCause());
    }

    /**
     * Test an alias given to two passes.
     */
    @Test
    void testAliasTwice()
    {
        final LibretroPreset preset = preset(TWO_PASSES, "alias0 = same", "alias1 = same");

        assertRefused("Alias given twice: alias1 = same", 3, preset::checkAliases);
    }

    /**
     * Test a listed parameter without value: the error names the line of the parameters.
     */
    @Test
    void testParameterWithoutValue()
    {
        final LibretroPreset preset = preset(ONE_PASS, "parameters = \"curve;mask\"", "curve = 1");

        assertFalse(preset.getParameterNames().isEmpty());
        assertRefused("Parameter without value: mask", 2, () -> preset.getValue("mask"));
    }

    /**
     * Test a parameter value that is not a number.
     */
    @Test
    void testParameterNotNumber()
    {
        final LibretroPreset preset = preset(ONE_PASS, "parameters = curve", "curve = high");

        assertRefused("Number expected: curve = high", 3, () -> preset.getValue("curve"));
    }

    /**
     * Test a line that is not a key and a value.
     */
    @Test
    void testLineMalformed()
    {
        assertRefused("Malformed line, key = value expected", 2, () -> preset(ONE_PASS, "shader0 a.glsl"));
    }

    /**
     * Test a directive.
     */
    @Test
    void testDirective()
    {
        assertRefused("Unsupported directive: #reference", 1, () -> preset("#reference \"other.glslp\""));
    }

    /**
     * Test a key given twice.
     */
    @Test
    void testKeyTwice()
    {
        assertRefused("Key given twice: shaders", 2, () -> preset(ONE_PASS, TWO_PASSES));
    }
}
