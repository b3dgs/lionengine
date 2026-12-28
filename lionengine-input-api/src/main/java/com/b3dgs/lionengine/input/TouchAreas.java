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

import java.util.Arrays;

/**
 * The controls a game draws on a touch screen: rectangles of the logical frame, each held while a finger is on it and
 * bound to an action of an {@link InputState}, and sticks (REQ-IN-005, REQ-IN-014, REQ-IN-020, ADR-0472, ADR-0551).
 *
 * <p>
 * One per state ({@link InputState#getTouchAreas()}). The game adds its areas once, in logical-frame pixels, then only
 * reads its actions: an area is one more held code of its action, beside the keys and the gamepads. {@link
 * #add(Action, double, double, double, double)} holds a digital action, or gives {@code 1} to an analog one, {@link
 * #addNegative(Action, double, double, double, double)} gives {@code -1}; the areas held on one analog action are added
 * up, so left and right together give {@code 0}, and their sum counts as one binding. The drawing stays in the game,
 * from the rectangles and {@link #isHeld(int)}, or is that of {@code TouchControls} of the module {@code ui}.
 * </p>
 *
 * <p>
 * {@link #addStick(Action, Action, double, double, double, double)} adds an analog stick, which keeps the finger that
 * lands in its zone. A finger on a control should not also play the game under it: {@link #isFree(int)} is the filter
 * to give to a {@link TouchGesture} or a {@link PinchGesture}.
 * </p>
 *
 * <p>
 * Every pointer inside the presented frame counts ({@link InputState#POINTERS}), so several fingers hold several areas
 * and a finger that slides from one to the next leaves the first and holds the second. The areas are taken by the same
 * {@link InputState#advance()} as the positions of the pointers, without a step of delay, and a tap shorter than a step
 * gives the pressed and the released edges. A left or top edge belongs to its area, a right or bottom one does not.
 * </p>
 *
 * <p>
 * The areas are off at the creation: a mouse is a pointer inside the frame too, button pressed or not. The game turns
 * them on when it is played by touch ({@link #setEnabled(boolean)}), and off while a gamepad plays for example; one
 * area alone is turned off while its control is not shown ({@link #setEnabled(int, boolean)}). An area turned off, or
 * bound to an action the current bindings do not declare, is released.
 * </p>
 *
 * <p>
 * Runtime thread; allocates only when an area is added.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchAreas
{
    /** Index of no area. */
    public static final int NONE = -1;

    /** Index of the height in a rectangle, after the left edge, the top edge and the width. */
    private static final int HEIGHT = 3;
    /** Number of areas the tables grow by. */
    private static final int CAPACITY = 8;
    /** End of the messages of an index out of range. */
    private static final String ERROR_END = "): ";

    /** State whose actions are held. */
    private final InputState state;
    /** Action of each area. */
    private Action[] actions = new Action[CAPACITY];
    /** Value each area gives while held, {@code -1} or {@code 1}. */
    private int[] signs = new int[CAPACITY];
    /** Left edge, top edge, width and height of each area, in logical-frame pixels. */
    private double[][] bounds = new double[CAPACITY][];
    /** Whether each area alone is on. */
    private boolean[] shown = new boolean[CAPACITY];
    /** Whether each area is held (pending state). */
    private boolean[] pending = new boolean[CAPACITY];
    /** Whether each area is held in the current step. */
    private boolean[] held = new boolean[CAPACITY];
    /** Sticks. */
    private TouchStick[] sticks = new TouchStick[0];
    /** Number of areas. */
    private int count;
    /** Whether the areas are on. */
    private boolean enabled;

    /**
     * Creates the areas of a state, none and off.
     *
     * @param state The state.
     */
    TouchAreas(InputState state)
    {
        this.state = state;
    }

    /**
     * Adds an area that holds a digital action, or gives {@code 1} to an analog one, while a finger is on it.
     *
     * @param action An action of the bindings of the state.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels, Y down.
     * @param width The width, in logical-frame pixels, more than {@code 0}.
     * @param height The height, in logical-frame pixels, more than {@code 0}.
     * @return The index of the area, from {@code 0} in the order of the additions.
     * @throws IllegalArgumentException If the action is {@code null} or not declared in the bindings, or the rectangle
     *             is empty or not finite.
     */
    public int add(Action action, double x, double y, double width, double height)
    {
        state.checkDeclared(action);
        return add(action, 1, createBounds(x, y, width, height));
    }

    /**
     * Adds an area that gives {@code -1} to an analog action while a finger is on it, such as the left arrow of a pad.
     *
     * @param action An analog action of the bindings of the state.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels, Y down.
     * @param width The width, in logical-frame pixels, more than {@code 0}.
     * @param height The height, in logical-frame pixels, more than {@code 0}.
     * @return The index of the area, from {@code 0} in the order of the additions.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings or not analog, or
     *             the rectangle is empty or not finite.
     */
    public int addNegative(Action action, double x, double y, double width, double height)
    {
        state.checkAnalog(action);
        return add(action, -1, createBounds(x, y, width, height));
    }

    /**
     * Adds an analog stick, fixed at the center of its zone, on, whose radius is half the smaller side of the zone.
     *
     * @param horizontal The analog action of the horizontal axis, {@code null} for a stick that moves up and down only.
     * @param vertical The analog action of the vertical axis, {@code null} for a stick that moves left and right only.
     * @param x The left edge of the zone where a finger takes the stick, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels, Y down.
     * @param width The width, in logical-frame pixels, more than {@code 0}.
     * @param height The height, in logical-frame pixels, more than {@code 0}.
     * @return The stick.
     * @throws IllegalArgumentException If both actions are {@code null}, one is not declared in the bindings or not
     *             analog, or the rectangle is empty or not finite.
     */
    public TouchStick addStick(Action horizontal, Action vertical, double x, double y, double width, double height)
    {
        if (horizontal != null || vertical == null)
        {
            state.checkAnalog(horizontal);
        }
        if (vertical != null)
        {
            state.checkAnalog(vertical);
        }
        final TouchStick stick = new TouchStick(horizontal, vertical, createBounds(x, y, width, height));
        sticks = Arrays.copyOf(sticks, sticks.length + 1);
        sticks[sticks.length - 1] = stick;
        return stick;
    }

    /**
     * Moves an area, when the layout of the controls changes. Taken by the next {@link InputState#advance()}.
     *
     * @param area The index of the area.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels, Y down.
     * @param width The width, in logical-frame pixels, more than {@code 0}.
     * @param height The height, in logical-frame pixels, more than {@code 0}.
     * @throws IllegalArgumentException If there is no such area, or the rectangle is empty or not finite.
     */
    public void setBounds(int area, double x, double y, double width, double height)
    {
        checkArea(area);
        bounds[area] = createBounds(x, y, width, height);
    }

    /**
     * Turns the areas on or off, off at the creation. Taken by the next {@link InputState#advance()}: the areas turned
     * off are released, with the released edges of their actions.
     *
     * @param enabled {@code true} while the game is played by touch.
     */
    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    /**
     * Turns one area on or off, on when it is added, while its control is shown or not. Taken by the next
     * {@link InputState#advance()}. An area on is held only while the areas are on ({@link #setEnabled(boolean)}).
     *
     * @param area The index of the area.
     * @param visible {@code true} while its control is shown.
     * @throws IllegalArgumentException If there is no such area.
     */
    public void setEnabled(int area, boolean visible)
    {
        checkArea(area);
        shown[area] = visible;
    }

    /**
     * Tells whether the areas are on.
     *
     * @return {@code true} if on.
     */
    public boolean isEnabled()
    {
        return enabled;
    }

    /**
     * Tells whether an area can be held: the areas are on, and this one is.
     *
     * @param area The index of the area.
     * @return {@code true} if on.
     * @throws IllegalArgumentException If there is no such area.
     */
    public boolean isEnabled(int area)
    {
        checkArea(area);
        return isUsable(area);
    }

    /**
     * Tells whether an area is held in the current step, to draw its control.
     *
     * @param area The index of the area.
     * @return {@code true} if a finger was on it at the last {@link InputState#advance()}.
     * @throws IllegalArgumentException If there is no such area.
     */
    public boolean isHeld(int area)
    {
        checkArea(area);
        return held[area];
    }

    /**
     * Finds the area at a place, to tell a finger on a control from one that touches the game.
     *
     * @param x The horizontal position, in logical-frame pixels.
     * @param y The vertical position, in logical-frame pixels, Y down.
     * @return The index of the first area on that contains the place, {@link #NONE} if none.
     */
    public int find(double x, double y)
    {
        int found = NONE;
        for (int area = 0; area < count && found == NONE; area++)
        {
            final double[] rectangle = bounds[area];
            final boolean column = x >= rectangle[0] && x < rectangle[0] + rectangle[2];
            final boolean row = y >= rectangle[1] && y < rectangle[1] + rectangle[HEIGHT];
            if (isUsable(area) && column && row)
            {
                found = area;
            }
        }
        return found;
    }

    /**
     * Tells whether a pointer is on no control in the current step: neither on an area on, nor in the zone of a stick
     * on, nor holding one.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}.
     * @return {@code true} if it plays the game under the controls.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean isFree(int pointer)
    {
        final double x = state.getPointerX(pointer);
        final double y = state.getPointerY(pointer);
        boolean free = find(x, y) == NONE;
        for (int i = 0; i < sticks.length && free; i++)
        {
            free = sticks[i].getPointer() != pointer && !(enabled && sticks[i].contains(x, y));
        }
        return free;
    }

    /**
     * Returns the number of areas.
     *
     * @return The number of areas added.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the number of sticks.
     *
     * @return The number of sticks added.
     */
    public int getStickCount()
    {
        return sticks.length;
    }

    /**
     * Returns a stick, to draw them all.
     *
     * @param index The index, from {@code 0} in the order of the additions.
     * @return The stick.
     * @throws IllegalArgumentException If there is no such stick.
     */
    public TouchStick getStick(int index)
    {
        if (index < 0 || index >= sticks.length)
        {
            throw new IllegalArgumentException("Touch stick out of [0, " + sticks.length + ERROR_END + index);
        }
        return sticks[index];
    }

    /**
     * Returns the left edge of an area.
     *
     * @param area The index of the area.
     * @return The edge, in logical-frame pixels.
     * @throws IllegalArgumentException If there is no such area.
     */
    public double getX(int area)
    {
        checkArea(area);
        return bounds[area][0];
    }

    /**
     * Returns the top edge of an area.
     *
     * @param area The index of the area.
     * @return The edge, in logical-frame pixels, Y down.
     * @throws IllegalArgumentException If there is no such area.
     */
    public double getY(int area)
    {
        checkArea(area);
        return bounds[area][1];
    }

    /**
     * Returns the width of an area.
     *
     * @param area The index of the area.
     * @return The width, in logical-frame pixels.
     * @throws IllegalArgumentException If there is no such area.
     */
    public double getWidth(int area)
    {
        checkArea(area);
        return bounds[area][2];
    }

    /**
     * Returns the height of an area.
     *
     * @param area The index of the area.
     * @return The height, in logical-frame pixels.
     * @throws IllegalArgumentException If there is no such area.
     */
    public double getHeight(int area)
    {
        checkArea(area);
        return bounds[area][HEIGHT];
    }

    /**
     * Holds and releases the areas from the pending positions of the pointers, at each change of a pointer and before
     * each step.
     *
     * @param positions The positions of the pointers.
     */
    void update(PointerPositions positions)
    {
        int kept = 0;
        for (final TouchStick stick : sticks)
        {
            final boolean usable = enabled && stick.isEnabled() && stick.isDeclared(state.getBindings());
            stick.update(positions, usable, findLanded(positions, stick, kept));
            if (stick.getPointer() >= 0)
            {
                kept |= 1 << stick.getPointer();
            }
        }
        for (int area = 0; area < count; area++)
        {
            final double[] rectangle = bounds[area];
            final boolean usable = isUsable(area) && state.getBindings().contains(actions[area]);
            final boolean now = usable && positions.isTouched(kept,
                                                              rectangle[0],
                                                              rectangle[1],
                                                              rectangle[0] + rectangle[2],
                                                              rectangle[1] + rectangle[HEIGHT]);
            if (now != pending[area])
            {
                pending[area] = now;
                change(actions[area], now);
            }
        }
    }

    /**
     * Finds a finger that landed in the zone of a stick, on no area and kept by no other stick.
     *
     * @param positions The pointers.
     * @param stick The stick.
     * @param kept The fingers of the sticks before it, one bit each.
     * @return The lowest pointer, {@link #NONE} if none.
     */
    private int findLanded(PointerPositions positions, TouchStick stick, int kept)
    {
        int found = NONE;
        for (int pointer = 0; pointer < InputState.POINTERS && found == NONE; pointer++)
        {
            final double x = positions.getLandingX(pointer);
            final double y = positions.getLandingY(pointer);
            final boolean landed = positions.isPendingLanded(pointer) && positions.isPendingTouch(pointer);
            final boolean here = stick.contains(x, y) && find(x, y) == NONE;
            if (landed && here && (kept & 1 << pointer) == 0)
            {
                found = pointer;
            }
        }
        return found;
    }

    /**
     * Holds or releases the action of an area, when it is digital; the value of an analog one is computed at the step.
     *
     * @param action The action.
     * @param now {@code true} to hold it.
     */
    private void change(Action action, boolean now)
    {
        if (action.kind() == ActionKind.DIGITAL)
        {
            if (now)
            {
                state.hold(action.id());
            }
            else
            {
                state.free(action.id());
            }
        }
    }

    /**
     * Follows other bindings: an area held stays held while they declare its action.
     *
     * @param next The bindings from now on.
     * @param counts The number of held codes of each action of these bindings, by id, to which the areas held are
     *     added.
     */
    void rebind(Bindings next, int[] counts)
    {
        for (int area = 0; area < count; area++)
        {
            pending[area] &= next.contains(actions[area]);
            if (pending[area] && actions[area].kind() == ActionKind.DIGITAL)
            {
                counts[actions[area].id()]++;
            }
        }
    }

    /**
     * Takes the areas held as those of the step.
     */
    void advance()
    {
        System.arraycopy(pending, 0, held, 0, count);
        for (final TouchStick stick : sticks)
        {
            stick.advance();
        }
    }

    /**
     * Returns the value the areas and the sticks held give an analog action.
     *
     * @param id The action id.
     * @return The sum of their values, in {@code [-1, 1]}, {@code 0} if none is held.
     */
    double getValue(int id)
    {
        double sum = 0.0;
        for (int area = 0; area < count; area++)
        {
            if (pending[area] && actions[area].id() == id)
            {
                sum += signs[area];
            }
        }
        for (final TouchStick stick : sticks)
        {
            sum += stick.getValue(id);
        }
        return Math.clamp(sum, -1.0, 1.0);
    }

    /**
     * Adds an area.
     *
     * @param action The action, checked.
     * @param sign The value given while held.
     * @param rectangle The rectangle.
     * @return The index of the area.
     */
    private int add(Action action, int sign, double[] rectangle)
    {
        if (count == actions.length)
        {
            grow(count + CAPACITY);
        }
        actions[count] = action;
        signs[count] = sign;
        bounds[count] = rectangle;
        shown[count] = true;
        count++;
        return count - 1;
    }

    /**
     * Grows the tables.
     *
     * @param length The new length.
     */
    private void grow(int length)
    {
        actions = Arrays.copyOf(actions, length);
        signs = Arrays.copyOf(signs, length);
        bounds = Arrays.copyOf(bounds, length);
        shown = Arrays.copyOf(shown, length);
        pending = Arrays.copyOf(pending, length);
        held = Arrays.copyOf(held, length);
    }

    /**
     * Tells whether an area can be held.
     *
     * @param area The index of an area added.
     * @return {@code true} if the areas are on, and this one is.
     */
    private boolean isUsable(int area)
    {
        return enabled && shown[area];
    }

    /**
     * Checks the index of an area.
     *
     * @param area The index.
     * @throws IllegalArgumentException If there is no such area.
     */
    private void checkArea(int area)
    {
        if (area < 0 || area >= count)
        {
            throw new IllegalArgumentException("Touch area out of [0, " + count + ERROR_END + area);
        }
    }

    /**
     * Creates the rectangle of an area or of a stick.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @return The left edge, top edge, width and height.
     * @throws IllegalArgumentException If the rectangle is empty or not finite.
     */
    static double[] createBounds(double x, double y, double width, double height)
    {
        final double[] rectangle =
        {
            x, y, width, height
        };
        final boolean finite = Double.isFinite(x) && Double.isFinite(y);
        if (!finite || !isSize(width) || !isSize(height))
        {
            throw new IllegalArgumentException("Touch area empty or not finite: " + Arrays.toString(rectangle));
        }
        return rectangle;
    }

    /**
     * Tells whether a value is a size.
     *
     * @param size The value.
     * @return {@code true} if finite and more than {@code 0}.
     */
    private static boolean isSize(double size)
    {
        return size > 0.0 && Double.isFinite(size);
    }
}
