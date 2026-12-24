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
package com.b3dgs.lionengine.graphics.skeleton;

import java.util.List;

import com.b3dgs.lionengine.Easing;

/**
 * The keys of a bone in an animation, immutable, and the values between them (REQ-SKEL-002, ADR-0501).
 *
 * <p>
 * Before its first key a bone has the values of the first key, after its last key those of the last key. Between two
 * keys, each value goes from the one to the other along the easing of the first of them, the rotation by the way this
 * key gives.
 * </p>
 */
final class SkeletonTrack
{
    /** The time of each key, in seconds, ascending. */
    private final double[] times;
    /** The values of the keys, an entry per key. */
    private final SkeletonPose keys;
    /** The turn from each key to the next one, in degrees; {@code 0} for the last one. */
    private final double[] turns;
    /** The curve from each key to the next one. */
    private final Easing[] easings;

    /**
     * Creates a track.
     *
     * @param list The keys, at least one, their times ascending; copied.
     */
    SkeletonTrack(List<SkeletonKey> list)
    {
        super();

        final int count = list.size();
        times = new double[count];
        keys = new SkeletonPose(count);
        turns = new double[count];
        easings = new Easing[count];
        for (int i = 0; i < count; i++)
        {
            final SkeletonKey key = list.get(i);
            times[i] = key.time;
            easings[i] = key.easing;
            keys.copy(i, key.values, 0);
            if (i > 0)
            {
                turns[i - 1] = getTurn(list.get(i - 1), key);
            }
        }
    }

    /**
     * Returns the turn from a key to the next one.
     *
     * @param from The key.
     * @param to The next key.
     * @return The turn, in degrees.
     */
    private static double getTurn(SkeletonKey from, SkeletonKey to)
    {
        final double turn = to.values.getRotation(0) - from.values.getRotation(0);
        return from.turn == SkeletonTurn.AS_WRITTEN ? turn : SkeletonPose.getShortest(turn);
    }

    /**
     * Writes the values of the bone at a time.
     *
     * @param time The time in the animation, in seconds.
     * @param pose The pose to write.
     * @param bone The index of the bone in the pose.
     */
    void read(double time, SkeletonPose pose, int bone)
    {
        int next = 0;
        while (next < times.length && times[next] <= time)
        {
            next++;
        }
        final int key = Math.max(0, next - 1);
        if (next > 0 && next < times.length)
        {
            final double part = easings[key].apply((time - times[key]) / (times[next] - times[key]));
            pose.read(bone, keys, key, turns[key], part);
        }
        else
        {
            pose.copy(bone, keys, key);
        }
    }
}
