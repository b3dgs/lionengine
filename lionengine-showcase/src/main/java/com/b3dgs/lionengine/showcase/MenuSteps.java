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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.ui.Choice;

/**
 * An option the game steps through itself, such as the screen mode, the resolution or the language: a {@link Choice} of
 * three copies of the live text of its value, which the game puts back on the middle one after each change, so that the
 * value shown stays the game's own and the side the player pressed, or the next value for a confirmation or a click,
 * tells the step (ADR-0225).
 *
 * <p>
 * The game creates the choice with {@link #create(String, CharSequence, CharSequence)}, and in its
 * {@link com.b3dgs.lionengine.ui.UiListener#onChanged(com.b3dgs.lionengine.ui.Widget) listener} reads the step with
 * {@link #take(Choice)}, which puts the choice back on its middle value. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuSteps
{
    /** Index of the middle value, the current one. */
    private static final int MIDDLE = 1;

    /**
     * Creates the choice, on its middle value.
     *
     * @param id The id of the widget, unique in its screen.
     * @param label The label.
     * @param value The text of the value, read at each frame: a {@link MenuText} of the value of the game.
     * @return The choice.
     */
    public static Choice create(String id, CharSequence label, CharSequence value)
    {
        final Choice choice = new Choice(id, label, value, value, value);
        choice.setIndex(MIDDLE);
        return choice;
    }

    /**
     * Reads the step the player asked and puts the choice back on its middle value.
     *
     * @param choice A choice made by {@link #create(String, CharSequence, CharSequence)}, just changed.
     * @return {@code 1} for the next value, {@code -1} for the previous one.
     */
    public static int take(Choice choice)
    {
        final int step = choice.getIndex() > MIDDLE ? 1 : -1;
        choice.setIndex(MIDDLE);
        return step;
    }

    /**
     * Private constructor.
     */
    private MenuSteps()
    {
        throw new UnsupportedOperationException();
    }
}
