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

import java.io.File;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The members of one object of the lists of a document, by the schema of its format (ADR-0594).
 */
final class ElementRows implements RowSource
{
    /** The workspace the document is opened in. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** The pointer of the object: the name of a list then an index, once or more. */
    private final JsonPointer pointer;

    /**
     * Creates the source.
     *
     * @param workspace The workspace.
     * @param file The file of the document, opened as long as the source is used.
     * @param pointer The pointer of the object.
     */
    ElementRows(Workspace workspace, File file, JsonPointer pointer)
    {
        super();

        this.workspace = workspace;
        this.file = file;
        this.pointer = pointer;
    }

    @Override
    public List<InspectorRow> build(EditDocument document, boolean basicOnly)
    {
        final List<InspectorRow> rows;
        if (pointer.find(document.getRoot()) == null)
        {
            rows = List.of();
        }
        else
        {
            final FieldPath path = getPath(document);
            final RowBuilder builder = new RowBuilder(workspace.getRegistry(), document.getRoot(), basicOnly);
            rows = builder.build(path, path.getParameter().getSchema());
        }
        return rows;
    }

    @Override
    public JsonObject getRoot(EditDocument document)
    {
        return document.getRoot();
    }

    @Override
    public String getInspector(EditDocument document)
    {
        return null;
    }

    @Override
    public OperationGroup apply(EditDocument document, OperationGroup group, boolean merge)
    {
        return workspace.apply(file, group, merge);
    }

    /**
     * Follows the pointer in the schema of the document.
     *
     * @param document The document.
     * @return The path of the object.
     * @throws IllegalArgumentException If the schema has no such list of objects.
     */
    private FieldPath getPath(EditDocument document)
    {
        final List<String> tokens = pointer.getTokens();
        Schema schema = document.getSchema();
        FieldPath path = null;
        for (int i = 1; i < tokens.size(); i += 2)
        {
            path = SchemaQueries.member(path, find(schema, tokens.get(i - 1))).element(Integer.parseInt(tokens.get(i)));
            schema = path.getParameter().getSchema();
        }
        if (schema == null || path == null)
        {
            throw new IllegalArgumentException("Not an object of a list: " + pointer);
        }
        return path;
    }

    /**
     * Finds a member of a schema.
     *
     * @param schema The schema, {@code null} for none.
     * @param name The name of the member.
     * @return The member.
     * @throws IllegalArgumentException If there is none.
     */
    private Parameter<?> find(Schema schema, String name)
    {
        final int count = schema == null ? 0 : schema.getCount();
        Parameter<?> found = null;
        for (int i = 0; i < count; i++)
        {
            if (schema.get(i).getName().equals(name))
            {
                found = schema.get(i);
            }
        }
        if (found == null)
        {
            throw new IllegalArgumentException("Not a member of the format: " + name + " in " + pointer);
        }
        return found;
    }
}
