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

import com.b3dgs.lionengine.Checks;

/**
 * What one finger does on a touch screen, read from the pointers of an {@link InputState} once per update step: a tap
 * and how many follow each other, a long press, a drag and its speed, a swipe (REQ-IN-019, ADR-0551).
 *
 * <p>
 * A finger takes part when it lands on the presented frame while no other finger the filter accepts touches. The filter
 * is asked when a finger lands only: {@link TouchAreas#isFree(int)} keeps out those of the on-screen controls. The left
 * button of a mouse is a finger, so a gesture also works on the desktop. Each {@link #update(InputState, PointerFilter,
 * double)}, after {@link InputState#advance()}:
 * </p>
 * <ul>
 * <li>{@link #wasStarted()} at the step the finger lands, {@link #wasEnded()} at the step it is lifted;</li>
 * <li>a drag starts once the finger went farther than the slop from its landing, and lasts until it is lifted:
 * {@link #getMoveX()} and {@link #getMoveY()} are its move in each step, the first one counted from the landing, so
 * that what is dragged stays under the finger;</li>
 * <li>{@link #wasLongPressed()} at the step the finger was down for the long press duration without a drag; a drag may
 * follow, such as that of an item picked up;</li>
 * <li>{@link #wasTapped()} at the step a finger is lifted without a drag nor a long press, a tap shorter than a step
 * included; {@link #getTapCount()} is {@code 2} for a double tap: a tap that lands within {@link #TAP_DELAY} of the
 * last one, near it. The first tap of a double tap is given too, without waiting for the second;</li>
 * <li>{@link #getSwipe()} at the step a drag ends with at least the swipe speed;</li>
 * <li>a second finger cancels the gesture, without an end nor a tap, and leaves both to a {@link PinchGesture}.</li>
 * </ul>
 *
 * <p>
 * Distances are in pixels of the logical frame, Y down. Deterministic: the same pointers and steps give the same
 * gestures on every platform. A step allocates nothing. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchGesture
{
    /** Distance from the landing past which the finger drags, in pixels. */
    public static final double DEFAULT_SLOP = 6.0;
    /** Duration of a long press, in seconds. */
    public static final double DEFAULT_LONG_PRESS = 0.5;
    /** Speed of the finger from which the end of a drag is a swipe, in pixels per second. */
    public static final double DEFAULT_SWIPE_SPEED = 200.0;
    /** Longest time between a tap and the landing of the next one of a double tap, in seconds. */
    public static final double TAP_DELAY = 0.3;
    /** No pointer. */
    public static final int NONE = -1;

    /** Distance between two taps that follow each other, in slops. */
    private static final double TAP_REACH = 4.0;
    /** Time the measured speed takes to follow the finger, in seconds. */
    private static final double SPEED_TIME = 0.04;
    /** Filter that accepts every pointer. */
    private static final PointerFilter EVERY = pointer -> true;

    /** Distance from the landing past which the finger drags, in pixels. */
    private final double slop;
    /** Duration of a long press, in seconds. */
    private final double longPress;
    /** Speed from which the end of a drag is a swipe, in pixels per second. */
    private final double swipeSpeed;
    /** Finger of the gesture, {@link #NONE} if none. */
    private int pointer = NONE;
    /** Horizontal position of the finger. */
    private double x;
    /** Vertical position of the finger. */
    private double y;
    /** Horizontal position of the landing. */
    private double startX;
    /** Vertical position of the landing. */
    private double startY;
    /** Horizontal move of the drag in the step. */
    private double moveX;
    /** Vertical move of the drag in the step. */
    private double moveY;
    /** Horizontal speed of the finger, in pixels per second. */
    private double velocityX;
    /** Vertical speed of the finger, in pixels per second. */
    private double velocityY;
    /** Time the finger is down, in seconds. */
    private double time;
    /** Time since the last tap, in seconds. */
    private double idle;
    /** Number of taps that followed each other, the last one included. */
    private int taps;
    /** Horizontal position of the last tap. */
    private double tapX;
    /** Vertical position of the last tap. */
    private double tapY;
    /** Whether the finger drags. */
    private boolean dragging;
    /** Whether the finger was down for a long press. */
    private boolean pressed;
    /** Whether the gesture started at this step. */
    private boolean started;
    /** Whether the gesture ended at this step. */
    private boolean ended;
    /** Whether a tap ended at this step. */
    private boolean tapped;
    /** Whether the long press was reached at this step. */
    private boolean longPressed;
    /** Swipe of the step. */
    private SwipeDirection swipe = SwipeDirection.NONE;

    /**
     * Creates a gesture with the default slop, long press and swipe speed.
     */
    public TouchGesture()
    {
        this(DEFAULT_SLOP, DEFAULT_LONG_PRESS, DEFAULT_SWIPE_SPEED);
    }

    /**
     * Creates a gesture.
     *
     * @param slop The distance from the landing past which the finger drags, in pixels of the logical frame, finite,
     *            {@code 0} or more.
     * @param longPress The duration of a long press, in seconds, finite, {@code 0} or more.
     * @param swipeSpeed The speed from which the end of a drag is a swipe, in pixels of the logical frame per second,
     *            finite, {@code 0} or more.
     * @throws IllegalArgumentException If an argument is not finite or negative.
     */
    public TouchGesture(double slop, double longPress, double swipeSpeed)
    {
        this.slop = Checks.notNegative(slop, "Slop");
        this.longPress = Checks.notNegative(longPress, "Long press duration");
        this.swipeSpeed = Checks.notNegative(swipeSpeed, "Swipe speed");
    }

    /**
     * Reads the pointers of a step, any of which may take part: as {@link #update(InputState, PointerFilter, double)}
     * with a filter that accepts them all.
     *
     * @param state The input state (never {@code null}).
     * @param stepSeconds The duration of the step, in seconds, finite, {@code 0} or more.
     * @throws IllegalArgumentException If the state is {@code null}, or the duration not finite or negative.
     */
    public void update(InputState state, double stepSeconds)
    {
        update(state, EVERY, stepSeconds);
    }

    /**
     * Reads the pointers of a step. Called once per update step, after {@link InputState#advance()}.
     *
     * @param state The input state (never {@code null}).
     * @param eligible The filter of the pointer indexes that may take part (never {@code null}), asked at the step
     *            they land.
     * @param stepSeconds The duration of the step, in seconds, finite, {@code 0} or more.
     * @throws IllegalArgumentException If an argument is {@code null}, or the duration not finite or negative.
     */
    public void update(InputState state, PointerFilter eligible, double stepSeconds)
    {
        Checks.notNull(state, "State");
        Checks.notNull(eligible, "Filter");
        Checks.notNegative(stepSeconds, "Step duration");
        clear();
        idle += stepSeconds;
        final PointerPositions positions = state.getPositions();
        final int landed = findLanded(positions, eligible);
        if (pointer != NONE)
        {
            follow(positions, stepSeconds);
        }
        if (landed != NONE)
        {
            if (pointer == NONE && isAlone(positions, eligible, landed))
            {
                start(positions, landed, stepSeconds);
            }
            else
            {
                reset();
            }
        }
    }

    /**
     * Forgets the gesture and the last taps, without an end at this step.
     */
    public void reset()
    {
        pointer = NONE;
        taps = 0;
        clear();
    }

    /**
     * Forgets what the last step gave.
     */
    private void clear()
    {
        moveX = 0.0;
        moveY = 0.0;
        started = false;
        ended = false;
        tapped = false;
        longPressed = false;
        swipe = SwipeDirection.NONE;
        if (pointer == NONE)
        {
            dragging = false;
            pressed = false;
        }
    }

    /**
     * Finds a finger that landed at this step.
     *
     * @param positions The pointers.
     * @param eligible The filter.
     * @return The lowest pointer accepted, {@link #NONE} if none.
     */
    private static int findLanded(PointerPositions positions, PointerFilter eligible)
    {
        int found = NONE;
        for (int index = 0; index < InputState.POINTERS && found == NONE; index++)
        {
            if (positions.isLanded(index) && eligible.accept(index))
            {
                found = index;
            }
        }
        return found;
    }

    /**
     * Tells whether no other finger the filter accepts touches.
     *
     * @param positions The pointers.
     * @param eligible The filter.
     * @param landed The finger that landed.
     * @return {@code true} if it is alone.
     */
    private static boolean isAlone(PointerPositions positions, PointerFilter eligible, int landed)
    {
        boolean alone = true;
        for (int index = 0; index < InputState.POINTERS && alone; index++)
        {
            final boolean touch = positions.isTouch(index) || positions.isLanded(index);
            alone = index == landed || !touch || !eligible.accept(index);
        }
        return alone;
    }

    /**
     * Starts a gesture, and ends it when the finger is lifted already.
     *
     * @param positions The pointers.
     * @param landed The finger.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void start(PointerPositions positions, int landed, double stepSeconds)
    {
        pointer = landed;
        startX = positions.getLandingX(landed);
        startY = positions.getLandingY(landed);
        x = startX;
        y = startY;
        velocityX = 0.0;
        velocityY = 0.0;
        time = 0.0;
        dragging = false;
        pressed = false;
        started = true;
        if (idle > TAP_DELAY || Math.hypot(startX - tapX, startY - tapY) > slop * TAP_REACH)
        {
            taps = 0;
        }
        move(positions.getX(landed), positions.getY(landed), stepSeconds);
        if (!positions.isTouch(landed))
        {
            end();
        }
    }

    /**
     * Follows the finger: its move, the long press, and its end once lifted.
     *
     * @param positions The pointers.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void follow(PointerPositions positions, double stepSeconds)
    {
        time += stepSeconds;
        // One that landed again was lifted where it was, and the pointer is at its new place.
        final boolean again = positions.isLanded(pointer);
        if (again || !positions.isTouch(pointer))
        {
            final double nextX = positions.getX(pointer);
            final double nextY = positions.getY(pointer);
            // A finger lifted where it was did not slow down.
            if (!again && (Double.compare(nextX, x) != 0 || Double.compare(nextY, y) != 0))
            {
                move(nextX, nextY, stepSeconds);
            }
            end();
        }
        else
        {
            move(positions.getX(pointer), positions.getY(pointer), stepSeconds);
            hold();
        }
    }

    /**
     * Gives the long press, once the finger was down long enough without a drag.
     */
    private void hold()
    {
        if (!dragging && !pressed && time >= longPress)
        {
            pressed = true;
            longPressed = true;
        }
    }

    /**
     * Moves the finger.
     *
     * @param nextX The horizontal position.
     * @param nextY The vertical position.
     * @param stepSeconds The duration of the step, in seconds.
     */
    private void move(double nextX, double nextY, double stepSeconds)
    {
        if (stepSeconds > 0.0)
        {
            final double part = stepSeconds / (stepSeconds + SPEED_TIME);
            velocityX += ((nextX - x) / stepSeconds - velocityX) * part;
            velocityY += ((nextY - y) / stepSeconds - velocityY) * part;
        }
        if (dragging)
        {
            moveX = nextX - x;
            moveY = nextY - y;
        }
        else if (Math.hypot(nextX - startX, nextY - startY) > slop)
        {
            dragging = true;
            moveX = nextX - startX;
            moveY = nextY - startY;
        }
        x = nextX;
        y = nextY;
    }

    /**
     * Ends the gesture at this step: a swipe, a tap, or neither.
     */
    private void end()
    {
        ended = true;
        pointer = NONE;
        if (dragging)
        {
            taps = 0;
            if (Math.hypot(velocityX, velocityY) >= swipeSpeed)
            {
                swipe = findDirection();
            }
        }
        else if (pressed)
        {
            taps = 0;
        }
        else
        {
            tapped = true;
            taps++;
            idle = 0.0;
            tapX = startX;
            tapY = startY;
        }
    }

    /**
     * Finds the side the finger goes to.
     *
     * @return The nearest of the four sides.
     */
    private SwipeDirection findDirection()
    {
        final SwipeDirection direction;
        if (Math.abs(velocityX) >= Math.abs(velocityY))
        {
            direction = velocityX < 0.0 ? SwipeDirection.LEFT : SwipeDirection.RIGHT;
        }
        else
        {
            direction = velocityY < 0.0 ? SwipeDirection.UP : SwipeDirection.DOWN;
        }
        return direction;
    }

    /**
     * Tells whether a finger is down in this gesture.
     *
     * @return {@code true} from the step it lands until the one before it is lifted.
     */
    public boolean isActive()
    {
        return pointer != NONE;
    }

    /**
     * Returns the finger of the gesture.
     *
     * @return The pointer index, {@link #NONE} if none is down.
     */
    public int getPointer()
    {
        return pointer;
    }

    /**
     * Tells whether a finger landed at this step.
     *
     * @return {@code true} at the step the gesture started.
     */
    public boolean wasStarted()
    {
        return started;
    }

    /**
     * Tells whether the finger was lifted at this step.
     *
     * @return {@code true} at the step the gesture ended, {@code false} if a second finger cancelled it.
     */
    public boolean wasEnded()
    {
        return ended;
    }

    /**
     * Tells whether a tap ended at this step.
     *
     * @return {@code true} if so, at {@link #getStartX()} and {@link #getStartY()}.
     */
    public boolean wasTapped()
    {
        return tapped;
    }

    /**
     * Returns the number of taps that followed each other.
     *
     * @return The number of the tap of this step, {@code 1} for a single one, {@code 0} without a tap at this step.
     */
    public int getTapCount()
    {
        return tapped ? taps : 0;
    }

    /**
     * Tells whether the finger was down for the long press duration at this step.
     *
     * @return {@code true} at this one step, the finger being still down.
     */
    public boolean wasLongPressed()
    {
        return longPressed;
    }

    /**
     * Tells whether the finger drags, or was lifted from a drag at this step.
     *
     * @return {@code true} once the finger went farther than the slop, until the step it is lifted, included.
     */
    public boolean isDragging()
    {
        return dragging;
    }

    /**
     * Returns the horizontal move of the drag in the step.
     *
     * @return The move, in pixels of the logical frame, {@code 0} without a drag.
     */
    public double getMoveX()
    {
        return moveX;
    }

    /**
     * Returns the vertical move of the drag in the step.
     *
     * @return The move, in pixels of the logical frame, Y down, {@code 0} without a drag.
     */
    public double getMoveY()
    {
        return moveY;
    }

    /**
     * Returns the swipe that ended at this step.
     *
     * @return The direction, {@link SwipeDirection#NONE} if none.
     */
    public SwipeDirection getSwipe()
    {
        return swipe;
    }

    /**
     * Returns the horizontal speed of the finger, smoothed over the last steps: at the end of a drag, that of a view
     * that goes on by itself.
     *
     * @return The speed, in pixels of the logical frame per second, that of the last gesture once ended.
     */
    public double getVelocityX()
    {
        return velocityX;
    }

    /**
     * Returns the vertical speed of the finger, smoothed over the last steps.
     *
     * @return The speed, in pixels of the logical frame per second, Y down, that of the last gesture once ended.
     */
    public double getVelocityY()
    {
        return velocityY;
    }

    /**
     * Returns the horizontal position of the finger.
     *
     * @return The position, in pixels of the logical frame, that of the last gesture once ended.
     */
    public double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position of the finger.
     *
     * @return The position, in pixels of the logical frame, Y down, that of the last gesture once ended.
     */
    public double getY()
    {
        return y;
    }

    /**
     * Returns the horizontal position where the finger landed.
     *
     * @return The position, in pixels of the logical frame, that of the last gesture once ended.
     */
    public double getStartX()
    {
        return startX;
    }

    /**
     * Returns the vertical position where the finger landed.
     *
     * @return The position, in pixels of the logical frame, Y down, that of the last gesture once ended.
     */
    public double getStartY()
    {
        return startY;
    }
}
