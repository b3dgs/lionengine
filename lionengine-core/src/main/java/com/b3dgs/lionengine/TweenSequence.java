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

/**
 * One or several values moved by tweens that follow each other, in steps, played once, several times or without end
 * (REQ-TWEEN-004, ADR-0586).
 *
 * <p>
 * A sequence is made by a {@link TweenSequenceBuilder}: its tracks, each a value with its start, and its steps, each
 * moving some of the tracks together or holding them all. It is a plain object owned by the game, as a {@link Tween},
 * and used on the runtime thread only. It advances only by the seconds given to {@link #update(double)}, in the update
 * step of the game (ADR-0017), never by a clock, so the same inputs give the same values on every machine
 * (REQ-LOOP-004). Nothing is called back: the game reads the values, and learns from the number returned by
 * {@link #update(double)} and from {@link #getStep()} that a step ended, to play a sound for example.
 * </p>
 *
 * <p>
 * The time left over by a step goes to the next one, and by a round to the next round, so a sequence lasts exactly the
 * sum of its steps whatever the length of the updates. The values depend on the time of the round only: a track is
 * exactly at the target of a move from the end of that move, and keeps it until its next move or the end of the round.
 * A new round starts from the start values again.
 * </p>
 *
 * <p>
 * After construction no call allocates (REQ-PERF-001).
 * </p>
 *
 * @since 11.0.0
 */
public final class TweenSequence
{
    /** Number of rounds of a sequence without end. */
    static final int ENDLESS = 0;

    /** Moves by track, shared with the other sequences of the builder. */
    private final TweenMoves[] tracks;
    /** End of each step from the start of the round, in seconds, never decreasing, shared likewise. */
    private final double[] stepEnds;
    /** Number of rounds, {@link #ENDLESS} for no end. */
    private final int rounds;
    /** Start value of each track. */
    private final double[] starts;
    /** Current value of each track. */
    private final double[] values;
    /** Time in the current round, in seconds. */
    private double time;
    /** Current round, from {@code 0}. */
    private int round;
    /** Current step, from {@code 0}, the number of steps once finished. */
    private int step;
    /** Seconds given beyond the end by the update that finished the sequence. */
    private double overflow;
    /** Finished flag. */
    private boolean finished;

    /**
     * Creates a sequence at its start; built by {@link TweenSequenceBuilder#build()}.
     *
     * @param tracks The moves by track, never written.
     * @param stepEnds The end of each step, at least one, never written.
     * @param rounds The number of rounds, {@link #ENDLESS} for no end.
     * @param starts The start value of each track, owned by the sequence.
     */
    TweenSequence(TweenMoves[] tracks, double[] stepEnds, int rounds, double[] starts)
    {
        super();

        this.tracks = tracks;
        this.stepEnds = stepEnds;
        this.rounds = rounds;
        this.starts = starts;
        values = new double[starts.length];
        System.arraycopy(starts, 0, values, 0, starts.length);
    }

    /**
     * Goes back to the start of the first round: every track at its start value, the first step running. Allocates
     * nothing.
     */
    public void restart()
    {
        time = 0.0;
        round = 0;
        step = 0;
        overflow = 0.0;
        finished = false;
        System.arraycopy(starts, 0, values, 0, starts.length);
    }

    /**
     * Changes the start value of a track, from the next {@link #restart()} or the next round: a panel leaves from where
     * it stands. The values already moving are not changed before. Allocates nothing.
     *
     * @param track The track, {@code 0} for the first one.
     * @param value The start value, finite.
     * @throws IllegalArgumentException If the track does not exist or the value is {@code NaN} or infinite; the
     *             sequence is then unchanged.
     */
    public void setStart(int track, double value)
    {
        checkTrack(track);
        starts[track] = Checks.finite(value, "Track start");
    }

    /**
     * Advances the sequence. Does nothing and returns {@code 0} once the sequence is finished. Allocates nothing.
     *
     * @param seconds The seconds to advance, finite and not negative.
     * @return The number of steps that ended during the update, those of every round passed included (capped to
     *         {@link Integer#MAX_VALUE}).
     * @throws IllegalArgumentException If {@code seconds} is {@code NaN}, infinite or negative.
     */
    public int update(double seconds)
    {
        Checks.notNegative(seconds, "Sequence step");
        int ended = 0;
        if (!finished)
        {
            final double passed = advance(time + seconds);
            final int before = step;
            step = finished ? stepEnds.length : findStep();
            ended = (int) Math.min(passed * stepEnds.length + step - before, Integer.MAX_VALUE);
            for (int i = 0; i < values.length; i++)
            {
                values[i] = tracks[i].getValue(time, starts[i]);
            }
        }
        return ended;
    }

    /**
     * Returns the current value of the first track.
     *
     * @return The start value before the first update, exactly the last target once finished.
     */
    public double getValue()
    {
        return values[0];
    }

    /**
     * Returns the current value of a track.
     *
     * @param track The track, {@code 0} for the first one.
     * @return The start value before the first update, exactly the last target once finished.
     * @throws IllegalArgumentException If the track does not exist.
     */
    public double getValue(int track)
    {
        checkTrack(track);
        return values[track];
    }

    /**
     * Returns the step that runs.
     *
     * @return The step, {@code 0} for the first one, {@link #getStepCount()} once finished.
     */
    public int getStep()
    {
        return step;
    }

    /**
     * Returns the number of steps of a round.
     *
     * @return The number of steps, at least {@code 1}.
     */
    public int getStepCount()
    {
        return stepEnds.length;
    }

    /**
     * Returns the round that runs.
     *
     * @return The round, {@code 0} for the first one, the last one once finished (capped to {@link Integer#MAX_VALUE}).
     */
    public int getRound()
    {
        return round;
    }

    /**
     * Returns the duration of a round: the sum of its steps.
     *
     * @return The duration, in seconds, not negative.
     */
    public double getRoundSeconds()
    {
        return stepEnds[stepEnds.length - 1];
    }

    /**
     * Returns whether the last round ended.
     *
     * @return {@code true} once an update reached the end, never for a sequence without end.
     */
    public boolean isFinished()
    {
        return finished;
    }

    /**
     * Returns the time left over by the update that finished the sequence.
     *
     * @return The seconds given beyond the end, {@code 0} while the sequence runs.
     */
    public double getOverflow()
    {
        return overflow;
    }

    /**
     * Sets the time, the round and the end of the sequence.
     *
     * @param elapsed The time from the start of the current round, in seconds, that may go beyond its end.
     * @return The rounds passed, the last one not counted when the sequence finishes.
     */
    private double advance(double elapsed)
    {
        final double total = getRoundSeconds();
        double passed = 0.0;
        time = elapsed;
        if (elapsed >= total)
        {
            // The remainder is exact; the quotient, rounded, agrees with it.
            final double rest = total > 0.0 ? elapsed % total : elapsed;
            final double full = total > 0.0 ? Math.rint((elapsed - rest) / total) : Double.POSITIVE_INFINITY;
            final double left = (double) rounds - round;
            if (rounds != ENDLESS && full >= left)
            {
                finished = true;
                passed = left - 1.0;
                time = total;
                overflow = Math.max(0.0, elapsed - left * total);
            }
            else
            {
                passed = full;
                time = rest;
            }
            round = (int) Math.min(round + passed, Integer.MAX_VALUE);
        }
        return passed;
    }

    /**
     * Returns the step that runs at the time of the round: the first one that is not ended.
     *
     * @return The step, from {@code 0}.
     */
    private int findStep()
    {
        int current = 0;
        while (stepEnds[current] <= time)
        {
            current++;
        }
        return current;
    }

    /**
     * Checks that a track exists.
     *
     * @param track The track.
     * @throws IllegalArgumentException If it does not.
     */
    private void checkTrack(int track)
    {
        if (track < 0 || track >= values.length)
        {
            throw new IllegalArgumentException("Track outside [0, " + values.length + "): " + track);
        }
    }
}
