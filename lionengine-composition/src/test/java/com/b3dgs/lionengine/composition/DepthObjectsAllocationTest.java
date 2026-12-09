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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.DepthLayer;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.DepthCaptureSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Checks that {@link DepthObjects} allocates nothing per frame: steady frames of objects moving in depth, stepped,
 * fed and drawn, frames where objects leave the world and new ones are created and attached, within the
 * capacities, and attaching an object before its flush then clearing the feed, which registers nothing in the world
 * (REQ-RT-006, REQ-DEPTH-004, ADR-0019, ADR-0250, ADR-0254, ADR-0299).
 */
final class DepthObjectsAllocationTest
{
    /** Key of the image. */
    private static final ResourceKey IMAGE = new ResourceKey("images/asteroid.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Objects of the world. */
    private static final int OBJECTS = 256;
    /** Frames per measured round. */
    private static final int FRAMES = 100;
    /** Allocation tolerance, in bytes, over a round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Slot of the game system that moves the objects, in the input and intent range (ADR-0034). */
    private static final int GAME_SLOT = 500;
    /** Depth the objects start from, in meters. */
    private static final double FAR = 300.0;
    /** Depth the objects come back to the far end from, in meters. */
    private static final double NEAR = 2.0;

    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The depths. */
    private final TraitStorage<Depth> depths = world.register(Depth.TYPE);
    /** The IDs of the objects. */
    private final long[] ids = new long[OBJECTS];
    /** The image. */
    private Image image;
    /** The sprite. */
    private Sprite sprite;
    /** The projection. */
    private Projection projection;
    /** The layer. */
    private DepthLayer layer;
    /** The feed. */
    private DepthObjects objects;
    /** The commands. */
    private CommandBuffer commands;
    /** The index of the frame. */
    private int frame;
    /** Sum of the values read, so that no call is removed as dead code. */
    private long sink;

    /**
     * Creates the test.
     */
    DepthObjectsAllocationTest()
    {
        super();
    }

    /**
     * Loads the image and fills a world of objects spread in depth, each attached to the feed of a layer created for
     * them, with the captures and a system that brings each object nearer at its own speed.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        sprite = new Sprite(image);
        projection = new Projection(WIDTH, HEIGHT, 20.0);
        layer = new DepthLayer(projection, OBJECTS);
        objects = new DepthObjects(world, transformables, depths, layer);
        commands = new CommandBuffer(WIDTH, HEIGHT, OBJECTS);
        world.reserve(OBJECTS * 2);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new DepthCaptureSystem(world, depths), DepthCaptureSystem.SLOT);
        world.addSystem(this::approach, GAME_SLOT);
        for (int i = 0; i < OBJECTS; i++)
        {
            ids[i] = create(i);
        }
        world.flush();
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void release()
    {
        image.release();
    }

    /**
     * Requests an object and attaches it at once.
     *
     * @param index The index of the object, which gives its place.
     * @return The object ID, pending until the flush.
     */
    private long create(int index)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(index % 16 - 8.0, index % 5 - 2.0);
        transformable.setPreviousPosition(index % 16 - 8.0, index % 5 - 2.0);
        final Depth depth = depths.add(id);
        depth.setZ(NEAR + index);
        depth.setPreviousZ(NEAR + index);
        objects.attach(id, sprite);
        return id;
    }

    /**
     * Brings each object nearer at its own speed, back to the far end once it is too near: the game system of the
     * test.
     *
     * @param stepSeconds The step, in seconds.
     */
    private void approach(double stepSeconds)
    {
        for (int i = 0; i < OBJECTS; i++)
        {
            final Depth depth = depths.get(ids[i]);
            final double z = depth.getZ() - (10.0 + i % 7) * stepSeconds;
            if (z < NEAR)
            {
                depth.setZ(FAR);
                depth.setPreviousZ(FAR);
            }
            else
            {
                depth.setZ(z);
            }
        }
    }

    /**
     * Steps the world, feeds the layer and draws it.
     */
    private void frame()
    {
        frame++;
        world.update(STEP);
        objects.update(frame % 4 * 0.25);
        commands.clear();
        layer.render(commands);
        sink += layer.getDrawn() + commands.size();
    }

    /**
     * Replaces an object of the world by a new one, attached at its creation, then runs a frame: the old one leaves
     * the feed at the update after the flush.
     */
    private void replaceAndFrame()
    {
        final int index = frame % OBJECTS;
        world.remove(ids[index]);
        ids[index] = create(index);
        world.flush();
        frame();
    }

    /**
     * Measures a round of frames.
     *
     * @param step The frame.
     * @return The bytes allocated by a round in steady state.
     */
    private static long measure(Runnable step)
    {
        final Runnable round = () ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                step.run();
            }
        };
        round.run();
        return AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);
    }

    /**
     * Frames of objects moving in depth, stepped, fed with an interpolation factor and drawn, allocate nothing.
     */
    @Test
    void testUpdateNoAllocation()
    {
        final long allocated = measure(this::frame);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(OBJECTS, objects.size());
        assertEquals(OBJECTS, layer.size());
        assertTrue(sink > 0L);
    }

    /**
     * Frames where an object leaves the world and a new one is created and attached allocate nothing: the world, the
     * layer and the feed give their room again.
     */
    @Test
    void testObjectsLeavingAndComingNoAllocation()
    {
        final long allocated = measure(this::replaceAndFrame);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(OBJECTS, objects.size());
        assertEquals(OBJECTS, layer.size());
        assertEquals(OBJECTS, world.getObjectCount());
        assertTrue(sink > 0L);
    }

    /**
     * Attaching an object before its flush and clearing the feed allocate nothing within the capacity of the feed:
     * the feed registers no listener in the world, whose array of listeners would be replaced at each registration
     * and each removal.
     */
    @Test
    void testAttachBeforeTheFlushAndClearNoAllocation()
    {
        final DepthObjects spare = new DepthObjects(world, transformables, depths, new DepthLayer(projection, 1));
        final long allocated = measure(() ->
        {
            final long id = world.create();
            spare.attach(id, sprite);
            spare.update(1.0);
            spare.clear();
            world.remove(id);
            world.flush();
        });

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(0, spare.size());
        assertEquals(OBJECTS, world.getObjectCount());
    }
}
