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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.ShaderInput;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests of the way {@link AwtTriangles} draws the rows of a triangle at once (ADR-0582).
 */
final class AwtTrianglesTest
{
    /** Width and height of the frame in pixels. */
    private static final int SIZE = 128;
    /** Width and height of the texture in pixels. */
    private static final int TEXTURE = 32;
    /** Meshes drawn on each other. */
    private static final int MESHES = 40;
    /** Shader that leaves the picture as it is: every pixel is worked out alone. */
    private static final CustomShader SAME = new CustomShader()
    {
        @Override
        public ResourceKey getFragmentShader()
        {
            return null;
        }

        @Override
        public CpuShader getCpuShader()
        {
            return ShaderInput::getColor;
        }

        @Override
        public List<FilterParameter> getParameters()
        {
            return List.of();
        }
    };

    /**
     * Draws the same meshes, turned and stretched, over a part of a texture and beyond it.
     *
     * @param wrap What the meshes show beyond the part.
     * @param corner The left and top side of the part in the texture.
     * @param shaded Whether each pixel is worked out alone.
     * @return The frame.
     */
    private static int[] draw(WrapMode wrap, int corner, boolean shaded)
    {
        final RandomGenerator random = RandomGeneratorFactory.of("L64X128MixRandom").create(1L);
        final AwtRenderBackend backend = new AwtRenderBackend(AwtRenderFixtures.platform(SIZE, SIZE));
        backend.registerShader(SAME);
        // opaque, translucent and transparent texels
        final int[] texels = random.ints((long) TEXTURE * TEXTURE)
                                   .map(texel -> texel < 0 ? texel | 0xFF000000 : texel & 0x1FFFFFFF)
                                   .toArray();
        final int texture = backend.getTextureStore().create(TEXTURE, TEXTURE, texels);
        final CommandBuffer commands = new CommandBuffer(SIZE, SIZE, MESHES);
        for (int i = 0; i < MESHES; i++)
        {
            final Mesh mesh = new Mesh(3, 1);
            for (int vertex = 0; vertex < 3; vertex++)
            {
                mesh.addVertex(random.nextDouble(SIZE),
                               random.nextDouble(SIZE),
                               random.nextInt(-TEXTURE, 2 * TEXTURE),
                               random.nextInt(0, TEXTURE / 2));
            }
            mesh.addTriangle(0, 1, 2);
            commands.add(texture, corner, corner, TEXTURE / 2, TEXTURE / 2).mesh(mesh, wrap);
            if (shaded)
            {
                commands.material(new Material(SAME));
            }
        }
        backend.present(commands);
        final int[] frame = new int[SIZE * SIZE];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * A mesh without shader is the same as with one that changes nothing, inside the picture and beyond it.
     */
    @Test
    void testRows()
    {
        final int[] repeated = draw(WrapMode.REPEAT, 6, false);
        final int[] clamped = draw(WrapMode.CLAMP, 6, false);

        assertArrayEquals(draw(WrapMode.REPEAT, 6, true), repeated);
        assertArrayEquals(draw(WrapMode.CLAMP, 6, true), clamped);
        assertFalse(Arrays.equals(repeated, clamped));
    }

    /**
     * A part that starts before the texture, or ends after it, shows the side of the texture there.
     */
    @Test
    void testBeyondTexture()
    {
        for (final int corner : new int[]
        {
            -5, TEXTURE - 9
        })
        {
            assertArrayEquals(draw(WrapMode.REPEAT, corner, true), draw(WrapMode.REPEAT, corner, false));
            assertArrayEquals(draw(WrapMode.CLAMP, corner, true), draw(WrapMode.CLAMP, corner, false));
        }
    }
}
