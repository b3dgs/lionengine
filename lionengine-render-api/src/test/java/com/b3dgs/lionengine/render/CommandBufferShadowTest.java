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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of the shadows of a {@link CommandBuffer}: the occluders of each lighting, the source of a light and the lights
 * that cast none, the refusals, and the shadows read by {@link LightShadows}, which hold every pixel hidden and skip
 * the edges that hide none (REQ-SPRITE-023, ADR-0603).
 */
final class CommandBufferShadowTest
{
    /** Side of the frame in pixels. */
    private static final int SIDE = 64;
    /** Radius of the lights in pixels. */
    private static final float RADIUS = 30.0F;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The buffer. */
    private final CommandBuffer buffer = new CommandBuffer(SIDE, SIDE, 1);
    /** The stage read. */
    private final RenderStage stage = new RenderStage();
    /** The shadows read. */
    private final LightShadows shadows = new LightShadows();

    /**
     * Counts the shadows of the first light of the first stage.
     *
     * @return The number of shadows.
     */
    private int count()
    {
        buffer.readStage(0, stage);
        shadows.begin(stage, 0, 0, 0, SIDE, SIDE);
        int count = 0;
        while (shadows.next())
        {
            count++;
        }
        return count;
    }

    /**
     * Adds a lighting with a light in the middle of the frame.
     */
    private void light()
    {
        buffer.clear();
        buffer.lighting(0, 0);
        buffer.light(SIDE / 2.0F, SIDE / 2.0F, RADIUS, 0xFFFFFF, 1.0F);
    }

    /**
     * Tells whether a point is in the polygon of the shadow read.
     *
     * @param x The horizontal place, relative to the light.
     * @param y The vertical place, relative to the light.
     * @return {@code true} if it is.
     */
    private boolean isCovered(double x, double y)
    {
        boolean before = false;
        boolean after = false;
        for (int point = 0; point < shadows.getPointCount(); point++)
        {
            final int next = (point + 1) % shadows.getPointCount();
            final double dx = shadows.getPointX(next) - shadows.getPointX(point);
            final double dy = shadows.getPointY(next) - shadows.getPointY(point);
            final double side = dx * (y - shadows.getPointY(point)) - dy * (x - shadows.getPointX(point));
            before |= side < 0.0;
            after |= side > 0.0;
        }
        return !(before && after);
    }

    /**
     * Each lighting has the occluders added after it until the next lighting, in the order added, with their place and
     * their rotation, beyond the first capacity; a clear removes them.
     */
    @Test
    void testOccluders()
    {
        final Occluder first = Occluder.rectangle(0.0, 0.0, 1.0, 1.0);
        final Occluder second = new Occluder();
        buffer.lighting(0, 0);
        buffer.occluder(first, 1.5F, -2.5F);
        buffer.light(0.0F, 0.0F, 1.0F, 0, 1.0F);
        for (int i = 0; i < 20; i++)
        {
            buffer.occluder(second, (float) i, 3.0F, i * 10.0F);
        }
        buffer.lighting(1, 0);
        buffer.lighting(2, 0);
        buffer.occluder(second, 7.0F, 8.0F);

        buffer.readStage(0, stage);
        assertEquals(21, stage.getOccluderCount());
        assertSame(first, stage.getOccluder(0));
        assertEquals(1.5F, stage.getOccluderX(0));
        assertEquals(-2.5F, stage.getOccluderY(0));
        assertEquals(0.0F, stage.getOccluderRotation(0));
        assertSame(second, stage.getOccluder(20));
        assertEquals(19.0F, stage.getOccluderX(20));
        assertEquals(190.0F, stage.getOccluderRotation(20));
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getOccluder(21));
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getOccluderX(-1));
        buffer.readStage(1, stage);
        assertEquals(0, stage.getOccluderCount());
        buffer.readStage(2, stage);
        assertEquals(1, stage.getOccluderCount());
        assertEquals(7.0F, stage.getOccluderX(0));

        buffer.clear();
        buffer.lighting(0, 0);
        buffer.readStage(0, stage);
        assertEquals(0, stage.getOccluderCount());
    }

    /**
     * A light has a source of no size and casts shadows unless set otherwise, which changes the last light only.
     */
    @Test
    void testLights()
    {
        buffer.lighting(0, 0);
        buffer.light(0.0F, 0.0F, 8.0F, 0, 1.0F);
        assertSame(buffer, buffer.light(0.0F, 0.0F, 8.0F, 0, 1.0F).lightSize(8.0F).lightShadows(false));
        buffer.light(0.0F, 0.0F, 8.0F, 0, 1.0F).lightShadows(false).lightShadows(true);

        buffer.readStage(0, stage);
        assertEquals(0.0F, stage.getLightSize(0));
        assertTrue(stage.isLightShadowed(0));
        assertEquals(8.0F, stage.getLightSize(1));
        assertFalse(stage.isLightShadowed(1));
        assertEquals(0.0F, stage.getLightSize(2));
        assertTrue(stage.isLightShadowed(2));
        assertThrows(IndexOutOfBoundsException.class, () -> stage.getLightSize(3));
        assertThrows(IndexOutOfBoundsException.class, () -> stage.isLightShadowed(3));

        buffer.clear();
        buffer.lighting(0, 0);
        buffer.light(0.0F, 0.0F, 8.0F, 0, 1.0F);
        buffer.light(0.0F, 0.0F, 8.0F, 0, 1.0F);
        buffer.readStage(0, stage);
        assertEquals(0.0F, stage.getLightSize(1));
        assertTrue(stage.isLightShadowed(1));
    }

    /**
     * An occluder without lighting, a place that is not finite, a source larger than its light and a setting without
     * light are refused, and nothing is changed.
     */
    @Test
    void testRefusals()
    {
        final Occluder shape = new Occluder();
        buffer.effect(0, new OutputFilter("test:post", FilterKind.POST));
        assertThrows(IllegalStateException.class, () -> buffer.occluder(shape, 0.0F, 0.0F));
        assertThrows(IllegalStateException.class, () -> buffer.lightSize(1.0F));
        assertThrows(IllegalStateException.class, () -> buffer.lightShadows(false));

        light();
        assertThrows(IllegalArgumentException.class, () -> buffer.occluder(null, 0.0F, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> buffer.occluder(shape, Float.NaN, 0.0F));
        assertThrows(IllegalArgumentException.class, () -> buffer.occluder(shape, 0.0F, Float.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> buffer.occluder(shape, 0.0F, 0.0F, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> buffer.lightSize(-1.0F));
        assertThrows(IllegalArgumentException.class, () -> buffer.lightSize(Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> buffer.lightSize(RADIUS + 1.0F));
        buffer.readStage(0, stage);
        assertEquals(0, stage.getOccluderCount());
        assertEquals(0.0F, stage.getLightSize(0));
        assertThrows(IllegalArgumentException.class, () -> shadows.begin(null, 0, 0, 0, 1, 1));
    }

    /**
     * A rectangle has the shadows of its two sides far from a light at its corner, none for a light inside it, too far
     * from it or that casts no shadow; a line always has one, a face only when the light leaves its solid.
     */
    @Test
    void testCount()
    {
        assertFalse(shadows.next());

        final Occluder crate = Occluder.rectangle(-4.0, -4.0, 8.0, 8.0);
        light();
        buffer.occluder(crate, 44.0F, 44.0F);
        assertEquals(2, count());
        light();
        buffer.occluder(crate, 32.0F, 32.0F);
        assertEquals(0, count());
        light();
        buffer.occluder(crate, 66.5F, 32.0F);
        assertEquals(0, count());
        light();
        buffer.lightShadows(false).occluder(crate, 44.0F, 44.0F);
        assertEquals(0, count());

        final Occluder line = new Occluder();
        line.addLine(-5.0, 0.0, 5.0, 0.0);
        light();
        buffer.occluder(line, 32.0F, 40.0F);
        buffer.occluder(line, 32.0F, 24.0F);
        assertEquals(2, count());

        // The ground under the light lets the light in, the ceiling's upper side over the light lets it out.
        final Occluder top = new Occluder();
        top.addFace(-5.0, 0.0, 5.0, 0.0);
        light();
        buffer.occluder(top, 32.0F, 40.0F);
        assertEquals(0, count());
        light();
        buffer.occluder(top, 32.0F, 24.0F);
        assertEquals(1, count());
        light();
        buffer.occluder(top, 32.0F, 40.0F, 180.0F);
        assertEquals(1, count());
    }

    /**
     * An edge of no length, and an edge whose shadow is out of the pixels asked, have no shadow.
     */
    @Test
    void testOutOfView()
    {
        final Occluder point = new Occluder();
        point.addLine(1.0, 1.0, 1.0, 1.0);
        light();
        buffer.occluder(point, 40.0F, 40.0F);
        assertEquals(0, count());

        final Occluder line = new Occluder();
        line.addLine(-5.0, 0.0, 5.0, 0.0);
        light();
        buffer.occluder(line, 32.0F, 50.0F);
        buffer.readStage(0, stage);
        shadows.begin(stage, 0, 0, 0, SIDE, 40);
        assertFalse(shadows.next());
        shadows.begin(stage, 0, 0, 0, SIDE, SIDE);
        assertTrue(shadows.next());
    }

    /**
     * The polygon of a shadow is convex and holds every pixel whose light it hides, for sources of any size and edges
     * all around the light, across it too; the parts hidden stay between none and the whole light.
     */
    @Test
    void testPolygons()
    {
        final Occluder line = new Occluder();
        line.addLine(-7.0, 0.0, 7.0, 0.0);
        int hidden = 0;
        for (int i = 0; i < 90; i++)
        {
            light();
            buffer.lightSize(i % 3 * 4.0F);
            buffer.occluder(line, 32.0F + i % 5 * 4.0F, 32.0F + i % 7 * 3.0F, i * 23.0F);
            buffer.readStage(0, stage);
            shadows.begin(stage, 0, 0, 0, SIDE, SIDE);
            while (shadows.next())
            {
                hidden += checkPolygon();
            }
        }
        assertTrue(hidden > 10_000, "Pixels hidden: " + hidden);
    }

    /**
     * Checks that the polygon read holds every pixel hidden.
     *
     * @return The number of pixels hidden.
     */
    private int checkPolygon()
    {
        assertTrue(shadows.getPointCount() > 2 && shadows.getPointCount() <= LightShadows.MAX_POINTS);
        int hidden = 0;
        for (int i = 0; i < SIDE * SIDE; i++)
        {
            final double x = i % SIDE + 0.5 - stage.getPlacedLightX(0);
            final double y = i / SIDE + 0.5 - stage.getPlacedLightY(0);
            final double part = shadows.getHidden(x, y);
            assertTrue(part >= 0.0 && part <= 1.0);
            if (part * 255.0 >= 0.5)
            {
                assertTrue(isCovered(x, y), () -> x + " " + y);
                hidden++;
            }
        }
        return hidden;
    }

    /**
     * Building and reading the shadows of a frame allocates nothing once the arrays fit.
     */
    @Test
    void testNoAllocation()
    {
        final Occluder crate = Occluder.rectangle(-4.0, -4.0, 8.0, 8.0);
        final int[] total = new int[1];
        final Runnable frames = () ->
        {
            for (int frame = 0; frame < 1000; frame++)
            {
                light();
                for (int i = 0; i < 10; i++)
                {
                    buffer.occluder(crate, i * 6.0F, i * 5.0F, (float) frame);
                }
                total[0] += count();
            }
        };
        frames.run();

        final long allocated = AllocationMeasure.steadyState(frames, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(total[0] > 0);
    }
}
