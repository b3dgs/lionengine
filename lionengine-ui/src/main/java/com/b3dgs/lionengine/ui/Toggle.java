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

import com.b3dgs.lionengine.Checks;

/**
 * A value widget holding a boolean, shown by one of two value texts (REQ-UI-005, ADR-0198 decisions 6 and 7,
 * ADR-0207).
 *
 * <p>
 * Value: {@code false} at creation. The player flips it with {@code confirm} while it is focused, with a press of
 * {@link Direction#LEFT} or {@link Direction#RIGHT} across the axis of its page (once per press: a held direction does
 * not repeat on a toggle), or with a press and a release of the pointer over it; each flip tells the listener once
 * ({@link UiListener#onChanged(Widget)}). The game sets it with {@link #setOn(boolean)}, which tells no listener.
 * </p>
 *
 * <p>
 * Value text: the text of the current value, given at creation (such as {@code OFF} and {@code ON} from the strings of
 * the game), read at each frame and never copied. A text set with {@link #setValueText(CharSequence)} is replaced at
 * the next change of the value. The value markers of the theme are drawn around it while the toggle is focused.
 * </p>
 *
 * @since 11.0.0
 */
public final class Toggle extends Widget
{
    /** The value text of {@code false}. */
    private final CharSequence offText;
    /** The value text of {@code true}. */
    private final CharSequence onText;
    /** The value. */
    private boolean on;

    /**
     * Creates an enabled, visible toggle set to {@code false}, at {@code (0, 0)} of size {@code 1} by {@code 1},
     * showing {@code offText}.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The label, read at each frame (never {@code null}, may be empty).
     * @param offText The value text of {@code false}, read at each frame (never {@code null}, may be empty).
     * @param onText The value text of {@code true}, read at each frame (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or a text is {@code null}.
     */
    public Toggle(String id, CharSequence label, CharSequence offText, CharSequence onText)
    {
        super(id, label);

        Checks.notNull(offText, "Off text");
        Checks.notNull(onText, "On text");
        this.offText = offText;
        this.onText = onText;
        setValueText(offText);
    }

    /**
     * Returns the value.
     *
     * @return {@code true} if on, {@code false} by default.
     */
    public boolean isOn()
    {
        return on;
    }

    /**
     * Sets the value and its value text; the listener is not told.
     *
     * @param on {@code true} for on.
     */
    public void setOn(boolean on)
    {
        this.on = on;
        if (on)
        {
            setValueText(onText);
        }
        else
        {
            setValueText(offText);
        }
    }

    @Override
    boolean canFocus()
    {
        return true;
    }

    @Override
    void activate(UiScreen screen)
    {
        setOn(!on);
        screen.changed(this);
    }

    @Override
    boolean shift(Direction direction, boolean pressed)
    {
        final boolean flip = pressed && (direction == Direction.LEFT || direction == Direction.RIGHT);
        if (flip)
        {
            setOn(!on);
        }
        return flip;
    }

    @Override
    boolean hasValueMarkers()
    {
        return true;
    }
}
