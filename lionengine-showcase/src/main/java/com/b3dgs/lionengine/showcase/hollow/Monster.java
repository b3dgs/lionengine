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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.StateTrack;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * The trait of a monster: its kind, the track of its mind on {@link MindMachine#MINDS}, the time its mind lasts, the
 * place it walks to and what its death leaves behind.
 *
 * <p>
 * The track is started by the {@link MonsterSystem} at its first update of the monster, in the mind the monster was
 * given (resting at its appearance). A mind asked from outside, by a blow or a death ({@link #ask(Mind)}), is a request
 * of the state machine, applied at the next update of the minds; {@link #getMind()} tells it at once, so that the
 * rules read the mind the monster is about to have.
 * </p>
 *
 * @since 11.0.0
 */
public final class Monster
{
    /** Type of the trait. */
    public static final TraitType<Monster> TYPE = new TraitType<>()
    {
        @Override
        public Monster create()
        {
            return new Monster();
        }

        @Override
        public void reset(Monster trait)
        {
            trait.spawn(Kind.SKELETON, 0.0);
        }
    };

    /** Time before the drop meaning that nothing is to fall. */
    private static final double NO_DROP = -1.0;

    /** The track of the mind. */
    private final StateTrack<Mind> track = new StateTrack<>();
    /** Kind. */
    private Kind kind = Kind.SKELETON;
    /** The mind the track starts in. */
    private Mind initial = Mind.REST;
    /** The time the current mind lasts, in seconds, for the minds that end with time. */
    private double duration;
    /** Horizontal coordinate of the place it walks to, in meters. */
    private double targetX;
    /** Vertical coordinate of the place it walks to, in meters. */
    private double targetY;
    /** {@code true} once the blow of the current strike was dealt. */
    private boolean dealt;
    /** {@code true} if its blow landed in this step, until the rules take it. */
    private boolean blow;
    /** Time left before what it drops reaches the ground, in seconds; negative when nothing is to fall. */
    private double drop = NO_DROP;

    /**
     * Creates a resting skeleton.
     */
    public Monster()
    {
        super();
    }

    /**
     * Makes the monster appear: it rests, its track starts at the next update of the minds.
     *
     * @param appeared Its kind.
     * @param rest The time it rests before its first walk, in seconds.
     */
    public void spawn(Kind appeared, double rest)
    {
        track.clear();
        kind = appeared;
        initial = Mind.REST;
        duration = rest;
        targetX = 0.0;
        targetY = 0.0;
        dealt = false;
        blow = false;
        drop = NO_DROP;
    }

    /**
     * Asks for a mind from outside the minds (a blow, a death): a request of {@link MindMachine#MINDS}, applied at the
     * next update of the minds; before its track started, the mind it starts in.
     *
     * @param next The mind.
     * @throws IllegalStateException If the mind does not follow the current one.
     */
    public void ask(Mind next)
    {
        if (track.isStarted())
        {
            MindMachine.MINDS.request(track, next);
        }
        else
        {
            initial = next;
        }
    }

    /**
     * Sets how long a mind lasts, counted from its entry: the mind entered next, or the current one to make it last
     * longer (a mind that goes on is not entered again).
     *
     * @param seconds The time, in seconds from the entry of the mind.
     */
    public void setDuration(double seconds)
    {
        duration = seconds;
    }

    /**
     * Sets the place the monster walks to.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    public void aim(double x, double y)
    {
        targetX = x;
        targetY = y;
    }

    /**
     * Readies the blow of a new strike.
     */
    public void ready()
    {
        dealt = false;
    }

    /**
     * Deals the blow of the current strike, once: the calls after the first one of a strike do nothing.
     *
     * @param landed {@code true} if the soldier is in reach, {@code false} if the blow misses.
     */
    public void deal(boolean landed)
    {
        if (!dealt)
        {
            dealt = true;
            blow = landed;
        }
    }

    /**
     * Takes the blow that landed in this step.
     *
     * @return {@code true} if a blow landed, which is then forgotten.
     */
    public boolean takeBlow()
    {
        final boolean landed = blow;
        blow = false;
        return landed;
    }

    /**
     * Slays the monster: it is dead from now on for the rules, its mind at the next update of the minds; what it drops
     * falls after {@value Tuning#DROP_DELAY} s.
     *
     * @param loot {@code true} if it drops something.
     */
    public void die(boolean loot)
    {
        ask(Mind.DEAD);
        blow = false;
        drop = loot ? Tuning.DROP_DELAY : NO_DROP;
    }

    /**
     * Advances the fall of what the monster drops.
     *
     * @param seconds The step, in seconds.
     * @return {@code true} in the step it reaches the ground, once.
     */
    public boolean fall(double seconds)
    {
        boolean landed = false;
        if (drop >= 0.0)
        {
            drop -= seconds;
            if (drop < 0.0)
            {
                drop = NO_DROP;
                landed = true;
            }
        }
        return landed;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the track of the mind.
     *
     * @return The track, started by the minds at their first update of the monster.
     */
    public StateTrack<Mind> getTrack()
    {
        return track;
    }

    /**
     * Returns the mind the track starts in.
     *
     * @return The mind.
     */
    public Mind getInitial()
    {
        return initial;
    }

    /**
     * Returns what the monster has in mind, or is about to: the mind asked and not yet entered first.
     *
     * @return The mind.
     */
    public Mind getMind()
    {
        final Mind mind;
        if (!track.isStarted())
        {
            mind = initial;
        }
        else if (track.getRequest() != null)
        {
            mind = track.getRequest();
        }
        else
        {
            mind = track.getState();
        }
        return mind;
    }

    /**
     * Returns the time the current mind lasts.
     *
     * @return The time, in seconds.
     */
    public double getDuration()
    {
        return duration;
    }

    /**
     * Returns the horizontal coordinate of the place walked to.
     *
     * @return The coordinate, in meters.
     */
    public double getTargetX()
    {
        return targetX;
    }

    /**
     * Returns the vertical coordinate of the place walked to.
     *
     * @return The coordinate, in meters.
     */
    public double getTargetY()
    {
        return targetY;
    }
}
