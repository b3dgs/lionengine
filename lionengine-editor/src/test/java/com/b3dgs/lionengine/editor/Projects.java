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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * What the tests of the {@link Workspace} share: the particle files of the examples copied into a folder, the files
 * written by hand, the groups of a change of the drag, and a listener that records the changes.
 */
final class Projects
{
    /** The particle files of the examples, from the folder of this module. */
    static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/"
                                          + "com/b3dgs/lionengine/examples/editor");
    /** The key of the dust file below its folder. */
    static final String DUST = "particles/dust.json";
    /** The pointer of the drag. */
    static final String DRAG = "/drag";
    /** A particle file with a drag below zero, which the particle reader refuses. */
    static final String BROKEN = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "drag": -1
        }
        """;
    /** A particle file with a drag of 2. */
    static final String DRAG_TWO = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "drag": 2
        }
        """;

    /**
     * Copies the particle files of the examples into a folder.
     *
     * @param folder The folder receiving them.
     * @return The dust file of the copy.
     * @throws IOException If a file cannot be copied.
     */
    static File copyExamples(Path folder) throws IOException
    {
        final Path source = EXAMPLES.toPath();
        try (var paths = Files.walk(source))
        {
            for (final Path path : paths.toList())
            {
                final Path target = folder.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path))
                {
                    Files.createDirectories(target);
                }
                else
                {
                    Files.copy(path, target);
                }
            }
        }
        return folder.resolve(DUST).toFile();
    }

    /**
     * Writes a file.
     *
     * @param folder The folder.
     * @param name The path of the file in the folder.
     * @param text The content.
     * @return The file.
     * @throws IOException If the file cannot be written.
     */
    static File write(Path folder, String name, String text) throws IOException
    {
        final Path path = folder.resolve(name);
        Files.createDirectories(path.getParent());
        return Files.writeString(path, text, StandardCharsets.UTF_8).toFile();
    }

    /**
     * Returns the group of a change of the drag.
     *
     * @param drag The new drag.
     * @return The group, labeled {@code drag}.
     */
    static OperationGroup drag(long drag)
    {
        return new OperationGroup(List.of(Operation.replace(DRAG, drag)), "drag");
    }

    /**
     * Opens a workspace with the extension of the engine modules.
     *
     * @param folders The folders.
     * @return The workspace.
     */
    static Workspace engine(File... folders)
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        return new Workspace(registry, List.of(folders));
    }

    /**
     * Private constructor.
     */
    private Projects()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * A listener that records the changes, as {@code CHANGE file-name}.
     */
    static final class Recorder implements WorkspaceListener
    {
        /** The changes. */
        private final List<String> changes = new ArrayList<>();

        /**
         * Creates the listener.
         */
        Recorder()
        {
            super();
        }

        @Override
        public void notifyWorkspaceChanged(WorkspaceChange change, File file)
        {
            changes.add(change + " " + file.getName());
        }

        /**
         * Returns the changes recorded.
         *
         * @return The changes, in order.
         */
        List<String> getChanges()
        {
            return changes;
        }
    }
}
