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
package com.b3dgs.lionengine.editor;

/**
 * What changed in a {@link Workspace}, given to its {@link WorkspaceListener}s with the file concerned (ADR-0361).
 *
 * @since 11.0.0
 */
public enum WorkspaceChange
{
    /** The problem or the format of a data file changed: it was checked again after a save or a change on disk. */
    PROBLEM,
    /** A data file was opened as a document. */
    OPENED,
    /** A group, an undo or a redo was applied to the document of a file. */
    CHANGED,
    /** The document of a file was saved: it is no longer changed. */
    SAVED,
    /** The document of a file was opened again from the disk: {@link Workspace#getDocument(java.io.File)} is new. */
    RELOADED,
    /**
     * The file of a changed document, or of a document being saved, changed on the disk: the user is asked whether to
     * open it again ({@link Workspace#reload(java.io.File)}) or to keep the document, which a save then writes over
     * it.
     */
    CONFLICT,
    /** The document of a file was closed, by a call or because the file on the disk can no longer be opened. */
    CLOSED,
    /**
     * The list of the data files changed: files were created or deleted on the disk ({@link Workspace#refresh()});
     * the file given is the first folder of the project.
     */
    FILES
}
