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
package com.b3dgs.lionengine.showcase.demos.colonnade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.scenery.DepthLayer;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the walk of the demo: where its objects stand, how they come back ahead of the walker for an endless walk,
 * unseen beyond the depth cue, and what a frame draws (REQ-DEPTH-002, REQ-DEPTH-004, ADR-0304).
 */
final class ColonnadeTest
{
    /** A step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-9;
    /** Rank of the first joint of the paving. */
    private static final int FIRST_SLAB = Colonnade.PILLARS;
    /** Rank of the first gate. */
    private static final int FIRST_ARCH = FIRST_SLAB + Colonnade.SLABS;
    /** Rank of the first cypress. */
    private static final int FIRST_TREE = FIRST_ARCH + Colonnade.ARCHES;
    /** Rank of the first firefly. */
    private static final int FIRST_GLOW = FIRST_TREE + Colonnade.TREES;

    /** The renderer, for its texture store. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The images. */
    private final Art art = new Art(new ImageCache(PackagedResources.create(DemoKit.class), renderer.getTextureStore()));
    /** The projection. */
    private final Projection projection = new Projection(DemoKit.WIDTH, DemoKit.HEIGHT, ColonnadeDemo.VIEW_WIDTH);
    /** The walk. */
    private final Colonnade colonnade = new Colonnade(art, projection);
    /** The render commands. */
    private final CommandBuffer commands = new CommandBuffer(DemoKit.WIDTH, DemoKit.HEIGHT, 256);

    /**
     * Creates the test.
     */
    ColonnadeTest()
    {
        super();
    }

    /**
     * Releases the images.
     */
    @AfterEach
    void release()
    {
        art.release();
    }

    /**
     * The columns stand in pairs, the joints and the gates at their spacing, and the cypresses and the fireflies inside
     * the length of the walk; every object is in the depth layer.
     */
    @Test
    void testPlaces()
    {
        assertEquals(Colonnade.OBJECTS, colonnade.getLayer().size());
        for (int i = 0; i < Colonnade.PILLARS; i += 2)
        {
            assertEquals((i / 2 + 1) * Colonnade.PILLAR_SPACING, colonnade.getDepth(i), DELTA);
            assertEquals(colonnade.getDepth(i), colonnade.getDepth(i + 1), DELTA);
        }
        for (int i = 1; i < Colonnade.SLABS; i++)
        {
            assertEquals(Colonnade.SLAB_SPACING,
                         colonnade.getDepth(FIRST_SLAB + i) - colonnade.getDepth(FIRST_SLAB + i - 1),
                         DELTA);
        }
        assertEquals(Colonnade.ARCH_SPACING,
                     colonnade.getDepth(FIRST_ARCH + 1) - colonnade.getDepth(FIRST_ARCH),
                     DELTA);
        for (int i = FIRST_TREE; i < Colonnade.OBJECTS; i++)
        {
            assertTrue(colonnade.getDepth(i) >= 0.0 && colonnade.getDepth(i) < Colonnade.LENGTH);
        }
    }

    /**
     * The objects are placed from a fixed seed: two walks are the same.
     */
    @Test
    void testSameAtEachRun()
    {
        final Colonnade other = new Colonnade(art, projection);

        for (int i = 0; i < Colonnade.OBJECTS; i++)
        {
            assertEquals(colonnade.getDepth(i), other.getDepth(i), DELTA);
        }
    }

    /**
     * The first frame places the columns of a pair on both sides of the axis, and draws at least the near objects.
     */
    @Test
    void testFirstFrame()
    {
        projection.setCamera(0.0, Walk.HEIGHT, 0.0);
        colonnade.render(commands, 1.0);

        final DepthLayer layer = colonnade.getLayer();
        assertEquals(-Colonnade.HALF_WIDTH, layer.getX(colonnade.getHandle(0)), DELTA);
        assertEquals(Colonnade.HALF_WIDTH, layer.getX(colonnade.getHandle(1)), DELTA);
        assertEquals(0.0, layer.getY(colonnade.getHandle(0)), DELTA);
        assertEquals(Colonnade.PILLAR_SPACING, layer.getZ(colonnade.getHandle(0)), DELTA);
        assertTrue(layer.getDrawn() > Colonnade.PILLARS / 2);
        assertTrue(layer.getDrawn() <= Colonnade.OBJECTS);
        assertEquals(layer.getDrawn(), commands.size());
    }

    /**
     * However far and fast the walker goes, every object stays ahead of it, within the length of the walk, and the
     * columns keep their pairs and their spacing.
     */
    @Test
    void testEndless()
    {
        double cameraZ = 0.0;
        for (int i = 0; i < 6000; i++)
        {
            cameraZ += Walk.MAX_SPEED * STEP;
            colonnade.update(STEP, cameraZ);
        }
        final double near = cameraZ + projection.getNear();
        for (int i = 0; i < Colonnade.OBJECTS; i++)
        {
            final double depth = colonnade.getDepth(i);
            assertTrue(depth >= near && depth < near + Colonnade.LENGTH, () -> "Object out of the walk: " + depth);
        }
        for (int i = 0; i < Colonnade.PILLARS; i += 2)
        {
            assertEquals(colonnade.getDepth(i), colonnade.getDepth(i + 1), DELTA);
            assertEquals(0.0, colonnade.getDepth(i) % Colonnade.PILLAR_SPACING, 1.0e-6);
        }
        assertTrue(cameraZ > 15.0 * Colonnade.LENGTH);
    }

    /**
     * An object comes back beyond the end of the depth cue, where it is fully transparent, at its new depth at once:
     * no frame draws it on the way.
     */
    @Test
    void testComesBackUnseen()
    {
        final double first = colonnade.getDepth(0);
        final double cameraZ = first - projection.getNear() + 0.01;
        colonnade.update(STEP, cameraZ);

        assertEquals(first + Colonnade.LENGTH, colonnade.getDepth(0), DELTA);
        assertTrue(colonnade.getDepth(0) - cameraZ > Colonnade.FOG_END);

        projection.setCamera(0.0, Walk.HEIGHT, cameraZ);
        colonnade.render(commands, 0.0);

        assertEquals(first + Colonnade.LENGTH, colonnade.getLayer().getZ(colonnade.getHandle(0)), DELTA);
    }

    /**
     * A firefly drifts around its rest between the columns, and a column never moves sideways.
     */
    @Test
    void testFirefliesDrift()
    {
        projection.setCamera(0.0, Walk.HEIGHT, 0.0);
        colonnade.render(commands, 1.0);
        final DepthLayer layer = colonnade.getLayer();
        final double startX = layer.getX(colonnade.getHandle(FIRST_GLOW));
        final double startY = layer.getY(colonnade.getHandle(FIRST_GLOW));
        for (int i = 0; i < 90; i++)
        {
            colonnade.update(STEP, 0.0);
        }
        commands.clear();
        colonnade.render(commands, 1.0);

        assertNotEquals(startX, layer.getX(colonnade.getHandle(FIRST_GLOW)), DELTA);
        assertNotEquals(startY, layer.getY(colonnade.getHandle(FIRST_GLOW)), DELTA);
        for (int i = FIRST_GLOW; i < Colonnade.OBJECTS; i++)
        {
            assertTrue(Math.abs(layer.getX(colonnade.getHandle(i))) < Colonnade.HALF_WIDTH);
            assertTrue(layer.getY(colonnade.getHandle(i)) > 0.0);
        }
        assertEquals(-Colonnade.HALF_WIDTH, layer.getX(colonnade.getHandle(0)), DELTA);
    }

    /**
     * The images of the demo are found by their keys only.
     */
    @Test
    void testUnknownImage()
    {
        final ResourceKey unknown = new ResourceKey("images/unknown.png");

        assertThrows(IllegalArgumentException.class, () -> art.get(unknown));
    }
}
