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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * Builds a {@link SkeletonAnimation} in code: the bones one after the other, each with its keys in time order
 * (REQ-SKEL-002, ADR-0501).
 *
 * <pre>
 * new SkeletonAnimationBuilder(0.5, AnimationLoop.ONCE)
 *     .bone("arm")
 *     .key(0.0).easing(Easing.QUAD_OUT)
 *     .key(0.2).rotation(110.0).easing(Easing.CUBIC_IN)
 *     .key(0.3).rotation(-40.0)
 *     .key(0.5)
 *     .bone("hips")
 *     .key(0.0)
 *     .key(0.3).move(6.0, 2.0)
 *     .key(0.5)
 *     .build();
 * </pre>
 *
 * <p>
 * {@link #bone(String)} opens the track of a bone, {@link #key(double)} adds a key to it, and the calls that follow
 * give the values of this key. The values add to the rest of the bone: a key without any is the bone at rest. The
 * easing and the turn of a key hold from this key to the next one. A call that is refused changes nothing.
 * </p>
 *
 * <p>
 * One thread at a time; not meant for a per-frame path.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonAnimationBuilder
{
    /** The duration, in seconds. */
    private final double duration;
    /** The loop mode. */
    private final AnimationLoop loop;
    /** The keys by bone. */
    private final Map<String, List<SkeletonKey>> tracks = new LinkedHashMap<>();
    /** The bone being described, {@code null} at first. */
    private String current;
    /** The keys of the bone being described. */
    private List<SkeletonKey> keys;
    /** The last key added to the bone being described, {@code null} before its first one. */
    private SkeletonKey last;

    /**
     * Starts an animation.
     *
     * @param duration The duration of a pass, in seconds, positive and finite.
     * @param loop The loop mode (never {@code null}).
     * @throws IllegalArgumentException If the duration is not positive and finite, or the loop mode is {@code null}.
     */
    public SkeletonAnimationBuilder(double duration, AnimationLoop loop)
    {
        super();

        this.duration = Checks.positive(duration, "Duration");
        this.loop = Checks.notNull(loop, "Loop");
    }

    /**
     * Starts the track of a bone.
     *
     * @param name The name of the bone (never {@code null} nor empty).
     * @return This builder.
     * @throws IllegalArgumentException If the name is {@code null} or empty, or the bone has its track.
     * @throws IllegalStateException If the bone before has no key.
     */
    public SkeletonAnimationBuilder bone(String name)
    {
        SkeletonNames.check(name, "Bone name");
        checkTrack();
        if (tracks.containsKey(name))
        {
            throw new IllegalArgumentException("Bone already has its track: " + name);
        }
        current = name;
        keys = new ArrayList<>();
        last = null;
        tracks.put(name, keys);
        return this;
    }

    /**
     * Adds a key to the track of the bone, at rest until the calls that follow.
     *
     * @param seconds The time in the animation, in seconds: in {@code [0, duration]}, after the key before.
     * @return This builder.
     * @throws IllegalArgumentException If the time is outside the animation, or not after the key before.
     * @throws IllegalStateException If no bone was given.
     */
    public SkeletonAnimationBuilder key(double seconds)
    {
        if (keys == null)
        {
            throw new IllegalStateException("Key without bone");
        }
        Checks.notNegative(seconds, "Key time");
        if (!isInside(seconds))
        {
            throw new IllegalArgumentException("Key after the end of the animation: " + seconds);
        }
        if (!isAfter(seconds))
        {
            throw new IllegalArgumentException("Key not after the key before: " + seconds);
        }
        last = new SkeletonKey(seconds);
        keys.add(last);
        return this;
    }

    /**
     * Gives the rotation of the bone at the key.
     *
     * @param degrees The rotation added to the one of the bone at rest, in degrees, counter-clockwise on the screen
     *            (finite); {@code 0} by default.
     * @return This builder.
     * @throws IllegalArgumentException If the rotation is not finite.
     * @throws IllegalStateException If no key was given.
     */
    public SkeletonAnimationBuilder rotation(double degrees)
    {
        getKey().values.setRotation(0, Checks.finite(degrees, "Rotation"));
        return this;
    }

    /**
     * Gives the move of the joint of the bone at the key.
     *
     * @param x The horizontal move from the place at rest, in pixels in the axes of the parent (finite); {@code 0} by
     *            default.
     * @param y The vertical move from the place at rest, in pixels in the axes of the parent, Y down (finite);
     *            {@code 0} by default.
     * @return This builder.
     * @throws IllegalArgumentException If a value is not finite.
     * @throws IllegalStateException If no key was given.
     */
    public SkeletonAnimationBuilder move(double x, double y)
    {
        final SkeletonKey key = getKey();
        Checks.finite(x, y, "Move");
        key.values.setMove(0, x, y);
        return this;
    }

    /**
     * Gives the scale of the bone at the key, along its own axes: it stretches the pictures of its slots and moves the
     * joints of its children, which keep their own scale.
     *
     * @param x The horizontal scale, zero or positive; {@code 1} by default.
     * @param y The vertical scale, zero or positive; {@code 1} by default.
     * @return This builder.
     * @throws IllegalArgumentException If a value is negative or not finite.
     * @throws IllegalStateException If no key was given.
     */
    public SkeletonAnimationBuilder scale(double x, double y)
    {
        final SkeletonKey key = getKey();
        Checks.notNegative(x, "Horizontal scale");
        Checks.notNegative(y, "Vertical scale");
        key.values.setScale(0, x, y);
        return this;
    }

    /**
     * Gives the curve from the key to the next one.
     *
     * @param curve The curve (never {@code null}); {@link Easing#LINEAR} by default.
     * @return This builder.
     * @throws IllegalArgumentException If the curve is {@code null}.
     * @throws IllegalStateException If no key was given.
     */
    public SkeletonAnimationBuilder easing(Easing curve)
    {
        getKey().easing = Checks.notNull(curve, "Easing");
        return this;
    }

    /**
     * Gives the way of the rotation from the key to the next one.
     *
     * @param way The way (never {@code null}); {@link SkeletonTurn#SHORTEST} by default.
     * @return This builder.
     * @throws IllegalArgumentException If the way is {@code null}.
     * @throws IllegalStateException If no key was given.
     */
    public SkeletonAnimationBuilder turn(SkeletonTurn way)
    {
        getKey().turn = Checks.notNull(way, "Turn");
        return this;
    }

    /**
     * Builds the animation. An animation that moves no bone is the skeleton at rest.
     *
     * @return The animation.
     * @throws IllegalStateException If the last bone has no key.
     */
    public SkeletonAnimation build()
    {
        checkTrack();
        final Map<String, SkeletonTrack> built = new LinkedHashMap<>();
        for (final Map.Entry<String, List<SkeletonKey>> entry : tracks.entrySet())
        {
            built.put(entry.getKey(), new SkeletonTrack(entry.getValue()));
        }
        return new SkeletonAnimation(duration, loop, built);
    }

    /**
     * Tells whether a time is not after the end of the animation.
     *
     * @param seconds The time, in seconds.
     * @return {@code true} if a key may have it.
     */
    boolean isInside(double seconds)
    {
        return seconds <= duration;
    }

    /**
     * Tells whether a time is after the last key of the bone.
     *
     * @param seconds The time, in seconds.
     * @return {@code true} if the next key may have it.
     */
    boolean isAfter(double seconds)
    {
        return last == null || seconds > last.time;
    }

    /**
     * Returns the key being described.
     *
     * @return The key.
     * @throws IllegalStateException If no key was given to the bone.
     */
    private SkeletonKey getKey()
    {
        if (last == null)
        {
            throw new IllegalStateException("Value without key");
        }
        return last;
    }

    /**
     * Checks that the bone being described has a key.
     *
     * @throws IllegalStateException If it has none.
     */
    private void checkTrack()
    {
        if (current != null && last == null)
        {
            throw new IllegalStateException("Bone without key: " + current);
        }
    }
}
