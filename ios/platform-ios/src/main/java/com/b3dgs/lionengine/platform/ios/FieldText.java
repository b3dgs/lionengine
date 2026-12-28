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
package com.b3dgs.lionengine.platform.ios;

/**
 * Reads what the player typed and erased in the text field of {@link IosTextEntry}, which holds {@link #KEPT} after
 * each change, so that the keyboard always has something to erase. Plain Java.
 */
final class FieldText
{
    /** Text of the field between two changes: spaces no keyboard corrects. */
    static final String KEPT = "\u00a0\u00a0";

    /**
     * Returns the number of characters erased.
     *
     * @param value The text of the field after a change.
     * @return The number of characters, {@code 0} if none.
     */
    static int getErased(String value)
    {
        int same = 0;
        while (same < Math.min(KEPT.length(), value.length()) && value.charAt(same) == KEPT.charAt(same))
        {
            same++;
        }
        return KEPT.length() - same;
    }

    /**
     * Returns the text typed, once the characters erased are.
     *
     * @param value The text of the field after a change.
     * @return The text, empty if none.
     */
    static String getTyped(String value)
    {
        return value.substring(KEPT.length() - getErased(value));
    }

    /**
     * Private constructor.
     */
    private FieldText()
    {
        throw new UnsupportedOperationException();
    }
}
