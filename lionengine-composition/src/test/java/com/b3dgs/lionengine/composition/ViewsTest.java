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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link Views} on a {@link RecordingBackend}: several views in order, each clipped to and offset by its
 * viewport with its own camera, the same world in each, the split layouts with odd sizes, the viewport reset after
 * the last view, the refusals, and no allocation per frame beyond the camera's view transforms (REQ-MP-001,
 * REQ-CAM-009, REQ-RT-006, ADR-0031 section 3, ADR-0091 decision 2, ADR-0146 decision 5, ADR-0149).
 */
final class ViewsTest
{
    /** Odd logical frame width. */
    private static final int FRAME_WIDTH = 321;
    /** Odd logical frame height. */
    private static final int FRAME_HEIGHT = 181;
    /** View width of the cameras, in meters. */
    private static final double VIEW_WIDTH = 10.0;
    /** Horizontal position of the second camera, in meters. */
    private static final double FAR_X = 100.0;
    /** Capacity of the command buffer. */
    private static final int CAPACITY = 16;
    /** Frames of a round of the allocation test. */
    private static final int FRAMES = 1_000;
    /** Tolerance of the allocation test, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Comparison precision. */
    private static final float EPSILON = 1E-3F;
    /** Whole logical frame. */
    private static final Viewport FRAME = new Viewport(0, 0, FRAME_WIDTH, FRAME_HEIGHT);

    /** Backend recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Texture of the markers. */
    private final int texture = backend.create(1, 1, new int[] {-1});
    /** Commands of the frame. */
    private final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
    /** Cameras, one per view. */
    private final List<Camera> cameras = new ArrayList<>();
    /** Ranks of the frames given to the renderer, in call order. */
    private final List<Integer> ranks = new ArrayList<>();

    /**
     * Creates cameras.
     *
     * @param count The number of cameras.
     * @return The cameras.
     */
    private List<Camera> cameras(int count)
    {
        for (int i = 0; i < count; i++)
        {
            cameras.add(new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH));
        }
        return cameras;
    }

    /**
     * Renderer of the same world in each view: a marker at the world origin and one at {@link #FAR_X}.
     *
     * @param buffer The commands.
     * @param frame The frame.
     */
    private void world(CommandBuffer buffer, ViewFrame frame)
    {
        ranks.add(Integer.valueOf(frame.getIndex()));
        final ViewTransform transform = frame.getTransform();
        buffer.add(texture, 0, 0, 1, 1).position((float) transform.toScreenX(0.0), (float) transform.toScreenY(0.0));
        buffer.add(texture, 0, 0, 1, 1).position((float) transform.toScreenX(FAR_X), (float) transform.toScreenY(0.0));
    }

    /**
     * Renders the views, adds a command over the whole frame and presents the frame.
     *
     * @param views The views.
     * @return The commands of the frame.
     */
    private List<RecordedCommand> render(Views views)
    {
        commands.clear();
        views.render(commands, 1.0, this::world);
        commands.add(texture, 0, 0, 1, 1);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Two views side by side over an odd frame: each view clipped to its viewport, the odd pixel to the right one,
     * each camera centered in its own view, the same world rendered in both, then the whole frame again.
     */
    @Test
    void testSideBySide()
    {
        final Views views = Views.split(SplitLayout.SIDE_BY_SIDE, FRAME_WIDTH, FRAME_HEIGHT, cameras(2));
        cameras.get(1).setPosition(FAR_X, 0.0);

        final List<RecordedCommand> frame = render(views);

        final Viewport left = new Viewport(0, 0, 160, FRAME_HEIGHT);
        final Viewport right = new Viewport(160, 0, 161, FRAME_HEIGHT);
        assertEquals(List.of(left, left, right, right, FRAME),
                     frame.stream().map(RecordedCommand::getViewport).toList());
        assertEquals(List.of(Integer.valueOf(0), Integer.valueOf(1)), ranks);
        // Left view, 16 pixels per meter: the origin at its center, the far marker outside, clipped.
        assertEquals(80.0F, frame.get(0).getX(), EPSILON);
        assertEquals(90.5F, frame.get(0).getY(), EPSILON);
        assertEquals(1_680.0F, frame.get(1).getX(), EPSILON);
        // Right view, 16.1 pixels per meter: the far marker at its center, positions relative to the viewport.
        assertEquals(80.5F - 1_610.0F, frame.get(2).getX(), EPSILON);
        assertEquals(80.5F, frame.get(3).getX(), EPSILON);
        assertEquals(90.5F, frame.get(3).getY(), EPSILON);
        assertEquals(160, cameras.get(0).getFrameWidth());
        assertEquals(161, cameras.get(1).getFrameWidth());
    }

    /**
     * Four quarters over an odd frame: four viewports in order, each camera sized to its quarter.
     */
    @Test
    void testQuarters()
    {
        final Views views = Views.split(SplitLayout.QUARTERS, FRAME_WIDTH, FRAME_HEIGHT, cameras(4));

        final List<RecordedCommand> frame = render(views);

        final List<Viewport> expected = List.of(new Viewport(0, 0, 160, 90),
                                                new Viewport(160, 0, 161, 90),
                                                new Viewport(0, 90, 160, 91),
                                                new Viewport(160, 90, 161, 91));
        assertEquals(4, views.getCount());
        for (int i = 0; i < expected.size(); i++)
        {
            assertEquals(expected.get(i), views.get(i).getViewport());
            assertSame(cameras.get(i), views.get(i).getCamera());
            assertEquals(expected.get(i).width(), cameras.get(i).getFrameWidth());
            assertEquals(expected.get(i).height(), cameras.get(i).getFrameHeight());
            assertEquals(expected.get(i), frame.get(2 * i).getViewport());
            assertEquals(expected.get(i), frame.get(2 * i + 1).getViewport());
        }
        assertEquals(FRAME, frame.get(frame.size() - 1).getViewport());
        assertEquals(List.of(Integer.valueOf(0), Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3)), ranks);
    }

    /**
     * Views given as a list render in the given order, whatever their place on the frame: a picture in picture.
     */
    @Test
    void testGivenOrder()
    {
        final List<Camera> two = cameras(2);
        final Viewport inset = new Viewport(10, 10, 64, 36);
        final View small = new View(two.get(0), inset);
        final View full = new View(two.get(1), FRAME);
        final Views views = new Views(List.of(full, small));

        final List<RecordedCommand> frame = render(views);

        assertEquals(List.of(FRAME, FRAME, inset, inset, FRAME),
                     frame.stream().map(RecordedCommand::getViewport).toList());
        assertSame(full, views.get(0));
        assertSame(small, views.get(1));
    }

    /**
     * Split refusals: null arguments, a wrong number of cameras, a null or shared camera, a frame too small; no
     * camera changes.
     */
    @Test
    void testSplitRefused()
    {
        final List<Camera> two = cameras(2);
        final Camera camera = two.get(0);
        final List<Camera> shared = List.of(camera, camera);
        final List<Camera> missing = Arrays.asList(camera, null);

        assertThrows(IllegalArgumentException.class, () -> Views.split(null, FRAME_WIDTH, FRAME_HEIGHT, two));
        assertThrows(IllegalArgumentException.class,
                     () -> Views.split(SplitLayout.STACKED, FRAME_WIDTH, FRAME_HEIGHT, null));
        assertThrows(IllegalArgumentException.class,
                     () -> Views.split(SplitLayout.QUARTERS, FRAME_WIDTH, FRAME_HEIGHT, two));
        assertThrows(IllegalArgumentException.class,
                     () -> Views.split(SplitLayout.STACKED, FRAME_WIDTH, FRAME_HEIGHT, shared));
        assertThrows(IllegalArgumentException.class,
                     () -> Views.split(SplitLayout.STACKED, FRAME_WIDTH, FRAME_HEIGHT, missing));
        assertThrows(IllegalArgumentException.class, () -> Views.split(SplitLayout.STACKED, FRAME_WIDTH, 1, two));
        assertEquals(FRAME_WIDTH, camera.getFrameWidth());
        assertEquals(FRAME_HEIGHT, camera.getFrameHeight());
    }

    /**
     * Group refusals: null, empty, a null view, two views sharing a camera, an index outside the group, null render
     * arguments.
     */
    @Test
    void testRefused()
    {
        final List<Camera> two = cameras(2);
        final View first = new View(two.get(0), FRAME);
        final List<View> shared = List.of(first, new View(two.get(0), FRAME));
        final List<View> missing = Arrays.asList(first, null);
        final List<View> empty = Collections.emptyList();
        final Views views = new Views(List.of(first));

        assertThrows(IllegalArgumentException.class, () -> new Views(null));
        assertThrows(IllegalArgumentException.class, () -> new Views(empty));
        assertThrows(IllegalArgumentException.class, () -> new Views(missing));
        assertThrows(IllegalArgumentException.class, () -> new Views(shared));
        assertThrows(IllegalArgumentException.class, () -> views.get(-1));
        assertThrows(IllegalArgumentException.class, () -> views.get(1));
        assertThrows(IllegalArgumentException.class, () -> views.render(null, 1.0, this::world));
        assertThrows(IllegalArgumentException.class, () -> views.render(commands, 1.0, null));
        assertThrows(IllegalArgumentException.class, () -> views.render(commands, 2.0, this::world));
        assertEquals(1, views.getCount());
        assertTrue(ranks.isEmpty());
    }

    /**
     * Rendering the views allocates nothing beyond the one view transform per view and per frame that the cameras
     * create (ADR-0091 decision 2): a round of frames allocates no more than the same number of transforms read from
     * the cameras alone, within the tolerance (REQ-RT-006).
     */
    @Test
    void testNoAllocation()
    {
        final Views views = Views.split(SplitLayout.QUARTERS, FRAME_WIDTH, FRAME_HEIGHT, cameras(4));
        final double[] sink = new double[1];
        final ViewTransform[] kept = new ViewTransform[1];
        final ViewRenderer renderer = (buffer, frame) ->
        {
            final ViewTransform transform = frame.getTransform();
            buffer.add(texture, 0, 0, 1, 1)
                  .position((float) transform.toScreenX(0.0), (float) transform.toScreenY(0.0))
                  .layer(frame.getIndex());
            sink[0] += frame.getPixelX() + frame.getPixelY() + frame.getWidth() + frame.getHeight();
        };
        final long baseline = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                for (int view = 0; view < views.getCount(); view++)
                {
                    kept[0] = cameras.get(view).getViewTransform(1.0);
                    sink[0] += kept[0].scale();
                }
            }
        }, ALLOCATION_TOLERANCE);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                commands.clear();
                views.render(commands, 1.0, renderer);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < baseline + ALLOCATION_TOLERANCE,
                   () -> "Allocated bytes: " + allocated + ", transforms alone: " + baseline);
        assertEquals(4, commands.size());
        assertTrue(sink[0] > 0.0);
    }
}
