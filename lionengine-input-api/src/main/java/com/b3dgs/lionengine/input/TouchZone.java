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
 * A control of a touch screen that keeps the finger that lands in its zone until it is lifted, wherever it goes: a
 * {@link TouchStick} or a {@link TouchSlide} of the {@link TouchAreas} (REQ-IN-020, REQ-IN-022, ADR-0551, ADR-0640).
 *
 * <p>
 * The zone is where a finger may land, as large as the thumb needs, up to half of the screen and the borders beside the
 * frame ({@link TouchAreas#setBorders(boolean)}). The control is drawn around its center, which is at rest in the
 * middle of the zone or where {@link #setRest(double, double)} puts it. Runtime thread; allocates nothing once created.
 * </p>
 *
 * @since 11.0.0
 */
public abstract sealed class TouchZone permits TouchStick, TouchSlide
{
    /** No finger. */
    static final int NONE = -1;
    /** Index of the height in a zone. */
    private static final int ZONE_HEIGHT = 3;

    /** Left edge of the zone. */
    private double left;
    /** Top edge of the zone. */
    private double top;
    /** Width of the zone. */
    private double width;
    /** Height of the zone. */
    private double height;
    /** Horizontal center at rest. */
    private double restX;
    /** Vertical center at rest. */
    private double restY;
    /** Whether the game chose the center at rest. */
    private boolean placed;
    /** Radius, in pixels. */
    private double radius;
    /** Whether the control alone is on. */
    private boolean shown = true;
    /** Finger kept, {@link #NONE} if none (pending state). */
    private int pointer = NONE;

    /**
     * Creates a control.
     *
     * @param zone The left edge, the top edge, the width and the height of the zone, valid.
     */
    TouchZone(double... zone)
    {
        super();
        setZone(zone);
        radius = Math.min(width, height) / 2.0;
    }

    /**
     * Moves the zone, when the layout of the controls changes, and puts the center at rest in its middle; the radius
     * stays. Taken by the next {@link InputState#advance()}.
     *
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param zoneWidth The width, in logical-frame pixels, positive.
     * @param zoneHeight The height, in logical-frame pixels, positive.
     * @throws IllegalArgumentException If the rectangle is empty or not finite.
     */
    public final void setBounds(double x, double y, double zoneWidth, double zoneHeight)
    {
        setZone(TouchAreas.createBounds(x, y, zoneWidth, zoneHeight));
    }

    /**
     * Takes a zone.
     *
     * @param zone The left edge, the top edge, the width and the height, valid.
     */
    private void setZone(double... zone)
    {
        left = zone[0];
        top = zone[1];
        width = zone[2];
        height = zone[ZONE_HEIGHT];
        restX = left + width / 2.0;
        restY = top + height / 2.0;
        placed = false;
    }

    /**
     * Sets the center while no finger holds the control, where it is drawn to show the player where it is: the middle
     * of the zone at the creation.
     *
     * @param x The horizontal position, in logical-frame pixels, finite.
     * @param y The vertical position, in logical-frame pixels, finite.
     * @throws IllegalArgumentException If a position is not finite.
     */
    public final void setRest(double x, double y)
    {
        Checks.finite(x, y, "Rest center");
        restX = x;
        restY = y;
        placed = true;
    }

    /**
     * Tells whether the game chose the center at rest since the zone last changed: a floating stick is then drawn there
     * while no finger holds it.
     *
     * @return {@code true} after {@link #setRest(double, double)}.
     */
    public final boolean isPlaced()
    {
        return placed;
    }

    /**
     * Sets the radius, half the smaller side of the zone at the creation: the way of the knob of a stick that gives the
     * value {@code 1}, the size a slide is drawn at.
     *
     * @param pixels The radius, in logical-frame pixels, finite and positive.
     * @throws IllegalArgumentException If the radius is not finite or not positive.
     */
    public final void setRadius(double pixels)
    {
        radius = Checks.positive(pixels, "Radius");
    }

    /**
     * Turns the control on or off, on when it is added. Taken by the next {@link InputState#advance()}. A control on is
     * held only while the areas are on ({@link TouchAreas#setEnabled(boolean)}).
     *
     * @param visible {@code true} to turn it on.
     */
    public final void setEnabled(boolean visible)
    {
        shown = visible;
    }

    /**
     * Tells whether the control is on.
     *
     * @return {@code true} if on.
     */
    public final boolean isEnabled()
    {
        return shown;
    }

    /**
     * Returns the radius.
     *
     * @return The radius, in logical-frame pixels.
     */
    public final double getRadius()
    {
        return radius;
    }

    /**
     * Returns the horizontal center at rest.
     *
     * @return The position, in logical-frame pixels.
     */
    final double getRestX()
    {
        return restX;
    }

    /**
     * Returns the vertical center at rest.
     *
     * @return The position, in logical-frame pixels.
     */
    final double getRestY()
    {
        return restY;
    }

    /**
     * Tells whether a place is in the zone of the control on.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if the control is on and the place in its zone.
     */
    final boolean contains(double x, double y)
    {
        final boolean column = x >= left && x < left + width;
        final boolean row = y >= top && y < top + height;
        return shown && column && row;
    }

    /**
     * Returns the finger kept (pending state).
     *
     * @return The pointer, {@link #NONE} if none.
     */
    final int getPointer()
    {
        return pointer;
    }

    /**
     * Keeps a finger, or none (pending state).
     *
     * @param kept The pointer, {@link #NONE} for none.
     */
    final void setPointer(int kept)
    {
        pointer = kept;
    }

    /**
     * Tells whether a finger holds the control in the current step, to draw it.
     *
     * @return {@code true} if held.
     */
    public abstract boolean isHeld();

    /**
     * Returns the horizontal center of the control in the current step.
     *
     * @return The position, in logical-frame pixels.
     */
    public abstract double getCenterX();

    /**
     * Returns the vertical center of the control in the current step.
     *
     * @return The position, in logical-frame pixels.
     */
    public abstract double getCenterY();

    /**
     * Takes a finger that landed, or leaves its own once lifted, and follows it (pending state).
     *
     * @param positions The pointers.
     * @param usable {@code true} if the control may be held: it is on, and so are the areas, and the bindings declare
     *            its actions.
     * @param landed The finger that landed in the zone, {@link #NONE} if none.
     */
    abstract void update(PointerPositions positions, boolean usable, int landed);

    /**
     * Takes the pending state as that of the step.
     */
    abstract void advance();

    /**
     * Tells whether bindings declare the actions of the control.
     *
     * @param bindings The bindings.
     * @return {@code true} if they declare them all.
     */
    abstract boolean isDeclared(Bindings bindings);

    /**
     * Returns what the control gives an analog action (pending state).
     *
     * @param id The action id.
     * @return The value in {@code [-1, 1]}, {@code 0} if it does not play it.
     */
    abstract double getValue(int id);

    /**
     * Follows other bindings: an action held stays held while they declare it.
     *
     * @param next The new bindings.
     * @param counts The number of codes held by action id under the new bindings, to which the control held is added.
     */
    abstract void rebind(Bindings next, int[] counts);
}
