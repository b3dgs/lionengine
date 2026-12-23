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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Finds what a save of the {@link Workspace} breaks on the disk (ADR-0496): a tileset that lost a tile is saved while
 * the level changed to stop using that tile is not, so the engine refuses the file of the level until its changes are
 * saved too.
 *
 * <p>
 * Created before the save with the files to save, it keeps their content on the disk; {@link #findBroken()}, called
 * after the save, checks the file on the disk of each document still changed. A file the engine refuses is broken by
 * the save when the engine accepts it with the former content of the files saved; a file refused before the save too is
 * left out. A file without unsaved changes is not looked at: no save can repair it.
 * </p>
 *
 * <p>
 * It writes and notifies nothing, and the problems of the workspace stay as they are: {@link Workspace#getFile(File)}
 * gives the problem of a broken file once that file is checked again. One object serves one save. Not thread-safe: the
 * thread that drives the workspace makes every call.
 * </p>
 *
 * @since 11.0.0
 */
public final class SaveCheck
{
    /** The workspace. */
    private final Workspace workspace;
    /** The content of the files to save before the save, by key, by folder of their resources. */
    private final Map<File, Map<ResourceKey, byte[]>> before = new HashMap<>();
    /** The files found broken, which stay so whatever is saved before the next search. */
    private final Set<File> broken = new HashSet<>();

    /**
     * Prepares the check of a save, before it: reads the files to save.
     *
     * @param workspace The workspace (never {@code null}).
     * @param files The files to save, opened in the workspace (never {@code null}, no {@code null} element).
     * @throws IllegalArgumentException If an argument or a file is {@code null}.
     * @throws IllegalStateException If a file is not opened.
     * @throws IOException If a file cannot be read; one that no longer exists is left out.
     */
    public SaveCheck(Workspace workspace, List<File> files) throws IOException
    {
        Checks.notNull(workspace, "Workspace");
        Checks.notNull(files, "Files");
        this.workspace = workspace;
        for (final File file : files)
        {
            final File path = workspace.require(file).getFile();
            final Map<ResourceKey, byte[]> contents = before.computeIfAbsent(workspace.getFolder(path),
                                                                             folder -> new HashMap<>());
            if (path.isFile())
            {
                contents.put(workspace.getKey(path), Files.readAllBytes(path.toPath()));
            }
        }
    }

    /**
     * Finds the changed documents whose files on the disk the save broke, as the disk and the documents are now: called
     * again after another save, it leaves out the files saved or repaired since. It costs one check per changed
     * document of the same resources as a file saved, and more for each one refused.
     *
     * @return The broken files, in opening order; a new list, empty if none.
     */
    public List<BrokenFile> findBroken()
    {
        final List<BrokenFile> found = new ArrayList<>();
        for (final File file : workspace.getOpened())
        {
            final Map<ResourceKey, byte[]> contents = before.get(workspace.getFolder(file));
            if (contents != null && workspace.isChanged(file))
            {
                final ProjectFile checked = check(file, DataFiles.NONE_EDITED);
                if (checked.hasProblem() && isBroken(file, contents))
                {
                    found.add(new BrokenFile(checked.problem(), findUnsaved(file)));
                }
            }
        }
        return found;
    }

    /**
     * Tells whether the save broke a file the engine refuses.
     *
     * @param file The file refused.
     * @param contents The former content of the files saved in its resources, by key.
     * @return {@code true} if the engine accepts it with that content, now or in a search before.
     */
    private boolean isBroken(File file, Map<ResourceKey, byte[]> contents)
    {
        if (!broken.contains(file) && !check(file, contents::get).hasProblem())
        {
            broken.add(file);
        }
        return broken.contains(file);
    }

    /**
     * Finds the changed documents to save for the engine to accept a broken file.
     *
     * @param file The broken file.
     * @return Their files, the file itself among them when its own changes are needed; empty if saving them would not
     *         repair it.
     */
    private List<File> findUnsaved(File file)
    {
        final File folder = workspace.getFolder(file);
        final List<OpenedFile> changed = new ArrayList<>();
        for (final File other : workspace.getOpened())
        {
            if (workspace.isChanged(other) && folder.equals(workspace.getFolder(other)))
            {
                changed.add(workspace.require(other));
            }
        }
        return UnsavedCauses.find(changed, edited -> !check(file, edited).hasProblem());
    }

    /**
     * Checks an opened file as it is on the disk, but for the content given.
     *
     * @param file The file.
     * @param edited Gives the content that replaces a file of the same resources, itself included, {@code null} to read
     *            the file.
     * @return The file checked.
     */
    private ProjectFile check(File file, Function<ResourceKey, byte[]> edited)
    {
        final OpenedFile document = workspace.require(file);
        final byte[] own = edited.apply(document.getDocument().getKey());
        return own == null ? workspace.read(file, document.getFolder(), edited)
                           : workspace.check(file, document.getFolder(), own, edited);
    }
}
