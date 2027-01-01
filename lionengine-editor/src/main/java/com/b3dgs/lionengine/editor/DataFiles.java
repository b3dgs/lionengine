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
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Finds the data files under the paths of a command, and opens one as a {@link DataFile}.
 *
 * <p>
 * A file named on the command line is taken whatever its name; a folder is walked recursively, in name order, for its
 * files named {@code *.json}, leaving out the folders {@code target} and {@code node_modules} and the hidden folders
 * (a name starting with {@code .}).
 * </p>
 *
 * <p>
 * A file is opened with the resources of its root and its key in them: the nearest folder holding it whose path ends
 * with a resource root of the registry ({@link EditorRegistry#getRoots()}), its key its path in that folder; under no
 * root, its own folder and its name.
 * </p>
 */
final class DataFiles
{
    /** Extension of the data files. */
    static final String EXTENSION = ".json";
    /** Extension of the auto-tiling rules files named without {@link #EXTENSION}, listed in a project. */
    static final String RULES_EXTENSION = ".autotile";
    /** Extensions of the data files. */
    private static final List<String> DATA = List.of(EXTENSION);
    /** Extensions of the files of a project. */
    private static final List<String> PROJECT = List.of(EXTENSION, RULES_EXTENSION);
    /** Gives no file as edited: every file is read from the disk. */
    static final Function<ResourceKey, byte[]> NONE_EDITED = key -> null;
    /** Separator of the resource paths. */
    private static final char SLASH = '/';

    /**
     * Adds the data files of a path, in name order.
     *
     * @param path An existing file or folder.
     * @param files The list receiving the files.
     */
    static void collect(File path, List<File> files)
    {
        if (path.isDirectory())
        {
            walk(path, files, DATA);
        }
        else
        {
            files.add(path);
        }
    }

    /**
     * Adds the files of a folder of a project, in name order: its data files, and its auto-tiling rules files named
     * {@code *.autotile} (desktop-editor.md, "The project and its files").
     *
     * @param folder An existing folder.
     * @param files The list receiving the files.
     */
    static void collectProject(File folder, List<File> files)
    {
        walk(folder, files, PROJECT);
    }

    /**
     * Adds the files of a folder with an extension, in name order.
     *
     * @param folder An existing folder.
     * @param files The list receiving the files.
     * @param extension The end of the names of the files.
     */
    static void collect(File folder, List<File> files, String extension)
    {
        walk(folder, files, List.of(extension));
    }

    /**
     * Opens a data file for its reader.
     *
     * @param file The file.
     * @param source The name of the file in the reports.
     * @param root The root value of the file, read with this source.
     * @param roots The resource roots, paths with {@code /} separators.
     * @return The data file, with the resources of its root.
     * @throws IllegalArgumentException If the file has no folder.
     */
    static DataFile open(File file, String source, JsonValue root, List<String> roots)
    {
        return open(file, null, source, root, roots, NONE_EDITED);
    }

    /**
     * Opens a data file for its reader, served by a given folder when no folder holding it is a resource root.
     *
     * @param file The file.
     * @param fallback The folder serving the file when no folder holding it is a resource root, a parent folder of the
     *            file; {@code null} for the folder of the file.
     * @param source The name of the file in the reports.
     * @param root The root value of the file, read with this source.
     * @param roots The resource roots, paths with {@code /} separators.
     * @param edited Gives the bytes of a file of the resources as edited, {@code null} to read the file.
     * @return The data file, with the resources of its root.
     * @throws IllegalArgumentException If the file has no folder.
     */
    static DataFile open(File file,
                         File fallback,
                         String source,
                         JsonValue root,
                         List<String> roots,
                         Function<ResourceKey, byte[]> edited)
    {
        final File parent = fallback == null ? file.getAbsoluteFile().getParentFile() : fallback;
        if (parent == null)
        {
            throw new IllegalArgumentException("File has no folder: " + file);
        }
        final Location location = locate(file, parent, roots);
        return new DataFile(source,
                            root,
                            new Resources(new EditedProvider(new FileProvider(location.folder()), edited)),
                            new ResourceKey(location.key()),
                            location.folder());
    }

    /**
     * Returns the key of a file in the resources of its resource root, as {@link #locate(File, File, List)} finds it.
     *
     * @param file The file.
     * @param fallback The folder serving the file when no folder holding it is a resource root.
     * @param roots The resource roots of the registry.
     * @return The key of the file.
     */
    static ResourceKey key(File file, File fallback, List<String> roots)
    {
        return new ResourceKey(locate(file, fallback, roots).key());
    }

    /**
     * Finds the resource root of a data file and its key in it.
     *
     * @param file The file.
     * @param fallback The folder serving the file when no folder holding it is a resource root, a parent folder of the
     *            file.
     * @param roots The resource roots, paths with {@code /} separators.
     * @return The nearest folder holding the file whose path ends with a root and the path of the file in it, else the
     *         fallback folder and the path of the file in it.
     */
    static Location locate(File file, File fallback, List<String> roots)
    {
        final File absolute = file.getAbsoluteFile();
        File folder = absolute.getParentFile();
        while (folder != null && !isRoot(folder, roots))
        {
            folder = folder.getParentFile();
        }
        if (folder == null)
        {
            folder = fallback.getAbsoluteFile();
        }
        final String path = absolute.getPath().substring(folder.getPath().length() + 1);
        return new Location(absolute, folder, path.replace(File.separatorChar, SLASH));
    }

    /**
     * Tells whether a folder is a resource root.
     *
     * @param folder The absolute folder.
     * @param roots The resource roots.
     * @return {@code true} if its path, with {@code /} separators, ends with a root after a separator.
     */
    private static boolean isRoot(File folder, List<String> roots)
    {
        final String path = folder.getPath().replace(File.separatorChar, SLASH);
        boolean found = false;
        final int count = roots.size();
        for (int i = 0; !found && i < count; i++)
        {
            found = path.endsWith(SLASH + roots.get(i));
        }
        return found;
    }

    /**
     * Adds the data files of a folder and its sub-folders, in name order.
     *
     * @param folder The folder.
     * @param files The list receiving the files.
     * @param extensions The ends of the names of the files added.
     */
    private static void walk(File folder, List<File> files, List<String> extensions)
    {
        final File[] children = folder.listFiles();
        if (children != null)
        {
            Arrays.sort(children);
            for (final File child : children)
            {
                if (child.isDirectory())
                {
                    walkFolder(child, files, extensions);
                }
                else if (isListed(child.getName(), extensions))
                {
                    files.add(child);
                }
            }
        }
    }

    /**
     * Walks a sub-folder, unless it is left out.
     *
     * @param folder The sub-folder.
     * @param files The list receiving the files.
     * @param extensions The ends of the names of the files added.
     */
    private static void walkFolder(File folder, List<File> files, List<String> extensions)
    {
        final String name = folder.getName();
        final boolean skipped = "target".equals(name) || "node_modules".equals(name) || name.startsWith(".");
        if (!skipped)
        {
            walk(folder, files, extensions);
        }
    }

    /**
     * Tells whether a file of a folder is listed.
     *
     * @param name The name of the file.
     * @param extensions The ends of the names of the files listed.
     * @return {@code true} if its name ends with one of the extensions.
     */
    private static boolean isListed(String name, List<String> extensions)
    {
        boolean listed = false;
        for (final String extension : extensions)
        {
            listed = listed || name.endsWith(extension);
        }
        return listed;
    }

    /**
     * Replaces a file with bytes: written to a temporary file of its folder, then moved over the file.
     *
     * @param file The file, existing.
     * @param bytes The new content.
     * @throws IOException If the temporary file cannot be written or moved.
     */
    static void replace(File file, byte[] bytes) throws IOException
    {
        final Path target = file.toPath().toAbsolutePath();
        final Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try
        {
            if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix"))
            {
                Files.setPosixFilePermissions(temporary, Files.getPosixFilePermissions(target));
            }
            Files.write(temporary, bytes);
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Writes a file: replaced as {@link #replace(File, byte[])} when it exists, else created.
     *
     * @param file The file.
     * @param bytes The content.
     * @throws IOException If the file cannot be written; an existing file is unchanged.
     */
    static void write(File file, byte[] bytes) throws IOException
    {
        if (file.isFile())
        {
            replace(file, bytes);
        }
        else
        {
            Files.write(file.toPath(), bytes);
        }
    }

    /**
     * Returns a file as the workspace names it.
     *
     * @param file The file (never {@code null}).
     * @return The file, absolute and normalized.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    static File normalize(File file)
    {
        Checks.notNull(file, "File");
        return file.getAbsoluteFile().toPath().normalize().toFile();
    }

    /**
     * Returns the format of a file.
     *
     * @param root The root value of the file.
     * @return The text of its member {@value Configuration#FORMAT}, {@code null} if the root is not an object or has
     *         no such text member.
     */
    static String formatOf(JsonValue root)
    {
        String format = null;
        if (root.getKind() == JsonValue.Kind.OBJECT)
        {
            final JsonValue value = root.asObject().get(Configuration.FORMAT);
            if (value != null && value.getKind() == JsonValue.Kind.STRING)
            {
                format = value.asString();
            }
        }
        return format;
    }

    /**
     * Private constructor.
     */
    private DataFiles()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Where a data file lives: its folder as a resource root and its key in it.
     *
     * @param file The absolute file.
     * @param folder The absolute folder the resources of the file read.
     * @param key The key of the file in those resources, with {@code /} separators.
     */
    record Location(File file, File folder, String key)
    {
    }
}
