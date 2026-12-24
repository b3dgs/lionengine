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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A fade from one theme to another (REQ-RASTER-006, ADR-0439, features/themes.md): a weight {@code t} in
 * {@code [0, 1]}, {@code 0} the first theme, {@code 1} the second, moved by time ({@link #start(double)} then
 * {@link #update(double)}) or by a position of the camera ({@link #follow(double, double, double)}).
 *
 * <p>
 * The weight is quantized to the steps of the first theme ({@link ThemeDefinition#getSteps()}). The colors are
 * interpolated linearly component by component and quantized to the color depth of the first theme: the rows of the
 * gradation and the tints of every step are computed once, when the fade is made, the colors of the sky when their step
 * is drawn. A fade allocates nothing and creates no texture while it fades: its gradation is one line palette whose
 * rows are the bands of the first theme for every step, {@code bands * (steps + 1)} rows after the source colors, both
 * themes cut into the bands of the first, and a step only changes which rows {@link #apply(LineProgram, int)} writes.
 * </p>
 *
 * <p>
 * The layers: when both themes name the same background file, its layers are drawn once, with the values of the first
 * theme; otherwise the background of the first theme is drawn at the opacity {@code 1 - t} and the one of the second
 * at {@code t} (nothing at {@code 0}). A sky only one theme has is drawn at the opacity of that theme. The water is the
 * one of the first theme, then, from the step where {@code t} reaches the half, the one of the second.
 * </p>
 *
 * <p>
 * Both themes have a gradation of the same source colors, or neither has one; they have the same number of lines. The
 * fade draws, applies and tints as a theme does: a game holds a {@link ThemeView}, the fade during the change and the
 * second theme alone after it. A fade has no background of its own to give: it draws those of its themes. The fade owns
 * its line palette, not the themes: they stay open while it is used, and their owner closes them. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeFade implements ThemeView
{
    /** Error: a use after the close. */
    private static final String ERROR_CLOSED = "Fade is closed";
    /** Separator of the parts of a message. */
    private static final String SEPARATOR = ", ";

    /** The first theme. */
    private final Theme first;
    /** The second theme. */
    private final Theme second;
    /** The colors of every step. */
    private final ThemeBlend blend;
    /** The line palette of the gradation of every step, {@code null} for none. */
    private final ThemeLines colors;
    /** The step reached, in {@code [0, steps]}. */
    private int step;
    /** Duration of a fade by time, in seconds. */
    private double duration;
    /** Time elapsed in a fade by time, in seconds. */
    private double elapsed;
    /** The light, opaque. */
    private int light = CommandBuffer.NO_TINT;
    /** {@code true} while a fade by time runs. */
    private boolean running;
    /** Whether the fade is closed. */
    private boolean closed;

    /**
     * Creates a fade at the weight {@code 0}: computes the rows of the gradation and the tints of every step, and
     * creates the line palette of the gradation in the texture store of the first theme.
     *
     * @param first The theme at the weight {@code 0}, open (never {@code null}).
     * @param second The theme at the weight {@code 1}, open, of the same number of lines (never {@code null}).
     * @throws IllegalArgumentException If a theme is {@code null}, the themes have other numbers of lines, or one only
     *             has a gradation, or their gradations have other source colors.
     * @throws IllegalStateException If a theme is closed.
     */
    public ThemeFade(Theme first, Theme second)
    {
        blend = new ThemeBlend(first, second);
        this.first = first;
        this.second = second;
        colors = blend.createLines();
    }

    /**
     * Starts a fade by time from the weight {@code 0}: {@link #update(double)} then moves the weight to {@code 1} in
     * the duration.
     *
     * @param seconds The duration, in seconds, positive and finite.
     * @throws IllegalArgumentException If the duration is not positive and finite.
     * @throws IllegalStateException If the fade is closed.
     */
    public void start(double seconds)
    {
        checkOpen();
        Checks.positive(seconds, "Duration");
        duration = seconds;
        elapsed = 0.0;
        running = true;
        setWeight(0.0);
    }

    /**
     * Advances both themes, and the weight of a fade by time.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite.
     * @throws IllegalStateException If the fade or a theme is closed.
     */
    @Override
    public void update(double seconds)
    {
        checkOpen();
        Checks.notNegative(seconds, "Elapsed time");
        first.update(seconds);
        second.update(seconds);
        if (running)
        {
            elapsed = Math.min(duration, elapsed + seconds);
            running = elapsed < duration;
            setWeight(elapsed / duration);
        }
    }

    /**
     * Sets the weight from a position of the camera between two positions of the world: {@code 0} at {@code from},
     * {@code 1} at {@code to}, clamped; {@code from} greater than {@code to} fades the other way, and a position going
     * back fades back. Stops a fade by time.
     *
     * @param from The position of the weight {@code 0}, finite.
     * @param to The position of the weight {@code 1}, finite, other than {@code from}.
     * @param position The position of the camera, finite.
     * @throws IllegalArgumentException If a value is not finite or both positions are equal.
     * @throws IllegalStateException If the fade is closed.
     */
    public void follow(double from, double to, double position)
    {
        checkOpen();
        final boolean finite = Double.isFinite(from) && Double.isFinite(to) && Double.isFinite(position);
        if (!finite || Double.compare(from, to) == 0)
        {
            throw new IllegalArgumentException("Positions refused: " + from + SEPARATOR + to + SEPARATOR + position);
        }
        running = false;
        setWeight(Math.clamp((position - from) / (to - from), 0.0, 1.0));
    }

    /**
     * Draws the sky of the step, then the layers.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     * @throws IllegalStateException If the fade or a theme is closed.
     */
    @Override
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        checkOpen();
        Theme.checkFrame(commands, scrollX, scrollY, width, height);
        blend.renderSky(commands, step, light, width, height);
        blend.renderBackgrounds(commands, step, scrollX, scrollY, width, height);
        showLight();
    }

    /**
     * Writes the bands of the gradation of the step into the line program of the tiles, anchored to the world from
     * the camera line, as {@link Theme#apply(LineProgram, int)} does, at the rows of the step in the line palette of
     * the fade. Nothing is written without gradation.
     *
     * @param program The line program of the tiles (never {@code null}).
     * @param cameraY The level line shown by the line {@code 0} of the frame, Y down.
     * @throws IllegalArgumentException If the program is {@code null}.
     * @throws IllegalStateException If the fade is closed.
     */
    @Override
    public void apply(LineProgram program, int cameraY)
    {
        checkOpen();
        Checks.notNull(program, "Program");
        blend.apply(program, cameraY, blend.getRow(step));
        showLight();
    }

    /**
     * Returns the tint of a group of drawn objects on the step. Allocates nothing.
     *
     * @param group The group.
     * @return The color transform of the group, {@link ColorTransform#NONE} for a group neither theme lists.
     * @throws IllegalStateException If the fade is closed.
     */
    @Override
    public ColorTransform getTint(String group)
    {
        checkOpen();
        return blend.getTint(group, step);
    }

    @Override
    public void setLight(int argb)
    {
        checkOpen();
        light = Argb.OPAQUE | argb;
    }

    @Override
    public int getLight()
    {
        return light;
    }

    /**
     * Returns the line palette of the fade, for the opt-in of a tile map: resolved by its owner with the line program
     * {@link #apply(LineProgram, int)} wrote.
     *
     * @return The line palette, owned by the fade; {@code null} if the themes have no gradation.
     * @throws IllegalStateException If the fade is closed.
     */
    @Override
    public LinePalette getLinePalette()
    {
        checkOpen();
        return colors == null ? null : colors.getPalette();
    }

    /**
     * Returns the water of the step: the one of the first theme, then, from the half of the fade, the one of the
     * second.
     *
     * @return The water, owned by its theme; {@code null} if that theme has no water.
     * @throws IllegalStateException If the fade is closed.
     */
    @Override
    public Water getWater()
    {
        checkOpen();
        return blend.getWaterTheme(step).getWater();
    }

    /**
     * Returns the time of the theme whose water {@link #getWater()} gives: the time to resolve it with.
     *
     * @return The time, in seconds.
     */
    @Override
    public double getTime()
    {
        return blend.getWaterTheme(step).getTime();
    }

    /**
     * Returns the weight reached, quantized to the steps.
     *
     * @return The weight, {@code getStep() / getSteps()}, in {@code [0, 1]}.
     */
    public double getWeight()
    {
        return blend.getWeight(step);
    }

    /**
     * Returns the step reached.
     *
     * @return The step, in {@code [0, getSteps()]}.
     */
    public int getStep()
    {
        return step;
    }

    /**
     * Returns the number of steps.
     *
     * @return The steps of the first theme.
     */
    public int getSteps()
    {
        return blend.getSteps();
    }

    /**
     * Tells whether a fade by time runs.
     *
     * @return {@code true} from {@link #start(double)} until the weight {@code 1} or a
     *         {@link #follow(double, double, double)}.
     */
    public boolean isRunning()
    {
        return running;
    }

    /**
     * Tells whether the fade is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    @Override
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Releases the line palette of the fade; the themes are left open. Idempotent.
     */
    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            if (colors != null)
            {
                colors.getPalette().close();
            }
        }
    }

    /**
     * Shows the light in the line palette, nothing without gradation.
     */
    private void showLight()
    {
        if (colors != null)
        {
            colors.show(light, blend.getColorDepth(), false);
        }
    }

    /**
     * Sets the step of a weight: the nearest step.
     *
     * @param weight The weight, in {@code [0, 1]}.
     */
    private void setWeight(double weight)
    {
        step = (int) Math.round(weight * blend.getSteps());
    }

    /**
     * Checks that the fade is open.
     *
     * @throws IllegalStateException If the fade is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
