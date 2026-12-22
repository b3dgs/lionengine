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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Standard trait: an object whose hands catch the horizontal lines marked on the cells (a rope, a climbing edge) while
 * it falls past them, then hang from them, move along them, climb up onto them, let go or jump from them, and that
 * climbs down from a line it stands on to hang from it (REQ-STD-024, ADR-0426, ADR-0444).
 *
 * <p>
 * Data only, the rules being applied by {@link HangSystem}. Settings:
 * </p>
 * <ul>
 * <li>the hands ({@link #getHandsX()}, {@link #getHandsY()}), in meters relative to the middle of the top of the box
 * of its {@link Collidable} (X right, Y up), {@code (0, 0)} by default: the point that catches a line; a game that
 * catches the edge of a ledge beside its box puts them beyond the side of the box it faces;</li>
 * <li>the catch distance ({@link #getCatchDistance()}), in meters, positive or zero, {@code 0} by default: how far
 * under the hands at the end of the step a line is still caught;</li>
 * <li>the delay ({@link #getDelay()}), in seconds, positive or zero, {@value #DEFAULT_DELAY} by default: how long after
 * letting go or jumping the hands catch no line;</li>
 * <li>the climb duration ({@link #getClimbDuration()}), in seconds, positive or zero, {@code 0} by default: how long
 * the climb up onto a line lasts before the object stands on it, and the climb down from a line before it hangs from
 * it, the time of the animation of the game;</li>
 * <li>the kinds caught ({@link #getKinds()}), a mask of the indexes of the kinds of its system (the kind {@code i} the
 * bit {@code 1 << i}), {@link #ALL_KINDS} by default.</li>
 * </ul>
 *
 * <p>
 * State, written by {@link HangSystem}: the state ({@link #getState()}), the direction of a climb
 * ({@link #isDescending()}), the index of the kind of the line held ({@link #getKind()}, {@link #NO_KIND} when free),
 * the line held or climbed down to ({@link #getLineMinX()}, {@link #getLineMaxX()}, {@link #getLineY()}, {@code 0}
 * when free), the time left before the hands catch again ({@link #getDelayLeft()}) and the time left of the climb
 * ({@link #getClimbLeft()}).
 * </p>
 *
 * <p>
 * A new or reset instance has the default settings, is free, and may catch at once.
 * </p>
 *
 * <p>
 * Interactions: a hanger has a {@link Transformable}, a {@link Movable}, a {@link Collidable} and a {@link Hanger};
 * {@link HangSystem} (slot {@value HangSystem#SLOT}) catches the lines and holds the object on them, the game calls
 * its operations from its actions. Registered in a world with {@link #TYPE}; instances are pooled by the world and
 * must not be kept after their removal. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Hanger
{
    /** The default delay before catching again, in seconds. */
    public static final double DEFAULT_DELAY = 0.25;
    /** Every kind of the system caught. */
    public static final int ALL_KINDS = -1;
    /** The kind of a free hanger: none. */
    public static final int NO_KIND = -1;

    /** The registry id of the trait in the object definition files, given to {@link #FACTORY} (ADR-0463). */
    public static final String ID = "lionengine:hanger";

    /**
     * The trait type to register in a world: creates instances in the reset state and resets them to it on removal.
     * Shared by every world, which each register it once.
     */
    public static final TraitType<Hanger> TYPE = new TraitType<>()
    {
        @Override
        public Hanger create()
        {
            return new Hanger();
        }

        @Override
        public void reset(Hanger trait)
        {
            trait.handsX = 0.0;
            trait.handsY = 0.0;
            trait.catchDistance = 0.0;
            trait.delay = DEFAULT_DELAY;
            trait.climbDuration = 0.0;
            trait.kinds = ALL_KINDS;
            trait.land();
        }
    };

    /**
     * The factory of the registry id {@code lionengine:hanger} for object definition files (REQ-RT-007, REQ-DEF-002,
     * ADR-0137, ADR-0426): register it with the storage of {@link #TYPE} in a {@link TraitFactoryRegistry}.
     *
     * <p>
     * Parameters: {@code handsX} and {@code handsY} (meters, {@code 0} by default), {@code catchDistance} (meters,
     * positive or zero, {@code 0} by default), {@code delay} (seconds, positive or zero, {@value #DEFAULT_DELAY} by
     * default), {@code climbDuration} (seconds, positive or zero, {@code 0} by default) and {@code kinds} (a list of
     * the indexes of the kinds caught, each in {@code [0, 31]}, every kind when absent). The state is runtime state,
     * not a parameter: a created hanger is free.
     * </p>
     */
    public static final TraitFactory<Hanger> FACTORY = new HangerFactory();

    /** Horizontal place of the hands from the middle of the top of the box, in meters. */
    private double handsX;
    /** Vertical place of the hands from the middle of the top of the box, in meters. */
    private double handsY;
    /** Distance under the hands a line is still caught, in meters. */
    private double catchDistance;
    /** Delay before catching again, in seconds. */
    private double delay = DEFAULT_DELAY;
    /** Duration of a climb, in seconds. */
    private double climbDuration;
    /** Mask of the kinds caught. */
    private int kinds = ALL_KINDS;
    /** State. */
    private HangState state = HangState.FREE;
    /** Kind of the line held. */
    private int kind = NO_KIND;
    /** Left end of the line held, in meters. */
    private double lineMinX;
    /** Right end of the line held, in meters. */
    private double lineMaxX;
    /** Height of the line held, in meters. */
    private double lineY;
    /** Vertical center of the cells of the line held, in meters. */
    private double cellY;
    /** Width of the cells of the line held, in meters. */
    private double cellWidth;
    /** Time left before catching again, in seconds. */
    private double delayLeft;
    /** Time left of the climb, in seconds. */
    private double climbLeft;
    /** {@code true} while climbing down to the line. */
    private boolean descending;
    /** Horizontal place of the hands at the end of the climb down, in meters. */
    private double descentX;

    /**
     * Creates a hanger in its reset state: the default settings, free.
     */
    public Hanger()
    {
        super();
    }

    /**
     * Checks a value positive or zero and finite.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is negative, infinite or not a number.
     */
    private static void checkPositive(double value, String name)
    {
        if (!Double.isFinite(value) || value < 0.0)
        {
            throw new IllegalArgumentException(name + " is not finite and positive or zero: " + value);
        }
    }

    /**
     * Returns the horizontal place of the hands.
     *
     * @return The place, in meters from the middle of the top of the box, positive to the right.
     */
    public double getHandsX()
    {
        return handsX;
    }

    /**
     * Returns the vertical place of the hands.
     *
     * @return The place, in meters from the middle of the top of the box, positive up.
     */
    public double getHandsY()
    {
        return handsY;
    }

    /**
     * Sets the place of the hands.
     *
     * @param handsX The horizontal place, in meters from the middle of the top of the box, positive to the right,
     *            finite.
     * @param handsY The vertical place, in meters from the middle of the top of the box, positive up, finite.
     * @throws IllegalArgumentException If a value is infinite or not a number; the place is left unchanged.
     */
    public void setHands(double handsX, double handsY)
    {
        if (!Double.isFinite(handsX) || !Double.isFinite(handsY))
        {
            throw new IllegalArgumentException("Hands are not finite: " + handsX + ", " + handsY);
        }
        this.handsX = handsX;
        this.handsY = handsY;
    }

    /**
     * Returns the catch distance.
     *
     * @return How far under the hands at the end of a step a line is still caught, in meters, positive or zero.
     */
    public double getCatchDistance()
    {
        return catchDistance;
    }

    /**
     * Sets the catch distance.
     *
     * @param catchDistance How far under the hands at the end of a step a line is still caught, in meters, positive
     *            or zero, finite.
     * @throws IllegalArgumentException If the distance is negative, infinite or not a number.
     */
    public void setCatchDistance(double catchDistance)
    {
        checkPositive(catchDistance, "Catch distance");
        this.catchDistance = catchDistance;
    }

    /**
     * Returns the delay before catching again.
     *
     * @return How long after letting go or jumping the hands catch no line, in seconds, positive or zero.
     */
    public double getDelay()
    {
        return delay;
    }

    /**
     * Sets the delay before catching again, applied from the next release or jump.
     *
     * @param delay How long after letting go or jumping the hands catch no line, in seconds, positive or zero, finite.
     * @throws IllegalArgumentException If the delay is negative, infinite or not a number.
     */
    public void setDelay(double delay)
    {
        checkPositive(delay, "Hang delay");
        this.delay = delay;
    }

    /**
     * Returns the climb duration.
     *
     * @return How long a climb up onto a line, or down from it, lasts, in seconds, positive or zero.
     */
    public double getClimbDuration()
    {
        return climbDuration;
    }

    /**
     * Sets the climb duration, applied from the next climb, up or down.
     *
     * @param climbDuration How long a climb up onto a line, or down from it, lasts, in seconds, positive or zero,
     *            finite; {@code 0} to stand on the line, or hang from it, at the next step of the system.
     * @throws IllegalArgumentException If the duration is negative, infinite or not a number.
     */
    public void setClimbDuration(double climbDuration)
    {
        checkPositive(climbDuration, "Climb duration");
        this.climbDuration = climbDuration;
    }

    /**
     * Returns the kinds caught.
     *
     * @return The mask of the indexes of the kinds of the system caught, the kind {@code i} the bit {@code 1 << i}.
     */
    public int getKinds()
    {
        return kinds;
    }

    /**
     * Sets the kinds caught, from the next catch.
     *
     * @param kinds The mask of the indexes of the kinds of the system caught, the kind {@code i} the bit
     *            {@code 1 << i}; {@link #ALL_KINDS} for every kind, {@code 0} for none.
     */
    public void setKinds(int kinds)
    {
        this.kinds = kinds;
    }

    /**
     * Tells whether a kind is caught.
     *
     * @param index The index of the kind in its system, in {@code [0, 32)}.
     * @return {@code true} if the bit of the kind is set in {@link #getKinds()}.
     */
    public boolean catches(int index)
    {
        return (kinds & (1 << index)) != 0;
    }

    /**
     * Returns the state.
     *
     * @return The state, not {@code null}.
     */
    public HangState getState()
    {
        return state;
    }

    /**
     * Tells whether the object hangs from a line.
     *
     * @return {@code true} while it hangs, not while it climbs.
     */
    public boolean isHanging()
    {
        return state == HangState.HANGING;
    }

    /**
     * Tells the direction of the climb: down from a line the object stood on to hang from it
     * ({@link HangSystem#descend(long)}), or up onto the line held ({@link HangSystem#climb(long)}).
     *
     * @return {@code true} while climbing down ({@link HangState#CLIMBING}), {@code false} while climbing up, hanging
     *         or free.
     */
    public boolean isDescending()
    {
        return descending;
    }

    /**
     * Returns the kind of the line held, or climbed down to.
     *
     * @return The index of the kind in its system, {@link #NO_KIND} when free.
     */
    public int getKind()
    {
        return kind;
    }

    /**
     * Returns the left end of the line held, or climbed down to.
     *
     * @return The left edge of its first cell, in meters, {@code 0} when free.
     */
    public double getLineMinX()
    {
        return lineMinX;
    }

    /**
     * Returns the right end of the line held, or climbed down to.
     *
     * @return The right edge of its last cell, in meters, {@code 0} when free.
     */
    public double getLineMaxX()
    {
        return lineMaxX;
    }

    /**
     * Returns the height of the line held, or climbed down to.
     *
     * @return The height, in meters, {@code 0} when free.
     */
    public double getLineY()
    {
        return lineY;
    }

    /**
     * Returns the time left before the hands catch again.
     *
     * @return The time, in seconds, {@code 0} once over.
     */
    public double getDelayLeft()
    {
        return delayLeft;
    }

    /**
     * Returns the time left of the climb.
     *
     * @return The time, in seconds, {@code 0} when not climbing.
     */
    public double getClimbLeft()
    {
        return climbLeft;
    }

    /**
     * Returns the vertical center of the cells of the line held.
     *
     * @return The center, in meters.
     */
    double getCellY()
    {
        return cellY;
    }

    /**
     * Returns the width of the cells of the line held.
     *
     * @return The width, in meters.
     */
    double getCellWidth()
    {
        return cellWidth;
    }

    /**
     * Returns the horizontal place of the hands at the end of the climb down.
     *
     * @return The place, in meters, {@code 0} when not climbing down.
     */
    double getDescentX()
    {
        return descentX;
    }

    /**
     * Hangs from a line.
     *
     * @param kind The index of its kind.
     * @param cellY The vertical center of its cells, in meters.
     * @param cellWidth The width of its cells, in meters.
     * @param minX The left end, in meters.
     * @param maxX The right end, in meters.
     * @param y The height, in meters.
     */
    void hang(int kind, double cellY, double cellWidth, double minX, double maxX, double y)
    {
        state = HangState.HANGING;
        this.kind = kind;
        this.cellY = cellY;
        this.cellWidth = cellWidth;
        lineMinX = minX;
        lineMaxX = maxX;
        lineY = y;
        delayLeft = 0.0;
        climbLeft = 0.0;
        descending = false;
        descentX = 0.0;
    }

    /**
     * Sets the ends of the line held.
     *
     * @param minX The left end, in meters.
     * @param maxX The right end, in meters.
     */
    void setSpan(double minX, double maxX)
    {
        lineMinX = minX;
        lineMaxX = maxX;
    }

    /**
     * Starts the climb up onto the line held, for the climb duration.
     */
    void climb()
    {
        state = HangState.CLIMBING;
        climbLeft = climbDuration;
        descending = false;
    }

    /**
     * Starts the climb down from a line stood on, for the climb duration, to hang from it at its end.
     *
     * @param kind The index of its kind.
     * @param cellY The vertical center of its cells, in meters.
     * @param cellWidth The width of its cells, in meters.
     * @param minX The left end, in meters.
     * @param maxX The right end, in meters.
     * @param y The height, in meters.
     * @param handsX The horizontal place of the hands at the end, in meters.
     */
    void descend(int kind, double cellY, double cellWidth, double minX, double maxX, double y, double handsX)
    {
        hang(kind, cellY, cellWidth, minX, maxX, y);
        climb();
        descending = true;
        descentX = handsX;
    }

    /**
     * Lets go of the line: free, the delay started.
     */
    void release()
    {
        land();
        delayLeft = delay;
    }

    /**
     * Becomes free without delay.
     */
    void land()
    {
        state = HangState.FREE;
        kind = NO_KIND;
        cellY = 0.0;
        cellWidth = 0.0;
        lineMinX = 0.0;
        lineMaxX = 0.0;
        lineY = 0.0;
        delayLeft = 0.0;
        climbLeft = 0.0;
        descending = false;
        descentX = 0.0;
    }

    /**
     * Counts a step off the delay.
     *
     * @param stepSeconds The step, in seconds.
     * @param over The time left under which the delay is over, in seconds.
     * @return {@code true} if the delay is over after the step.
     */
    boolean tickDelay(double stepSeconds, double over)
    {
        delayLeft = Math.max(0.0, delayLeft - stepSeconds);
        if (delayLeft <= over)
        {
            delayLeft = 0.0;
        }
        return delayLeft <= 0.0;
    }

    /**
     * Counts a step off the climb.
     *
     * @param stepSeconds The step, in seconds.
     * @param over The time left under which the climb is over, in seconds.
     * @return {@code true} if the climb is over after the step.
     */
    boolean tickClimb(double stepSeconds, double over)
    {
        climbLeft = Math.max(0.0, climbLeft - stepSeconds);
        if (climbLeft <= over)
        {
            climbLeft = 0.0;
        }
        return climbLeft <= 0.0;
    }
}
