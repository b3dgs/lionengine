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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * An animation of a skeleton: a duration, a loop mode, and for some bones a track of keys (REQ-SKEL-002, ADR-0501).
 *
 * <p>
 * Built by {@link SkeletonAnimationBuilder} or read from a definition file. It names its bones: the same animation may
 * be given to several skeletons that have them. A bone without track stays at rest, or as the animation under it when
 * this one is played over another ({@link Skeleton#getOverlay()}).
 * </p>
 *
 * <p>
 * Times: {@link AnimationLoop#ONCE} stays at its end; {@link AnimationLoop#LOOP} starts again at {@code 0} when it
 * reaches its duration, so an animation that closes gives its last key, at the duration, the values of its first one;
 * {@link AnimationLoop#PING_PONG} goes to its duration, then back to {@code 0}, and again. A time less than a
 * nanosecond before the end of a pass is its end, so that steps of {@code 1 / 30}, {@code 1 / 60} and {@code 1 / 120}
 * of a second end an animation at the same moment, although their sums differ in their last bits.
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonAnimation
{
    /** Time that is no time left, in seconds. */
    static final double INSTANT = 1.0e-9;

    /**
     * Tells whether a time reached another, within {@link #INSTANT}.
     *
     * @param time The time, in seconds.
     * @param end The time to reach, in seconds.
     * @return {@code true} if reached.
     */
    static boolean isReached(double time, double end)
    {
        return end - time < INSTANT;
    }

    /** The duration, in seconds. */
    private final double duration;
    /** The loop mode. */
    private final AnimationLoop loop;
    /** The tracks by bone, in order, unmodifiable. */
    private final Map<String, SkeletonTrack> tracks;
    /** The names of the bones, in order, unmodifiable. */
    private final List<String> bones;

    /**
     * Creates an animation, for {@link SkeletonAnimationBuilder} only, which checks the values.
     *
     * @param duration The duration, in seconds.
     * @param loop The loop mode.
     * @param tracks The tracks by bone, in order; copied.
     */
    SkeletonAnimation(double duration, AnimationLoop loop, Map<String, SkeletonTrack> tracks)
    {
        super();

        this.duration = duration;
        this.loop = loop;
        this.tracks = Collections.unmodifiableMap(new LinkedHashMap<>(tracks));
        bones = List.copyOf(tracks.keySet());
    }

    /**
     * Returns the duration.
     *
     * @return The duration of a pass, one way for a ping-pong, in seconds, positive.
     */
    public double getDuration()
    {
        return duration;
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
     * Returns the bones the animation moves.
     *
     * @return The names of the bones that have a track, in order, unmodifiable.
     */
    public List<String> getBones()
    {
        return bones;
    }

    /**
     * Returns the track of a bone.
     *
     * @param bone The name of the bone.
     * @return The track, {@code null} if the animation does not move the bone.
     */
    SkeletonTrack getTrack(String bone)
    {
        return tracks.get(bone);
    }

    /**
     * Returns the time to keep for a time since the start: the end of {@link AnimationLoop#ONCE}, the rest of the
     * passes of the two others.
     *
     * @param seconds The time since the start, in seconds, zero or positive.
     * @return The time, in {@code [0, duration]}, in {@code [0, duration[} for a loop and in
     *         {@code [0, 2 * duration[} for a ping-pong.
     */
    double wrap(double seconds)
    {
        return switch (loop)
        {
            case ONCE -> isReached(seconds, duration) ? duration : seconds;
            case LOOP -> getRest(seconds, duration);
            case PING_PONG -> getRest(seconds, 2.0 * duration);
        };
    }

    /**
     * Returns the place in the keys of a time kept.
     *
     * @param time The time, as {@link #wrap(double)} gives it.
     * @return The place, in {@code [0, duration]}, in seconds.
     */
    double getPlace(double time)
    {
        return time > duration ? 2.0 * duration - time : time;
    }

    /**
     * Returns what is left of a time after whole passes.
     *
     * @param seconds The time, in seconds.
     * @param pass The duration of a pass, in seconds.
     * @return The rest, in {@code [0, pass[}.
     */
    private static double getRest(double seconds, double pass)
    {
        final double rest = seconds % pass;
        return isReached(rest, pass) ? 0.0 : rest;
    }
}
