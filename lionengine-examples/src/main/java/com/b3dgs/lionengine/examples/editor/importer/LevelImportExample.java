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
package com.b3dgs.lionengine.examples.editor.importer;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.b3dgs.lionengine.editor.ImportReport;
import com.b3dgs.lionengine.editor.LevelImport;
import com.b3dgs.lionengine.editor.LevelImporter;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The import of a Tiled map into the level format of the engine, headless (level-format.md, "The importers and the
 * command import", REQ-EDIT-008, REQ-EDIT-010, ADR-0386).
 *
 * <p>
 * The launcher of a game gives the editor its import table: here the object of type {@value HillsGame#PLAYER} of the
 * map {@value #MAP} becomes an object of the kind {@value HillsGame#RUNNER}, whose schema gives the type of its values
 * ({@link HillsGame}, {@link com.b3dgs.lionengine.editor.EditorRegistry#addImport(LevelImport)}); a game whose objects
 * are object files names the file instead, and an object of no entry becomes a shape. The {@link LevelImporter} reads
 * the map with the Tiled loader of the engine, then writes the level file and the tileset file of its tiles into a
 * folder of the resource root of the map ({@value #FOLDER}), their keys those of that root, after checking them with
 * the readers of the engine; the game then reads the level as any other with {@link LevelReader}. An import is done
 * once: a file of the folder is never written over, and a second import of the same map writes nothing, its files
 * having the same bytes. The command line of the editor does the same: {@code import <map> <folder>} with the launcher
 * of the game.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelImportExample
{
    /** The Tiled map, in the resource root {@value HillsGame#ROOT}. */
    public static final String MAP = "composition/hills/hills.tmj";
    /** The folder receiving the imported files, in the resource root. */
    public static final String FOLDER = "imported";

    /**
     * Private constructor.
     */
    private LevelImportExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Imports the map of a resource root into its folder {@value #FOLDER}, created if needed, then reads the level
     * back.
     *
     * @param root The folder of the resource root {@value HillsGame#ROOT}, holding the map, its tileset and its image.
     * @return The report of the import and the level read back.
     * @throws IOException If a file cannot be read or written, or a file of the folder has other bytes.
     */
    public static Result run(File root) throws IOException
    {
        final Path folder = Files.createDirectories(root.toPath().resolve(FOLDER));
        final LevelImporter importer = new LevelImporter(HillsGame.createRegistry());
        final ImportReport report = importer.importLevel(root.toPath().resolve(MAP).toFile(),
                                                         null,
                                                         TileMap.DEFAULT_TILE_SIZE,
                                                         folder.toFile());
        final Level level = LevelReader.load(new Resources(new FileProvider(root)),
                                             new ResourceKey(FOLDER + "/" + report.level().getName()),
                                             null,
                                             null);
        return new Result(report, level);
    }

    /**
     * What an import gave.
     *
     * @param report The report of the import: the files written and the lines to review.
     * @param level The level read back from the file written.
     * @since 11.0.0
     */
    public record Result(ImportReport report, Level level)
    {
        // Value type of the example.
    }
}
