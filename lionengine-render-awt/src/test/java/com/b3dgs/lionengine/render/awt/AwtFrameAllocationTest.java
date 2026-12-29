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
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CpuFilter;
import com.b3dgs.lionengine.render.CpuShader;
import com.b3dgs.lionengine.render.CustomFilter;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of {@link AwtFrame}: entries alternating between tints, opacities and blend modes allocate nothing in steady
 * state, scaled entries neither, and a tint multiplies each channel as {@code RescaleOp} does
 * (REQ-PERF-001, REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-016, REQ-DEPTH-005). The test JVM of the module runs
 * without escape analysis: the entries measured here are drawn by the loops of {@link AwtEntryLoops}, which allocate
 * nothing whatever the compiler does (ADR-0300), rotated entries and scaled entries of every blend mode included
 * (ADR-0302).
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
    /** Frames drawn before the measure, so that the JIT has compiled the drawing and its arrays are grown. */
    private static final int WARM_UP = 3000;
    /** Bytes tolerated: the clip set once per frame, far below one allocation per entry (800 entries a round). */
    private static final long ALLOCATION_TOLERANCE = 4096L;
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
    /** Blend modes used in turn, after the tints and opacities. */
    private static final BlendMode[] MODES = BlendMode.values();
    /** Scales used in turn, horizontal then vertical: up, down, mirrored, flipped and on one axis. */
    private static final float[][] SCALES =
    {
        {
            2.0F, 2.0F
        },
        {
            0.5F, 0.75F
        },
        {
            -1.0F, 1.0F
        },
        {
            1.5F, -2.5F
        },
        {
            1.0F, 3.25F
        }
    };

    /**
     * Fills the commands of a frame, alternating the tint and the opacity from an entry to the next, or none.
     *
     * @param commands The commands.
     * @param texture The texture.
     * @param alternate {@code true} to alternate the tints and opacities, {@code false} for untinted entries at full
     *            opacity.
     * @param blended {@code true} to alternate the blend modes too, {@code false} for normal entries.
     * @param staged {@code true} to keep the stages of the commands, {@code false} to clear them.
     */
    private static void fill(CommandBuffer commands, int texture, boolean alternate, boolean blended, boolean staged)
    {
        if (!staged)
        {
            commands.clear();
        }
        for (int i = 0; i < ENTRIES; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(i % 3 * SIZE, i % 2 * SIZE)
                    .tint(alternate ? TINTS[i % TINTS.length] : TINTS[0])
                    .alpha(alternate ? OPACITIES[i % OPACITIES.length] : 1.0F)
                    .blend(blended ? MODES[i % MODES.length] : BlendMode.NORMAL);
        }
    }

    /**
     * Measures the bytes allocated by frames of the commands in steady state.
     *
     * @param texture The texture.
     * @param alternate {@code true} to alternate the tints and opacities.
     * @param blended {@code true} to alternate the blend modes too.
     * @return The bytes allocated by {@link #FRAMES} frames.
     */
    private long measure(int texture, boolean alternate, boolean blended)
    {
        return measure(texture, alternate, blended, false);
    }

    /**
     * Measures the bytes allocated by frames of the commands in steady state.
     *
     * @param texture The texture.
     * @param alternate {@code true} to alternate the tints and opacities.
     * @param blended {@code true} to alternate the blend modes too.
     * @param staged {@code true} to keep the stages of the commands.
     * @return The bytes allocated by {@link #FRAMES} frames.
     */
    private long measure(int texture, boolean alternate, boolean blended, boolean staged)
    {
        fill(commands, texture, alternate, blended, staged);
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
    /** Filters, with the inverting effect registered. */
    private final AwtFilters filters = new AwtFilters(WIDTH, HEIGHT);
    /** Shaders and textures drawn into. */
    private final AwtShapes shapes = new AwtShapes();
    /** Frame. */
    private final AwtFrame frame = new AwtFrame(WIDTH, HEIGHT, filters, shapes);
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
     * Entries alternating between four tints and three opacities allocate nothing, measured in steady state by
     * {@link AllocationMeasure}: the loop of {@link AwtScaled} draws them, where Java2D created three rectangles per
     * entry that only the escape analysis of the compiler removed (ADR-0300; this test runs without it).
     */
    @Test
    void testAlternatingAllocatesNothing()
    {
        final long allocated = measure(texture(), true, false);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Entries alternating between the three blend modes, besides the tints and opacities, allocate nothing once the
     * image and the arrays of the blending exist (ADR-0196): those of the other modes are copied into its image by
     * {@link AwtScaled} (ADR-0300).
     */
    @Test
    void testBlendedAllocatesNothing()
    {
        final long allocated = measure(texture(), true, true);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Scaled entries, scaled up and down, mirrored, flipped and scaled on one axis, at fractional positions, half of
     * them in a viewport, alternating between the tints and the opacities, allocate nothing: the loop of
     * {@link AwtScaled} draws them, where Java2D allocated for each one at each frame (ADR-0253, REQ-DEPTH-005).
     */
    @Test
    void testScaledAllocatesNothing()
    {
        final int texture = texture();
        commands.clear();
        for (int i = 0; i < ENTRIES; i++)
        {
            if (i == ENTRIES / 2)
            {
                commands.setViewport(new Viewport(6, 5, 40, 30));
            }
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(i % 5 * 11.5F, i % 3 * 9.25F)
                    .pivot(i % 2 * SIZE / 2.0F, i % 4 * SIZE / 4.0F)
                    .scale(SCALES[i % SCALES.length][0], SCALES[i % SCALES.length][1])
                    .tint(TINTS[i % TINTS.length])
                    .alpha(OPACITIES[i % OPACITIES.length]);
        }
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * A veil whose rows are each of one color, repeated at its own size and stretched over the frame, tinted and faded,
     * allocates nothing: {@link AwtScaled} lays its runs of equal texels at once (REQ-PERF-001).
     */
    @Test
    void testRunsAllocateNothing()
    {
        final int[] pixels = new int[SIZE * SIZE];
        Arrays.setAll(pixels, i -> 0x80 + i / SIZE << 24 | 0xFFFFFF);
        final int texture = textures.create(SIZE, SIZE, pixels);
        commands.clear();
        for (int i = 0; i < ENTRIES; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(i % 3 * SIZE, i % 2 * SIZE)
                    .scale(i % 2 == 0 ? 1.0F : 3.0F, 1.0F)
                    .tint(TINTS[i % TINTS.length])
                    .alpha(OPACITIES[i % OPACITIES.length]);
        }
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Rotated entries, at their own size and scaled, mirrored, at fractional positions, half of them in a viewport,
     * alternating between the tints, the opacities and the three blend modes, and scaled entries of the additive and
     * multiplied modes, allocate nothing: the loop of {@link AwtScaled} draws or copies them, where Java2D allocated
     * about 350 bytes for each one at each frame (ADR-0302, REQ-RT-006).
     */
    @Test
    void testRotatedAllocatesNothing()
    {
        final int texture = texture();
        commands.clear();
        for (int i = 0; i < ENTRIES; i++)
        {
            if (i == ENTRIES / 2)
            {
                commands.setViewport(new Viewport(6, 5, 40, 30));
            }
            final float[] scale = i % 2 == 0 ? SCALES[i / 2 % SCALES.length] : SCALES[2];
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(i % 5 * 11.5F, i % 3 * 9.25F)
                    .pivot(i % 2 * SIZE / 2.0F, i % 4 * SIZE / 4.0F)
                    .scale(scale[0], i % 2 == 0 ? scale[1] : 1.0F)
                    .rotation(i % 7 == 0 ? 0.0F : i * 23.5F)
                    .tint(TINTS[i % TINTS.length])
                    .alpha(OPACITIES[i % OPACITIES.length])
                    .blend(MODES[i % MODES.length]);
        }
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Effect stages, one on the whole frame and one in a viewport, besides alternating entries, allocate nothing once
     * the arrays of the effects exist (ADR-0209).
     */
    @Test
    void testEffectsAllocateNothing()
    {
        filters.register(new InvertFilter());
        final int texture = texture();
        commands.effect(0, InvertFilter.ID);
        commands.setViewport(new Viewport(4, 4, 20, 10));
        commands.effect(1, InvertFilter.ID);

        final long allocated = measure(texture, true, false, true);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Lighting stages, one on the whole frame with two lights and one in a viewport with a light across its edge,
     * besides alternating entries, allocate nothing once the arrays of the light map exist (ADR-0209, REQ-SPRITE-016).
     */
    @Test
    void testLightingsAllocateNothing()
    {
        final int texture = texture();
        commands.lighting(0, 0x202020);
        commands.light(10.0F, 12.0F, 16.0F, 0xFFC080, 1.5F);
        commands.light(40.5F, 30.5F, 24.0F, 0x4080FF, 0.75F);
        commands.setViewport(new Viewport(4, 4, 20, 10));
        commands.lighting(1, 0x808080);
        commands.light(18.0F, 5.0F, 8.0F, 0xFFFFFF, 1.0F);

        final long allocated = measure(texture, true, false, true);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Lights stopped by occluders, with a sharp and a soft shadow, allocate nothing once the arrays of the shadows
     * exist (ADR-0603, REQ-SPRITE-023).
     */
    @Test
    void testShadowsAllocateNothing()
    {
        final int texture = texture();
        final Occluder crate = Occluder.rectangle(-3.0, -3.0, 6.0, 6.0);
        commands.lighting(0, 0x202020);
        commands.light(10.0F, 12.0F, 16.0F, 0xFFC080, 1.5F);
        commands.light(40.5F, 30.5F, 24.0F, 0x4080FF, 0.75F).lightSize(4.0F);
        commands.occluder(crate, 18.0F, 12.0F);
        commands.occluder(crate, 30.0F, 25.0F, 30.0F);

        final long allocated = measure(texture, true, false, true);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Entries with normal maps under a lighting, alternating with entries without normal map and of each blend mode,
     * allocate nothing once the normal image exists (ADR-0209, REQ-SPRITE-017).
     */
    @Test
    void testNormalMapsAllocateNothing()
    {
        final int texture = texture();
        final int normalMap = texture();
        commands.clear();
        for (int i = 0; i < ENTRIES; i++)
        {
            commands.add(texture, 0, 0, SIZE, SIZE)
                    .position(i % 3 * SIZE, i % 2 * SIZE)
                    .alpha(OPACITIES[i % OPACITIES.length])
                    .blend(MODES[i % MODES.length])
                    .normalMap(i % 2 == 0 ? normalMap : CommandBuffer.NO_NORMAL_MAP)
                    .layer(i % 2);
        }
        commands.lighting(0, 0x202020);
        commands.light(10.0F, 12.0F, 16.0F, 0xFFC080, 1.5F).lightHeight(4.0F);
        commands.lighting(1, 0x808080);
        commands.light(40.5F, 30.5F, 24.0F, 0x4080FF, 0.75F);
        for (int i = 0; i < WARM_UP; i++)
        {
            frame.draw(commands, textures);
        }

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                frame.draw(commands, textures);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }

    /**
     * An effect stage replaces the frame drawn so far by the output of the CPU implementation of its filter, inside its
     * viewport, clipped to the frame, and the next layers are drawn over it unchanged (ADR-0209).
     */
    @Test
    void testEffectPixels()
    {
        filters.register(new InvertFilter());
        final int red = textures.create(1, 1, new int[]
        {
            0xFFFF0000
        });
        commands.clear();
        commands.add(red, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        commands.add(red, 0, 0, 1, 1).position(1.0F, 1.0F).layer(1);
        commands.setViewport(new Viewport(-2, -2, 4, 4));
        commands.effect(0, InvertFilter.ID);

        frame.draw(commands, textures);

        assertEquals(0xFF00FFFF, frame.getImage().getRGB(0, 0));
        assertEquals(0xFFFF0000, frame.getImage().getRGB(1, 1));
        assertEquals(0xFFFF0000, frame.getImage().getRGB(2, 2));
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

    /**
     * Custom post filter inverting the colors, on the CPU only.
     */
    private static final class InvertFilter implements CustomFilter, CpuFilter
    {
        /** Identifier. */
        static final OutputFilter ID = new OutputFilter("test:invert", FilterKind.POST);

        @Override
        public OutputFilter getFilter()
        {
            return ID;
        }

        @Override
        public CpuFilter getCpuFilter()
        {
            return this;
        }

        @Override
        public void apply(int[] source, int sourceWidth, int sourceHeight, int[] target, int targetWidth, int height)
        {
            for (int i = 0; i < targetWidth * height; i++)
            {
                target[i] = 0xFF000000 | (~source[i] & 0xFFFFFF);
            }
        }
    }

    /**
     * Entries drawn by a shader, on a mesh and from a texture drawn into allocate nothing, and drawing into the texture
     * neither (ADR-0581, ADR-0582, ADR-0583).
     */
    @Test
    void testMaterialsAllocateNothing()
    {
        final CustomShader shader = new CustomShader()
        {
            @Override
            public CpuShader getCpuShader()
            {
                return input -> input.getTexel(input.getX() + input.getValue(0), input.getY());
            }

            @Override
            public List<FilterParameter> getParameters()
            {
                return List.of(new FilterParameter("offset", 1.0F, 0.0F, 4.0F));
            }
        };
        shapes.register(shader);
        final Material material = new Material(shader);
        final Mesh mesh = Mesh.grid(4, 4, SIZE, SIZE);
        mesh.setPosition(6, 7.0, 3.0);
        final int texture = texture();
        final int target = textures.createTarget(SIZE, SIZE);
        final byte[] slots = new byte[SIZE * SIZE];
        Arrays.fill(slots, (byte) 1);
        final int indexMap = textures.createIndexMap(0, 0, SIZE, SIZE, 1, slots);
        final int palette = textures.createLinePalette(1, 1, new int[1]);
        final CommandBuffer drawing = new CommandBuffer(SIZE, SIZE, 1);
        drawing.add(texture, 0, 0, SIZE, SIZE).alpha(0.5F);
        final Runnable round = () ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                shapes.draw(target, drawing, textures, i % 2 == 0);
                commands.clear();
                commands.add(texture, 0, 0, SIZE, SIZE).material(material);
                commands.add(texture, 0, 0, SIZE, SIZE).mesh(mesh, WrapMode.REPEAT).rotation(20.0F).tint(TINTS[1]);
                commands.add(target, 0, 0, SIZE, SIZE).position(SIZE, SIZE).blend(BlendMode.ADDITIVE).material(material);
                commands.add(texture, 0, 0, SIZE, SIZE).mesh(mesh, WrapMode.CLAMP).raster(indexMap, palette);
                commands.add(texture, 0, 0, SIZE, SIZE).material(material).raster(indexMap, palette);
                frame.draw(commands, textures);
            }
        };
        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
