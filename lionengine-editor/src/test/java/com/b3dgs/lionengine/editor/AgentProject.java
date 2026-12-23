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

import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The project of the tests of the command {@code render} and of the agent server: the meadow of the examples with the
 * files it names, the crate, the dust and the sheet of the hero, read with the views of the engine, the engine formats
 * and the game data of the examples at 32 pixels per meter.
 */
final class AgentProject
{
    /** The folder of the resources of the examples. */
    static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples");
    /** The level. */
    static final String LEVEL = "level/meadow.json";
    /** The object. */
    static final String CRATE = "editor/objects/crate.json";
    /** The particles. */
    static final String DUST = "editor/particles/dust.json";
    /** The sheet. */
    static final String HERO = "hero.json";
    /** The tileset, a format without picture. */
    static final String TILESET = "tilemap/tileset/meadow.json";
    /** Pixels per meter of the project. */
    static final int SCALE = 32;
    /** The data files of the project. */
    static final List<String> DATA = List.of(LEVEL,
                                             TILESET,
                                             CRATE,
                                             DUST,
                                             "graphics/background/valley.json",
                                             HERO);
    /** The files of the project but the sheet. */
    private static final List<String> FILES = List.of(LEVEL,
                                                      TILESET,
                                                      "tutorial/platformer/images/tiles.png",
                                                      CRATE,
                                                      DUST,
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png");

    /**
     * The extension of the project: the views of the engine, the engine formats, the game data of the examples, the
     * scale and the sprite of the crate.
     *
     * @param registry The registry.
     */
    static void register(EditorRegistry registry)
    {
        registry.setPictures(new ViewPictures());
        new EngineExtension().register(registry);
        new ExamplesGame().register(registry);
        registry.setPixelsPerMeter(SCALE);
        registry.addObjectSprite(new ResourceKey(CRATE), new ResourceKey(HERO), "walk");
    }

    /**
     * Copies the files of the project.
     *
     * @param folder The folder.
     * @throws IOException If a copy fails.
     */
    static void copy(Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            final Path target = folder.resolve(path);
            Files.createDirectories(target.getParent());
            Files.copy(new File(EXAMPLES, path).toPath(), target);
        }
        for (final String path : List.of(HERO, "hero.png"))
        {
            Files.copy(new File(EXAMPLES, "editor/" + path).toPath(), folder.resolve(path));
        }
    }

    /**
     * Writes the tileset of the level with other rows, its first tile solid, over the one copied.
     *
     * @param folder The folder.
     * @param rows The rows, of 8 tiles, at most 4 for its image.
     * @return The tileset file.
     * @throws IOException If the file cannot be written.
     */
    static File writeTileset(Path folder, long rows) throws IOException
    {
        return Projects.write(folder,
                              TILESET,
                              "{\"format\": \"lionengine.tileset\", \"version\": 1, "
                                       + "\"image\": \"tutorial/platformer/images/tiles.png\", \"cellWidth\": 32, "
                                       + "\"cellHeight\": 32, \"columns\": 8, \"rows\": " + rows
                                       + ", \"tiles\": [{\"tile\": 0, \"collision\": \"solid\"}]}");
    }

    /**
     * Private constructor.
     */
    private AgentProject()
    {
        throw new UnsupportedOperationException();
    }
}
