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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Allocation measure of {@link DepthLayer}: drawing with a camera that moves, every setter, an object removed and
 * added again, and an order shuffled at each frame allocate nothing once the layer holds its objects (REQ-DEPTH-002,
 * REQ-RT-006, ADR-0250, ADR-0252).
 */
final class DepthLayerAllocationTest
{
    /** Key of the image: 16 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/pillar.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Objects of the layer. */
    private static final int OBJECTS = 256;
    /** Frames of a round. */
    private static final int FRAMES = 100;
    /** Allocation tolerance of a round, in bytes. */
    private static final long TOLERANCE = 1024L;
    /** Multiplier of the shuffle: odd, so that it maps the objects onto themselves one to one. */
    private static final int SHUFFLE = 97;

    /** The image. */
    private Image image;
    /** The sprite of most objects. */
    private Sprite sprite;
    /** The sprite objects change to. */
    private Sprite other;
    /** The projection. */
    private Projection projection;
    /** The layer. */
    private DepthLayer layer;
    /** The commands. */
    private CommandBuffer commands;
    /** The handles of the objects. */
    private int[] handles;
    /** The index of the frame. */
    private int frame;
    /** Sum of the values read, so that no call is removed as dead code. */
    private double sink;

    /**
     * Creates the test.
     */
    DepthLayerAllocationTest()
    {
        super();
    }

    /**
     * Loads the image and fills a layer created for its objects: a row of them every half meter from 5 m.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(16, 32, new int[16 * 32]).write());
        final ImageCache cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        sprite = new Sprite(image);
        other = new Sprite(image);
        other.setRotation(0.5);
        projection = new Projection(WIDTH, HEIGHT, 20.0);
        layer = new DepthLayer(projection, OBJECTS);
        commands = new CommandBuffer(WIDTH, HEIGHT, OBJECTS);
        handles = new int[OBJECTS];
        for (int i = 0; i < OBJECTS; i++)
        {
            handles[i] = layer.add(sprite, i % 16 - 8.0, 0.0, 5.0 + i * 0.5);
        }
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
     * Draws the layer into cleared commands.
     */
    private void render()
    {
        commands.clear();
        layer.render(commands);
        sink += layer.getDrawn() + commands.size();
    }

    /**
     * Measures a round of frames.
     *
     * @param step The frame.
     * @return The bytes allocated by a round in steady state.
     */
    private long measure(Runnable step)
    {
        return AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                step.run();
                frame++;
            }
        }, TOLERANCE);
    }

    /**
     * Drawing objects that do not move, with a camera that advances through them and moves sideways, allocates
     * nothing: the order is kept, each frame projects, culls and writes.
     */
    @Test
    void testRenderNoAllocation()
    {
        final long allocated = measure(() ->
        {
            projection.setCamera(frame % 9 - 4.0, 1.5, frame % 200 * 0.5);
            render();
        });

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sink > 0.0);
    }

    /**
     * Every setter of an object and of the layer, an object removed and one added at each frame, then drawing,
     * allocate nothing: the handle of the removed object is given again, the layer does not grow.
     */
    @Test
    void testSettersNoAllocation()
    {
        final long allocated = measure(() ->
        {
            change(frame % OBJECTS);
            settings();
            render();
        });

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(OBJECTS, layer.size());
        assertTrue(Double.isFinite(sink));
    }

    /**
     * Objects whose depths are shuffled at each frame, which the sort by merging puts back in order, then drawn,
     * allocate nothing.
     */
    @Test
    void testShuffleNoAllocation()
    {
        final long allocated = measure(() ->
        {
            for (int i = 0; i < OBJECTS; i++)
            {
                final int rank = (i * SHUFFLE + frame * 31) % OBJECTS;
                layer.setPosition(handles[i], i % 16 - 8.0, 0.0, 5.0 + rank * 0.5);
            }
            render();
        });

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(layer.getDrawn() > 0);
    }

    /**
     * Changes an object through every setter, reads it back, then removes it and adds it again.
     *
     * @param index The index of the object.
     */
    private void change(int index)
    {
        final int handle = handles[index];
        layer.setPosition(handle, index % 16 - 8.0, frame % 3, 5.0 + (index + frame) % OBJECTS * 0.5);
        layer.setSprite(handle, frame % 2 == 0 ? other : sprite);
        layer.setScale(handle, 1.0 + frame % 3, frame % 2 == 0 ? -1.0 : 1.0);
        layer.setAnchor(handle, 0.5, frame % 2);
        layer.setTint(handle, 0xFF804020 + frame % 16);
        layer.setAlpha(handle, 0.5 + frame % 2 * 0.5);
        layer.setVisible(handle, frame % 5 != 0);
        sink += layer.getX(handle) + layer.getY(handle) + layer.getZ(handle) + layer.getTint(handle);
        sink += layer.getScaleX(handle) + layer.getScaleY(handle) + layer.getAnchorX(handle);
        sink += layer.getAnchorY(handle) + layer.getAlpha(handle) + layer.getSprite(handle).getWidth();
        sink *= 0.5;

        final int next = handles[(index + 1) % OBJECTS];
        final double z = layer.getZ(next);
        layer.remove(next);
        handles[(index + 1) % OBJECTS] = layer.add(sprite, (index + 1) % 16 - 8.0, 0.0, z);
    }

    /**
     * Changes every setting of the layer.
     */
    private void settings()
    {
        layer.setLayer(frame % 4);
        layer.setMinimumSize(0.5 + frame % 2);
        layer.setScaleStep(frame % 2 * 0.0625);
        if (frame % 3 == 0)
        {
            layer.clearDepthCue();
        }
        else
        {
            layer.setDepthCue(20.0, 100.0 + frame % 7, 0xFF203040, 0.25);
        }
        projection.setCamera(0.0, 1.5, frame % 50 * 0.25);
        sink += layer.getLayer() + layer.getMinimumSize() + layer.getScaleStep() + layer.getProjection().getZoom();
    }
}
