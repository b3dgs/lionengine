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
package com.b3dgs.lionengine.editor.inspector;

import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * What an {@link InspectorModel} shows and changes (ADR-0480): the members of a document ({@link DocumentRows}), or the
 * values of an object placed in a level ({@link ObjectRows}). The model gives each call the document opened at that
 * time, so that a source never looks for a document that was closed.
 */
interface RowSource
{
    /**
     * Builds the rows at the current revision of the document.
     *
     * @param document The document, opened (never {@code null}).
     * @param basicOnly {@code true} to show the basic members only.
     * @return The rows, in the order of their schema.
     */
    List<InspectorRow> build(EditDocument document, boolean basicOnly);

    /**
     * Returns the object the rows were read from, their pointers starting at it.
     *
     * @param document The document, opened (never {@code null}).
     * @return The root, at the revision of the last {@link #build(EditDocument, boolean)}.
     */
    JsonObject getRoot(EditDocument document);

    /**
     * Returns the inspector an extension registers for the whole source.
     *
     * @param document The document the rows were built from, closed since or not (never {@code null}).
     * @return The name of the inspector, {@code null} if none.
     */
    String getInspector(EditDocument document);

    /**
     * Applies a change of the root through the workspace.
     *
     * @param document The document, opened (never {@code null}).
     * @param group The change, its pointers starting at the root.
     * @param merge {@code true} to join the last step when the group continues it.
     * @return The group as recorded by the document, {@code null} if it changes nothing.
     */
    OperationGroup apply(EditDocument document, OperationGroup group, boolean merge);
}
