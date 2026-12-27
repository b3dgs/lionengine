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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.AnimationLoop;

/**
 * Plays one animation at a time on a figure, with a blend from the pose shown to the new animation (REQ-SKEL-003,
 * ADR-0501).
 *
 * <p>
 * A figure has two of them ({@link Skeleton#getBase()} and {@link Skeleton#getOverlay()}). The base moves the whole
 * figure: a bone its animation has no track for is at rest. The overlay is played over the base: a bone its animation
 * has a track for follows it, the other bones follow the base; it is the upper body that strikes over legs that walk.
 * Without animation, the base is the figure at rest and the overlay moves nothing.
 * </p>
 *
 * <p>
 * Time: {@link Skeleton#update(double)} advances the time of the animation by the step multiplied by the speed. The
 * speed is {@code 1} by default; at {@code 0} the time is the one the game gives with {@link #setTime(double)}, for an
 * animation driven by the rules of the game, such as the progress of a blow. The speed stays from an animation to the
 * next one.
 * </p>
 *
 * <p>
 * Blend: {@link #play(String, double)} and {@link #stop(double)} keep the pose shown at the call, then leave it
 * linearly for the new animation, which plays meanwhile, during the duration given. The blend advances with the step
 * whatever the speed, and a call during a blend starts from the pose shown: a figure never jumps. A rotation takes
 * the shortest way from the pose left to the pose the figure blends to when the first step of the blend begins, after
 * a {@link #setTime(double)} called before that step, then keeps its side, also when that pose turns past the opposite
 * of the pose left. Without duration the figure takes the new pose at once.
 * </p>
 *
 * <p>
 * Runtime thread only. Nothing here allocates.
 * </p>
 *
 * @since 11.0.0
 */
public final class SkeletonPlayer
{
    /** The skeleton of the figure. */
    private final SkeletonDefinition definition;
    /** The player under this one, {@code null} for the base. */
    private final SkeletonPlayer below;
    /** The pose shown by this player and those under it. */
    private final SkeletonPose pose;
    /** The pose the blend leaves. */
    private final SkeletonPose left;
    /** The bones the blend moves. */
    private final boolean[] blended;
    /** The turn of each bone from the pose left to the one it blends to, in degrees, followed at each step. */
    private final double[] turns;
    /** The animation, {@code null} for none. */
    private SkeletonMotion motion;
    /** The time kept, in seconds, as {@link SkeletonAnimation#wrap(double)} gives it. */
    private double time;
    /** The speed. */
    private double speed = 1.0;
    /** The time since the start of the blend, in seconds. */
    private double blendTime;
    /** The duration of the blend, in seconds, {@code 0} for none. */
    private double blendDuration;
    /** {@code true} when the pose is no longer the one of the time. */
    private boolean stale;
    /** The number of poses computed. */
    private int revision;
    /** The number of poses computed by the player under this one when the pose was. */
    private int belowRevision;

    /**
     * Creates a player without animation.
     *
     * @param definition The skeleton of the figure.
     * @param below The player under this one, {@code null} for the base.
     */
    SkeletonPlayer(SkeletonDefinition definition, SkeletonPlayer below)
    {
        super();

        this.definition = definition;
        this.below = below;
        pose = new SkeletonPose(definition.getBoneCount());
        left = new SkeletonPose(definition.getBoneCount());
        blended = new boolean[definition.getBoneCount()];
        turns = new double[definition.getBoneCount()];
    }

    /**
     * Plays an animation from its start, at once, also when it is already the one played.
     *
     * @param name The name of the animation in the skeleton.
     * @throws IllegalStateException If the skeleton has no animation of this name; nothing is changed.
     */
    public void play(String name)
    {
        play(name, 0.0);
    }

    /**
     * Plays an animation from its start, also when it is already the one played, with a blend from the pose shown.
     *
     * @param name The name of the animation in the skeleton.
     * @param blendSeconds The duration of the blend, in seconds, zero or positive; {@code 0} for none.
     * @throws IllegalArgumentException If the duration is negative or not finite; nothing is changed.
     * @throws IllegalStateException If the skeleton has no animation of this name; nothing is changed.
     */
    public void play(String name, double blendSeconds)
    {
        change(definition.getMotion(name), blendSeconds);
    }

    /**
     * Leaves the animation at once: the figure at rest for the base, the pose of the base for the overlay.
     */
    public void stop()
    {
        stop(0.0);
    }

    /**
     * Leaves the animation with a blend: for the figure at rest for the base, for the pose of the base for the
     * overlay.
     *
     * @param blendSeconds The duration of the blend, in seconds, zero or positive; {@code 0} for none.
     * @throws IllegalArgumentException If the duration is negative or not finite; nothing is changed.
     */
    public void stop(double blendSeconds)
    {
        change(null, blendSeconds);
    }

    /**
     * Returns the animation played.
     *
     * @return The name of the animation in the skeleton, {@code null} for none.
     */
    public String getAnimation()
    {
        return motion == null ? null : motion.getName();
    }

    /**
     * Tells whether the animation is at its end: an {@link AnimationLoop#ONCE} one at its duration, where it stays.
     *
     * @return {@code true} at the end; {@code false} without animation, and for the two loop modes that go on.
     */
    public boolean isFinished()
    {
        return motion != null
               && motion.getAnimation().getLoop() == AnimationLoop.ONCE
               && SkeletonAnimation.isReached(time, motion.getAnimation().getDuration());
    }

    /**
     * Returns the time in the animation.
     *
     * @return The place in the keys, in {@code [0, duration]}, in seconds; {@code 0} without animation.
     */
    public double getTime()
    {
        return motion == null ? 0.0 : motion.getAnimation().getPlace(time);
    }

    /**
     * Moves to a time of the animation: the pose the animation has after this time at a speed of {@code 1}. Before the
     * first step of a blend, the blend starts at this pose, each rotation by the shortest way; after it, the rotations
     * keep the side they took.
     *
     * @param seconds The time since the start, in seconds, zero or positive; past the duration, the end for
     *            {@link AnimationLoop#ONCE}, the place in the current pass for the two loop modes that go on.
     * @throws IllegalArgumentException If the time is negative or not finite; nothing is changed.
     * @throws IllegalStateException If no animation is played.
     */
    public void setTime(double seconds)
    {
        Checks.notNegative(seconds, "Time");
        if (motion == null)
        {
            throw new IllegalStateException("No animation played, cannot set its time");
        }
        moveTo(motion.getAnimation().wrap(seconds));
        if (blendTime > 0.0 && isBlending())
        {
            followTurns();
        }
    }

    /**
     * Returns the speed.
     *
     * @return The speed, {@code 1} by default.
     */
    public double getSpeed()
    {
        return speed;
    }

    /**
     * Sets the speed of the animation and of those played after it.
     *
     * @param factor The seconds of animation in a second of step, zero or positive; {@code 0} to keep the time until
     *            {@link #setTime(double)} gives another.
     * @throws IllegalArgumentException If the speed is negative or not finite; nothing is changed.
     */
    public void setSpeed(double factor)
    {
        speed = Checks.notNegative(factor, "Speed");
    }

    /**
     * Tells whether a blend is going on.
     *
     * @return {@code true} from {@link #play(String, double)} or {@link #stop(double)} with a duration until the pose
     *         is the one of the new animation alone.
     */
    public boolean isBlending()
    {
        return blendDuration > 0.0;
    }

    /**
     * Chooses the side of each rotation when no time of the blend has passed: the shortest way to the pose of this
     * moment, whatever was set since the start of the blend. Called on every player of the figure before the first one
     * advances, so that an overlay reads the player under it where it is.
     */
    void startBlend()
    {
        if (isBlending() && blendTime <= 0.0)
        {
            Arrays.fill(turns, 0.0);
            followTurns();
        }
    }

    /**
     * Advances the animation and the blend, once started by {@link #startBlend()}.
     *
     * @param step The step, in seconds, zero or positive.
     */
    void update(double step)
    {
        if (motion != null)
        {
            moveTo(motion.getAnimation().wrap(time + step * speed));
        }
        if (isBlending())
        {
            blendTime += step;
            if (SkeletonAnimation.isReached(blendTime, blendDuration))
            {
                blendDuration = 0.0;
                stale = true;
            }
            else
            {
                followTurns();
            }
        }
    }

    /**
     * Returns the pose shown by this player and those under it, computed when something changed.
     *
     * @return The pose, not to change, valid until the next change.
     */
    SkeletonPose getPose()
    {
        if (below != null)
        {
            below.getPose();
            stale |= below.revision != belowRevision;
            belowRevision = below.revision;
        }
        if (stale)
        {
            stale = false;
            revision++;
            compute();
        }
        return pose;
    }

    /**
     * Returns the number of poses computed, which changes with the pose.
     *
     * @return The number of poses.
     */
    int getRevision()
    {
        return revision;
    }

    /**
     * Changes the time.
     *
     * @param kept The time kept, in seconds.
     */
    private void moveTo(double kept)
    {
        stale |= Double.compare(kept, time) != 0;
        time = kept;
    }

    /**
     * Changes the animation, from its start.
     *
     * @param next The animation, {@code null} for none.
     * @param seconds The duration of the blend, in seconds.
     * @throws IllegalArgumentException If the duration is negative or not finite; nothing is changed.
     */
    private void change(SkeletonMotion next, double seconds)
    {
        Checks.notNegative(seconds, "Blend duration");
        if (seconds > 0.0)
        {
            left.copy(getPose());
            final boolean blending = isBlending();
            for (int i = 0; i < blended.length; i++)
            {
                blended[i] = blending && blended[i] || moves(motion, i) || moves(next, i);
            }
        }
        blendTime = 0.0;
        blendDuration = seconds;
        motion = next;
        time = 0.0;
        stale = true;
    }

    /**
     * Tells whether an animation moves a bone.
     *
     * @param motion The animation, {@code null} for none.
     * @param bone The index of the bone.
     * @return {@code true} if there is one and it moves the bone.
     */
    private static boolean moves(SkeletonMotion motion, int bone)
    {
        return motion != null && motion.moves(bone);
    }

    /**
     * Follows the turn of each bone the blend moves to the pose it blends to at this time, which makes the pose stale:
     * done when the time changes and not when the pose is read, so that a bone keeps its side whoever reads the pose.
     */
    private void followTurns()
    {
        if (below != null)
        {
            below.getPose();
        }
        final double place = getTime();
        for (int i = 0; i < blended.length; i++)
        {
            if (blended[i])
            {
                read(i, place);
                turns[i] = pose.follow(i, left, turns[i]);
            }
        }
        stale = true;
    }

    /**
     * Writes the values of a bone without the blend: those of the animation, or else those of the player under this
     * one, whose pose is computed, or the rest.
     *
     * @param bone The index of the bone.
     * @param place The place in the keys, in seconds.
     */
    private void read(int bone, double place)
    {
        if (moves(motion, bone))
        {
            motion.read(bone, place, pose);
        }
        else if (below == null)
        {
            pose.rest(bone);
        }
        else
        {
            pose.copy(bone, below.pose, bone);
        }
    }

    /**
     * Computes the pose of the time and of the blend.
     */
    private void compute()
    {
        final double place = getTime();
        final double weight = isBlending() ? blendTime / blendDuration : 1.0;
        for (int i = 0; i < blended.length; i++)
        {
            read(i, place);
            if (weight < 1.0 && blended[i])
            {
                pose.mix(i, left, turns[i], weight);
            }
        }
    }
}
