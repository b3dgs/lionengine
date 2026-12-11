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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * The files under the resource root of a document, offered to a resource key (desktop-editor.md, "Widgets by kind",
 * ADR-0362).
 */
final class ResourceFiles
{
    /** Separator of the folders of a key. */
    private static final char SLASH = '/';
    /** Start of the name of a hidden file or folder. */
    private static final String HIDDEN = ".";

    /**
     * Lists the files under the resource root of a document.
     *
     * @param file The file of the document.
     * @param key The path of its key in its resource root.
     * @return The paths of the files from the folder of the root, with {@code /}, hidden files and folders left out,
     *         in name order.
     * @throws IOException If the folder cannot be read.
     */
    static List<String> list(File file, String key) throws IOException
    {
        File root = file.getAbsoluteFile().getParentFile();
        for (int i = 0; i < key.length() && root != null; i++)
        {
            if (key.charAt(i) == SLASH)
            {
                root = root.getParentFile();
            }
        }
        List<String> keys = List.of();
        if (root != null)
        {
            final Path folder = root.toPath();
            try (Stream<Path> paths = Files.walk(folder))
            {
                keys = paths.filter(Files::isRegularFile)
                            .map(folder::relativize)
                            .filter(ResourceFiles::isVisible)
                            .map(path -> path.toString().replace(File.separatorChar, SLASH))
                            .sorted()
                            .toList();
            }
        }
        return keys;
    }

    /**
     * Tells whether a path is not hidden.
     *
     * @param path The path from the root.
     * @return {@code true} if no name of the path starts with a dot.
     */
    private static boolean isVisible(Path path)
    {
        boolean visible = true;
        for (int i = 0; i < path.getNameCount() && visible; i++)
        {
            visible = !path.getName(i).toString().startsWith(HIDDEN);
        }
        return visible;
    }

    /**
     * Private constructor.
     */
    private ResourceFiles()
    {
        throw new UnsupportedOperationException();
    }
}
