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

import java.util.function.Supplier;

/**
 * A text that reads its characters from a source at each frame: the label of an option in the language of the player,
 * or a value of the settings, so that a widget of a menu follows a change of language or of option without being
 * written again (ADR-0223).
 *
 * <p>
 * The source returns a text it already holds (a string of {@link GameStrings}, a label kept by the settings), so
 * reading the characters allocates nothing. Shared by the games of the showcase; runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuText implements CharSequence
{
    /** The source of the text. */
    private final Supplier<String> source;

    /**
     * Creates the text.
     *
     * @param source The source, read at each use; it returns a string it holds, never {@code null}.
     */
    public MenuText(Supplier<String> source)
    {
        super();

        this.source = source;
    }

    @Override
    public int length()
    {
        return source.get().length();
    }

    @Override
    public char charAt(int index)
    {
        return source.get().charAt(index);
    }

    @Override
    public CharSequence subSequence(int start, int end)
    {
        return source.get().subSequence(start, end);
    }

    @Override
    public String toString()
    {
        return source.get();
    }
}
