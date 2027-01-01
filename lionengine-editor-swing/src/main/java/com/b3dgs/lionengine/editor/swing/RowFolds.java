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

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.inspector.RowKind;

/**
 * The structures folded in an inspector (desktop-editor.md, "Inspector model", ADR-0630): those the user folded, and at
 * first the long lists and the elements of a list that has several.
 */
final class RowFolds
{
    /** The elements above which a list starts folded. */
    static final int LONG_LIST = 20;
    /** The elements above which the structures of a list start folded. */
    static final int SEVERAL = 6;

    /** The structures the user folded or unfolded, by key. */
    private final Map<String, Boolean> chosen = new HashMap<>();

    /**
     * Creates the folds of an inspector shown first.
     */
    RowFolds()
    {
        super();
    }

    /**
     * Tells whether a row can be folded.
     *
     * @param row The row.
     * @return {@code true} for a group, a registered object, a list or a map.
     */
    static boolean canFold(InspectorRow row)
    {
        return switch (row.getKind())
        {
            case GROUP, REGISTERED, LIST, MAP -> true;
            default -> false;
        };
    }

    /**
     * Tells whether a row is folded.
     *
     * @param row The row.
     * @return {@code true} if the rows below it are hidden.
     */
    boolean isFolded(InspectorRow row)
    {
        final Boolean folded = chosen.get(InspectorPanel.key(row));
        return folded == null ? isFoldedFirst(row) : folded.booleanValue();
    }

    /**
     * Folds or unfolds a row.
     *
     * @param key The key of the row.
     * @param folded {@code true} to hide the rows below it.
     */
    void set(String key, boolean folded)
    {
        chosen.put(key, Boolean.valueOf(folded));
    }

    /**
     * Tells whether a row starts folded.
     *
     * @param row The row.
     * @return {@code true} for a long list and a structure of a list that has several.
     */
    private static boolean isFoldedFirst(InspectorRow row)
    {
        final InspectorRow parent = row.getParent();
        final boolean several = parent != null && parent.getKind() == RowKind.LIST && parent.getRows().size() > SEVERAL;
        return canFold(row) && (several || row.getRows().size() > LONG_LIST);
    }
}
