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

import java.util.Arrays;

/**
 * Animation: the cells of a sprite sheet shown one after the other, each for a duration in seconds, and a loop mode
 * (ADR-0003, ADR-0026, ADR-0033, REQ-ANIM-001, REQ-SPR-002).
 *
 * <p>
 * Frames are cell indices of one sheet, numbered as {@link SpriteSheet#getCellX(int)} numbers them; a frame may be
 * given more than once. Each frame has its duration, in seconds of simulation time: built in code with one duration
 * for every frame or one per frame, and read from the {@code animations} of a sheet definition, where
 * {@code frameDurations} overrides {@code frameDuration} ({@link SpriteSheet#getAnimation(String)}). The loop mode
 * says what follows the last frame ({@link AnimationLoop}).
 * </p>
 *
 * <p>
 * An animation describes; it does not play: time advances in the {@link Animator}, from the update step only
 * (REQ-ANIM-002, REQ-ANIM-003). An object that already has a time or a progress of its own, such as an effect with an
 * age or a blow with a duration, needs no animator: {@link #getFrameAt(double)} and
 * {@link #getFrameAtProgress(double)} give the cell to show, without state and without allocation (ADR-0461). An
 * animation built in code is not bound to a sheet: its frames are checked against the cells of a
 * sheet when it is played on a sprite; an animation read from a definition was checked against its sheet.
 * </p>
 *
 * <p>
 * Immutable and thread-safe; the arrays given are copied. Equal animations have equal frames, frame
 * durations and loop mode ({@code -0.0} cannot occur: every duration is positive).
 * </p>
 *
 * @since 11.0.0
 */
public final class Animation
{
    /** Name of the frames argument, for the messages. */
    private static final String NAME_FRAMES = "Frames";

    /**
     * Tells whether a value is a valid frame duration.
     *
     * @param duration The value in seconds.
     * @return {@code true} if it is positive and finite; {@code false} for zero, a negative value, an infinity and
     *         not a number.
     */
    static boolean isDuration(double duration)
    {
        return duration > 0.0 && duration < Double.POSITIVE_INFINITY;
    }

    /**
     * Checks a duration.
     *
     * @param duration The duration.
     * @return The duration.
     * @throws IllegalArgumentException If the duration is not positive and finite.
     */
    private static double checkDuration(double duration)
    {
        if (!isDuration(duration))
        {
            throw new IllegalArgumentException("Frame duration not positive and finite, in seconds: " + duration);
        }
        return duration;
    }

    /**
     * Checks and copies the frames.
     *
     * @param frames The frames.
     * @return The copy.
     * @throws IllegalArgumentException If the frames are {@code null}, empty or a frame is negative.
     */
    private static int[] copyFrames(int[] frames)
    {
        ImageCache.checkNotNull(frames, NAME_FRAMES);
        if (frames.length == 0)
        {
            throw new IllegalArgumentException("No frame");
        }
        for (final int frame : frames)
        {
            if (frame < 0)
            {
                throw new IllegalArgumentException("Frame negative: " + frame);
            }
        }
        return frames.clone();
    }

    /**
     * Returns one duration per frame.
     *
     * @param count The number of frames.
     * @param duration The duration of every frame.
     * @return The durations.
     * @throws IllegalArgumentException If the duration is not positive and finite.
     */
    private static double[] fill(int count, double duration)
    {
        final double[] durations = new double[count];
        Arrays.fill(durations, checkDuration(duration));
        return durations;
    }

    /**
     * Checks and copies the frame durations.
     *
     * @param count The number of frames.
     * @param durations The durations.
     * @return The copy.
     * @throws IllegalArgumentException If the durations are {@code null}, not one per frame, or one is not positive
     *             and finite.
     */
    private static double[] copyDurations(int count, double[] durations)
    {
        ImageCache.checkNotNull(durations, "Frame durations");
        if (durations.length != count)
        {
            throw new IllegalArgumentException("One duration per frame expected, frames: "
                                               + count
                                               + ", durations: "
                                               + durations.length);
        }
        for (final double duration : durations)
        {
            checkDuration(duration);
        }
        return durations.clone();
    }

    /**
     * Checks the loop mode.
     *
     * @param mode The loop mode.
     * @return The loop mode.
     * @throws IllegalArgumentException If the loop mode is {@code null}.
     */
    private static AnimationLoop checkLoop(AnimationLoop mode)
    {
        ImageCache.checkNotNull(mode, "Loop");
        return mode;
    }

    /**
     * Tells whether every frame lasts the same.
     *
     * @param durations The durations.
     * @return {@code true} if they are equal.
     */
    private static boolean isEven(double[] durations)
    {
        boolean result = true;
        for (final double value : durations)
        {
            result &= Double.compare(value, durations[0]) == 0;
        }
        return result;
    }

    /** The frames, cell indices. */
    private final int[] frames;
    /** The duration of each frame in seconds. */
    private final double[] durations;
    /** The loop mode. */
    private final AnimationLoop loop;
    /** Whether every frame lasts the same: the frame of a time is then found by a division. */
    private final boolean even;
    /** Number of frames shown by a pass: the frames, and the ones shown again on the way back of a ping-pong. */
    private final int shown;
    /** The duration of a pass, in seconds. */
    private final double duration;

    /**
     * Creates an animation whose frames all last the same duration.
     *
     * @param frames The frames, cell indices of a sheet, at least one, each zero or positive; copied (never
     *            {@code null}).
     * @param frameDuration The duration of each frame in seconds, positive and finite.
     * @param loop The loop mode (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, there is no frame, a frame is negative, or the
     *             duration is not positive and finite.
     */
    public Animation(int[] frames, double frameDuration, AnimationLoop loop)
    {
        super();

        this.frames = copyFrames(frames);
        durations = fill(this.frames.length, frameDuration);
        this.loop = checkLoop(loop);
        even = true;
        shown = countShown();
        duration = sumDurations();
    }

    /**
     * Creates an animation with a duration per frame.
     *
     * @param frames The frames, cell indices of a sheet, at least one, each zero or positive; copied (never
     *            {@code null}).
     * @param frameDurations The duration of each frame in seconds, one per frame, each positive and finite; copied
     *            (never {@code null}).
     * @param loop The loop mode (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, there is no frame, a frame is negative, the
     *             durations are not one per frame, or a duration is not positive and finite.
     */
    public Animation(int[] frames, double[] frameDurations, AnimationLoop loop)
    {
        super();

        this.frames = copyFrames(frames);
        durations = copyDurations(this.frames.length, frameDurations);
        this.loop = checkLoop(loop);
        even = isEven(durations);
        shown = countShown();
        duration = sumDurations();
    }

    /**
     * Returns the number of frames.
     *
     * @return The number of frames, at least one.
     */
    public int getFrameCount()
    {
        return frames.length;
    }

    /**
     * Returns the cell of a frame.
     *
     * @param index The index of the frame, from {@code 0}.
     * @return The cell index in the sheet.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getFrameCount())}.
     */
    public int getFrame(int index)
    {
        checkIndex(index);
        return frames[index];
    }

    /**
     * Returns the duration of a frame.
     *
     * @param index The index of the frame, from {@code 0}.
     * @return The duration in seconds, positive.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getFrameCount())}.
     */
    public double getFrameDuration(int index)
    {
        checkIndex(index);
        return durations[index];
    }

    /**
     * Returns the loop mode.
     *
     * @return The loop mode.
     */
    public AnimationLoop getLoop()
    {
        return loop;
    }

    /**
     * Returns the duration of a pass, from the first frame until the animation ends ({@link AnimationLoop#ONCE}) or
     * starts again: the sum of the frame durations, plus, for {@link AnimationLoop#PING_PONG}, those of the frames
     * between the two ends, shown again on the way back.
     *
     * @return The duration in seconds, positive.
     */
    public double getDuration()
    {
        return duration;
    }

    /**
     * Returns the cell shown at a time since the start, for every loop mode, as an {@link Animator} updated to that
     * time shows it: a frame is shown from its start included to its end excluded. Allocates nothing.
     *
     * @param seconds The time since the start, in seconds, finite; before {@code 0}, the first frame.
     * @return The cell index in the sheet; the last frame once an {@link AnimationLoop#ONCE} animation ended.
     * @throws IllegalArgumentException If the time is not finite.
     */
    public int getFrameAt(double seconds)
    {
        if (!Double.isFinite(seconds))
        {
            throw new IllegalArgumentException("Time not finite: " + seconds);
        }
        final double time = Math.max(0.0, seconds);
        final int rank;
        if (loop == AnimationLoop.ONCE)
        {
            rank = getRank(time);
        }
        else if (even)
        {
            rank = (int) ((long) (time / durations[0]) % shown);
        }
        else
        {
            rank = getRank(time % duration);
        }
        return getShownFrame(rank);
    }

    /**
     * Returns the cell shown at a part of a pass ({@link #getDuration()}): the frames spread over an action whose
     * duration is not the one of the animation, such as the time of an attack. Allocates nothing.
     *
     * @param progress The part done, {@code 0} at the start, {@code 1} at the end; clamped to {@code [0, 1]}.
     * @return The cell index in the sheet; at {@code 1}, the last frame of the pass, whatever the loop mode.
     * @throws IllegalArgumentException If the progress is not a number.
     */
    public int getFrameAtProgress(double progress)
    {
        if (Double.isNaN(progress))
        {
            throw new IllegalArgumentException("Progress not a number");
        }
        final double part = Math.clamp(progress, 0.0, 1.0);
        final int rank;
        if (even)
        {
            rank = Math.min((int) (part * shown), shown - 1);
        }
        else
        {
            rank = getRank(part * duration);
        }
        return getShownFrame(rank);
    }

    /**
     * Counts the frames shown by a pass.
     *
     * @return The number of frames, those between the two ends counted twice for a ping-pong.
     */
    private int countShown()
    {
        final int count = frames.length;
        return loop == AnimationLoop.PING_PONG && count > 1 ? 2 * count - 2 : count;
    }

    /**
     * Returns the duration of a pass.
     *
     * @return The duration, in seconds.
     */
    private double sumDurations()
    {
        double sum = 0.0;
        if (even)
        {
            sum = shown * durations[0];
        }
        else
        {
            for (int i = 0; i < shown; i++)
            {
                sum += durations[getIndex(i)];
            }
        }
        return sum;
    }

    /**
     * Returns the rank in a pass of the frame shown at a time of the pass.
     *
     * @param time The time since the start of the pass, in seconds, zero or positive.
     * @return The rank, in {@code [0, shown)}, the last one after the end of the pass.
     */
    private int getRank(double time)
    {
        int rank = 0;
        if (even)
        {
            rank = (int) Math.min((long) (time / durations[0]), shown - 1L);
        }
        else
        {
            double rest = time - durations[0];
            while (rest >= 0.0 && rank < shown - 1)
            {
                rank++;
                rest -= durations[getIndex(rank)];
            }
        }
        return rank;
    }

    /**
     * Returns the index of the frame of a rank in a pass.
     *
     * @param rank The rank, in {@code [0, shown)}.
     * @return The index of the frame, counted back after the last one for a ping-pong.
     */
    private int getIndex(int rank)
    {
        return rank < frames.length ? rank : shown - rank;
    }

    /**
     * Returns the cell of a rank in a pass.
     *
     * @param rank The rank, in {@code [0, shown)}.
     * @return The cell index in the sheet.
     */
    private int getShownFrame(int rank)
    {
        return frames[getIndex(rank)];
    }

    /**
     * Checks a frame index.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getFrameCount())}.
     */
    private void checkIndex(int index)
    {
        if (index < 0 || index >= frames.length)
        {
            throw new IndexOutOfBoundsException("Animation frame: " + index + " of " + frames.length);
        }
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final Animation other
               && loop == other.loop
               && Arrays.equals(frames, other.frames)
               && Arrays.equals(durations, other.durations);
    }

    @Override
    public int hashCode()
    {
        return (Arrays.hashCode(frames) * 31 + Arrays.hashCode(durations)) * 31 + loop.hashCode();
    }

    /**
     * Returns a text of the animation, for messages: its frames, their durations and its loop mode, for example
     * {@code Animation[frames=[0, 1], durations=[0.1, 0.2], loop=loop]}.
     *
     * @return The text.
     */
    @Override
    public String toString()
    {
        return "Animation[frames="
               + Arrays.toString(frames)
               + ", durations="
               + Arrays.toString(durations)
               + ", loop="
               + loop.getName()
               + "]";
    }
}
