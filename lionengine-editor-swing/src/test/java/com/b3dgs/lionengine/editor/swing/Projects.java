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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What the tests of the window share: the particle files of the examples copied into a folder, a file the particle
 * reader refuses, the group of a change of the drag and the registry of the engine.
 */
final class Projects
{
    /** The particle files of the examples, from the folder of this module. */
    static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/"
                                          + "com/b3dgs/lionengine/examples/editor");
    /** The key of the dust file below its folder. */
    static final String DUST = "particles/dust.json";
    /** The key of the broken file below its folder. */
    static final String BROKEN = "particles/broken.json";
    /** The line of the drag in the broken file. */
    static final int BROKEN_LINE = 4;
    /** The drag of the dust file. */
    static final long OLD_DRAG = 4L;
    /** The drag after the change. */
    static final long NEW_DRAG = 6L;
    /** A particle file with a drag below zero, which the particle reader refuses, the drag on line 4. */
    private static final String BROKEN_TEXT = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "drag": -1
        }
        """;

    /**
     * Copies the particle files of the examples into a folder, with a broken particle file beside them.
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
        Files.writeString(folder.resolve(BROKEN), BROKEN_TEXT, StandardCharsets.UTF_8);
        return getFile(folder, DUST);
    }

    /**
     * Returns a file of a copy as the workspace names it.
     *
     * @param folder The folder of the copy.
     * @param key The key of the file below the folder.
     * @return The file, absolute and normalized.
     */
    static File getFile(Path folder, String key)
    {
        return folder.resolve(key).toAbsolutePath().normalize().toFile();
    }

    /**
     * Returns the group of a change of the drag.
     *
     * @param drag The new drag.
     * @return The group, labeled {@code drag}.
     */
    static OperationGroup drag(long drag)
    {
        return new OperationGroup(List.of(Operation.replace("/drag", drag)), "drag");
    }

    /**
     * Reads the drag of the dust file with the engine reader.
     *
     * @param folder The folder of the copy.
     * @return The drag.
     */
    static double readDrag(Path folder)
    {
        return new ParticleLoader(new Resources(new FileProvider(folder.toFile()))).load(new ResourceKey(DUST))
                             .getDrag();
    }

    /**
     * Returns a registry filled with the extension of the engine modules.
     *
     * @return The registry.
     */
    static EditorRegistry engine()
    {
        return EditorLauncher.createRegistry(new ViewPictures());
    }

    /**
     * Private constructor.
     */
    private Projects()
    {
        throw new UnsupportedOperationException();
    }
}
