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
     * Creates the resources of the tests, holding the filter shaders.
     *
     * @return The resources.
     */
    static Resources resources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(CONTRACT_SHADER, "void main() { gl_FragColor = vec4(1.0); }".getBytes(StandardCharsets.UTF_8));
        provider.put(GLOW_SHADER, GLOW.getBytes(StandardCharsets.UTF_8));
        provider.put(CONTRACT_VERTEX,
                     """
                     attribute vec2 a_position;
                     void main() { gl_Position = vec4(a_position, 0.0, 1.0); }
                     """.getBytes(StandardCharsets.UTF_8));
        provider.put(WAVE_VERTEX, WAVE.getBytes(StandardCharsets.UTF_8));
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
