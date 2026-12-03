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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Tests of {@link AwtFrame}: entries alternating between tints and opacities allocate no more in steady state than the
 * same entries untinted at full opacity, and a tint multiplies each channel as the former {@code RescaleOp} did
 * (REQ-PERF-001, REQ-SPRITE-010). The {@code drawImage} of Java2D itself allocates about 96 bytes per entry on the
 * OpenJDK 25 of the build, tinted or not, which the engine cannot avoid: the test compares with that floor.
 */
final class AwtFrameAllocationTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Texture width. */
    private static final int SIZE = 16;
    /** Entries per frame. */
    private static final int ENTRIES = 40;
    /** Frames per measured round. */
    private static final int FRAMES = 20;
    /** Frames drawn before the measure, so that the JIT has compiled the drawing. */
    private static final int WARM_UP = 400;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tints used in turn, one of them white (untinted). */
    private static final int[] TINTS =
    {
        0xFFFFFFFF, 0xFFFF8040, 0x80336699, 0xFF00FF00
    };
    /** Opacities used in turn. */
    private static final float[] OPACITIES =
    {
        1.0F, 0.5F, 0.25F
    };

    /**
     * Fills the commands of a frame, alternating the tint and the opacity from an entry to the next, or none.
     *
     * @param commands The commands.
     * @param texture The texture.
     * @param alternate {@code true} to alternate the tints and opacities, {@code false} for untinted entries at full
     *            opacity.
     */
    private static void fill(CommandBuffer commands, int texture, boolean alternate)
    {
        commands.clear();
        for (int i = 0; i < ENTRIES; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(i % 3 * SIZE, i % 2 * SIZE)
                    .tint(alternate ? TINTS[i % TINTS.length] : TINTS[0])
                    .alpha(alternate ? OPACITIES[i % OPACITIES.length] : 1.0F);
        }
    }

    /**
     * Measures the bytes allocated by frames of the commands in steady state.
     *
     * @param texture The texture.
     * @param alternate {@code true} to alternate the tints and opacities.
     * @return The bytes allocated by {@link #FRAMES} frames.
     */
    private long measure(int texture, boolean alternate)
    {
        fill(commands, texture, alternate);
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }
        return AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);
    }

    /** Textures. */
    private final AwtTextures textures = new AwtTextures();
    /** Frame. */
    private final AwtFrame frame = new AwtFrame(WIDTH, HEIGHT);
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, ENTRIES);

    /**
     * Creates a texture of gradient pixels.
     *
     * @return The texture handle.
     */
    private int texture()
    {
        final int[] pixels = new int[SIZE * SIZE];
        Arrays.setAll(pixels, i -> 0xFF000000 | (i * 7 & 0xFF) << 16 | (i * 3 & 0xFF) << 8 | (i * 11 & 0xFF));
        return textures.create(SIZE, SIZE, pixels);
    }

    /**
     * Entries alternating between four tints and three opacities allocate no more than the same entries untinted,
     * measured in steady state by {@link AllocationMeasure}: the tint and the opacity add nothing to what Java2D
     * allocates to draw an image.
     */
    @Test
    void testAlternatingAllocatesNothingMore()
    {
        final int texture = texture();
        final long plain = measure(texture, false);
        final long alternating = measure(texture, true);

        assertTrue(alternating - plain < ALLOCATION_TOLERANCE,
                   () -> "Allocated bytes: " + alternating + " against " + plain + " untinted");
    }

    /**
     * A tint multiplies each channel by the tint channel over 255 in single precision, truncated, and keeps the
     * texture alpha, as {@link java.awt.image.RescaleOp} did.
     */
    @Test
    void testTintTruncates()
    {
        final int color = 0xFF8C5A23;
        final int tint = 0xFFC0A07F;
        final int texture = textures.create(1, 1, new int[]
        {
            color
        });
        commands.clear();
        commands.add(texture, 0, 0, 1, 1).tint(tint);

        frame.draw(commands, textures);

        final int red = (int) (0x8C * (float) (0xC0 / 255.0));
        final int green = (int) (0x5A * (float) (0xA0 / 255.0));
        final int blue = (int) (0x23 * (float) (0x7F / 255.0));
        assertEquals(0xFF000000 | red << 16 | green << 8 | blue, frame.getImage().getRGB(0, 0));
    }
}
