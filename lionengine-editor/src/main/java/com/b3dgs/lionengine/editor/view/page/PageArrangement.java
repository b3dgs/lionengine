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
package com.b3dgs.lionengine.editor.view.page;

/**
 * How the widgets of a page are placed.
 *
 * @since 11.0.0
 */
public enum PageArrangement
{
    /** Each widget by its own bounds. */
    FREE(null),
    /** One under the other. */
    COLUMN("column"),
    /** Side by side. */
    ROW("row"),
    /** In rows of cells. */
    GRID("grid");

    /** The member of the page, {@code null} for none. */
    private final String member;

    /**
     * Creates the arrangement.
     *
     * @param member The member of the page, {@code null} for none.
     */
    PageArrangement(String member)
    {
        this.member = member;
    }

    /**
     * Returns the member of the page that states it.
     *
     * @return The name of the member, {@code null} when the bounds of the widgets do.
     */
    public String getMember()
    {
        return member;
    }
}
