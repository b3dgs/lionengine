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

import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * The component of a row by its kind (desktop-editor.md, "Widgets by kind"): a number, a range, a value chosen, a
 * value typed as text, the fold of a group, the add of a list or a map, the component of an extension, a value only
 * shown.
 */
final class RowEditors
{
    /** The tooltip of a row whose inspector is not bound. */
    static final String UNBOUND = "No component is bound to the inspector ";

    /**
     * Creates the component of a row.
     *
     * @param panel The inspector.
     * @param row The row.
     * @param tooltip The tooltip of the row, {@code null} if none.
     * @return The component.
     */
    static JComponent create(InspectorPanel panel, InspectorRow row, String tooltip)
    {
        return switch (row.getKind())
        {
            case INTEGER, LONG, REAL -> NumberEditor.create(panel, row);
            case RANGE -> StructureEditors.createRange(panel, row);
            case BOOLEAN, CHOICE, UNION, ALTERNATIVES -> ChoiceEditors.create(panel, row);
            case TEXT, RESOURCE_KEY, REGISTRY_ID, COLOR, VALUE -> TextEditors.create(panel, row);
            case GROUP, REGISTERED -> StructureEditors.createFold(panel, row);
            case LIST, MAP -> StructureEditors.createAdd(panel, row);
            case CUSTOM -> createCustom(panel, row, tooltip);
            default -> ChoiceEditors.createLabel(row, tooltip);
        };
    }

    /**
     * Creates the component of a row of an inspector of an extension.
     *
     * @param panel The inspector.
     * @param row The row of kind {@code CUSTOM}.
     * @param tooltip The tooltip of the row, {@code null} if none.
     * @return The component bound to its inspector, else the label of its value.
     */
    private static JComponent createCustom(InspectorPanel panel, InspectorRow row, String tooltip)
    {
        final CustomInspector custom = panel.getCustom(row.getInspector());
        final JComponent component;
        if (custom == null)
        {
            component = ChoiceEditors.createLabel(row, UNBOUND + row.getInspector() + ". " + tooltip);
        }
        else
        {
            component = custom.create(panel.getModel(), row);
        }
        return component;
    }

    /**
     * Private constructor.
     */
    private RowEditors()
    {
        throw new UnsupportedOperationException();
    }
}
