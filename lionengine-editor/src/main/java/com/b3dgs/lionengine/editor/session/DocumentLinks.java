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
package com.b3dgs.lionengine.editor.session;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The documents of a game linked to the files of a workspace by their resource key, with the hash the game last
 * reported for each.
 */
final class DocumentLinks
{
    /** The workspace. */
    private final Workspace workspace;
    /** The linked files, by key, in linking order. */
    private final Map<String, File> files = new LinkedHashMap<>();
    /** The keys, by linked file. */
    private final Map<File, String> keys = new HashMap<>();
    /** The hash of the game's document, by key, when known. */
    private final Map<String, String> hashes = new HashMap<>();
    /** The keys with no file in the project, in order. */
    private final Set<String> leftOut = new LinkedHashSet<>();
    /** Why the last file could not be opened, {@code null} if none failed since the last link or document. */
    private String problem;

    /**
     * Creates empty links.
     *
     * @param workspace The workspace.
     */
    DocumentLinks(Workspace workspace)
    {
        this.workspace = workspace;
    }

    /**
     * Links the document of a key to its file, opening it in the workspace if needed.
     *
     * @param key The key of the document in the game.
     * @return The file, {@code null} if the project has none or it cannot be opened (the key is then left out).
     */
    File link(String key)
    {
        problem = null;
        File file = files.get(key);
        if (file == null)
        {
            file = find(key);
            if (file != null)
            {
                files.put(key, file);
                keys.put(file, key);
            }
            else
            {
                leftOut.add(key);
            }
        }
        return file;
    }

    /**
     * Finds and opens the file of a key: a data file of the project whose path ends with the key and whose document
     * has that key.
     *
     * @param key The key.
     * @return The file, {@code null} if none.
     */
    private File find(String key)
    {
        final String suffix = "/" + key;
        File found = null;
        for (final ProjectFile data : workspace.getFiles())
        {
            final String path = data.file().getPath().replace(File.separatorChar, '/');
            if (found == null && path.endsWith(suffix) && hasKey(data.file(), key))
            {
                found = data.file();
            }
        }
        return found;
    }

    /**
     * Opens a file and tells whether its document has a key.
     *
     * @param file The file.
     * @param key The key.
     * @return {@code true} if it opens with that key.
     */
    private boolean hasKey(File file, String key)
    {
        boolean same = false;
        if (workspace.canOpen(file))
        {
            try
            {
                same = workspace.open(file).getKey().path().equals(key);
            }
            catch (final IOException | DefinitionException | ResourceException exception)
            {
                problem = describe(exception);
            }
        }
        return same;
    }

    /**
     * Returns the document of a linked file, opening it again if the workspace closed it.
     *
     * @param file The file.
     * @return The document, {@code null} if it cannot be opened.
     */
    EditDocument document(File file)
    {
        EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            try
            {
                document = workspace.open(file);
            }
            catch (final IOException | DefinitionException | ResourceException exception)
            {
                problem = describe(exception);
            }
        }
        return document;
    }

    /**
     * Returns the key of a linked file.
     *
     * @param file The file.
     * @return The key, {@code null} if not linked.
     */
    String getKey(File file)
    {
        return keys.get(file);
    }

    /**
     * Sets the hash of the game's document.
     *
     * @param key The key.
     * @param hash The hash, {@code null} when unknown.
     */
    void setGameHash(String key, String hash)
    {
        hashes.put(key, hash);
    }

    /**
     * Returns the hash of the game's document.
     *
     * @param key The key.
     * @return The hash, {@code null} if unknown.
     */
    String getGameHash(String key)
    {
        return hashes.get(key);
    }

    /**
     * Returns the linked files whose document differs from the game's.
     *
     * @return The files, in linking order.
     */
    List<File> getDifferent()
    {
        final List<File> different = new ArrayList<>();
        for (final Map.Entry<String, File> link : files.entrySet())
        {
            final EditDocument document = document(link.getValue());
            if (document == null || !document.getHash().equals(hashes.get(link.getKey())))
            {
                different.add(link.getValue());
            }
        }
        return different;
    }

    /**
     * Returns the linked files.
     *
     * @return The files, in linking order; a copy.
     */
    List<File> getFiles()
    {
        return new ArrayList<>(files.values());
    }

    /**
     * Describes an error of a file or of a group for a report.
     *
     * @param exception The error.
     * @return Its message, its class name if it has none.
     */
    static String describe(Exception exception)
    {
        final String message = exception.getMessage();
        return message == null ? exception.getClass().getName() : message;
    }

    /**
     * Returns why the last file could not be opened, or a default reason.
     *
     * @param otherwise The reason when no file failed to open.
     * @return The reason.
     */
    String getProblem(String otherwise)
    {
        return problem == null ? otherwise : problem;
    }

    /**
     * Returns the keys with no file.
     *
     * @return The keys, in order; a copy.
     */
    List<String> getLeftOut()
    {
        return new ArrayList<>(leftOut);
    }

    /**
     * Forgets every link.
     */
    void clear()
    {
        files.clear();
        keys.clear();
        hashes.clear();
        leftOut.clear();
        problem = null;
    }
}
