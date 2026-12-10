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
package com.b3dgs.lionengine.examples.platform;

import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PresentationGeometry;

/**
 * Captures the mouse during play where the platform offers it, and moves a ship by its relative motion, which no edge
 * of the window stops (REQ-PLATFORM-004, ADR-0306).
 *
 * <p>
 * A game steered by the motion of the mouse (a shooter, a first-person view) captures the pointer while it plays: the
 * pointer cannot leave the window, the system cursor is not drawn over it, and the motion keeps coming when the
 * pointer would have reached an edge. It looks the {@link PointerCapture} capability up once: the desktop platforms
 * offer it; Android, the libretro platform and the headless platform do not, and the game then follows the absolute
 * position of the pointer as before. The capture is released on the pause and in the menu, so that the key that
 * leaves the play (such as {@code ESCAPE}) always gives the pointer back.
 * </p>
 *
 * <p>
 * Each step takes the motion accumulated since the previous one, in device pixels, and converts it to logical-frame
 * pixels with the scale of the presented frame; the ship stays inside the frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class PointerCaptureExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;

    /** The platform. */
    private final Platform platform;
    /** The capture, {@code null} where the platform has none. */
    private final PointerCapture capture;
    /** Horizontal position of the ship, in logical-frame pixels. */
    private double x = WIDTH / 2.0;
    /** Vertical position of the ship, in logical-frame pixels, Y down. */
    private double y = HEIGHT / 2.0;

    /**
     * Looks the capture up; called on the runtime thread, before the start or while the loop runs.
     *
     * @param platform The platform.
     */
    public PointerCaptureExample(Platform platform)
    {
        this.platform = platform;
        capture = platform.getCapability(PointerCapture.class);
    }

    /**
     * Tells whether the platform captures the mouse.
     *
     * @return {@code true} with the capability, {@code false} without (the game then follows the absolute pointer).
     */
    public boolean canCapture()
    {
        return capture != null;
    }

    /**
     * Captures the mouse when the play starts or resumes, releases it on the pause, in the menu and at the end;
     * nothing without the capability.
     *
     * @param playing {@code true} while playing.
     */
    public void setPlaying(boolean playing)
    {
        if (capture != null)
        {
            capture.setCaptured(playing);
        }
    }

    /**
     * Moves the ship by the motion of the captured mouse since the previous step, once per update step.
     */
    public void step()
    {
        if (capture != null && capture.isCaptured())
        {
            final PresentationGeometry geometry = platform.getPresentationGeometry();
            x = Math.clamp(x + capture.takeMotionX() / geometry.scaleX(), 0.0, WIDTH - 1.0);
            y = Math.clamp(y + capture.takeMotionY() / geometry.scaleY(), 0.0, HEIGHT - 1.0);
        }
    }

    /**
     * Returns the horizontal position of the ship.
     *
     * @return The position in logical-frame pixels.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the ship.
     *
     * @return The position in logical-frame pixels, Y down.
     */
    public double getY()
    {
        return y;
    }
}
