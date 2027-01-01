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

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Shared fixtures of the OpenGL renderer tests.
 */
final class GlFixtures
{
    /** Shader of the contract suite. */
    static final ResourceKey CONTRACT_SHADER = new ResourceKey("shaders/test.frag");
    /** Inverting shader of the contract, {@code RenderBackendContract.INVERT_SHADER}. */
    static final ResourceKey CONTRACT_INVERT = new ResourceKey("shaders/invert.frag");
    /** Vertex shader of the contract suite. */
    static final ResourceKey CONTRACT_VERTEX = new ResourceKey("shaders/test.vert");
    /** Vertex shader of a custom filter of the tests. */
    static final ResourceKey WAVE_VERTEX = new ResourceKey("shaders/wave.vert");
    /** Source of {@link #WAVE_VERTEX}: the quad moved by a parameter and the frame count. */
    static final String WAVE = """
        attribute vec2 a_position;
        attribute vec2 a_texCoord;
        uniform float amplitude;
        uniform int u_frameCount;
        varying vec2 v_texCoord;
        void main()
        {
            v_texCoord = a_texCoord;
            gl_Position = vec4(a_position.x + amplitude * mod(float(u_frameCount), 2.0), a_position.y, 0.0, 1.0);
        }
        """;
    /** Shader of a custom filter of the tests. */
    static final ResourceKey GLOW_SHADER = new ResourceKey("shaders/glow.frag");
    /** Source of {@link #GLOW_SHADER}. */
    static final String GLOW = """
        uniform sampler2D u_source;
        varying vec2 v_texCoord;
        void main() { gl_FragColor = texture2D(u_source, v_texCoord) * 2.0; }
        """;
    /** Libretro file of the contract suite and of the tests, holding both stages. */
    static final ResourceKey CONTRACT_LIBRETRO = new ResourceKey("shaders/test.glsl");
    /**
     * Source of {@link #CONTRACT_LIBRETRO}: a libretro GLSL file as the libretro shaders write them, with a version
     * line, a parameter, the compatibility macros and a precision block, mixing the source and the original frame.
     */
    static final String LIBRETRO = """
        #version 130
        // Test shader in the libretro GLSL format.
        #pragma parameter strength "Strength" 0.5 0.0 1.0 0.05
        #if defined(VERTEX)
        #if __VERSION__ >= 130
        #define COMPAT_VARYING out
        #define COMPAT_ATTRIBUTE in
        #else
        #define COMPAT_VARYING varying
        #define COMPAT_ATTRIBUTE attribute
        #endif
        #ifdef GL_ES
        #define COMPAT_PRECISION mediump
        #else
        #define COMPAT_PRECISION
        #endif
        COMPAT_ATTRIBUTE vec4 VertexCoord;
        COMPAT_ATTRIBUTE vec4 COLOR;
        COMPAT_ATTRIBUTE vec4 TexCoord;
        COMPAT_VARYING vec4 COL0;
        COMPAT_VARYING vec4 TEX0;
        uniform mat4 MVPMatrix;
        uniform COMPAT_PRECISION int FrameCount;
        uniform COMPAT_PRECISION vec2 OutputSize;
        uniform COMPAT_PRECISION vec2 TextureSize;
        uniform COMPAT_PRECISION vec2 InputSize;
        void main()
        {
            gl_Position = MVPMatrix * VertexCoord;
            COL0 = COLOR;
            TEX0.xy = TexCoord.xy;
        }
        #elif defined(FRAGMENT)
        #if __VERSION__ >= 130
        #define COMPAT_VARYING in
        #define COMPAT_TEXTURE texture
        out vec4 FragColor;
        #else
        #define COMPAT_VARYING varying
        #define FragColor gl_FragColor
        #define COMPAT_TEXTURE texture2D
        #endif
        #ifdef GL_ES
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        #define COMPAT_PRECISION mediump
        #else
        #define COMPAT_PRECISION
        #endif
        uniform COMPAT_PRECISION int FrameCount;
        uniform COMPAT_PRECISION vec2 OutputSize;
        uniform COMPAT_PRECISION vec2 TextureSize;
        uniform COMPAT_PRECISION vec2 InputSize;
        uniform sampler2D Texture;
        uniform sampler2D OrigTexture;
        COMPAT_VARYING vec4 TEX0;
        #ifdef PARAMETER_UNIFORM
        uniform COMPAT_PRECISION float strength;
        #else
        #define strength 0.5
        #endif
        void main()
        {
            FragColor = mix(COMPAT_TEXTURE(Texture, TEX0.xy), COMPAT_TEXTURE(OrigTexture, TEX0.xy), strength);
        }
        #endif
        """;
    /** Fragment shader of an engine pass of the tests, mixing the source and the original frame. */
    static final ResourceKey ORIGINAL_SHADER = new ResourceKey("shaders/original.frag");
    /** Source of {@link #ORIGINAL_SHADER}. */
    static final String ORIGINAL = """
        uniform sampler2D u_source;
        uniform sampler2D u_original;
        uniform vec2 u_originalSize;
        varying vec2 v_texCoord;
        void main() { gl_FragColor = mix(texture2D(u_source, v_texCoord), texture2D(u_original, v_texCoord), 0.5); }
        """;
    /** Sink writing nothing. */
    static final LogSink SINK = (level, message, error) ->
    {
        // Nothing to write.
    };

    /**
     * Creates a request with {@code FIT} scaling.
     *
     * @param filters The filter chain.
     * @return The request.
     */
    static DisplayRequest request(List<OutputFilter> filters)
    {
        return new DisplayRequest(ScreenMode.WINDOWED, null, null, ScalingPolicy.FIT, filters);
    }

    /**
     * Creates a headless platform with a GL context, without filter.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param context The GL context.
     * @return The platform.
     */
    static HeadlessPlatform platform(int width, int height, GlContext context)
    {
        return platform(width, height, context, Collections.emptyList());
    }

    /**
     * Creates a headless platform with a GL context.
     *
     * @param width The logical frame width.
     * @param height The logical frame height.
     * @param context The GL context.
     * @param filters The requested filter chain.
     * @return The platform.
     */
    static HeadlessPlatform platform(int width, int height, GlContext context, List<OutputFilter> filters)
    {
        final HeadlessPlatform platform = new HeadlessPlatform(width, height, request(filters), SINK);
        platform.setCapability(GlContext.class, context);
        return platform;
    }

    /**
     * Checks that the quad of a draw has the edges of its scissor rectangle, in clip coordinates and in the texture of
     * the same size: a quad cut by the scissor test loses a triangle on the software renderer of macOS.
     *
     * @param draw The draw, a triangle strip over a target of {@code width} by {@code height} pixels.
     * @param width The width of the target.
     * @param height The height of the target.
     */
    static void assertCut(FakeGl.Draw draw, int width, int height)
    {
        final int[] scissor = draw.scissor();
        final float left = scissor[0] / (float) width;
        final float bottom = scissor[1] / (float) height;
        final float right = (scissor[0] + scissor[2]) / (float) width;
        final float top = (scissor[1] + scissor[3]) / (float) height;
        assertEquals(GlValues.TRIANGLE_STRIP, draw.mode());
        assertArrayEquals(new float[]
        {
            2.0F * left - 1.0F, 2.0F * bottom - 1.0F, left, bottom, 2.0F * right - 1.0F, 2.0F * bottom - 1.0F, right, bottom,
            2.0F * left - 1.0F, 2.0F * top - 1.0F, left, top, 2.0F * right - 1.0F, 2.0F * top - 1.0F, right, top
        }, draw.vertices(), 1.0E-6F);
    }

    /**
     * Creates the resources of the tests, holding the filter shaders.
     *
     * @return The resources.
     */
    static Resources resources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(CONTRACT_SHADER, "void main() { gl_FragColor = vec4(1.0); }".getBytes(StandardCharsets.UTF_8));
        provider.put(CONTRACT_INVERT,
                     """
                     uniform sampler2D u_source;
                     varying vec2 v_texCoord;
                     void main() { gl_FragColor = vec4(vec3(1.0) - texture2D(u_source, v_texCoord).rgb, 1.0); }
                     """.getBytes(StandardCharsets.UTF_8));
        provider.put(GLOW_SHADER, GLOW.getBytes(StandardCharsets.UTF_8));
        provider.put(CONTRACT_VERTEX,
                     """
                     attribute vec2 a_position;
                     void main() { gl_Position = vec4(a_position, 0.0, 1.0); }
                     """.getBytes(StandardCharsets.UTF_8));
        provider.put(WAVE_VERTEX, WAVE.getBytes(StandardCharsets.UTF_8));
        provider.put(CONTRACT_LIBRETRO, LIBRETRO.getBytes(StandardCharsets.UTF_8));
        provider.put(ORIGINAL_SHADER, ORIGINAL.getBytes(StandardCharsets.UTF_8));
        return new Resources(provider);
    }

    /**
     * Private constructor.
     */
    private GlFixtures()
    {
        throw new AssertionError();
    }
}
