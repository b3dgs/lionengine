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
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The members of a document, by the schema of its format.
 */
final class DocumentRows implements RowSource
{
    /** The workspace the document is opened in. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;

    /**
     * Creates the source.
     *
     * @param workspace The workspace.
     * @param file The file of the document, opened as long as the source is used.
     */
    DocumentRows(Workspace workspace, File file)
    {
        super();

        this.workspace = workspace;
        this.file = file;
    }

    @Override
    public List<InspectorRow> build(boolean basicOnly)
    {
        final EditDocument document = workspace.getDocument(file);
        final RowBuilder builder = new RowBuilder(workspace.getRegistry(), document.getRoot(), basicOnly);
        return builder.build(document.getSchema());
    }

    @Override
    public JsonObject getRoot()
    {
        return workspace.getDocument(file).getRoot();
    }

    @Override
    public String getInspector()
    {
        return workspace.getRegistry().getInspector(workspace.getDocument(file).getSchema());
    }

    @Override
    public OperationGroup apply(OperationGroup group, boolean merge)
    {
        return workspace.apply(file, group, merge);
    }
}
