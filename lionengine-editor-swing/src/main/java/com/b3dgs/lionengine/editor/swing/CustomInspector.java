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

import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * The Swing component of an inspector an extension registers (desktop-editor.md, "Inspectors of a game", ADR-0334
 * decision 5, ADR-0365): bound to the name the extension gave to
 * {@link com.b3dgs.lionengine.editor.EditorRegistry#addInspector(com.b3dgs.lionengine.Schema, String)} or
 * {@link com.b3dgs.lionengine.editor.EditorRegistry#addInspector(com.b3dgs.lionengine.Parameter.Type, String)}, it
 * shows a row of kind {@link com.b3dgs.lionengine.editor.inspector.RowKind#CUSTOM} in place of the generated
 * components, or the whole document when the schema of its format is the one registered.
 *
 * <p>
 * The component is created again at each new revision of the document, on the Swing event thread. It posts its
 * changes through the model only ({@link InspectorModel#change(InspectorRow, Object)}, a held gesture through
 * {@link InspectorModel#drag(InspectorRow, Object)} then {@link InspectorModel#endGesture()}, the structural edits),
 * so every change is a checked group of the journal, undone as one; a group the document refuses throws its
 * {@link com.b3dgs.lionengine.DefinitionException}, which the component shows itself and which changes nothing.
 * </p>
 *
 * <p>
 * The inspector of a whole document may return the component it returned last for its model, brought up to date: it
 * stays in place, with its focus and the drag of the mouse in progress (ADR-0631).
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface CustomInspector
{
    /**
     * Creates the component of a row, or of the whole document.
     *
     * @param model The inspector model of the document (never {@code null}).
     * @param row The row of kind {@link com.b3dgs.lionengine.editor.inspector.RowKind#CUSTOM} whose
     *            {@link InspectorRow#getInspector()} is the name bound; {@code null} for the inspector of the schema
     *            of the format of the document ({@link InspectorModel#getInspector()}).
     * @return The component (never {@code null}).
     */
    JComponent create(InspectorModel model, InspectorRow row);
}
