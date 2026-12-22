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
package com.b3dgs.lionengine.input;

/**
 * A pinch of two fingers on a touch screen, read from the pointers of an {@link InputState} once per update step: the
 * change of the distance between the two fingers as a scale factor of the step, and their midpoint (REQ-IN-011,
 * ADR-0353, ADR-0465).
 *
 * <p>
 * A pointer takes part while it is {@linkplain InputState#isPointerInside(int) inside} the presented frame: a touch
 * adapter posts a finger inside while it touches the frame and outside once lifted (ADR-0098, ADR-0122), so a finger
 * on the borders around the presented frame takes no part. The caller gives a filter of the pointers that may take
 * part, asked only when a pinch may start, so that a game keeps out the fingers that hold its virtual buttons; {@link
 * #update(InputState)} lets every pointer take part.
 * </p>
 *
 * <p>
 * Each {@link #update(InputState, PointerFilter)}, after {@link InputState#advance()}:
 * </p>
 * <ul>
 * <li>a pinch starts when exactly two pointers inside pass the filter: the two lowest pointer indexes are its fingers,
 * {@link #wasStarted()} is {@code true} for that step and its scale is {@code 1}; three fingers or more that pass the
 * filter start none until only two are left;</li>
 * <li>while both fingers stay inside, {@link #getScale()} is the distance between them over the distance of the last
 * scale given, once the distance changed by at least the dead zone, {@code 1} otherwise: a slow pinch adds up until it
 * passes the dead zone, and the product of the scales of a pinch is its last distance over its first one; a third
 * finger is ignored;</li>
 * <li>the pinch ends at the step one of its fingers is lifted ({@link #wasEnded()}, scale {@code 1}); none starts
 * again before the next step.</li>
 * </ul>
 *
 * <p>
 * Distances are in pixels of the logical frame, as the pointer positions; a distance under {@link #MIN_DISTANCE} is
 * taken as {@link #MIN_DISTANCE}, so two fingers on one pixel give no infinite scale. The gesture knows nothing of a
 * zoom: a game decides what the scale changes and its range. Deterministic: the same pointer positions give the same
 * scales on every platform. A filter kept by the caller (a field, or a lambda that captures nothing) makes a step
 * allocate nothing. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class PinchGesture
{
    /** Change of the distance between the fingers under which the scale stays {@code 1}, in pixels. */
    public static final double DEFAULT_DEAD_ZONE = 2.0;
    /** Smallest distance between the fingers taken into account, in pixels. */
    public static final double MIN_DISTANCE = 1.0;
    /** No pointer. */
    public static final int NONE = -1;

    /** Filter that accepts every pointer. */
    private static final PointerFilter EVERY = pointer -> true;

    /**
     * Checks a dead zone.
     *
     * @param deadZone The dead zone.
     * @return The dead zone.
     * @throws IllegalArgumentException If not finite or negative.
     */
    private static double checkDeadZone(double deadZone)
    {
        if (!Double.isFinite(deadZone) || deadZone < 0.0)
        {
            throw new IllegalArgumentException("Dead zone must be finite and not negative: " + deadZone);
        }
        return deadZone;
    }

    /**
     * Returns the distance between two pointers, at least {@link #MIN_DISTANCE}.
     *
     * @param state The input state.
     * @param a The first pointer.
     * @param b The second pointer.
     * @return The distance, in pixels.
     */
    private static double distance(InputState state, int a, int b)
    {
        final double dx = state.getPointerX(b) - state.getPointerX(a);
        final double dy = state.getPointerY(b) - state.getPointerY(a);
        return Math.max(Math.hypot(dx, dy), MIN_DISTANCE);
    }

    /** Change of the distance under which the scale stays {@code 1}, in pixels. */
    private final double deadZone;
    /** First finger of the pinch, {@link #NONE} when no pinch. */
    private int first = NONE;
    /** Second finger of the pinch, {@link #NONE} when no pinch. */
    private int second = NONE;
    /** Distance of the last scale given, in pixels. */
    private double reference;
    /** Scale of the step. */
    private double scale = 1.0;
    /** Horizontal midpoint of the fingers, in pixels. */
    private double centerX;
    /** Vertical midpoint of the fingers, in pixels. */
    private double centerY;
    /** {@code true} if the pinch started at this step. */
    private boolean started;
    /** {@code true} if the pinch ended at this step. */
    private boolean ended;

    /**
     * Creates a gesture with the {@linkplain #DEFAULT_DEAD_ZONE default dead zone}, no pinch.
     */
    public PinchGesture()
    {
        this(DEFAULT_DEAD_ZONE);
    }

    /**
     * Creates a gesture, no pinch.
     *
     * @param deadZone The change of the distance between the fingers under which the scale stays {@code 1}, in pixels
     *            of the logical frame, finite, {@code 0} or more.
     * @throws IllegalArgumentException If the dead zone is not finite or negative.
     */
    public PinchGesture(double deadZone)
    {
        this.deadZone = checkDeadZone(deadZone);
    }

    /**
     * Reads the pointers of a step, any of which may start a pinch: as {@link #update(InputState, PointerFilter)} with
     * a filter that accepts them all.
     *
     * @param state The input state (never {@code null}).
     * @throws IllegalArgumentException If the state is {@code null}.
     */
    public void update(InputState state)
    {
        update(state, EVERY);
    }

    /**
     * Reads the pointers of a step: starts, follows or ends the pinch. Called once per update step, after
     * {@link InputState#advance()}.
     *
     * @param state The input state (never {@code null}).
     * @param eligible The filter of the pointer indexes that may start a pinch (never {@code null}); asked only when no
     *            pinch runs, for the pointers inside.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void update(InputState state, PointerFilter eligible)
    {
        if (state == null || eligible == null)
        {
            throw new IllegalArgumentException("State and filter must not be null");
        }
        scale = 1.0;
        started = false;
        ended = false;
        if (first != NONE)
        {
            if (state.isPointerInside(first) && state.isPointerInside(second))
            {
                follow(state);
            }
            else
            {
                first = NONE;
                second = NONE;
                ended = true;
            }
        }
        else
        {
            start(state, eligible);
        }
    }

    /**
     * Forgets the pinch, without an end at this step; a pinch may start again at the next update.
     */
    public void reset()
    {
        first = NONE;
        second = NONE;
        scale = 1.0;
        started = false;
        ended = false;
    }

    /**
     * Starts a pinch when exactly two pointers inside pass the filter.
     *
     * @param state The input state.
     * @param eligible The filter.
     */
    private void start(InputState state, PointerFilter eligible)
    {
        int count = 0;
        int a = NONE;
        int b = NONE;
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            if (state.isPointerInside(pointer) && eligible.accept(pointer))
            {
                count++;
                if (a == NONE)
                {
                    a = pointer;
                }
                else if (b == NONE)
                {
                    b = pointer;
                }
            }
        }
        if (count == 2)
        {
            first = a;
            second = b;
            reference = distance(state, a, b);
            center(state);
            started = true;
        }
    }

    /**
     * Follows the two fingers: the scale once the distance changed by the dead zone, and the midpoint.
     *
     * @param state The input state.
     */
    private void follow(InputState state)
    {
        final double now = distance(state, first, second);
        if (Math.abs(now - reference) >= deadZone && Double.compare(now, reference) != 0)
        {
            scale = now / reference;
            reference = now;
        }
        center(state);
    }

    /**
     * Takes the midpoint of the fingers.
     *
     * @param state The input state.
     */
    private void center(InputState state)
    {
        centerX = (state.getPointerX(first) + state.getPointerX(second)) / 2.0;
        centerY = (state.getPointerY(first) + state.getPointerY(second)) / 2.0;
    }

    /**
     * Tells whether a pinch runs at this step, the step it started included.
     *
     * @return {@code true} while two fingers pinch.
     */
    public boolean isActive()
    {
        return first != NONE;
    }

    /**
     * Tells whether the pinch started at this step.
     *
     * @return {@code true} at the step two fingers started it.
     */
    public boolean wasStarted()
    {
        return started;
    }

    /**
     * Tells whether the pinch ended at this step, one of its fingers lifted.
     *
     * @return {@code true} at the step it ended.
     */
    public boolean wasEnded()
    {
        return ended;
    }

    /**
     * Returns the scale of the step: the distance between the fingers over the distance of the last scale given.
     *
     * @return The scale, positive: above {@code 1} when the fingers move apart, under {@code 1} when they come
     *         together, {@code 1} with no pinch, at its start, at its end and under the dead zone.
     */
    public double getScale()
    {
        return scale;
    }

    /**
     * Returns the horizontal midpoint of the fingers, at this step or when the last pinch was last followed.
     *
     * @return The midpoint, in pixels of the logical frame, {@code 0} before any pinch.
     */
    public double getCenterX()
    {
        return centerX;
    }

    /**
     * Returns the vertical midpoint of the fingers, at this step or when the last pinch was last followed.
     *
     * @return The midpoint, in pixels of the logical frame, Y down, {@code 0} before any pinch.
     */
    public double getCenterY()
    {
        return centerY;
    }

    /**
     * Returns the first finger of the pinch.
     *
     * @return The lower pointer index of the two fingers, {@link #NONE} with no pinch.
     */
    public int getFirst()
    {
        return first;
    }

    /**
     * Returns the second finger of the pinch.
     *
     * @return The higher pointer index of the two fingers, {@link #NONE} with no pinch.
     */
    public int getSecond()
    {
        return second;
    }

    /**
     * Returns the dead zone.
     *
     * @return The change of the distance under which the scale stays {@code 1}, in pixels.
     */
    public double getDeadZone()
    {
        return deadZone;
    }
}
