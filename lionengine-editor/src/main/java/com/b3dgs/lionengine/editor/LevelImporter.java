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
import java.nio.file.NoSuchFileException;
import java.util.Locale;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.LdtkMapLoader;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * Imports a Tiled map or a level of an LDtk project into the level format of the engine, once (REQ-EDIT-008,
 * REQ-EDIT-010, ADR-0333 decision 3, level-format.md, "The importers and the command import", decisions 14 to 18):
 * the importer of the command {@code import} and of the menu of the window.
 *
 * <p>
 * The source is read by the loader of the engine, {@link TiledMapLoader#loadLayers(SheetGroup, ResourceKey)} for a
 * {@code .tmj} map or {@link LdtkMapLoader#load(SheetGroup, ResourceKey, String)} for a level of a {@code .ldtk}
 * project, over a sheet group of headless textures released when the import ends; the editor parses no Tiled or LDtk
 * file itself. The source is read with the resources of its resource root, as {@code validate} reads a file: the
 * nearest folder holding it whose path ends with a resource root of the registry ({@link EditorRegistry#getRoots()}),
 * else its own folder. What the loader refuses stays refused, with its message.
 * </p>
 *
 * <p>
 * The result, written into a folder: a level file ({@code lionengine.level}) named after the Tiled map, or after the
 * identifier of the LDtk level, and a tileset file ({@code lionengine.tileset}) for each tileset the tile layers use,
 * named after its sheet ({@value ImportedLevel#TILESET_SUFFIX}{@code .json} after the name of its {@code .tsj} file,
 * of the map for an embedded tileset, or of its image for LDtk), written by the writers of {@code level} and
 * {@code tilemap}. Their keys are those of the resources of the folder, its resource root as {@code validate} reads it.
 * The level has the size of the tile layers and the tile size given, in meters; each tile layer has the cells and the
 * name of its map; one object layer named {@value ImportObjects#LAYER} above them holds the objects, which both loaders
 * give in one list. Positions in cells become meters with the tile size.
 * </p>
 *
 * <p>
 * Objects: the import table of the game ({@link EditorRegistry#addImport(LevelImport)}) gives an object its
 * definition: the first entry of its type whose property has the value of the entry, else the first entry of its type
 * alone. Such an object is placed at its center, named by its Tiled name, with the properties the schema of its
 * definition names as typed values, converted from their text by the type of their parameter. An object of no entry
 * becomes a shape named after its type: a rectangle for an object of an area, else a point. A property no parameter
 * names, a value its parameter refuses, a reference of an LDtk entity to another, the properties of a shape: each is
 * reported for review, one line with the file and the object, and kept in the {@code comment} of the object, which no
 * game reads. A tileset whose rules come from a Tiled wang set is written without rules and reported for review.
 * </p>
 *
 * <p>
 * Refused, nothing written: what the loaders refuse; a level the format cannot hold (tile layers of different sizes,
 * tilesets of different cell sizes, an LDtk layer of another grid, a tile layer without a name, two layers or two files
 * of one name); a written file the reader of its format would refuse, checked as {@code validate} checks it once
 * written (a key the folder does not hold, such as the image of a tileset outside the resources of the folder, a value
 * a definition refuses beyond its own parameter, a level property the game requires); a file of the folder of other
 * bytes, never written over. A file of the folder with the same bytes is kept (a tileset shared by two levels).
 * </p>
 *
 * <p>
 * Not thread-safe: one import at a time, on the thread that calls it (the command or the menu), which owns the sheet
 * group of the import.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelImporter
{
    /** The extension of a Tiled map. */
    public static final String TILED = ".tmj";
    /** The extension of an LDtk project. */
    public static final String LDTK = ".ldtk";

    /** The registry of the game. */
    private final EditorRegistry registry;

    /**
     * Creates an importer.
     *
     * @param registry The registry filled by the extensions of the launcher, the {@link EngineExtension} first: the
     *            formats, the resource roots, the import table, the trait factories and the object kinds of the game
     *            (never {@code null}).
     * @throws IllegalArgumentException If the registry is {@code null}.
     * @since 11.0.0
     */
    public LevelImporter(EditorRegistry registry)
    {
        if (registry == null)
        {
            throw new IllegalArgumentException("Registry must not be null");
        }
        super();

        this.registry = registry;
    }

    /**
     * Imports a Tiled map or a level of an LDtk project into a folder.
     *
     * @param source The Tiled map ({@value #TILED}) or the LDtk project ({@value #LDTK}) (never {@code null}).
     * @param level The identifier of the LDtk level, {@code null} for a Tiled map.
     * @param tileSize The side of a tile of the level, in meters, positive and finite
     *            ({@link TileMap#DEFAULT_TILE_SIZE} by default).
     * @param folder The folder receiving the files, existing (never {@code null}).
     * @return What the import wrote and left to review.
     * @throws IllegalArgumentException If an argument is {@code null} but the level, the source is neither a
     *             {@value #TILED} nor a {@value #LDTK} file, the level is given for a Tiled map or missing or empty for
     *             an LDtk project, or the tile size is not positive and finite; or if an entry of the import table
     *             names a registry id that is not {@code namespace:name}.
     * @throws NoSuchFileException If the source is not a file or the folder is not a folder.
     * @throws java.nio.file.FileAlreadyExistsException If a file of the folder would be written over with other bytes;
     *             nothing is written.
     * @throws IOException If a file cannot be read or written; nothing is left written.
     * @throws com.b3dgs.lionengine.DefinitionException If the loader refuses the source, the format cannot hold it, or
     *             a written file would not be valid; nothing is written.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file the source or the import table names is
     *             missing; nothing is written.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image of the source cannot be decoded.
     * @since 11.0.0
     */
    public ImportReport importLevel(File source, String level, double tileSize, File folder) throws IOException
    {
        final boolean ldtk = check(source, level, tileSize, folder);
        final DataFiles.Location location = DataFiles.locate(source,
                                                             source.getAbsoluteFile().getParentFile(),
                                                             registry.getRoots());
        final Resources resources = new Resources(new FileProvider(location.folder()));
        final ResourceKey key = new ResourceKey(location.key());
        final String name = (ldtk ? level : ImportedLevel.baseName(key.path())) + DataFiles.EXTENSION;
        final ImportOutput output = new ImportOutput(folder, registry.getRoots());
        final ImportedLevel imported = new ImportedLevel(registry, source.getPath(), key, tileSize, output);
        final SheetGroup group = SheetReader.group(resources);
        try
        {
            final SourceLevel read;
            if (ldtk)
            {
                read = LdtkImport.read(resources, key, level, group);
            }
            else
            {
                read = TiledImport.read(resources, key, group);
            }
            try
            {
                imported.build(read, name);
            }
            finally
            {
                read.close();
            }
        }
        finally
        {
            group.release();
        }
        output.check(registry);
        return new ImportReport(output.file(name), output.write(), imported.getReview());
    }

    /**
     * Checks the arguments of an import.
     *
     * @param source The source.
     * @param level The identifier of the LDtk level.
     * @param tileSize The tile size.
     * @param folder The folder.
     * @return {@code true} for an LDtk project, {@code false} for a Tiled map.
     * @throws IllegalArgumentException If an argument is not valid.
     * @throws NoSuchFileException If the source is not a file or the folder is not a folder.
     */
    private static boolean check(File source, String level, double tileSize, File folder) throws NoSuchFileException
    {
        if (source == null || folder == null)
        {
            throw new IllegalArgumentException("Source and folder must not be null");
        }
        if (tileSize <= 0.0 || !Double.isFinite(tileSize))
        {
            throw new IllegalArgumentException("Tile size must be positive and finite: " + tileSize);
        }
        final String name = source.getName().toLowerCase(Locale.ROOT);
        final boolean ldtk = name.endsWith(LDTK);
        if (!ldtk && !name.endsWith(TILED))
        {
            throw new IllegalArgumentException("Not a Tiled map (" + TILED + ") or an LDtk project (" + LDTK + "): "
                                               + source);
        }
        if (ldtk == (level == null || level.isEmpty()))
        {
            throw new IllegalArgumentException(ldtk ? "The level of the LDtk project must be given: " + source
                                                    : "A Tiled map has no level to choose: " + source);
        }
        checkFiles(source, folder);
        return ldtk;
    }

    /**
     * Checks that the source and the folder exist.
     *
     * @param source The source.
     * @param folder The folder.
     * @throws NoSuchFileException If the source is not a file or the folder is not a folder.
     */
    private static void checkFiles(File source, File folder) throws NoSuchFileException
    {
        if (!source.isFile())
        {
            throw new NoSuchFileException(source.getPath());
        }
        if (!folder.isDirectory())
        {
            throw new NoSuchFileException(folder.getPath());
        }
    }
}
