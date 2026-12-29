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
 * The moves of one track of a {@link TweenSequence}, in the order of their times, none overlapping another. Immutable,
 * shared by the sequences of a builder.
 */
final class TweenMoves
{
    /** Start of each move from the start of the round, in seconds, never decreasing. */
    private final double[] starts;
    /** End of each move from the start of the round, in seconds. */
    private final double[] ends;
    /** Last value of each move. */
    private final double[] targets;
    /** Curve of each move. */
    private final Easing[] easings;

    /**
     * Creates the moves of a track.
     *
     * @param starts The starts, in seconds, owned by the object.
     * @param ends The ends, in seconds, owned by the object.
     * @param targets The last values, owned by the object.
     * @param easings The curves, owned by the object.
     */
    TweenMoves(double[] starts, double[] ends, double[] targets, Easing[] easings)
    {
        super();

        this.starts = starts;
        this.ends = ends;
        this.targets = targets;
        this.easings = easings;
    }

    /**
     * Returns the value of the track at a time of the round: the value of the last move started, or the start value.
     * Allocates nothing.
     *
     * @param time The time from the start of the round, in seconds.
     * @param start The value of the track at the start of the round.
     * @return The value, exactly the target of a move from its end.
     */
    double getValue(double time, double start)
    {
        int move = starts.length - 1;
        while (move >= 0 && starts[move] > time)
        {
            move--;
        }
        final double value;
        if (move < 0)
        {
            value = start;
        }
        else if (time >= ends[move])
        {
            value = targets[move];
        }
        else
        {
            final double from = move == 0 ? start : targets[move - 1];
            final double part = Math.min(1.0, (time - starts[move]) / (ends[move] - starts[move]));
            value = from + (targets[move] - from) * easings[move].apply(part);
        }
        return value;
    }
}
