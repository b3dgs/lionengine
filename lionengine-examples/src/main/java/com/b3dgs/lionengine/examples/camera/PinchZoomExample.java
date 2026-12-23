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
package com.b3dgs.lionengine.examples.camera;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraZoom;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PinchGesture;
import com.b3dgs.lionengine.input.PointerFilter;

/**
 * A pinch of two fingers zooming the camera, as on a touch screen (REQ-IN-011, REQ-CAM-002, ADR-0353).
 *
 * <p>
 * Each update step, after {@link InputState#advance()}, the {@link PinchGesture} reads the touch pointers, and the zoom
 * of the camera is multiplied by the scale of the step ({@link CameraZoom#set(double)}, pivoting on the center of the
 * view), clamped by the zoom range of the camera, {@link #ZOOM_MIN} to {@link #ZOOM_MAX}: fingers moving apart zoom
 * in, fingers coming together zoom out, and the zoom follows the fingers continuously. A finger that touched down on
 * the button at the bottom left ({@link #BUTTON_X}, {@link #BUTTON_Y}, {@link #BUTTON_SIZE}) takes no part: the filter
 * of the gesture keeps it out, so a finger on a button and a free finger do not pinch, as a game keeps its virtual
 * buttons apart. The zoom and its range are the choice of this example, not of the engine (ADR-0351). Headless: the
 * test posts the pointers as a touch adapter does.
 * </p>
 *
 * @since 11.0.0
 */
public final class PinchZoomExample
{
    /** Width of the logical frame, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 240;
    /** Width of the view at zoom 1, in meters. */
    public static final double VIEW_WIDTH = 20.0;
    /** Lowest zoom of this example. */
    public static final double ZOOM_MIN = 0.5;
    /** Highest zoom of this example. */
    public static final double ZOOM_MAX = 3.0;
    /** Left edge of the button, in frame pixels. */
    public static final int BUTTON_X = 8;
    /** Top edge of the button, in frame pixels. */
    public static final int BUTTON_Y = 192;
    /** Side of the button, in frame pixels. */
    public static final int BUTTON_SIZE = 40;

    /**
     * Tells whether a place is on the button.
     *
     * @param x The horizontal position, in frame pixels.
     * @param y The vertical position, in frame pixels.
     * @return {@code true} if on the button, edges included.
     */
    private static boolean isOnButton(double x, double y)
    {
        final boolean horizontal = x >= BUTTON_X && x <= BUTTON_X + BUTTON_SIZE;
        return horizontal && y >= BUTTON_Y && y <= BUTTON_Y + BUTTON_SIZE;
    }

    /** The input of the player: no action bound, the pointers only. */
    private final InputState input = new InputState(new BindingsBuilder().build());
    /** The pointers that may pinch: those not on the button, asked when a pinch may start. */
    private final PointerFilter free = pointer -> !isOnButton(input.getPointerX(pointer), input.getPointerY(pointer));
    /** The pinch. */
    private final PinchGesture pinch = new PinchGesture();
    /** The camera. */
    private final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);

    /**
     * Creates the scene, at zoom 1.
     */
    public PinchZoomExample()
    {
        camera.getZoom().setRange(ZOOM_MIN, ZOOM_MAX);
        camera.capture();
    }

    /**
     * Applies one update step, after {@link InputState#advance()}: captures the camera, reads the pinch and zooms by
     * its scale. Allocates nothing.
     */
    public void update()
    {
        camera.capture();
        pinch.update(input, free);
        final double scale = pinch.getScale();
        if (Double.compare(scale, 1.0) != 0)
        {
            camera.getZoom().set(camera.getZoom().getValue() * scale);
        }
    }

    /**
     * Returns the input state, to attach the devices to.
     *
     * @return The input of the player.
     */
    public InputState getInput()
    {
        return input;
    }

    /**
     * Returns the pinch.
     *
     * @return The gesture.
     */
    public PinchGesture getPinch()
    {
        return pinch;
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera;
    }
}
