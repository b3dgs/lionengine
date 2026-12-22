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

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.Journal;

/**
 * The journal file an agent names in the tool {@value AgentTools#SAVE} (ADR-0469): absolute or relative to the first
 * folder of the project, normalized, in a folder of the project, its name ending with
 * {@value DataFiles#EXTENSION}, and either new or a journal already. Anything else is refused, before a file is
 * written: an agent never writes outside the project, nor over a data file or a source file.
 */
final class AgentJournal
{
    /** Start of a refusal. */
    private static final String REFUSED = "Journal refused, ";
    /** Reason of a file that is not a journal. */
    private static final String TAKEN = "the file exists and is not a journal: ";

    /**
     * Gives the journal file of a path.
     *
     * @param workspace The workspace of the project.
     * @param path The path given by the agent.
     * @return The file to write, absolute and normalized.
     * @throws IllegalArgumentException If the path is refused, the message saying why.
     * @throws IOException If an existing file or a folder cannot be read.
     */
    static File resolve(Workspace workspace, String path) throws IOException
    {
        final File given = new File(path);
        final File target = given.isAbsolute() ? given : new File(workspace.getFolders().get(0), path);
        final File file = target.toPath().normalize().toFile();
        if (!file.getName().endsWith(DataFiles.EXTENSION))
        {
            throw refuse("not a " + DataFiles.EXTENSION + " file: ", path);
        }
        final File parent = file.getParentFile();
        if (parent == null || !parent.isDirectory())
        {
            throw refuse("no such folder: ", path);
        }
        if (!isInside(workspace.getFolders(), parent))
        {
            throw refuse("outside the folders of the project: ", path);
        }
        checkFree(workspace, file, path);
        return file;
    }

    /**
     * Tells whether a folder is in a folder of the project, the symbolic links followed.
     *
     * @param folders The folders of the project.
     * @param parent The folder, existing.
     * @return {@code true} if a folder of the project is or holds the folder.
     * @throws IOException If a folder cannot be read.
     */
    private static boolean isInside(List<File> folders, File parent) throws IOException
    {
        final Path real = parent.toPath().toRealPath();
        boolean inside = false;
        for (final File folder : folders)
        {
            inside = inside || real.startsWith(folder.toPath().toRealPath());
        }
        return inside;
    }

    /**
     * Refuses a path that belongs to something else than a journal: a folder, another file, or a data file of the
     * project deleted since, which the save may write again.
     *
     * @param workspace The workspace of the project.
     * @param file The file.
     * @param path The path given.
     * @throws IllegalArgumentException If a journal must not be written there.
     * @throws IOException If the file cannot be read.
     */
    private static void checkFree(Workspace workspace, File file, String path) throws IOException
    {
        final ProjectFile listed = workspace.getFile(file);
        if (file.isFile())
        {
            checkJournal(file, path);
        }
        else if (file.exists() || listed != null && !Journal.FORMAT.equals(listed.format()))
        {
            throw refuse(TAKEN, path);
        }
    }

    /**
     * Refuses a file the reader of the journals refuses.
     *
     * @param file The file, existing.
     * @param path The path given.
     * @throws IllegalArgumentException If the file is not a journal.
     * @throws IOException If the file cannot be read.
     */
    private static void checkJournal(File file, String path) throws IOException
    {
        try
        {
            Journal.read(Files.readAllBytes(file.toPath()), file.getPath());
        }
        catch (final DefinitionException exception)
        {
            throw new IllegalArgumentException(REFUSED + TAKEN + path, exception);
        }
    }

    /**
     * Creates the refusal of a path.
     *
     * @param reason The reason.
     * @param path The path given.
     * @return The refusal.
     */
    private static IllegalArgumentException refuse(String reason, String path)
    {
        return new IllegalArgumentException(REFUSED + reason + path);
    }

    /**
     * Private constructor.
     */
    private AgentJournal()
    {
        throw new UnsupportedOperationException();
    }
}
