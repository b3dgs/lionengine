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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelGrid;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.Tileset;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetWriter;

/**
 * Builds the files of an imported level from what a loader read (level-format.md, "Import of Tiled and LDtk"): a
 * tileset file for each tileset its tile maps use, written by the {@link TilesetWriter} of {@code tilemap} from the
 * {@link Tileset} of the first map over it ({@link TilesetDefinition#of(Tileset)}: its image and grid, the collision,
 * slopes and animations of its tiles, the key of its rules file); a tile layer for each tile map, of the same name,
 * over its tileset file ({@link TileLayer#of(String, ResourceKey, TileMap)}); the object layer
 * {@value ImportObjects#LAYER} above them, when the source has objects; the level written by the {@link LevelWriter} of
 * {@code level}, with the {@code comment} of the objects to review.
 *
 * <p>
 * A tileset file is named after the sheet of its tileset, its {@code .tsj} file (the map for a tileset embedded in a
 * Tiled map) or its image (LDtk), without extension, followed by {@value #TILESET_SUFFIX}{@code .json}. Refused, as a
 * level the format cannot hold: no tile layer, tile layers of different sizes, tilesets of different cell sizes (an
 * LDtk layer of another grid), a tile layer without a name, two layers of one name, two files of one name. A tileset
 * whose terrain rules come from a Tiled wang set is written without them (a tileset file names a rules file), reported
 * for review.
 * </p>
 */
final class ImportedLevel
{
    /** The suffix of the name of a tileset file, before its extension. */
    static final String TILESET_SUFFIX = "-tiles";
    /** Separator of the parts of an error or a line of review. */
    private static final String COLON = ": ";

    /**
     * Returns the name of a file without its folders and its extension.
     *
     * @param path The path of the file, with {@code /} separators.
     * @return Its last segment, up to its last dot.
     */
    static String baseName(String path)
    {
        final String name = path.substring(path.lastIndexOf('/') + 1);
        final int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /** The registry of the game. */
    private final EditorRegistry registry;
    /** The source file as given, for the lines of review. */
    private final String source;
    /** The key of the source, for the errors. */
    private final ResourceKey key;
    /** The side of a tile, in meters. */
    private final double tileSize;
    /** The files of the import. */
    private final ImportOutput output;
    /** The writer of the tileset files. */
    private final TilesetWriter tilesets = new TilesetWriter();
    /** The key of the tileset file of each sheet, by the id of the sheet. */
    private final Map<ResourceKey, ResourceKey> written = new HashMap<>();
    /** The lines of review. */
    private final List<String> review = new ArrayList<>();

    /**
     * Creates the builder of an imported level.
     *
     * @param registry The registry of the game.
     * @param source The source file as given, for the lines of review.
     * @param key The key of the source, for the errors.
     * @param tileSize The side of a tile, in meters.
     * @param output The files of the import, receiving the tileset files and the level.
     */
    ImportedLevel(EditorRegistry registry, String source, ResourceKey key, double tileSize, ImportOutput output)
    {
        super();

        this.registry = registry;
        this.source = source;
        this.key = key;
        this.tileSize = tileSize;
        this.output = output;
    }

    /**
     * Builds the files of the level.
     *
     * @param read What the loader read.
     * @param name The name of the level file in the folder.
     * @throws DefinitionException If the format cannot hold the level, an object file of the import table is not
     *             valid JSON, or two files have one name.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an object file of the import table is missing.
     */
    void build(SourceLevel read, String name)
    {
        final List<TileMap> maps = read.maps();
        checkMaps(maps, read.names(), read.layout() == null);
        final int count = maps.size();
        final List<LevelLayer> layers = new ArrayList<>(count + 1);
        for (int i = 0; i < count; i++)
        {
            final TileMap map = maps.get(i);
            layers.add(TileLayer.of(read.names().get(i), tileset(map.getTileset()), map));
        }
        final ImportValues values = new ImportValues(registry, output.resources(), name);
        final ImportPlane plane = new ImportPlane(tileSize, read.layout());
        final ImportObjects objects = new ImportObjects(registry, values, source, plane);
        final ObjectLayer layer = objects.build(read.objects());
        if (layer != null)
        {
            checkName(layer.name(), read.names());
            layers.add(layer);
        }
        final TileMap first = maps.get(0);
        final LevelGrid grid = LevelGrid.of(read.layout());
        final Level level = new Level(first.getWidth(),
                                      first.getHeight(),
                                      tileSize,
                                      layers,
                                      null,
                                      null,
                                      grid,
                                      read.heights());
        review.addAll(objects.getReview());
        add(name, write(level, name, objects.getComments(count)));
    }

    /**
     * Returns the lines of review.
     *
     * @return The lines, the tilesets first, then the objects in their order; unmodifiable.
     */
    List<String> getReview()
    {
        return Collections.unmodifiableList(review);
    }

    /**
     * Checks that the format can hold the tile maps of a source.
     *
     * @param maps The tile maps.
     * @param names The name of each map.
     * @param square {@code true} for square cells, whose tilesets have one cell size.
     * @throws DefinitionException If there is no map, two maps differ in size, two square ones in cell size, or a name
     *             is empty or given twice.
     */
    private void checkMaps(List<TileMap> maps, List<String> names, boolean square)
    {
        if (maps.isEmpty())
        {
            throw error("No tile layer to import");
        }
        final TileMap first = maps.get(0);
        final Set<String> found = new HashSet<>();
        final int count = maps.size();
        for (int i = 0; i < count; i++)
        {
            final TileMap map = maps.get(i);
            final String name = names.get(i);
            if (map.getWidth() != first.getWidth() || map.getHeight() != first.getHeight())
            {
                throw error("Tile layers of different sizes: " + name);
            }
            if (square
                && (map.getTileWidth() != first.getTileWidth() || map.getTileHeight() != first.getTileHeight()))
            {
                throw error("Tilesets of different cell sizes: " + name);
            }
            if (name.isEmpty() || !found.add(name))
            {
                throw error("Tile layer without a name, or two layers of one name: " + name);
            }
        }
    }

    /**
     * Checks that the name of the object layer is not the name of a tile layer.
     *
     * @param name The name of the object layer.
     * @param names The names of the tile layers.
     * @throws DefinitionException If a tile layer has that name.
     */
    private void checkName(String name, List<String> names)
    {
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            if (names.get(i).equals(name))
            {
                throw error("A tile layer has the name of the object layer: " + name);
            }
        }
    }

    /**
     * Returns the key of the tileset file of a tileset, adding the file for its first map.
     *
     * @param tileset The tileset of a map.
     * @return The key of its tileset file.
     * @throws DefinitionException If another file of the import has its name.
     */
    private ResourceKey tileset(Tileset tileset)
    {
        final ResourceKey sheet = tileset.getId();
        ResourceKey file = written.get(sheet);
        if (file == null)
        {
            final TilesetDefinition definition = TilesetDefinition.of(tileset);
            if (definition.getAutoTileRulesKey() == null && definition.getAutoTileRules().size() > 0)
            {
                review.add(source + ": tileset " + sheet.path() + COLON
                           + "the terrain rules of its Tiled wang set are not written, a tileset file names a rules"
                           + " file");
            }
            file = add(baseName(sheet.path()) + TILESET_SUFFIX + DataFiles.EXTENSION, tilesets.write(definition));
            written.put(sheet, file);
        }
        return file;
    }

    /**
     * Adds a file to the import.
     *
     * @param name The name of the file in the folder.
     * @param bytes The bytes of the file.
     * @return The key of the file.
     * @throws DefinitionException If another file of the import has the name.
     */
    private ResourceKey add(String name, byte[] bytes)
    {
        if (output.has(name))
        {
            throw error("Two files of the import have one name: " + name);
        }
        return output.add(name, bytes);
    }

    /**
     * Writes the level, with the comments of its objects to review.
     *
     * @param level The level.
     * @param name The name of the level file.
     * @param comments The comments, by the path of their object.
     * @return The bytes of the level file.
     */
    private static byte[] write(Level level, String name, Map<String, String> comments)
    {
        final byte[] bytes = new LevelWriter().write(level);
        return comments.isEmpty() ? bytes : JsonTree.comment(bytes, name, comments);
    }

    /**
     * Creates the error of a level the format cannot hold.
     *
     * @param message The message.
     * @return The error of the source.
     */
    private DefinitionException error(String message)
    {
        return new DefinitionException(message,
                                       key.path(),
                                       DefinitionException.UNKNOWN,
                                       DefinitionException.UNKNOWN,
                                       null);
    }
}
