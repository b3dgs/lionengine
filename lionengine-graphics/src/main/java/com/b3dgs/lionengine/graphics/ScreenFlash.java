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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * A color laid over the whole frame with a changing opacity: a flash on a hit, a fade to black or from white between
 * two scenes (REQ-SPRITE-013, ADR-0142, ADR-0461).
 *
 * <p>
 * {@link #flash(int, double, double)} shows a color that fades away, {@link #fade(int, double, double, double)} goes
 * from an opacity to another: a fade out to a color is "{@code 0} to {@code 1}", a fade in is "{@code 1} to {@code 0}".
 * Both change at a constant speed; {@link #start(int, double, double, double, Easing)} takes the curve of the change.
 * At the end of the duration the opacity stays at the end value until the next call, so a scene stays covered while it
 * changes; {@link #isActive()} tells whether the duration is still running, and {@link #clear()} removes the effect.
 * The time is advanced by {@link #update(double)}: give it the unscaled frame time, so that the effect is neither
 * slowed by the time scale nor stopped by a pause (ADR-0017). It never changes the state of the simulation.
 * </p>
 *
 * <p>
 * The flash owns the {@link Shapes} it draws with, whose texture is created in the store given and released by
 * {@link #close()}. It is drawn as one rectangle of the size of the frame, on the layer given to
 * {@link #render(CommandBuffer, int, int, int)}, tinted with its color by a backend that supports the tint effect;
 * another backend draws it white. Rendering adds one entry at most and allocates nothing. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class ScreenFlash implements AutoCloseable
{
    /** Opaque bit mask of a tint. */
    private static final int OPAQUE = 0xFF000000;
    /** Message of a use after the close. */
    private static final String ERROR_CLOSED = "Screen flash is closed";

    /**
     * Checks that an opacity is finite and in {@code [0, 1]}.
     *
     * @param opacity The opacity.
     * @param name The name of the argument.
     * @throws IllegalArgumentException If it is not.
     */
    private static void checkOpacity(double opacity, String name)
    {
        if (!(opacity >= 0.0 && opacity <= 1.0))
        {
            throw new IllegalArgumentException(name + " not in [0, 1]: " + opacity);
        }
    }

    /** The shapes drawing the rectangle, owned. */
    private final Shapes shapes;
    /** Tint, opaque. */
    private int tint = Shapes.WHITE;
    /** Duration, in seconds. */
    private double duration;
    /** Elapsed time, in seconds. */
    private double elapsed;
    /** Start opacity. */
    private double from;
    /** End opacity. */
    private double to;
    /** Current opacity. */
    private double opacity;
    /** Curve. */
    private Easing curve = Easing.LINEAR;
    /** {@code true} while the duration runs. */
    private boolean active;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates a flash, with no effect, and its texture.
     *
     * @param textures The texture store of the render backend (never {@code null}).
     * @throws IllegalArgumentException If the store is {@code null}.
     */
    public ScreenFlash(TextureStore textures)
    {
        super();

        shapes = new Shapes(textures);
    }

    /**
     * Starts a flash, replacing the effect running: the color at an opacity, which goes down to {@code 0} at a constant
     * speed.
     *
     * @param rgb The color, {@code 0xRRGGBB} (the alpha byte is ignored).
     * @param seconds The duration, in seconds, finite and positive.
     * @param peak The opacity at the start, in {@code [0, 1]}.
     * @throws IllegalArgumentException If the duration is not finite and positive or the opacity is not in
     *             {@code [0, 1]}; nothing is changed.
     * @throws IllegalStateException If the flash is closed.
     */
    public void flash(int rgb, double seconds, double peak)
    {
        start(rgb, seconds, peak, 0.0, Easing.LINEAR);
    }

    /**
     * Starts a fade, replacing the effect running: the opacity goes from a value to another at a constant speed.
     *
     * @param rgb The color, {@code 0xRRGGBB} (the alpha byte is ignored).
     * @param seconds The duration, in seconds, finite and positive.
     * @param fromOpacity The opacity at the start, in {@code [0, 1]}.
     * @param toOpacity The opacity at the end, in {@code [0, 1]}, kept after the end.
     * @throws IllegalArgumentException If the duration is not finite and positive or an opacity is not in
     *             {@code [0, 1]}; nothing is changed.
     * @throws IllegalStateException If the flash is closed.
     */
    public void fade(int rgb, double seconds, double fromOpacity, double toOpacity)
    {
        start(rgb, seconds, fromOpacity, toOpacity, Easing.LINEAR);
    }

    /**
     * Starts an effect, replacing the one running.
     *
     * @param rgb The color, {@code 0xRRGGBB} (the alpha byte is ignored).
     * @param seconds The duration, in seconds, finite and positive.
     * @param fromOpacity The opacity at the start, in {@code [0, 1]}.
     * @param toOpacity The opacity at the end, in {@code [0, 1]}, kept after the end.
     * @param easing The curve of the change (never {@code null}, {@linkplain Easing#isMonotone() monotone}).
     * @throws IllegalArgumentException If the duration is not finite and positive, an opacity is not in
     *             {@code [0, 1]}, or the curve is {@code null} or is {@link Easing#BACK_OUT} or
     *             {@link Easing#BOUNCE_OUT} (not monotone); nothing is changed.
     * @throws IllegalStateException If the flash is closed.
     */
    public void start(int rgb, double seconds, double fromOpacity, double toOpacity, Easing easing)
    {
        checkOpen();
        if (!Double.isFinite(seconds) || seconds <= 0.0)
        {
            throw new IllegalArgumentException("Duration not positive and finite: " + seconds);
        }
        checkOpacity(fromOpacity, "Start opacity");
        checkOpacity(toOpacity, "End opacity");
        if (easing == null || !easing.isMonotone())
        {
            throw new IllegalArgumentException("Curve null or not monotone: " + easing);
        }
        tint = OPAQUE | rgb;
        duration = seconds;
        elapsed = 0.0;
        from = fromOpacity;
        to = toOpacity;
        curve = easing;
        opacity = fromOpacity;
        active = true;
    }

    /**
     * Removes the effect: no opacity, not active.
     *
     * @throws IllegalStateException If the flash is closed.
     */
    public void clear()
    {
        checkOpen();
        opacity = 0.0;
        active = false;
    }

    /**
     * Advances the effect.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}; the unscaled frame time.
     * @throws IllegalArgumentException If the time is negative or not finite.
     * @throws IllegalStateException If the flash is closed.
     */
    public void update(double seconds)
    {
        checkOpen();
        if (!Double.isFinite(seconds) || seconds < 0.0)
        {
            throw new IllegalArgumentException("Elapsed time not positive and finite: " + seconds);
        }
        if (active)
        {
            elapsed += seconds;
            if (elapsed >= duration)
            {
                opacity = to;
                active = false;
            }
            else
            {
                opacity = from + (to - from) * curve.apply(elapsed / duration);
            }
        }
    }

    /**
     * Tells whether the duration of the effect is still running.
     *
     * @return {@code true} from a start until its duration elapsed.
     */
    public boolean isActive()
    {
        return active;
    }

    /**
     * Returns the current opacity.
     *
     * @return The opacity, in {@code [0, 1]}: the end value once the duration elapsed, {@code 0} without effect.
     */
    public double getOpacity()
    {
        return opacity;
    }

    /**
     * Draws the color over the frame; nothing is drawn at an opacity of {@code 0}.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param width The width of the logical frame, in pixels, positive.
     * @param height The height of the logical frame, in pixels, positive.
     * @param layer The render layer, above what the effect covers.
     * @throws IllegalArgumentException If the commands are {@code null} or a size is not positive.
     * @throws IllegalStateException If the flash is closed.
     */
    public void render(CommandBuffer commands, int width, int height, int layer)
    {
        checkOpen();
        if (commands == null)
        {
            throw new IllegalArgumentException("Commands are null");
        }
        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Frame size not positive: " + width + " by " + height);
        }
        if (opacity > 0.0)
        {
            shapes.color(tint).layer(layer).fillRectangle(commands, 0.0F, 0.0F, (float) width, (float) height);
            commands.alpha((float) opacity);
        }
    }

    /**
     * Releases the shapes and their texture. Idempotent; the flash cannot be used afterwards.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            active = false;
            shapes.close();
        }
    }

    /**
     * Checks that the flash is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
