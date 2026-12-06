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
 * A widget showing text only: a title, a line of help, a heading of a page (REQ-UI-005, ADR-0198 decision 6). It
 * never takes the focus; it is drawn in the normal look, or in the disabled look when disabled.
 *
 * @since 11.0.0
 */
public final class Label extends Widget
{
    /**
     * Creates an enabled, visible label at {@code (0, 0)} of size {@code 1} by {@code 1}, without value text.
     *
     * @param id The id, unique in the screen (never {@code null}, not empty).
     * @param label The text, read at each frame (never {@code null}, may be empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, or the text is {@code null}.
     */
    public Label(String id, CharSequence label)
    {
        super(id, label);
    }

    @Override
    boolean canFocus()
    {
        return false;
    }

    @Override
    void activate(UiScreen screen)
    {
        // Never called: a label never takes the focus
    }
}
