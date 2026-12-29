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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Composition;
import com.b3dgs.lionengine.input.TextEdits;

/**
 * The input of one update step of a {@link UiScreen}, filled by the game from its own actions and handed to {@link
 * UiScreen#update(UiInput, double)}, or to the inventory interface (REQ-UI-001, REQ-INV-013, ADR-0198 decision 2,
 * ADR-0477).
 *
 * <p>
 * The game reads its keys, gamepad buttons, D-pad, stick and pointer, and writes into one reusable instance per step
 * what they mean for the interface, by itself or with a {@link UiActions}, which does it from the actions of an
 * {@link com.b3dgs.lionengine.input.InputState}:
 * </p>
 * <ul>
 * <li>the pointer ({@link #setPointer(double, double, boolean, boolean)}): its position in pixels of the logical frame,
 * origin top-left, Y down, the unit of the pointer positions of the input; whether it is inside the frame; whether it
 * hovers ({@code true} for a mouse, {@code false} for a finger, which is seen only while it touches). A finger lifted
 * is outside the frame at the step of its release, its position still the last one it touched: give the input as it is,
 * the screen reads the widget under that position to end the press it holds (ADR-0467);</li> <li>the primary button
 * ({@link #setPrimary(boolean, boolean, boolean)}): pressed in this step, held, released in this step;</li> <li>the
 * secondary button pressed in this step ({@link #setSecondaryPressed(boolean)}), a right click or a long press: a
 * {@link UiScreen} does not read it, the inventory interface uses an item with it (ADR-0477);</li> <li>the rows the
 * mouse wheel scrolls in this step ({@link #setScroll(int)}), for the {@link ListBox} under the pointer;</li> <li>the
 * four directions held ({@link #setHeld(Direction, boolean)}): the screen repeats a held direction itself, so the game
 * gives the held state, not the press edge, but for a tap shorter than a step, which is held for the step of its
 * press;</li> <li>{@code confirm} and {@code back} pressed in this step ({@link #setConfirmPressed(boolean)}, {@link
 * #setBackPressed(boolean)});</li> <li>the shortcut codes pressed in this step ({@link #addShortcut(int)}, {@value
 * #MAX_SHORTCUTS} at most, in the order given, the others ignored; {@link #clearShortcuts()} before the codes of the
 * next step): the game turns its key presses into the codes it gave its widgets ({@link Widget#setShortcut(int)},
 * REQ-UI-007, ADR-0276);</li> <li>the text of the step ({@link #setText(TextEdits, Composition)}), for the {@link
 * TextField} being edited, and whether {@code confirm} or {@code back} comes from a gamepad ({@link
 * #setGamepadPressed(boolean)}), which then accepts or cancels its text (REQ-UI-009, ADR-0593).</li>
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
    /** Maximum number of shortcut codes in one step: the codes after them are ignored. */
    public static final int MAX_SHORTCUTS = 8;

    /** Number of directions. */
    private static final int DIRECTIONS = Direction.values().length;
    /** Name of the argument in the message of a check. */
    private static final String DIRECTION_NAME = "Direction";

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
    /** {@code true} if the secondary button was pressed in this step. */
    private boolean secondaryPressed;
    /** The rows scrolled by the wheel in this step. */
    private int scroll;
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
    /** {@code true} if confirm or back was pressed on a gamepad. */
    private boolean gamepadPressed;
    /** What the player did to a text in this step, {@code null} if not given. */
    private TextEdits textEdits;
    /** The text the player composes, {@code null} if not given. */
    private Composition composition;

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
        Checks.finite(x, y, "Pointer position");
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
     * Sets whether the secondary button was pressed in this step, read by an interface that uses what is under the
     * pointer, such as the inventory interface; a {@link UiScreen} ignores it.
     *
     * @param pressed {@code true} on the step of the press.
     */
    public void setSecondaryPressed(boolean pressed)
    {
        secondaryPressed = pressed;
    }

    /**
     * Tells whether the secondary button was pressed in this step.
     *
     * @return {@code true} on the step of the press.
     */
    public boolean isSecondaryPressed()
    {
        return secondaryPressed;
    }

    /**
     * Sets the rows scrolled in the step, for the list under the pointer ({@link ListBox}): a game turns each notch of
     * the wheel ({@code PointerButton.WHEEL_UP} and {@code WHEEL_DOWN}) into the number of rows it chooses (ADR-0467).
     *
     * @param rows The rows, positive to scroll down to the later rows, negative to scroll up, {@code 0} for none.
     */
    public void setScroll(int rows)
    {
        scroll = rows;
    }

    /**
     * Returns the rows scrolled in the step.
     *
     * @return The rows, positive down, {@code 0} for none.
     */
    public int getScroll()
    {
        return scroll;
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
        held[Checks.notNull(direction, DIRECTION_NAME).ordinal()] = down;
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
        return held[Checks.notNull(direction, DIRECTION_NAME).ordinal()];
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
     * Sets whether {@code confirm} or {@code back} was pressed on a gamepad in this step. A {@link TextField} being
     * edited reads those of a gamepad only, since a key that confirms may also type.
     *
     * @param pressed {@code true} on the step of the press.
     */
    public void setGamepadPressed(boolean pressed)
    {
        gamepadPressed = pressed;
    }

    /**
     * Tells whether {@code confirm} or {@code back} was pressed on a gamepad in this step.
     *
     * @return {@code true} on the step of the press.
     */
    public boolean isGamepadPressed()
    {
        return gamepadPressed;
    }

    /**
     * Sets the text of the step: {@code InputState.getTextEdits()} and {@code InputState.getComposition()} of the input
     * of the game, read during the update and kept until set again.
     *
     * @param edits What the player did to a text in the step, {@code null} for nothing.
     * @param composed The text an input method composes, {@code null} for none.
     */
    public void setText(TextEdits edits, Composition composed)
    {
        textEdits = edits;
        composition = composed;
    }

    /**
     * Returns what the player did to a text in this step.
     *
     * @return The edits, {@code null} if none was given.
     */
    public TextEdits getTextEdits()
    {
        return textEdits;
    }

    /**
     * Returns the text an input method composes in this step.
     *
     * @return The composition, {@code null} if none was given.
     */
    public Composition getComposition()
    {
        return composition;
    }

    /**
     * Adds a shortcut code pressed in this step, after the others. The number of keys that go down in a step is up to
     * the player, so a code past the maximum is ignored.
     *
     * @param code The code the game gave a widget ({@link Widget#setShortcut(int)}), not {@link Widget#NO_SHORTCUT}.
     * @return {@code true} if the code is added, {@code false} if {@value #MAX_SHORTCUTS} codes were already added
     *         since the last {@link #clearShortcuts()}: it is ignored then.
     * @throws IllegalArgumentException If the code is {@link Widget#NO_SHORTCUT}; nothing changes then.
     */
    public boolean addShortcut(int code)
    {
        if (code == Widget.NO_SHORTCUT)
        {
            throw new IllegalArgumentException("Shortcut code meaning none: " + code);
        }
        final boolean added = shortcutCount < MAX_SHORTCUTS;
        if (added)
        {
            shortcuts[shortcutCount] = code;
            shortcutCount++;
        }
        return added;
    }

    /**
     * Clears the input: nothing pressed, held, released or scrolled, the pointer outside the frame at its last
     * position, no shortcut code, no text. For a step in which the interface must read nothing, such as the capture of
     * a key.
     */
    public void clear()
    {
        pointerInside = false;
        setPrimary(false, false, false);
        secondaryPressed = false;
        scroll = 0;
        Arrays.fill(held, false);
        confirmPressed = false;
        backPressed = false;
        shortcutCount = 0;
        gamepadPressed = false;
        setText(null, null);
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
