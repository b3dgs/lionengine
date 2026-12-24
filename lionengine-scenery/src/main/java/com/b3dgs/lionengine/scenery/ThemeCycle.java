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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A ring of themes that follow each other with the time, such as the hours of a day (REQ-RASTER-009, ADR-0503,
 * features/themes.md): each theme is shown alone for a time, then fades to the next one, and the last one fades to the
 * first.
 *
 * <p>
 * The cycle is at a time in {@code [0, period)}, the period being the sum of the times of its phases, from the start
 * of the first one. {@link #update(double)} advances it at a speed ({@link #setSpeed(double)}), and
 * {@link #setCycleTime(double)} sets it to any time, wrapped into the period. At each time it gives what the theme
 * alone, or the {@link ThemeFade} to the next one, gives: the sky, the gradation, the tints, the backgrounds and the
 * water, by the same rules, each fade having the steps, the bands and the color depth of the theme it leaves.
 * {@link #getIndex()}, {@link #getNextIndex()}, {@link #getWeight()} and {@link #getPresence(int)} tell where it is,
 * for what the game moves or lights with the hour.
 * </p>
 *
 * <p>
 * The colors of the sky and of the gradation are computed when the cycle reaches a step, in arrays kept for its life:
 * making a cycle costs little, however many steps its fades have. Its line palette stays the same, a tile map takes it
 * once. The band {@code i} of the gradation is always the row {@code 1 + i}, whose colors change with the step:
 * {@link LinePalette#getColor(int, int)} gives those shown, the rows of its raster palette hold the source colors only.
 * </p>
 *
 * <p>
 * When every theme names the same background file, the background of the first theme is the only one drawn, and
 * {@link #getBackground()} gives it, to tint its layers with the hour; otherwise two neighbours draw theirs as a fade
 * does.
 * </p>
 *
 * <p>
 * The cycle owns its line palette, not the themes: they stay open while it is used, and their owner closes them after
 * it. A theme may be in several phases, a twilight before and after the night. Updating, setting the time, drawing,
 * applying and tinting allocate nothing. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeCycle implements ThemeView
{
    /** Error: a use after the close. */
    private static final String ERROR_CLOSED = "Cycle is closed";
    /** Name of the time in the cycle, for an error. */
    private static final String NAME_TIME = "Cycle time";

    /**
     * Returns the themes of phases, each once.
     *
     * @param phases The phases.
     * @return The themes, in the order of their first phase.
     */
    private static Theme[] getThemes(List<Phase> phases)
    {
        final List<Theme> themes = new ArrayList<>(phases.size());
        for (int i = 0; i < phases.size(); i++)
        {
            final Theme theme = phases.get(i).theme();
            boolean known = false;
            for (int j = 0; !known && j < themes.size(); j++)
            {
                known = themes.get(j) == theme;
            }
            if (!known)
            {
                themes.add(theme);
            }
        }
        return themes.toArray(new Theme[0]);
    }

    /**
     * Tells whether themes all name the same background file.
     *
     * @param themes The themes.
     * @return {@code true} if they do, {@code false} if one names none or another one.
     */
    private static boolean hasOneBackground(Theme[] themes)
    {
        boolean same = themes[0].getDefinition().getBackgroundKey() != null;
        for (int i = 1; same && i < themes.length; i++)
        {
            same = themes[0].getDefinition().getBackgroundKey().equals(themes[i].getDefinition().getBackgroundKey());
        }
        return same;
    }

    /** The themes, each once. */
    private final Theme[] themes;
    /** The fade of each phase to the next one. */
    private final ThemeBlend[] blends;
    /** The time each phase starts at, in seconds. */
    private final double[] starts;
    /** The time the fade of each phase starts at, in seconds. */
    private final double[] fadeStarts;
    /** The duration of the fade of each phase, in seconds. */
    private final double[] fades;
    /** The sum of the times of the phases, in seconds. */
    private final double period;
    /** {@code true} if every theme names the same background file. */
    private final boolean oneBackground;
    /** The line palette of the gradation of the step shown, {@code null} for none. */
    private final ThemeLines colors;
    /** The time in the cycle, in seconds, in {@code [0, period)}. */
    private double cycleTime;
    /** Seconds of the cycle per second of an update. */
    private double speed = 1.0;
    /** The phase reached. */
    private int index;
    /** The step reached in the fade of the phase, {@code 0} while its theme is alone. */
    private int step;
    /** The phase whose colors are in the rows of the line palette, {@code -1} for none. */
    private int shownIndex = -1;
    /** The step whose colors are in the rows of the line palette. */
    private int shownStep;
    /** The light, opaque. */
    private int light = CommandBuffer.NO_TINT;
    /** Whether the cycle is closed. */
    private boolean closed;

    /**
     * Creates a cycle at the start of its first phase, at the speed {@code 1}: computes the tints of every step of
     * every fade and creates the line palette of the gradations in the texture store of the first theme.
     *
     * @param phases The phases, in their order, at least one, the last one fading to the first (never {@code null}).
     *            Copied.
     * @throws IllegalArgumentException If the list or a phase is {@code null}, there is no phase, the sum of the times
     *             is not finite, or two neighbours cannot fade: other numbers of lines, a gradation in one only, or
     *             gradations of other source colors.
     * @throws IllegalStateException If a theme is closed.
     */
    public ThemeCycle(List<Phase> phases)
    {
        Checks.notNull(phases, "Phases");
        final int count = phases.size();
        Checks.positive(count, "Phase count");
        for (int i = 0; i < count; i++)
        {
            Checks.notNull(phases.get(i), "Phase");
        }
        blends = new ThemeBlend[count];
        starts = new double[count];
        fadeStarts = new double[count];
        fades = new double[count];
        double time = 0.0;
        for (int i = 0; i < count; i++)
        {
            final Phase phase = phases.get(i);
            blends[i] = new ThemeBlend(phase.theme(), phases.get((i + 1) % count).theme());
            starts[i] = time;
            fadeStarts[i] = time + phase.hold();
            fades[i] = phase.fade();
            time = fadeStarts[i] + phase.fade();
        }
        period = Checks.finite(time, "Period");
        themes = getThemes(phases);
        oneBackground = hasOneBackground(themes);
        colors = ThemeBlend.createCycleLines(blends);
    }

    /**
     * Advances every theme by the time, the drift of its background and the time of its water, and the cycle by the
     * time multiplied by the speed.
     *
     * @param seconds The elapsed time, in seconds, finite and at least {@code 0}.
     * @throws IllegalArgumentException If the time is negative or not finite, alone or multiplied by the speed; nothing
     *             is advanced.
     * @throws IllegalStateException If the cycle or a theme is closed.
     */
    @Override
    public void update(double seconds)
    {
        checkOpen();
        Checks.notNegative(seconds, "Elapsed time");
        final double next = Checks.finite(cycleTime + seconds * speed, NAME_TIME);
        for (int i = 0; i < themes.length; i++)
        {
            themes[i].update(seconds);
        }
        moveTo(next);
    }

    /**
     * Sets the time in the cycle, to start at an hour or to follow another clock. The drift of the backgrounds and the
     * time of the waters are left as they are.
     *
     * @param seconds The time, in seconds, finite: a time beyond the period or negative is wrapped into it.
     * @throws IllegalArgumentException If the time is not finite.
     * @throws IllegalStateException If the cycle is closed.
     */
    public void setCycleTime(double seconds)
    {
        checkOpen();
        moveTo(Checks.finite(seconds, NAME_TIME));
    }

    /**
     * Returns the time in the cycle, not rounded to a step.
     *
     * @return The time, in seconds, in {@code [0, getPeriod())}.
     */
    public double getCycleTime()
    {
        return cycleTime;
    }

    /**
     * Returns the period.
     *
     * @return The sum of the times of the phases, in seconds.
     */
    public double getPeriod()
    {
        return period;
    }

    /**
     * Sets the speed of the cycle: how many seconds of the cycle pass in a second of
     * {@link #update(double)}. The backgrounds and the waters keep the pace of the update.
     *
     * @param factor The speed, finite and at least {@code 0}: {@code 0} stops the hour.
     * @throws IllegalArgumentException If the speed is negative or not finite.
     */
    public void setSpeed(double factor)
    {
        speed = Checks.notNegative(factor, "Speed");
    }

    /**
     * Returns the speed of the cycle.
     *
     * @return The speed, {@code 1} by default.
     */
    public double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the time a phase starts at, its theme then being alone.
     *
     * @param phase The index of the phase.
     * @return The time in the cycle, in seconds.
     * @throws IndexOutOfBoundsException If there is no such phase.
     */
    public double getStart(int phase)
    {
        checkPhase(phase);
        return starts[phase];
    }

    /**
     * Returns the phase the cycle is in, whose theme is alone or fades to the next one.
     *
     * @return The index of the phase.
     */
    public int getIndex()
    {
        return index;
    }

    /**
     * Returns the phase that comes next.
     *
     * @return The index of the phase after {@link #getIndex()}, {@code 0} after the last one.
     */
    public int getNextIndex()
    {
        return (index + 1) % blends.length;
    }

    /**
     * Returns the weight of the theme of the next phase, rounded to the steps of the fade, as
     * {@link ThemeFade#getWeight()}.
     *
     * @return The weight, in {@code [0, 1]}, {@code 0} while a theme is alone.
     */
    public double getWeight()
    {
        return blends[index].getWeight(step);
    }

    /**
     * Returns the part of a phase in what is shown: the opacity of the stars from the phase of the night, for example.
     *
     * @param phase The index of the phase.
     * @return The part, in {@code [0, 1]}: {@code 1 - getWeight()} for the phase the cycle is in, {@code getWeight()}
     *         for the next one, {@code 0} for another one, {@code 1} for a phase alone in its cycle.
     * @throws IndexOutOfBoundsException If there is no such phase.
     */
    public double getPresence(int phase)
    {
        checkPhase(phase);
        double presence = 0.0;
        if (phase == index)
        {
            presence = 1.0 - getWeight();
        }
        if (phase == getNextIndex())
        {
            presence += getWeight();
        }
        return presence;
    }

    /**
     * Draws the sky of the time, then the background or the backgrounds.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @param scrollX The left edge of the view, in pixels, finite.
     * @param scrollY The bottom edge of the view, in pixels, Y up, finite.
     * @param width The width of the frame, in pixels, positive.
     * @param height The height of the frame, in pixels, positive.
     * @throws IllegalArgumentException If the commands are {@code null}, a scroll is not finite or a size not positive.
     * @throws IllegalStateException If the cycle or a theme it draws is closed.
     */
    @Override
    public void render(CommandBuffer commands, double scrollX, double scrollY, int width, int height)
    {
        checkOpen();
        Theme.checkFrame(commands, scrollX, scrollY, width, height);
        final ThemeBlend blend = blends[index];
        blend.renderSky(commands, step, light, width, height);
        if (oneBackground)
        {
            themes[0].renderBackground(commands, scrollX, scrollY, width, height, 1.0F);
        }
        else
        {
            blend.renderBackgrounds(commands, step, scrollX, scrollY, width, height);
        }
        showColors();
    }

    /**
     * Writes the bands of the gradation of the time into the line program of the tiles, anchored to the world from
     * the camera line, as {@link Theme#apply(LineProgram, int)} does, and gives the rows of the line palette the colors
     * of the time. Nothing is written without gradation.
     *
     * @param program The line program of the tiles (never {@code null}).
     * @param cameraY The level line shown by the line {@code 0} of the frame, Y down.
     * @throws IllegalArgumentException If the program is {@code null}.
     * @throws IllegalStateException If the cycle is closed.
     */
    @Override
    public void apply(LineProgram program, int cameraY)
    {
        checkOpen();
        Checks.notNull(program, "Program");
        blends[index].apply(program, cameraY, 1);
        showColors();
    }

    /**
     * Returns the tint of a group of drawn objects at the time. Allocates nothing.
     *
     * @param group The group.
     * @return The color transform of the group, {@link ColorTransform#NONE} for a group neither the theme nor the one
     *         it fades to lists.
     * @throws IllegalStateException If the cycle is closed.
     */
    @Override
    public ColorTransform getTint(String group)
    {
        checkOpen();
        return blends[index].getTint(group, step);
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
     * Returns the line palette of the cycle, the same until it is closed, for the opt-in of a tile map: resolved by
     * its owner with the line program {@link #apply(LineProgram, int)} wrote.
     *
     * @return The line palette, owned by the cycle; {@code null} if the themes have no gradation.
     * @throws IllegalStateException If the cycle is closed.
     */
    @Override
    public LinePalette getLinePalette()
    {
        checkOpen();
        return colors == null ? null : colors.getPalette();
    }

    /**
     * Returns the background, when the cycle draws one only.
     *
     * @return The background of the first theme, owned by it, when every theme names the same background file;
     *         {@code null} otherwise.
     * @throws IllegalStateException If the cycle or the first theme is closed.
     */
    public Background getBackground()
    {
        checkOpen();
        return oneBackground ? themes[0].getBackground() : null;
    }

    /**
     * Returns the water of the time: the one of the theme, then, from the half of its fade, the one of the next theme.
     *
     * @return The water, owned by its theme; {@code null} if that theme has no water.
     * @throws IllegalStateException If the cycle or that theme is closed.
     */
    @Override
    public Water getWater()
    {
        checkOpen();
        return blends[index].getWaterTheme(step).getWater();
    }

    /**
     * Returns the time of the theme whose water {@link #getWater()} gives: the time to resolve it with, not the one in
     * the cycle ({@link #getCycleTime()}).
     *
     * @return The time, in seconds.
     */
    @Override
    public double getTime()
    {
        return blends[index].getWaterTheme(step).getTime();
    }

    /**
     * Tells whether the cycle is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    @Override
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Releases the line palette of the cycle; the themes are left open. Idempotent.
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
     * Shows the colors of the step under the light in the line palette: computes the rows when the step changed.
     * Nothing without gradation.
     */
    private void showColors()
    {
        if (colors != null)
        {
            final ThemeBlend blend = blends[index];
            final boolean changed = index != shownIndex || step != shownStep;
            if (changed)
            {
                shownIndex = index;
                shownStep = step;
                blend.writeRows(colors.getRows(), 1, step);
            }
            colors.show(light, blend.getColorDepth(), changed);
        }
    }

    /**
     * Goes to a time: the phase it is in, and the nearest step of its fade.
     *
     * @param seconds The time, finite, wrapped into the period.
     */
    private void moveTo(double seconds)
    {
        final double rest = seconds % period;
        final double wrapped = rest < 0.0 ? rest + period : rest;
        // A tiny negative rest added to the period may give the period itself; adding zero turns -0.0 into 0.0.
        cycleTime = wrapped < period ? wrapped + 0.0 : 0.0;
        index = 0;
        while (index < starts.length - 1 && cycleTime >= starts[index + 1])
        {
            index++;
        }
        final double weight = Math.clamp((cycleTime - fadeStarts[index]) / fades[index], 0.0, 1.0);
        step = (int) Math.round(weight * blends[index].getSteps());
    }

    /**
     * Checks an index of a phase.
     *
     * @param phase The index.
     * @throws IndexOutOfBoundsException If there is no such phase.
     */
    private void checkPhase(int phase)
    {
        if (phase < 0 || phase >= starts.length)
        {
            throw new IndexOutOfBoundsException("Phase " + phase + " of " + starts.length);
        }
    }

    /**
     * Checks that the cycle is open.
     *
     * @throws IllegalStateException If the cycle is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }

    /**
     * A theme of a cycle, the time it is shown alone, then the time it takes to fade to the theme of the next phase.
     *
     * @param theme The theme, owned by the code that made it (never {@code null}).
     * @param hold The time the theme is alone, in seconds, finite and at least {@code 0}: {@code 0} for a theme that
     *            fades as soon as it is reached.
     * @param fade The duration of the fade to the next theme, in seconds, finite and positive.
     * @since 11.0.0
     */
    public record Phase(Theme theme, double hold, double fade)
    {
        /**
         * Creates a phase.
         *
         * @param theme The theme, owned by the code that made it (never {@code null}).
         * @param hold The time the theme is alone, in seconds, finite and at least {@code 0}.
         * @param fade The duration of the fade to the next theme, in seconds, finite and positive.
         * @throws IllegalArgumentException If the theme is {@code null} or a time is refused.
         */
        public Phase
        {
            Checks.notNull(theme, "Theme");
            Checks.notNegative(hold, "Hold");
            Checks.positive(fade, "Fade");
        }
    }
}
