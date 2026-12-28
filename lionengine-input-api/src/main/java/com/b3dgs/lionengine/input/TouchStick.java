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
 * An analog stick a game draws on a touch screen: a finger that lands in its zone moves the knob around the center,
 * which gives a value to one or two analog actions (REQ-IN-020, ADR-0551).
 *
 * <p>
 * Created by {@link TouchAreas#addStick(Action, Action, double, double, double, double)}. The finger is kept from its
 * landing until it is lifted, wherever it goes, and holds no area meanwhile. The center is that of the zone, or the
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
public final class TouchStick
{
    /** Part of the radius around the center where the stick gives {@code 0}. */
    public static final double DEFAULT_DEAD_ZONE = 0.15;
    /** No finger. */
    private static final int NONE = -1;
    /** Index of the height in a zone. */
    private static final int ZONE_HEIGHT = 3;

    /** Action of the horizontal axis, {@code null} if none. */
    private final Action horizontal;
    /** Action of the vertical axis, {@code null} if none. */
    private final Action vertical;
    /** Left edge of the zone. */
    private double left;
    /** Top edge of the zone. */
    private double top;
    /** Width of the zone. */
    private double width;
    /** Height of the zone. */
    private double height;
    /** Way of the knob for the value {@code 1}, in pixels. */
    private double radius;
    /** Part of the radius where the stick gives {@code 0}. */
    private double deadZone = DEFAULT_DEAD_ZONE;
    /** Whether the center is where the finger lands. */
    private boolean floating;
    /** Whether the stick alone is on. */
    private boolean shown = true;
    /** Finger kept, {@link #NONE} if none (pending state). */
    private int pointer = NONE;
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
        super();
        this.horizontal = horizontal;
        this.vertical = vertical;
        setZone(zone);
        radius = Math.min(width, height) / 2.0;
    }

    /**
     * Moves the zone, when the layout of the controls changes; the radius stays. Taken by the next {@link
     * InputState#advance()}.
     *
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels, Y down.
     * @param zoneWidth The width, in logical-frame pixels, more than {@code 0}.
     * @param zoneHeight The height, in logical-frame pixels, more than {@code 0}.
     * @throws IllegalArgumentException If the rectangle is empty or not finite.
     */
    public void setBounds(double x, double y, double zoneWidth, double zoneHeight)
    {
        setZone(TouchAreas.createBounds(x, y, zoneWidth, zoneHeight));
    }

    /**
     * Takes a zone.
     *
     * @param zone The left edge, top edge, width and height, checked.
     */
    private void setZone(double... zone)
    {
        left = zone[0];
        top = zone[1];
        width = zone[2];
        height = zone[ZONE_HEIGHT];
    }

    /**
     * Sets the way of the knob that gives the value {@code 1}, half the smaller side of the zone at the creation.
     *
     * @param pixels The radius, in logical-frame pixels, finite, more than {@code 0}.
     * @throws IllegalArgumentException If the radius is not finite, zero or negative.
     */
    public void setRadius(double pixels)
    {
        radius = Checks.positive(pixels, "Stick radius");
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
     * Turns the stick on or off, on when it is added. Taken by the next {@link InputState#advance()}. A stick on is
     * held only while the areas are on ({@link TouchAreas#setEnabled(boolean)}).
     *
     * @param visible {@code true} while the stick is shown.
     */
    public void setEnabled(boolean visible)
    {
        shown = visible;
    }

    /**
     * Tells whether the stick is on.
     *
     * @return {@code true} if on, whether or not the areas are.
     */
    public boolean isEnabled()
    {
        return shown;
    }

    /**
     * Tells whether the center is where the finger lands.
     *
     * @return {@code true} for a floating stick: a game draws one while it is held only.
     */
    public boolean isFloating()
    {
        return floating;
    }

    /**
     * Tells whether a finger holds the stick in the current step, to draw it.
     *
     * @return {@code true} if a finger held it at the last {@link InputState#advance()}.
     */
    public boolean isHeld()
    {
        return held;
    }

    /**
     * Returns the horizontal center of the stick in the current step.
     *
     * @return The center, in logical-frame pixels: that of the zone while the stick is not held.
     */
    public double getCenterX()
    {
        return held ? centerX : left + width / 2.0;
    }

    /**
     * Returns the vertical center of the stick in the current step.
     *
     * @return The center, in logical-frame pixels, Y down: that of the zone while the stick is not held.
     */
    public double getCenterY()
    {
        return held ? centerY : top + height / 2.0;
    }

    /**
     * Returns the horizontal position of the knob in the current step, at most the radius away from the center.
     *
     * @return The position, in logical-frame pixels.
     */
    public double getKnobX()
    {
        return getCenterX() + knobX * radius;
    }

    /**
     * Returns the vertical position of the knob in the current step, at most the radius away from the center.
     *
     * @return The position, in logical-frame pixels, Y down.
     */
    public double getKnobY()
    {
        return getCenterY() + knobY * radius;
    }

    /**
     * Returns the way of the knob that gives the value {@code 1}.
     *
     * @return The radius, in logical-frame pixels.
     */
    public double getRadius()
    {
        return radius;
    }

    /**
     * Tells whether a place is in the zone.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if the stick is on and its zone contains it, the right and bottom edges excluded.
     */
    boolean contains(double x, double y)
    {
        final boolean column = x >= left && x < left + width;
        final boolean row = y >= top && y < top + height;
        return shown && column && row;
    }

    /**
     * Returns the finger kept (pending state).
     *
     * @return The pointer index, negative if none.
     */
    int getPointer()
    {
        return pointer;
    }

    /**
     * Takes a finger that landed, or leaves its own once lifted, and moves the knob (pending state).
     *
     * @param positions The pointers.
     * @param usable Whether the stick can be held.
     * @param landed A finger that landed for the stick, negative if none.
     */
    void update(PointerPositions positions, boolean usable, int landed)
    {
        if (pointer != NONE && !(usable && positions.isPendingTouch(pointer)))
        {
            pointer = NONE;
        }
        if (pointer == NONE && usable && landed != NONE)
        {
            pointer = landed;
            pendingCenterX = floating ? positions.getLandingX(landed) : left + width / 2.0;
            pendingCenterY = floating ? positions.getLandingY(landed) : top + height / 2.0;
        }
        pendingX = 0.0;
        pendingY = 0.0;
        if (pointer != NONE)
        {
            moveKnob(positions);
        }
    }

    /**
     * Moves the knob to the finger, at most the radius away from the center (pending state).
     *
     * @param positions The pointers.
     */
    private void moveKnob(PointerPositions positions)
    {
        final double x = (positions.getPendingX(pointer) - pendingCenterX) / radius;
        final double y = (positions.getPendingY(pointer) - pendingCenterY) / radius;
        // An axis without action does not move the knob.
        pendingX = horizontal == null ? 0.0 : x;
        pendingY = vertical == null ? 0.0 : y;
        final double way = Math.max(Math.hypot(pendingX, pendingY), 1.0);
        pendingX /= way;
        pendingY /= way;
    }

    /**
     * Takes the pending state as that of the step.
     */
    void advance()
    {
        held = pointer != NONE;
        centerX = pendingCenterX;
        centerY = pendingCenterY;
        knobX = pendingX;
        knobY = pendingY;
    }

    /**
     * Tells whether bindings declare the actions of the stick.
     *
     * @param bindings The bindings.
     * @return {@code true} if they do.
     */
    boolean isDeclared(Bindings bindings)
    {
        final boolean across = horizontal == null || bindings.contains(horizontal);
        return across && (vertical == null || bindings.contains(vertical));
    }

    /**
     * Returns the value given to an analog action (pending state).
     *
     * @param id The action id.
     * @return The value in {@code [-1, 1]}, {@code 0} for another action or in the dead zone.
     */
    double getValue(int id)
    {
        double value = 0.0;
        if (horizontal != null && horizontal.id() == id)
        {
            value = pendingX;
        }
        else if (vertical != null && vertical.id() == id)
        {
            value = pendingY;
        }
        final double way = Math.hypot(pendingX, pendingY);
        return way > deadZone ? value / way * (way - deadZone) / (1.0 - deadZone) : 0.0;
    }
}
