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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Round trip of every data file of the module {@code lionengine-showcase} of a registered format, each game folder with
 * the editor launcher of its game and the other folders with the engine only: opened as an edit document with the edit
 * format of the registry, saved, and checked (REQ-EDIT-003, REQ-EDIT-001, ADR-0330 decision 9, edit-documents.md,
 * "Saving and the round trip"). The auto-tiling rules files, which are not named {@code *.json}, are included. The
 * repository files are only read.
 */
final class ShowcaseRoundTripTest
{
    /** The folder of the files of the games, from the folder of this module. */
    private static final File GAMES = new File("../lionengine-showcase/src/main/resources"
                                               + "/com/b3dgs/lionengine/showcase");
    /** The extension of the auto-tiling rules files. */
    private static final String RULES = ".autotile";

    /**
     * Returns the data files of a folder: the {@code *.json} files and the auto-tiling rules files, in name order.
     *
     * @param folder The folder.
     * @return The files.
     * @throws IOException If the folder cannot be walked.
     */
    private static List<Path> files(File folder) throws IOException
    {
        try (Stream<Path> walk = Files.walk(folder.toPath()))
        {
            return walk.filter(Files::isRegularFile)
                       .filter(file -> file.toString().endsWith(".json") || file.toString().endsWith(RULES))
                       .sorted()
                       .toList();
        }
    }

    /**
     * Round-trips the files of a folder.
     *
     * @param folder The folder, the resource root of its files.
     * @param extension The extension of the editor launcher of the game, {@code null} for the engine only.
     * @param counts The files by format, filled.
     * @throws IOException If a file cannot be read.
     */
    private static void roundTrip(File folder, EditorExtension extension, Map<String, Integer> counts)
            throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        if (extension != null)
        {
            extension.register(registry);
        }
        final Resources resources = new Resources(new FileProvider(folder));
        for (final Path path : files(folder))
        {
            final File file = path.toFile();
            final JsonValue root = new JsonReader().read(Files.readAllBytes(path), file.getPath());
            final JsonValue format = root.asObject().get("format");
            final EditFormat edit = format == null ? null : registry.getEditFormat(format.asString(), folder);
            if (edit != null)
            {
                final String key = folder.toPath().relativize(path).toString().replace(File.separatorChar, '/');
                RoundTrip.check(file, edit, resources, new ResourceKey(key));
                counts.merge(edit.name(), Integer.valueOf(1), Integer::sum);
            }
        }
    }

    /**
     * Test every data file of the showcase of a registered format: the three conditions of the round trip hold, and
     * the number of files by format is the expected one.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testShowcaseRoundTrip() throws IOException
    {
        final Map<String, Integer> counts = new TreeMap<>();
        final Map<String, EditorExtension> games = new TreeMap<>();
        ShowcaseDataTest.games().forEach(game -> games.put((String) game.get()[0], (EditorExtension) game.get()[1]));
        final List<String> folders = new ArrayList<>(games.keySet());
        folders.add("colonnade");
        folders.add("common");
        folders.add("launcher");

        for (final String folder : folders)
        {
            final File files = new File(GAMES, folder);
            assertTrue(files.isDirectory(), files.getAbsolutePath());
            roundTrip(files, games.get(folder), counts);
        }

        assertEquals(Map.ofEntries(Map.entry("lionengine.autotile", Integer.valueOf(7)),
                                   Map.entry("lionengine.background", Integer.valueOf(5)),
                                   Map.entry("lionengine.items", Integer.valueOf(2)),
                                   Map.entry("lionengine.level", Integer.valueOf(1)),
                                   Map.entry("lionengine.object", Integer.valueOf(3)),
                                   Map.entry("lionengine.pages", Integer.valueOf(1)),
                                   Map.entry("lionengine.panel", Integer.valueOf(3)),
                                   Map.entry("lionengine.particle-effect", Integer.valueOf(5)),
                                   Map.entry("lionengine.particles", Integer.valueOf(82)),
                                   Map.entry("lionengine.playtest", Integer.valueOf(2)),
                                   Map.entry("lionengine.sheet", Integer.valueOf(83)),
                                   Map.entry("lionengine.skeleton", Integer.valueOf(1)),
                                   Map.entry("lionengine.strings", Integer.valueOf(72)),
                                   Map.entry("lionengine.theme", Integer.valueOf(4)),
                                   Map.entry("lionengine.tileset", Integer.valueOf(4)),
                                   Map.entry("lionengine.water", Integer.valueOf(4))),
                     counts);
    }
}
