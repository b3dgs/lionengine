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
package com.b3dgs.lionengine.input.web;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Characters printed on the keys, for the key menus (ADR-0472, ADR-0545): told by the browser where it knows the layout
 * of the player, and learnt from the keys pressed elsewhere. Plain Java.
 */
final class KeyLabels
{
    /** Characters by engine code. */
    private final Map<Integer, String> characters = new HashMap<>();

    /**
     * Creates the labels, none known.
     */
    KeyLabels()
    {
        super();
    }

    /**
     * Keeps the character of a key; one already known stays, since a modifier may change what a key types.
     *
     * @param name The name the browser gives the place of the key.
     * @param text What the key types, ignored unless it is one visible character.
     */
    void learn(String name, String text)
    {
        final int code = WebKeys.code(name);
        final boolean single = !text.isBlank() && text.codePointCount(0, text.length()) == 1;
        if (code != WebKeys.NONE && !WebKeys.isKeypad(name) && single)
        {
            characters.putIfAbsent(Integer.valueOf(code), text.toUpperCase(Locale.ROOT));
        }
    }

    /**
     * Returns the character of a key.
     *
     * @param code The engine code.
     * @return The character, {@code null} if not known.
     */
    String get(int code)
    {
        return characters.get(Integer.valueOf(code));
    }
}
