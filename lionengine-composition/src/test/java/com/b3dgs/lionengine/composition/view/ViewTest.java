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
package com.b3dgs.lionengine.composition.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link View} on a {@link RecordingBackend}: the camera frame size following the viewport, the clip and offset
 * of the view, the values of the frame, the viewport reset after the view, the refusals (REQ-CAM-009, ADR-0031
 * section 3, ADR-0149).
 */
final class ViewTest
{
    /** Logical frame width. */
    private static final int FRAME_WIDTH = 320;
    /** Logical frame height. */
    private static final int FRAME_HEIGHT = 180;
    /** View width of the camera, in meters. */
    private static final double VIEW_WIDTH = 10.0;
    /** Viewport of the right half of the frame: 16 pixels per meter. */
    private static final Viewport RIGHT = new Viewport(160, 0, 160, FRAME_HEIGHT);
    /** Smaller viewport: 8 pixels per meter. */
    private static final Viewport SMALL = new Viewport(16, 90, 80, 60);
    /** Horizontal camera position, in meters. */
    private static final double CAMERA_X = 5.0;
    /** Vertical camera position, in meters. */
    private static final double CAMERA_Y = 4.0;
    /** Translation of the step, in meters. */
    private static final double MOVE = 2.0;
    /** Presentation factor of the interpolated frame. */
    private static final double HALF = 0.5;
    /** Alpha outside [0, 1]. */
    private static final double WRONG_ALPHA = 1.5;
    /** Capacity of the command buffer. */
    private static final int CAPACITY = 8;
    /** Comparison precision. */
    private static final double EPSILON = 1E-9;

    /** Backend recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Texture of the marker. */
    private final int texture = backend.create(1, 1, new int[] {-1});
    /** Commands of the frame. */
    private final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
    /** Camera of the view. */
    private final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
    /** Values of the last frame given to the renderer. */
    private ViewFrame last;
    /** Rank of the last frame. */
    private int lastIndex = -1;

    /**
     * Renderer adding a marker at the camera position and keeping the values of the frame.
     *
     * @param buffer The commands.
     * @param frame The frame.
     */
    private void marker(CommandBuffer buffer, ViewFrame frame)
    {
        last = frame;
        lastIndex = frame.getIndex();
        buffer.add(texture, 0, 0, 1, 1)
              .position((float) frame.getCameraView().toScreenX(CAMERA_X),
                        (float) frame.getCameraView().toScreenY(CAMERA_Y));
    }

    /**
     * Adds a command after the view, presents the frame and returns it.
     *
     * @return The commands of the frame.
     */
    private List<RecordedCommand> present()
    {
        commands.add(texture, 0, 0, 1, 1);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * A camera that is turned shows its view turned: the renderer places its entries as before, and each is drawn where
     * the camera view sees the point, in the viewport; the entry after the view is not turned (ADR-0557, REQ-CAM-012).
     */
    @Test
    void testTurned()
    {
        final View view = new View(camera, RIGHT);
        camera.setPosition(CAMERA_X - MOVE, CAMERA_Y + 1.0);
        camera.getRotation().set(30.0);

        view.render(commands, 1.0, this::marker);
        commands.add(texture, 0, 0, 1, 1);

        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(30.0, command.getViewportRotation());
        assertEquals(-30.0, command.getPlacedRotation(), EPSILON);
        final CameraView shown = last.getCameraView();
        assertEquals(RIGHT.x() + shown.toScreenX(CAMERA_X, CAMERA_Y), command.getPlacedX(), 1.0E-4);
        assertEquals(RIGHT.y() + shown.toScreenY(CAMERA_X, CAMERA_Y), command.getPlacedY(), 1.0E-4);
        commands.readEntry(1, command);
        assertEquals(0.0, command.getViewportRotation());
    }

    /**
     * The camera's frame size is the viewport's size, at creation and at each change of viewport.
     */
    @Test
    void testCameraFrameSize()
    {
        final View view = new View(camera, RIGHT);

        assertSame(camera, view.getCamera());
        assertEquals(RIGHT, view.getViewport());
        assertEquals(RIGHT.width(), camera.getFrameWidth());
        assertEquals(RIGHT.height(), camera.getFrameHeight());
        assertEquals(VIEW_WIDTH, camera.getViewWidth(), EPSILON);

        view.setViewport(SMALL);

        assertEquals(SMALL, view.getViewport());
        assertEquals(SMALL.width(), camera.getFrameWidth());
        assertEquals(SMALL.height(), camera.getFrameHeight());
    }

    /**
     * The view clips to its viewport and offsets its commands: positions relative to the viewport, the camera center
     * in the middle of it; the viewport is reset after the view.
     */
    @Test
    void testClipAndOffset()
    {
        final View view = new View(camera, RIGHT);
        camera.setPosition(CAMERA_X, CAMERA_Y);
        commands.clear();

        view.render(commands, 1.0, this::marker);
        final List<RecordedCommand> frame = present();

        assertEquals(2, frame.size());
        assertEquals(RIGHT, frame.get(0).getViewport());
        assertEquals(80.0F, frame.get(0).getX());
        assertEquals(90.0F, frame.get(0).getY());
        assertEquals(new Viewport(0, 0, FRAME_WIDTH, FRAME_HEIGHT), frame.get(1).getViewport());
    }

    /**
     * The frame holds the rank, the alpha, the viewport, the camera interpolated and its pixel rectangle; the camera
     * view is the same instance at each frame.
     */
    @Test
    void testFrameValues()
    {
        final View view = new View(camera, RIGHT);
        camera.setPosition(CAMERA_X, CAMERA_Y);
        camera.capture();
        camera.translate(MOVE, 0.0);
        commands.clear();

        view.render(commands, HALF, this::marker);

        assertEquals(0, lastIndex);
        assertEquals(HALF, last.getAlpha(), EPSILON);
        assertEquals(RIGHT, last.getViewport());
        assertEquals(RIGHT.width(), last.getWidth());
        assertEquals(RIGHT.height(), last.getHeight());
        final CameraView expected = new CameraView();
        expected.sample(camera, HALF);
        final CameraView shown = last.getCameraView();
        assertEquals(expected.getScale(), shown.getScale());
        assertEquals(expected.getOffsetX(), shown.getOffsetX());
        assertEquals(expected.getOffsetY(), shown.getOffsetY());
        assertEquals(expected.getPixelX(), last.getPixelX());
        assertEquals(expected.getPixelY(), last.getPixelY());
        assertEquals(16.0, shown.getScale(), EPSILON);
        assertEquals(80.0 - MOVE * HALF * 16.0, shown.toScreenX(CAMERA_X), EPSILON);

        view.render(commands, 1.0, this::marker);

        assertSame(shown, last.getCameraView());
        assertEquals(80.0 - MOVE * 16.0, shown.toScreenX(CAMERA_X), EPSILON);
    }

    /**
     * After a change of viewport, the next frame uses the new size: the camera center in the middle of the new
     * viewport, at its scale.
     */
    @Test
    void testViewportChange()
    {
        final View view = new View(camera, RIGHT);
        camera.setPosition(CAMERA_X, CAMERA_Y);
        view.setViewport(SMALL);
        commands.clear();

        view.render(commands, 1.0, this::marker);
        final List<RecordedCommand> frame = present();

        assertEquals(SMALL, frame.get(0).getViewport());
        assertEquals(40.0F, frame.get(0).getX());
        assertEquals(30.0F, frame.get(0).getY());
        assertEquals(8.0, last.getCameraView().getScale(), EPSILON);
        assertEquals(0, last.getPixelX());
        assertEquals(2, last.getPixelY());
    }

    /**
     * A null camera or viewport is refused and leaves the camera unchanged.
     */
    @Test
    void testRefusedViewport()
    {
        assertThrows(IllegalArgumentException.class, () -> new View(null, RIGHT));
        assertThrows(IllegalArgumentException.class, () -> new View(camera, null));
        assertEquals(FRAME_WIDTH, camera.getFrameWidth());

        final View view = new View(camera, RIGHT);
        assertThrows(IllegalArgumentException.class, () -> view.setViewport(null));
        assertEquals(RIGHT, view.getViewport());
        assertEquals(RIGHT.width(), camera.getFrameWidth());
    }

    /**
     * A null buffer or renderer and an alpha outside [0, 1] are refused; nothing is added and the viewport is not
     * changed.
     */
    @Test
    void testRefusedRender()
    {
        final View view = new View(camera, RIGHT);
        commands.clear();

        assertThrows(IllegalArgumentException.class, () -> view.render(null, 1.0, this::marker));
        assertThrows(IllegalArgumentException.class, () -> view.render(commands, 1.0, null));
        assertThrows(IllegalArgumentException.class, () -> view.render(commands, WRONG_ALPHA, this::marker));
        assertThrows(IllegalArgumentException.class, () -> view.render(commands, -HALF, this::marker));
        final List<RecordedCommand> frame = present();

        assertEquals(1, frame.size());
        assertEquals(new Viewport(0, 0, FRAME_WIDTH, FRAME_HEIGHT), frame.get(0).getViewport());
        assertEquals(-1, lastIndex);
    }
}
