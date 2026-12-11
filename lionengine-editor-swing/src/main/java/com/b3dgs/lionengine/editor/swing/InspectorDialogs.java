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
package com.b3dgs.lionengine.editor.swing;

import java.util.List;

import com.b3dgs.lionengine.editor.inspector.ValuePrompt;

/**
 * The questions of the inspector components: the value no value can be built for (decision 6, through
 * {@link ValuePrompt}), a value chosen in a list, a text typed and a color chosen. A seam, so that the components are
 * tested without a display.
 */
interface InspectorDialogs extends ValuePrompt
{
    /**
     * Asks to choose a value in a list: a resource key, the key of a new entry of a map.
     *
     * @param title The question.
     * @param values The values offered (never empty).
     * @return The value chosen, {@code null} if cancelled.
     */
    String choose(String title, List<String> values);

    /**
     * Asks a text: the key of a new entry of a map, the new key of an entry.
     *
     * @param title The question.
     * @param text The text shown first.
     * @return The text typed, {@code null} if cancelled.
     */
    String askText(String title, String text);

    /**
     * Asks a color.
     *
     * @param argb The color shown first, packed {@code 0xAARRGGBB}.
     * @param alpha {@code true} to offer its alpha, {@code false} for an opaque color.
     * @return The color chosen, packed {@code 0xAARRGGBB}, {@code null} if cancelled.
     */
    Integer chooseColor(int argb, boolean alpha);
}
