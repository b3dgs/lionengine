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
package com.b3dgs.lionengine;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a {@link TweenSequence}: its tracks, then its steps in their order (REQ-TWEEN-004, ADR-0586).
 *
 * <p>
 * The builder starts with one track, the track {@code 0}; {@link #track(double)} adds others for the values that move
 * along with it. {@link #to(int, double, double, Easing)} adds a step that moves a track from where it is to a value;
 * {@link #with(int, double, double, Easing)} moves another track during that same step, which lasts as long as its
 * longest move; {@link #hold(double)} adds a step that waits. A panel that slides in while it appears, waits, then
 * slides out:
 * </p>
 *
 * <pre>{@code
 * final TweenSequenceBuilder builder = new TweenSequenceBuilder(-200.0);
 * final int alpha = builder.track(0.0);
 * final TweenSequence panel = builder.to(16.0, 0.5, Easing.QUAD_OUT)
 *                                    .with(alpha, 1.0, 0.25, Easing.LINEAR)
 *                                    .hold(2.0)
 *                                    .to(-200.0, 0.5, Easing.QUAD_IN)
 *                                    .build();
 * }</pre>
 *
 * <p>
 * The sequence is played once, unless {@link #rounds(int)} or {@link #loop()} says otherwise. The builder may go on
 * after {@link #build()}, and build one sequence per object: the sequences it built do not change and share only what
 * never changes. A call that refuses an argument changes nothing. Not thread-safe; one builder per thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class TweenSequenceBuilder
{
    /** Name of the argument in the message of a check. */
    private static final String SECONDS_NAME = "Step duration";

    /** The tracks, in the order of their addition. */
    private final List<Track> tracks = new ArrayList<>();
    /** End of each step from the start of the round, in seconds. */
    private final List<Double> stepEnds = new ArrayList<>();
    /** Number of rounds. */
    private int rounds = 1;

    /**
     * Creates a builder with one track, the track {@code 0}, and no step.
     *
     * @param start The start value of the track, finite.
     * @throws IllegalArgumentException If the value is {@code NaN} or infinite.
     */
    public TweenSequenceBuilder(double start)
    {
        super();

        tracks.add(new Track(Checks.finite(start, Track.START_NAME)));
    }

    /**
     * Adds a track: another value, that keeps its start until a step moves it.
     *
     * @param start The start value of the track, finite.
     * @return The track, to give to {@link #to(int, double, double, Easing)}, to
     *         {@link #with(int, double, double, Easing)} and to {@link TweenSequence#getValue(int)}.
     * @throws IllegalArgumentException If the value is {@code NaN} or infinite.
     */
    public int track(double start)
    {
        tracks.add(new Track(Checks.finite(start, Track.START_NAME)));
        return tracks.size() - 1;
    }

    /**
     * Adds a step that moves the track {@code 0} to a value.
     *
     * @param value The value at the end of the step, finite.
     * @param seconds The duration of the move, in seconds, finite and not negative; {@code 0} sets the value at once.
     * @param easing The curve, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If an argument is refused, or the round would last more than a {@code double}
     *             holds.
     */
    public TweenSequenceBuilder to(double value, double seconds, Easing easing)
    {
        return to(0, value, seconds, easing);
    }

    /**
     * Adds a step that moves a track to a value, from its value at the end of the step before.
     *
     * @param track The track, {@code 0} for the first one.
     * @param value The value at the end of the move, finite.
     * @param seconds The duration of the move, in seconds, finite and not negative; {@code 0} sets the value at once.
     * @param easing The curve, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If an argument is refused, or the round would last more than a {@code double}
     *             holds.
     */
    public TweenSequenceBuilder to(int track, double value, double seconds, Easing easing)
    {
        checkMove(track, value, seconds, easing);
        final double start = getEnd(stepEnds.size() - 1);
        final double end = Checks.finite(start + seconds, SECONDS_NAME);
        tracks.get(track).add(stepEnds.size(), start, end, new Target(value, easing));
        stepEnds.add(Double.valueOf(end));
        return this;
    }

    /**
     * Moves another track during the last step added, from the start of that step, which then lasts as long as its
     * longest move. After {@link #hold(double)}, the track moves during the wait.
     *
     * @param track The track, {@code 0} for the first one, that this step does not move yet.
     * @param value The value at the end of the move, finite.
     * @param seconds The duration of the move, in seconds, finite and not negative; {@code 0} sets the value at once.
     * @param easing The curve, not {@code null}.
     * @return This builder.
     * @throws IllegalArgumentException If an argument is refused, the step already moves the track, or the round would
     *             last more than a {@code double} holds.
     * @throws IllegalStateException If there is no step yet.
     */
    public TweenSequenceBuilder with(int track, double value, double seconds, Easing easing)
    {
        if (stepEnds.isEmpty())
        {
            throw new IllegalStateException("No step to move a track with");
        }
        checkMove(track, value, seconds, easing);
        final int last = stepEnds.size() - 1;
        final Track moved = tracks.get(track);
        if (moved.step == last)
        {
            throw new IllegalArgumentException("Track already moved by the step: " + track);
        }
        final double start = getEnd(last - 1);
        final double end = Checks.finite(start + seconds, SECONDS_NAME);
        moved.add(last, start, end, new Target(value, easing));
        stepEnds.set(last, Double.valueOf(Math.max(getEnd(last), end)));
        return this;
    }

    /**
     * Adds a step that keeps every track where it is.
     *
     * @param seconds The duration of the step, in seconds, finite and not negative.
     * @return This builder.
     * @throws IllegalArgumentException If the duration is refused, or the round would last more than a {@code double}
     *             holds.
     */
    public TweenSequenceBuilder hold(double seconds)
    {
        Checks.notNegative(seconds, SECONDS_NAME);
        final double end = Checks.finite(getEnd(stepEnds.size() - 1) + seconds, SECONDS_NAME);
        stepEnds.add(Double.valueOf(end));
        return this;
    }

    /**
     * Plays the steps a number of times, each round from the start values; {@code 1} by default. Replaces
     * {@link #loop()}.
     *
     * @param count The number of rounds, positive.
     * @return This builder.
     * @throws IllegalArgumentException If the number is not positive.
     */
    public TweenSequenceBuilder rounds(int count)
    {
        rounds = Checks.positive(count, "Rounds");
        return this;
    }

    /**
     * Plays the steps without end, each round from the start values. Replaces {@link #rounds(int)}.
     *
     * @return This builder.
     */
    public TweenSequenceBuilder loop()
    {
        rounds = TweenSequence.ENDLESS;
        return this;
    }

    /**
     * Builds a sequence at its start from what was declared so far.
     *
     * @return The sequence, independent of the others the builder built.
     * @throws IllegalStateException If there is no step, or the sequence has no end and its steps last {@code 0}.
     */
    public TweenSequence build()
    {
        final int steps = stepEnds.size();
        if (steps == 0)
        {
            throw new IllegalStateException("A sequence needs a step");
        }
        if (rounds == TweenSequence.ENDLESS && getEnd(steps - 1) <= 0.0)
        {
            throw new IllegalStateException("A sequence without end needs a duration");
        }
        final double[] ends = new double[steps];
        for (int i = 0; i < steps; i++)
        {
            ends[i] = getEnd(i);
        }
        final int count = tracks.size();
        final TweenMoves[] moves = new TweenMoves[count];
        final double[] starts = new double[count];
        for (int i = 0; i < count; i++)
        {
            moves[i] = tracks.get(i).toMoves();
            starts[i] = tracks.get(i).start;
        }
        return new TweenSequence(moves, ends, rounds, starts);
    }

    /**
     * Returns the end of a step.
     *
     * @param step The step, {@code -1} for the start of the round.
     * @return The end from the start of the round, in seconds.
     */
    private double getEnd(int step)
    {
        return step < 0 ? 0.0 : stepEnds.get(step).doubleValue();
    }

    /**
     * Checks the arguments of a move.
     *
     * @param track The track.
     * @param value The value.
     * @param seconds The duration, in seconds.
     * @param easing The curve.
     * @throws IllegalArgumentException If one is refused.
     */
    private void checkMove(int track, double value, double seconds, Easing easing)
    {
        if (track < 0 || track >= tracks.size())
        {
            throw new IllegalArgumentException("Track outside [0, " + tracks.size() + "): " + track);
        }
        Checks.finite(value, "Track value");
        Checks.notNegative(seconds, SECONDS_NAME);
        Checks.notNull(easing, "Track easing");
    }

    /**
     * What a move reaches, and how.
     *
     * @param value The value at the end of the move.
     * @param easing The curve.
     */
    private record Target(double value, Easing easing)
    {
        // Checked by the builder.
    }

    /**
     * A track being built.
     */
    private static final class Track
    {
        /** Name of the start value in the message of a check. */
        private static final String START_NAME = "Track start";

        /** Start value. */
        private final double start;
        /** Start and end of each move, in seconds from the start of the round, one after the other. */
        private final List<Double> times = new ArrayList<>();
        /** Target of each move. */
        private final List<Target> targets = new ArrayList<>();
        /** Last step that moves the track, {@code -1} if none. */
        private int step = -1;

        /**
         * Creates a track without move.
         *
         * @param start The start value.
         */
        Track(double start)
        {
            super();

            this.start = start;
        }

        /**
         * Adds a move after the others.
         *
         * @param index The step that moves the track.
         * @param from The start of the move, in seconds.
         * @param to The end of the move, in seconds.
         * @param target The target.
         */
        void add(int index, double from, double to, Target target)
        {
            step = index;
            times.add(Double.valueOf(from));
            times.add(Double.valueOf(to));
            targets.add(target);
        }

        /**
         * Returns the moves added so far.
         *
         * @return The moves, that later additions do not change.
         */
        TweenMoves toMoves()
        {
            final int count = targets.size();
            final double[] starts = new double[count];
            final double[] ends = new double[count];
            final double[] values = new double[count];
            final Easing[] easings = new Easing[count];
            for (int i = 0; i < count; i++)
            {
                starts[i] = times.get(2 * i).doubleValue();
                ends[i] = times.get(2 * i + 1).doubleValue();
                values[i] = targets.get(i).value();
                easings[i] = targets.get(i).easing();
            }
            return new TweenMoves(starts, ends, values, easings);
        }
    }
}
