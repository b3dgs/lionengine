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
package com.b3dgs.lionengine.showcase.hollow.app;

/**
 * The finger that aims, turned into the presses of the inventory screen when played by touch (ADR-0184).
 *
 * <p>
 * A finger that touches down where the screen takes it (over a visible panel, or anywhere while a thing is held)
 * presses nothing at once: lifted without moving, it is a primary press where it touched down (take, put, throw,
 * press a button, or describe in the inspect mode); held still {@value #LONG_PRESS} s, it is a secondary press there
 * (use); moved more than {@value #SLOP} pixels first, it takes what lies where it touched down, carries it and puts
 * it down where it is lifted. While it waits, the screen sees it as a pointer, which shows the description of the
 * thing under it outside the inspect mode. A finger that touches down elsewhere belongs to the hunt, which swings
 * toward it while it is held. With no finger, the screen sees no pointer, unless a thing is held: it stays drawn where
 * the last finger was lifted.
 * </p>
 */
final class TouchGesture
{
    /** Time a still finger is held for a secondary press, in seconds. */
    static final double LONG_PRESS = 0.5;
    /** Move of a finger that turns a press into a carry, in pixels. */
    static final double SLOP = 10.0;

    /** The state of the finger. */
    private State state = State.IDLE;
    /** Where the finger touched down, in pixels. */
    private double downX;
    /** Where the finger touched down, in pixels. */
    private double downY;
    /** Where the finger was last, in pixels. */
    private double lastX;
    /** Where the finger was last, in pixels. */
    private double lastY;
    /** Time the finger has been held, in seconds. */
    private double held;
    /** The pointer the screen sees at this step, in pixels. */
    private double x;
    /** The pointer the screen sees at this step, in pixels. */
    private double y;
    /** {@code true} if the screen sees a pointer inside the frame at this step. */
    private boolean inside;
    /** {@code true} for a primary press at this step. */
    private boolean primary;
    /** {@code true} for a secondary press at this step. */
    private boolean secondary;

    /**
     * Creates the gesture, no finger down.
     */
    TouchGesture()
    {
        super();
    }

    /**
     * Forgets the finger: a new hunt, or the backpack closed.
     */
    void reset()
    {
        state = State.IDLE;
        primary = false;
        secondary = false;
        inside = false;
    }

    /**
     * Reads the finger that aims for a step, before the screen is updated.
     *
     * @param controls The controls.
     * @param holding {@code true} if a thing is held.
     * @param seconds The step, in seconds.
     */
    void step(Controls controls, boolean holding, double seconds)
    {
        primary = false;
        secondary = false;
        final boolean down = controls.isPointerDown();
        final double fingerX = controls.getPointerX();
        final double fingerY = controls.getPointerY();
        if (controls.wasPointerPressed())
        {
            state = State.DOWN;
            downX = fingerX;
            downY = fingerY;
            held = 0.0;
            see(fingerX, fingerY, true);
        }
        else if (state == State.PENDING)
        {
            pending(down, fingerX, fingerY, seconds);
        }
        else if (state == State.CARRY && !down)
        {
            primary = true;
            state = State.IDLE;
            see(lastX, lastY, true);
        }
        else if (down)
        {
            see(fingerX, fingerY, true);
        }
        else
        {
            state = State.IDLE;
            see(lastX, lastY, holding);
        }
        if (down)
        {
            lastX = fingerX;
            lastY = fingerY;
        }
    }

    /**
     * Reads a finger of the screen waiting for its press.
     *
     * @param down {@code true} while the finger is on the frame.
     * @param fingerX The horizontal position of the finger, in pixels.
     * @param fingerY The vertical position of the finger, in pixels.
     * @param seconds The step, in seconds.
     */
    private void pending(boolean down, double fingerX, double fingerY, double seconds)
    {
        held += seconds;
        if (!down)
        {
            primary = true;
            state = State.IDLE;
            see(downX, downY, true);
        }
        else if (Math.hypot(fingerX - downX, fingerY - downY) > SLOP)
        {
            primary = true;
            state = State.PICKING;
            see(downX, downY, true);
        }
        else if (held >= LONG_PRESS)
        {
            secondary = true;
            state = State.DONE;
            see(downX, downY, true);
        }
        else
        {
            see(fingerX, fingerY, true);
        }
    }

    /**
     * Sets the pointer the screen sees.
     *
     * @param seenX The horizontal position, in pixels.
     * @param seenY The vertical position, in pixels.
     * @param seen {@code true} if inside the frame.
     */
    private void see(double seenX, double seenY, boolean seen)
    {
        x = seenX;
        y = seenY;
        inside = seen;
    }

    /**
     * Takes the answer of the screen after its update: a finger that touched down belongs to the screen if it was
     * over a panel or a thing is held, and a carry goes on if something was taken.
     *
     * @param over {@code true} if the screen took the pointer.
     * @param holding {@code true} if a thing is held after the update.
     */
    void settle(boolean over, boolean holding)
    {
        if (state == State.DOWN)
        {
            state = over ? State.PENDING : State.WORLD;
        }
        else if (state == State.PICKING)
        {
            state = holding ? State.CARRY : State.DONE;
        }
    }

    /**
     * Tells whether the finger belongs to the screen.
     *
     * @return {@code true} while a finger of the screen is down.
     */
    boolean isScreen()
    {
        return state != State.IDLE && state != State.WORLD;
    }

    /**
     * Returns the pointer the screen sees.
     *
     * @return The horizontal position, in pixels.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the pointer the screen sees.
     *
     * @return The vertical position, in pixels, Y down.
     */
    double getY()
    {
        return y;
    }

    /**
     * Tells whether the screen sees a pointer.
     *
     * @return {@code true} if inside the frame.
     */
    boolean isInside()
    {
        return inside;
    }

    /**
     * Tells whether the step is a primary press.
     *
     * @return {@code true} for a primary press.
     */
    boolean isPrimary()
    {
        return primary;
    }

    /**
     * Tells whether the step is a secondary press.
     *
     * @return {@code true} for a secondary press.
     */
    boolean isSecondary()
    {
        return secondary;
    }

    /**
     * The states of the finger.
     */
    private enum State
    {
        /** No finger, or the press it made is done. */
        IDLE,
        /** The finger touched down: the screen tells whether it takes it. */
        DOWN,
        /** A finger of the screen, waiting to be lifted, held or moved. */
        PENDING,
        /** A carry pressed where the finger touched down: the screen tells whether something was taken. */
        PICKING,
        /** A thing carried by the finger. */
        CARRY,
        /** A finger of the hunt. */
        WORLD,
        /** A finger of the screen whose press is done, until it is lifted. */
        DONE
    }
}
