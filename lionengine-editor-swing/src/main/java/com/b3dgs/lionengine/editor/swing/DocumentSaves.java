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

import java.io.File;
import java.io.IOException;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.SaveConflictException;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * Saves the documents of the {@link EditorShell}, the user asked which version to keep when a file changed on the disk
 * (desktop-editor.md, "The shell", ADR-0363). The Swing event thread makes every call.
 */
final class DocumentSaves
{
    /**
     * Saves documents in order; a failure is shown and stops.
     *
     * @param workspace The workspace of the documents, not read without file.
     * @param dialogs The questions and the errors.
     * @param files The files of the documents.
     * @return {@code true} if every document is saved.
     */
    static boolean save(Workspace workspace, Dialogs dialogs, List<File> files)
    {
        boolean saved = true;
        try
        {
            for (final File file : files)
            {
                saved = write(workspace, dialogs, file) && saved;
            }
        }
        catch (final IOException | DefinitionException | ResourceException exception)
        {
            saved = false;
            dialogs.showError(exception);
        }
        return saved;
    }

    /**
     * Opens a changed file again when the answer is yes.
     *
     * @param workspace The workspace of the document.
     * @param dialogs The questions.
     * @param file The file changed on the disk.
     * @return {@code true} if the version of the disk was taken.
     * @throws IOException If the file cannot be read.
     */
    static boolean reload(Workspace workspace, Dialogs dialogs, File file) throws IOException
    {
        final boolean taken = dialogs.askReload(file.getName());
        if (taken)
        {
            workspace.reload(file);
        }
        return taken;
    }

    /**
     * Saves a document; when its file changed on the disk since, the user is asked which version to keep.
     *
     * @param workspace The workspace of the document.
     * @param dialogs The questions.
     * @param file The file of the document.
     * @return {@code true} if saved, {@code false} if the version of the disk was taken.
     * @throws IOException If the file cannot be read or written.
     */
    private static boolean write(Workspace workspace, Dialogs dialogs, File file) throws IOException
    {
        boolean saved = true;
        try
        {
            workspace.save(file);
        }
        catch (final SaveConflictException exception)
        {
            saved = settle(workspace, dialogs, file, exception);
        }
        return saved;
    }

    /**
     * Settles a conflict: takes the version of the disk, or saves the document over it.
     *
     * @param workspace The workspace of the document.
     * @param dialogs The questions.
     * @param file The file of the document.
     * @param conflict The conflict, naming the file changed on the disk.
     * @return {@code true} if saved, {@code false} if the version of the disk was taken.
     * @throws IOException If the file cannot be read or written.
     */
    private static boolean settle(Workspace workspace, Dialogs dialogs, File file, SaveConflictException conflict)
        throws IOException
    {
        final boolean taken = reload(workspace, dialogs, conflict.getFile());
        if (!taken)
        {
            workspace.save(file);
        }
        return !taken;
    }

    /**
     * Private constructor.
     */
    private DocumentSaves()
    {
        throw new UnsupportedOperationException();
    }
}
