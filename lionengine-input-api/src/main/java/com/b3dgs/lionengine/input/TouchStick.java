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
 * An analog stick a game draws on a touch screen: a finger that lands in its zone moves the knob around the center,
 * which gives a value to one or two analog actions (REQ-IN-020, ADR-0551, ADR-0640).
 *
 * <p>
 * Created by {@link TouchAreas#addStick(Action, Action, double, double, double, double)}. The finger is kept from its
 * landing until it is lifted, wherever it goes, and holds no area meanwhile. The center is the one at rest, or the
 * place where the finger lands for a {@linkplain #setFloating(boolean) floating} stick. The value of each axis is the
 * way of the knob over the {@linkplain #setRadius(double) radius}, X to the right and Y down as those of a {@link
 * GamepadAxis}, with a radial dead zone. A finger that lands on an area holds the area, not the stick under it.
 * </p>
 *
 * <p>
 * The stick is one more binding of its actions: the value of largest magnitude wins. It is taken by the same {@link
 * InputState#advance()} as the areas, without a step of delay. Runtime thread; allocates nothing once created.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchStick extends TouchZone
{
    /** Part of the radius around the center where the stick gives {@code 0}. */
    public static final double DEFAULT_DEAD_ZONE = 0.15;

    /** Action of the horizontal axis, {@code null} if none. */
    private final Action horizontal;
    /** Action of the vertical axis, {@code null} if none. */
    private final Action vertical;
    /** Part of the radius where the stick gives {@code 0}. */
    private double deadZone = DEFAULT_DEAD_ZONE;
    /** Whether the center is where the finger lands. */
    private boolean floating;
    /** Whether the center follows the finger. */
    private boolean following;
    /** Whether the vertical value is positive up. */
    private boolean upright;
    /** Way of the finger from the center, in radii (pending state). */
    private double pendingPull;
    /** Way of the finger from the center in the current step, in radii. */
    private double pull;
    /** Horizontal center while held (pending state). */
    private double pendingCenterX;
    /** Vertical center while held (pending state). */
    private double pendingCenterY;
    /** Horizontal way of the knob, in radii (pending state). */
    private double pendingX;
    /** Vertical way of the knob, in radii (pending state). */
    private double pendingY;
    /** Whether the stick is held in the current step. */
    private boolean held;
    /** Horizontal center while held in the current step. */
    private double centerX;
    /** Vertical center while held in the current step. */
    private double centerY;
    /** Horizontal way of the knob in the current step, in radii. */
    private double knobX;
    /** Vertical way of the knob in the current step, in radii. */
    private double knobY;

    /**
     * Creates a stick.
     *
     * @param horizontal The action of the horizontal axis, checked, {@code null} if none.
     * @param vertical The action of the vertical axis, checked, {@code null} if none.
     * @param zone The left edge, top edge, width and height of the zone, checked.
     */
    TouchStick(Action horizontal, Action vertical, double... zone)
    {
        super(zone);
        this.horizontal = horizontal;
        this.vertical = vertical;
    }

    /**
     * Sets the part of the radius around the center where the stick gives {@code 0}: the values grow from {@code 0} at
     * its edge to {@code 1} at the radius. {@link #DEFAULT_DEAD_ZONE} at the creation.
     *
     * @param part The dead zone, in {@code [0, 1)}.
     * @throws IllegalArgumentException If out of range.
     */
    public void setDeadZone(double part)
    {
        if (!(part >= 0.0 && part < 1.0))
        {
            throw new IllegalArgumentException("Dead zone of a stick out of [0, 1): " + part);
        }
        deadZone = part;
    }

    /**
     * Makes the stick float: its center is where the finger lands, so that the zone may be half of the screen. Fixed at
     * the center of the zone at the creation. Taken by the next finger.
     *
     * @param floats {@code true} for the landing, {@code false} for the center of the zone.
     */
    public void setFloating(boolean floats)
    {
        floating = floats;
    }

    /**
     * Makes the center follow a finger that goes past the radius, so that the way back to the other side stays one
     * radius long and the thumb never leaves the stick. Off at the creation.
     *
     * @param follows {@code true} to follow it.
     */
    public void setFollowing(boolean follows)
    {
        following = follows;
    }

    /**
     * Gives the vertical action its positive value up, as a game whose Y axis is up binds its keys, rather than down.
     * Down at the creation.
     *
     * @param up {@code true} for up.
     */
    public void setUpright(boolean up)
    {
        upright = up;
    }

    /**
     * Tells whether the center is where the finger lands.
     *
     * @return {@code true} for a floating stick.
     */
    public boolean isFloating()
    {
        return floating;
    }

    @Override
    public boolean isHeld()
    {
        return held;
    }

    @Override
    public double getCenterX()
    {
        return held ? centerX : getRestX();
    }

    @Override
    public double getCenterY()
    {
        return held ? centerY : getRestY();
    }

    /**
     * Returns how far the finger is from the center in the current step, not bounded by the radius: a game may run or
     * dash when the thumb goes well past it. A center that {@linkplain #setFollowing(boolean) follows} keeps it near
     * {@code 1}.
     *
     * @return The distance, in radii, {@code 0} while the stick is not held.
     */
    public double getPull()
    {
        return pull;
    }

    /**
     * Returns the horizontal position of the knob in the current step, at most the radius away from the center.
     *
     * @return The position, in logical-frame pixels.
     */
    public double getKnobX()
    {
        return getCenterX() + knobX * getRadius();
    }

    /**
     * Returns the vertical position of the knob in the current step, at most the radius away from the center.
     *
     * @return The position, in logical-frame pixels, Y down.
     */
    public double getKnobY()
    {
        return getCenterY() + knobY * getRadius();
    }

    @Override
    void update(PointerPositions positions, boolean usable, int landed)
    {
        if (getPointer() != NONE && !(usable && positions.isPendingTouch(getPointer())))
        {
            setPointer(NONE);
        }
        if (getPointer() == NONE && usable && landed != NONE)
        {
            setPointer(landed);
            pendingCenterX = floating ? positions.getLandingX(landed) : getRestX();
            pendingCenterY = floating ? positions.getLandingY(landed) : getRestY();
        }
        pendingX = 0.0;
        pendingY = 0.0;
        pendingPull = 0.0;
        if (getPointer() != NONE)
        {
            moveKnob(positions.getPendingX(getPointer()), positions.getPendingY(getPointer()));
        }
    }

    /**
     * Moves the knob to the finger, at most the radius away from the center, and the center after it when it follows
     * (pending state).
     *
     * @param fingerX The horizontal position of the finger.
     * @param fingerY The vertical position of the finger.
     */
    private void moveKnob(double fingerX, double fingerY)
    {
        final double radius = getRadius();
        // An axis without action does not move the knob.
        pendingX = horizontal == null ? 0.0 : (fingerX - pendingCenterX) / radius;
        pendingY = vertical == null ? 0.0 : (fingerY - pendingCenterY) / radius;
        pendingPull = Math.hypot(pendingX, pendingY);
        final double way = Math.max(pendingPull, 1.0);
        pendingX /= way;
        pendingY /= way;
        if (following && pendingPull > 1.0)
        {
            pendingCenterX = horizontal == null ? pendingCenterX : fingerX - pendingX * radius;
            pendingCenterY = vertical == null ? pendingCenterY : fingerY - pendingY * radius;
        }
    }

    @Override
    void advance()
    {
        held = getPointer() != NONE;
        centerX = pendingCenterX;
        centerY = pendingCenterY;
        knobX = pendingX;
        knobY = pendingY;
        pull = pendingPull;
    }

    @Override
    void rebind(Bindings next, int[] counts)
    {
        // Its actions are analog: none counts a code held
    }

    @Override
    boolean isDeclared(Bindings bindings)
    {
        final boolean across = horizontal == null || bindings.contains(horizontal);
        return across && (vertical == null || bindings.contains(vertical));
    }

    @Override
    double getValue(int id)
    {
        double value = 0.0;
        if (horizontal != null && horizontal.id() == id)
        {
            value = pendingX;
        }
        else if (vertical != null && vertical.id() == id)
        {
            value = upright ? -pendingY : pendingY;
        }
        final double way = Math.hypot(pendingX, pendingY);
        return way > deadZone ? value / way * (way - deadZone) / (1.0 - deadZone) : 0.0;
    }
}
