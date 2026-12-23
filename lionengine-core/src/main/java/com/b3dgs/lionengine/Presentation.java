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
package com.b3dgs.lionengine;

/**
 * How an editor shows a parameter: its description and its flags (ADR-0331, ADR-0335). Immutable.
 *
 * @param description The short English description, empty if none.
 * @param basic {@code true} if shown first, and alone on a small screen.
 * @param labelKey The key of the label of a player-editable parameter, {@code null} if not player-editable.
 */
record Presentation(String description, boolean basic, String labelKey)
{
    /** No description and no flag: the element of a list, the value or the key of a map, the form of a union. */
    static final Presentation NONE = new Presentation("", false, null);

    /**
     * Gets this presentation with another description.
     *
     * @param text The description.
     * @return The new presentation.
     */
    Presentation withDescription(String text)
    {
        return new Presentation(text, basic, labelKey);
    }

    /**
     * Gets this presentation flagged as basic.
     *
     * @return The new presentation.
     */
    Presentation asBasic()
    {
        return new Presentation(description, true, labelKey);
    }

    /**
     * Gets this presentation flagged as player-editable.
     *
     * @param key The key of the label.
     * @return The new presentation.
     */
    Presentation withLabelKey(String key)
    {
        return new Presentation(description, basic, key);
    }
}
