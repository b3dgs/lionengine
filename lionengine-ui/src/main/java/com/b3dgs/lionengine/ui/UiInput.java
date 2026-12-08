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
package com.b3dgs.lionengine.ui;

/**
 * The input of one update step of a {@link UiScreen}, filled by the game from its own actions and handed to
 * {@link UiScreen#update(UiInput, double)} (REQ-UI-001, ADR-0198 decision 2, ADR-0171 decision 1).
 *
 * <p>
 * The screen depends on no input module: the game reads its keys, gamepad buttons, D-pad, stick and pointer, and
 * writes into one reusable instance per step what they mean for the interface:
 * </p>
 * <ul>
 * <li>the pointer ({@link #setPointer(double, double, boolean, boolean)}): its position in pixels of the logical frame,
 * origin top-left, Y down, the unit of the pointer positions of the input; whether it is inside the frame; whether it
 * hovers ({@code true} for a mouse, {@code false} for a finger, which is seen only while it touches);</li>
 * <li>the primary button ({@link #setPrimary(boolean, boolean, boolean)}): pressed in this step, held, released in this
 * step;</li>
 * <li>the four directions held ({@link #setHeld(Direction, boolean)}): the screen repeats a held direction itself, so
 * the game gives the held state, not the press edge;</li>
 * <li>{@code confirm} and {@code back} pressed in this step ({@link #setConfirmPressed(boolean)},
 * {@link #setBackPressed(boolean)});</li>
 * <li>the shortcut codes pressed in this step ({@link #addShortcut(int)}, at most {@value #MAX_SHORTCUTS}, in the
 * order given; {@link #clearShortcuts()} before the codes of the next step): the game turns its key presses into the
 * codes it gave its widgets ({@link Widget#setShortcut(int)}, REQ-UI-007, ADR-0276).</li>
 * </ul>
 *
 * <p>
 * A pressed edge comes from the press edges of the input ({@code InputState.wasPressed}), so that a quick tap is seen
 * by exactly one step (ADR-0035). Everything is {@code false} and the pointer at {@code (0, 0)} until set; a value
 * stays until set again. Not thread-safe: filled and read on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class UiInput
{
    /** Maximum number of shortcut codes in one step. */
    public static final int MAX_SHORTCUTS = 4;

    /** Number of directions. */
    private static final int DIRECTIONS = Direction.values().length;

    /**
     * Checks a direction.
     *
     * @param direction The direction.
     * @return The direction.
     * @throws IllegalArgumentException If the direction is {@code null}.
     */
    private static Direction checkDirection(Direction direction)
    {
        if (direction == null)
        {
            throw new IllegalArgumentException("Direction must not be null");
        }
        return direction;
    }

    /** The horizontal position of the pointer, in pixels of the logical frame. */
    private double pointerX;
    /** The vertical position of the pointer, in pixels of the logical frame, Y down. */
    private double pointerY;
    /** {@code true} if the pointer is inside the frame. */
    private boolean pointerInside;
    /** {@code true} if the pointer hovers (a mouse). */
    private boolean pointerHover;
    /** {@code true} if the primary button was pressed in this step. */
    private boolean primaryPressed;
    /** {@code true} while the primary button is held. */
    private boolean primaryHeld;
    /** {@code true} if the primary button was released in this step. */
    private boolean primaryReleased;
    /** The held state of each direction, by ordinal. */
    private final boolean[] held = new boolean[DIRECTIONS];
    /** {@code true} if confirm was pressed in this step. */
    private boolean confirmPressed;
    /** {@code true} if back was pressed in this step. */
    private boolean backPressed;
    /** The shortcut codes pressed in this step, the first {@link #shortcutCount} used. */
    private final int[] shortcuts = new int[MAX_SHORTCUTS];
    /** The number of shortcut codes pressed in this step. */
    private int shortcutCount;

    /**
     * Creates an input with nothing pressed or held, the pointer at {@code (0, 0)}, outside the frame, not hovering, no
     * shortcut code.
     */
    public UiInput()
    {
        super();
    }

    /**
     * Sets the pointer of the step.
     *
     * @param x The horizontal position, in pixels of the logical frame relative to the viewport (finite).
     * @param y The vertical position, in pixels of the logical frame relative to the viewport, Y down (finite).
     * @param inside {@code true} if the pointer is inside the frame.
     * @param hover {@code true} if the pointer hovers (a mouse), {@code false} for a finger.
     * @throws IllegalArgumentException If a position is not finite; nothing changes then.
     */
    public void setPointer(double x, double y, boolean inside, boolean hover)
    {
        if (!Double.isFinite(x) || !Double.isFinite(y))
        {
            throw new IllegalArgumentException("Pointer position not finite: " + x + ", " + y);
        }
        pointerX = x;
        pointerY = y;
        pointerInside = inside;
        pointerHover = hover;
    }

    /**
     * Returns the horizontal position of the pointer.
     *
     * @return The position, in pixels of the logical frame relative to the viewport.
     */
    public double getPointerX()
    {
        return pointerX;
    }

    /**
     * Returns the vertical position of the pointer.
     *
     * @return The position, in pixels of the logical frame relative to the viewport, Y down.
     */
    public double getPointerY()
    {
        return pointerY;
    }

    /**
     * Tells whether the pointer is inside the frame.
     *
     * @return {@code true} if inside.
     */
    public boolean isPointerInside()
    {
        return pointerInside;
    }

    /**
     * Tells whether the pointer hovers.
     *
     * @return {@code true} for a mouse, {@code false} for a finger.
     */
    public boolean isPointerHover()
    {
        return pointerHover;
    }

    /**
     * Sets the primary button of the step.
     *
     * @param pressed {@code true} if it was pressed in this step.
     * @param down {@code true} while it is held.
     * @param released {@code true} if it was released in this step.
     */
    public void setPrimary(boolean pressed, boolean down, boolean released)
    {
        primaryPressed = pressed;
        primaryHeld = down;
        primaryReleased = released;
    }

    /**
     * Tells whether the primary button was pressed in this step.
     *
     * @return {@code true} on the step of the press.
     */
    public boolean isPrimaryPressed()
    {
        return primaryPressed;
    }

    /**
     * Tells whether the primary button is held.
     *
     * @return {@code true} while held.
     */
    public boolean isPrimaryHeld()
    {
        return primaryHeld;
    }

    /**
     * Tells whether the primary button was released in this step.
     *
     * @return {@code true} on the step of the release.
     */
    public boolean isPrimaryReleased()
    {
        return primaryReleased;
    }

    /**
     * Sets whether a direction is held.
     *
     * @param direction The direction (never {@code null}).
     * @param down {@code true} while it is held: from a key, a D-pad or a stick the game reads as that direction.
     * @throws IllegalArgumentException If the direction is {@code null}.
     */
    public void setHeld(Direction direction, boolean down)
    {
        held[checkDirection(direction).ordinal()] = down;
    }

    /**
     * Tells whether a direction is held.
     *
     * @param direction The direction (never {@code null}).
     * @return {@code true} while it is held.
     * @throws IllegalArgumentException If the direction is {@code null}.
     */
    public boolean isHeld(Direction direction)
    {
        return held[checkDirection(direction).ordinal()];
    }

    /**
     * Sets whether confirm was pressed in this step.
     *
     * @param pressed {@code true} on the step of the press.
     */
    public void setConfirmPressed(boolean pressed)
    {
        confirmPressed = pressed;
    }

    /**
     * Tells whether confirm was pressed in this step.
     *
     * @return {@code true} on the step of the press.
     */
    public boolean isConfirmPressed()
    {
        return confirmPressed;
    }

    /**
     * Sets whether back was pressed in this step.
     *
     * @param pressed {@code true} on the step of the press.
     */
    public void setBackPressed(boolean pressed)
    {
        backPressed = pressed;
    }

    /**
     * Tells whether back was pressed in this step.
     *
     * @return {@code true} on the step of the press.
     */
    public boolean isBackPressed()
    {
        return backPressed;
    }

    /**
     * Adds a shortcut code pressed in this step, after the others.
     *
     * @param code The code the game gave a widget ({@link Widget#setShortcut(int)}), not {@link Widget#NO_SHORTCUT}.
     * @throws IllegalArgumentException If the code is {@link Widget#NO_SHORTCUT}, or if {@value #MAX_SHORTCUTS} codes
     *             were already added since the last {@link #clearShortcuts()}; nothing changes then.
     */
    public void addShortcut(int code)
    {
        if (code == Widget.NO_SHORTCUT)
        {
            throw new IllegalArgumentException("Shortcut code meaning none: " + code);
        }
        if (shortcutCount == MAX_SHORTCUTS)
        {
            throw new IllegalArgumentException("More than " + MAX_SHORTCUTS + " shortcut codes in one step");
        }
        shortcuts[shortcutCount] = code;
        shortcutCount++;
    }

    /**
     * Removes the shortcut codes, before the codes of the next step.
     */
    public void clearShortcuts()
    {
        shortcutCount = 0;
    }

    /**
     * Returns the number of shortcut codes pressed in this step.
     *
     * @return The number of codes, from {@code 0} to {@value #MAX_SHORTCUTS}.
     */
    public int getShortcutCount()
    {
        return shortcutCount;
    }

    /**
     * Returns a shortcut code pressed in this step.
     *
     * @param index The index of the code, in the order of addition (from {@code 0} to {@link #getShortcutCount()}
     *            excluded).
     * @return The code.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public int getShortcut(int index)
    {
        if (index < 0 || index >= shortcutCount)
        {
            throw new IllegalArgumentException("Shortcut index out of range: " + index);
        }
        return shortcuts[index];
    }
}
