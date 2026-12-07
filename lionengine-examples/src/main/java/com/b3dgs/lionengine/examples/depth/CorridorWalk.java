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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Tween;
import com.b3dgs.lionengine.graphics.FlashCurve;
import com.b3dgs.lionengine.graphics.ScreenFlash;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The walk of the camera of {@link DepthCorridorExample}: forward through the corridor in two tweens, then a fade to
 * black, and the walk starts again from the entrance with a fade from black (REQ-DOC-001, ADR-0254).
 *
 * <p>
 * The camera only has a depth here, eased by a {@link Tween} on each leg: nothing knows the pillars, and no object
 * follows a law of its own. The fade is a {@link ScreenFlash} drawn over the scene.
 * </p>
 */
final class CorridorWalk
{
    /** Easing of each leg: the camera starts and stops gently. */
    private static final Easing EASING = Easing.QUAD_IN_OUT;
    /** Color of the fade, {@code 0xRRGGBB}. */
    private static final int BLACK = 0x000000;

    /** Depths of the stops, in meters, from the entrance to the door. */
    private final double[] stops;
    /** Duration of a leg, in seconds. */
    private final double legSeconds;
    /** Duration of a fade, in seconds. */
    private final double fadeSeconds;
    /** The tween of the leg. */
    private final Tween tween;
    /** The fade. */
    private final ScreenFlash fade;
    /** Index of the stop the camera walks to. */
    private int leg = 1;
    /** {@code true} while the picture fades to black at the end of the walk. */
    private boolean leaving;
    /** Depth of the camera, in meters. */
    private double z;
    /** Depth of the camera at the start of the last step. */
    private double previousZ;

    /**
     * Creates the walk at its first stop, the picture fading from black.
     *
     * @param textures The texture store of the render backend, for the fade.
     * @param stops The depths of the stops, in meters, at least two.
     * @param legSeconds The duration of a leg, in seconds.
     * @param fadeSeconds The duration of a fade, in seconds.
     */
    CorridorWalk(TextureStore textures, double[] stops, double legSeconds, double fadeSeconds)
    {
        super();

        this.stops = stops.clone();
        this.legSeconds = legSeconds;
        this.fadeSeconds = fadeSeconds;
        z = stops[0];
        previousZ = z;
        tween = new Tween(stops[0], stops[1], legSeconds, EASING);
        fade = new ScreenFlash(textures);
        fade.start(BLACK, fadeSeconds, 1.0, 0.0, FlashCurve.LINEAR);
    }

    /**
     * Advances the walk by one step: the camera moves along its leg, then along the next one; after the last one the
     * picture fades to black, and the walk starts again.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        previousZ = z;
        fade.update(stepSeconds);
        if (leaving)
        {
            if (!fade.isActive())
            {
                restart();
            }
        }
        else
        {
            tween.update(stepSeconds);
            z = tween.getValue();
            if (tween.isFinished())
            {
                arrive();
            }
        }
    }

    /**
     * Ends a leg: the next one starts with the time the last step gave beyond the end of this one, or the picture
     * fades to black after the last one.
     */
    private void arrive()
    {
        final double overflow = tween.getOverflow();
        leg++;
        if (leg < stops.length)
        {
            tween.restart(stops[leg - 1], stops[leg], legSeconds, EASING);
            tween.update(overflow);
            z = tween.getValue();
        }
        else
        {
            leaving = true;
            fade.start(BLACK, fadeSeconds, 0.0, 1.0, FlashCurve.LINEAR);
        }
    }

    /**
     * Starts the walk again from its first stop, the picture fading from black. The camera jumps: its previous depth
     * is its new one, so that no frame is drawn in between.
     */
    private void restart()
    {
        leg = 1;
        leaving = false;
        z = stops[0];
        previousZ = z;
        tween.restart(stops[0], stops[1], legSeconds, EASING);
        fade.start(BLACK, fadeSeconds, 1.0, 0.0, FlashCurve.LINEAR);
    }

    /**
     * Returns the depth of the camera for a frame.
     *
     * @param alpha The interpolation factor.
     * @return The depth between the start and the end of the last step, in meters.
     */
    double getZ(double alpha)
    {
        return previousZ + (z - previousZ) * alpha;
    }

    /**
     * Returns the opacity of the fade.
     *
     * @return The opacity, {@code 0} when the scene is plainly seen and {@code 1} when the picture is black.
     */
    double getFade()
    {
        return fade.getOpacity();
    }

    /**
     * Draws the fade over the frame.
     *
     * @param commands The command buffer of the frame.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     * @param layer The render layer of the fade.
     */
    void render(CommandBuffer commands, int width, int height, int layer)
    {
        fade.render(commands, width, height, layer);
    }

    /**
     * Releases the texture of the fade.
     */
    void close()
    {
        fade.close();
    }
}
