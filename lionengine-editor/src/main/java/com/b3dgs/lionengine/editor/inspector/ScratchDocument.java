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

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * A change tried outside the workspace: the result of operations on a root, which is left as it is.
 */
final class ScratchDocument
{
    /** The format of the documents changes are tried on, without check: the document of the level checks them. */
    private static final EditFormat UNCHECKED = new EditFormat(LevelReader.FORMAT, null, (root, source, key) ->
    {
        // Accepted: only the operations are applied here
    });
    /** The key of the documents. */
    private static final ResourceKey KEY = new ResourceKey("inspector");

    /**
     * Applies operations to the root of a document.
     *
     * @param root The root, with the header of a level.
     * @param group The operations.
     * @return The new root.
     * @throws com.b3dgs.lionengine.DefinitionException If an operation cannot be applied.
     */
    static JsonObject apply(JsonObject root, OperationGroup group)
    {
        final byte[] bytes = new JsonWriter().value(root).toBytes();
        final EditDocument document = EditDocument.open(bytes,
                                                        KEY,
                                                        UNCHECKED,
                                                        new Resources(new StreamProvider()));
        document.apply(group);
        return document.getRoot();
    }

    /**
     * Private constructor.
     */
    private ScratchDocument()
    {
        throw new UnsupportedOperationException();
    }
}
