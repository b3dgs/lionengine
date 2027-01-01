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
 * A large button of a touch screen that also slides: a finger that lands in its zone holds the action of the press, and
 * the action of a direction once it slides that way, so that one thumb plays several actions without looking for
 * several buttons (REQ-IN-022, ADR-0640).
 *
 * <p>
 * Created by {@link TouchAreas#addSlide(Action, double, double, double, double)}. {@link #setAction(SwipeDirection,
 * Action)} gives an action to a direction; the others keep what is held. The finger is kept from its landing until it
 * is lifted, wherever it goes, and holds no area meanwhile. A direction is taken once the finger went the {@linkplain
 * #setDistance(double) distance} that way: the press is released and the action of the direction held until the finger
 * slides another way or is lifted. The start of a slide follows the finger, so that the way back is as short.
 * </p>
 *
 * <p>
 * The press is held from the landing. With a {@linkplain #setPressDelay(int) delay} it waits for that many steps
 * without a slide, and a finger lifted before is a press of one step: a slide then never presses first. An action is
 * always down in one step at least, even for a tap shorter than a step. Another finger that lands in the zone takes the
 * control from the first one and presses again, so that two thumbs may tap in turn.
 * </p>
 *
 * <p>
 * The actions are digital, or analog ones that get {@code 1}. They are taken by the same {@link InputState#advance()}
 * as the areas. Runtime thread; allocates nothing once created.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchSlide extends TouchZone
{
    /** Way of the finger that takes a direction, in logical-frame pixels. */
    public static final double DEFAULT_DISTANCE = 16.0;
    /** Farthest start of a slide behind the finger, in distances: more than a diagonal needs. */
    private static final double TRAIL = 1.5;
    /** Number of directions, the press included. */
    private static final int DIRECTIONS = SwipeDirection.values().length;

    /** Name of a direction in the messages. */
    private static final String DIRECTION_NAME = "Direction";

    /** State whose actions are held. */
    private final InputState state;
    /** Action of the press and of each direction, {@code null} if none. */
    private final Action[] actions = new Action[DIRECTIONS];
    /** Way of the finger that takes a direction. */
    private double distance = DEFAULT_DISTANCE;
    /** Number of steps the press waits for. */
    private int pressDelay;
    /** Number of steps since the landing. */
    private int steps;
    /** Horizontal start of the slide (pending state). */
    private double anchorX;
    /** Vertical start of the slide (pending state). */
    private double anchorY;
    /** What the finger does, {@code null} while none or while the press waits (pending state). */
    private SwipeDirection pending;
    /** Whether no step has seen what the finger does yet. */
    private boolean fresh;
    /** Whether the finger is lifted and what it did ends after the next step. */
    private boolean lifted;
    /** Whether a finger holds the control in the current step. */
    private boolean held;
    /** What the finger does in the current step, {@code null} if nothing. */
    private SwipeDirection direction;

    /**
     * Creates a slide.
     *
     * @param state The state whose actions are held.
     * @param press The action of the press, {@code null} if none.
     * @param zone The left edge, the top edge, the width and the height of the zone, valid.
     */
    TouchSlide(InputState state, Action press, double... zone)
    {
        super(zone);
        this.state = state;
        actions[SwipeDirection.NONE.ordinal()] = press;
    }

    /**
     * Gives an action to a direction, or to the press.
     *
     * @param way The direction, {@link SwipeDirection#NONE} for the press (never {@code null}).
     * @param action The action, {@code null} for none.
     * @throws IllegalArgumentException If the direction is {@code null}, or the action not declared by the bindings of
     *             the state.
     */
    public void setAction(SwipeDirection way, Action action)
    {
        Checks.notNull(way, DIRECTION_NAME);
        if (action != null)
        {
            ActionChecks.checkDeclared(state.getBindings(), action);
        }
        drop();
        actions[way.ordinal()] = action;
    }

    /**
     * Returns the action of a direction, to draw its mark.
     *
     * @param way The direction, {@link SwipeDirection#NONE} for the press (never {@code null}).
     * @return The action, {@code null} if none.
     */
    public Action getAction(SwipeDirection way)
    {
        return actions[Checks.notNull(way, DIRECTION_NAME).ordinal()];
    }

    /**
     * Sets the way of the finger that takes a direction, {@link #DEFAULT_DISTANCE} at the creation: about 3 millimeters
     * of the screen.
     *
     * @param pixels The distance, in logical-frame pixels, finite and positive.
     * @throws IllegalArgumentException If the distance is not finite or not positive.
     */
    public void setDistance(double pixels)
    {
        distance = Checks.positive(pixels, "Slide distance");
    }

    /**
     * Sets how long the press waits for a slide, {@code 0} at the creation: the press is held from the landing.
     *
     * @param count The number of steps, {@code 0} or more.
     * @throws IllegalArgumentException If negative.
     */
    public void setPressDelay(int count)
    {
        Checks.notNegative(count, "Press delay");
        pressDelay = count;
    }

    @Override
    public boolean isHeld()
    {
        return held;
    }

    /**
     * Tells what the finger does in the current step.
     *
     * @param way The direction, {@link SwipeDirection#NONE} for the press.
     * @return {@code true} if its action is held.
     */
    public boolean isHeld(SwipeDirection way)
    {
        return direction == way && way != null;
    }

    @Override
    public double getCenterX()
    {
        return getRestX();
    }

    @Override
    public double getCenterY()
    {
        return getRestY();
    }

    @Override
    void update(PointerPositions positions, boolean usable, int landed)
    {
        if (!usable)
        {
            drop();
        }
        else
        {
            final int kept = getPointer();
            if (kept != NONE && landed != kept && !positions.isPendingTouch(kept))
            {
                lift();
            }
            if (landed != NONE && landed != kept)
            {
                land(positions, landed);
            }
            if (getPointer() != NONE)
            {
                follow(positions);
            }
        }
    }

    /**
     * Takes a finger that landed.
     *
     * @param positions The pointers.
     * @param landed The finger.
     */
    private void land(PointerPositions positions, int landed)
    {
        free();
        setPointer(landed);
        anchorX = positions.getLandingX(landed);
        anchorY = positions.getLandingY(landed);
        steps = 0;
    }

    /**
     * Follows the finger: the press once its delay is over, a slide.
     *
     * @param positions The pointers.
     */
    private void follow(PointerPositions positions)
    {
        final int kept = getPointer();
        slide(positions.getPendingX(kept), positions.getPendingY(kept));
        if (pending == null && steps >= pressDelay)
        {
            hold(SwipeDirection.NONE);
        }
        if (!positions.isPendingTouch(kept))
        {
            lift();
        }
    }

    /**
     * Takes the direction of a finger that slid far enough, and pulls the start of the slide after it.
     *
     * @param x The horizontal position of the finger.
     * @param y The vertical position of the finger.
     */
    private void slide(double x, double y)
    {
        final double moveX = x - anchorX;
        final double moveY = y - anchorY;
        if (Math.max(Math.abs(moveX), Math.abs(moveY)) >= distance)
        {
            final SwipeDirection way = SwipeDirection.toward(moveX, moveY);
            if (way != pending && actions[way.ordinal()] != null)
            {
                free();
                hold(way);
            }
        }
        final double away = Math.hypot(moveX, moveY);
        final double trail = distance * TRAIL;
        if (away > trail)
        {
            anchorX += moveX * (1.0 - trail / away);
            anchorY += moveY * (1.0 - trail / away);
        }
    }

    /**
     * Leaves the finger lifted: what it did ends, after a step has seen it.
     */
    private void lift()
    {
        setPointer(NONE);
        if (pending == null)
        {
            hold(SwipeDirection.NONE);
        }
        if (fresh)
        {
            lifted = true;
        }
        else
        {
            free();
        }
    }

    /**
     * Holds the action of the press or of a direction.
     *
     * @param way The direction.
     */
    private void hold(SwipeDirection way)
    {
        pending = way;
        fresh = true;
        final Action action = actions[way.ordinal()];
        if (action != null && action.kind() == ActionKind.DIGITAL)
        {
            state.hold(action.id());
        }
    }

    /**
     * Releases the action held.
     */
    private void free()
    {
        if (pending != null)
        {
            final Action action = actions[pending.ordinal()];
            if (action != null && action.kind() == ActionKind.DIGITAL)
            {
                state.free(action.id());
            }
        }
        pending = null;
        fresh = false;
        lifted = false;
    }

    /**
     * Forgets the finger and releases the action held.
     */
    private void drop()
    {
        setPointer(NONE);
        free();
    }

    @Override
    void advance()
    {
        held = getPointer() != NONE || lifted;
        direction = pending;
        fresh = false;
        steps++;
        if (lifted)
        {
            free();
        }
    }

    @Override
    boolean isDeclared(Bindings bindings)
    {
        boolean declared = true;
        for (final Action action : actions)
        {
            declared &= action == null || bindings.contains(action);
        }
        return declared;
    }

    @Override
    double getValue(int id)
    {
        final Action action = pending == null ? null : actions[pending.ordinal()];
        return action != null && action.id() == id && action.kind() == ActionKind.ANALOG ? 1.0 : 0.0;
    }

    @Override
    void rebind(Bindings next, int[] counts)
    {
        final Action action = pending == null ? null : actions[pending.ordinal()];
        if (action != null && action.kind() == ActionKind.DIGITAL)
        {
            if (isDeclared(next))
            {
                counts[action.id()]++;
            }
            else
            {
                pending = null;
                lifted = false;
                setPointer(NONE);
            }
        }
    }
}
