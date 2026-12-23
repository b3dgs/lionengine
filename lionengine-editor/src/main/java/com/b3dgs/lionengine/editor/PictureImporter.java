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
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Imports a level from a picture of it and the tileset it was drawn with, once (REQ-EDIT-016, ADR-0438): the importer
 * of the command {@code import-picture} and of the menu of the window.
 *
 * <p>
 * The picture ({@value #PNG}) shows a whole level, its size a whole multiple of the cell size of the tileset (refused
 * otherwise). Each cell of the picture is compared with each tile of the tileset in each orientation ({@code 0} to
 * {@code 7}, the diagonal ones only for square tiles): the pixels of alpha {@code 0} of a tile are not compared, so a
 * tile drawn over a background matches, and a tile without an opaque pixel never matches; a cell matches a tile when
 * each other pixel is within the tolerance on each channel, alpha included. Among several matches: the tile with the
 * most opaque pixels, then the lowest tile, then the lowest orientation. A cell whose pixels all have the background
 * color is empty. A cell that matches nothing is empty and reported. A cell is compared with a tile only while its
 * pixels agree.
 * </p>
 *
 * <p>
 * The result: a level file ({@code lionengine.level}) named after the picture, with one tile layer named after the
 * picture, the tileset by its key, the size of the picture in cells and the tile size given; written into a folder of
 * a resource root as the command {@code import} writes ({@link LevelImporter}): checked by the reader of the engine
 * first, never over a file of other bytes, a file of the same bytes kept. The tileset is read with the resources of
 * its own resource root, as {@code validate} reads it; outside any, with those of the folder receiving the level when
 * that folder holds it (a project without resource root), else with those of its own folder. Its key must be one the
 * folder's resources hold.
 * </p>
 *
 * <p>
 * Not thread-safe: one import at a time, on the thread that calls it.
 * </p>
 *
 * @since 11.0.0
 */
public final class PictureImporter
{
    /** The extension of a picture. */
    public static final String PNG = ".png";
    /** The background color of a picture without background. */
    public static final int NO_BACKGROUND = -1;
    /** The largest tolerance per channel. */
    public static final int MAX_TOLERANCE = 255;
    /** The largest background color, {@code 0xRRGGBB}. */
    private static final int MAX_COLOR = 0xFF_FFFF;

    /**
     * Checks the arguments of an import.
     *
     * @param picture The picture.
     * @param tileset The tileset file.
     * @param folder The folder.
     * @throws IllegalArgumentException If an argument is {@code null} or the picture is not a {@value #PNG} file.
     * @throws NoSuchFileException If a file is missing or the folder is not a folder.
     */
    private static void check(File picture, File tileset, File folder) throws NoSuchFileException
    {
        if (picture == null || tileset == null || folder == null)
        {
            throw new IllegalArgumentException("Picture, tileset and folder must not be null");
        }
        if (!picture.getName().toLowerCase(Locale.ROOT).endsWith(PNG))
        {
            throw new IllegalArgumentException("Not a picture (" + PNG + "): " + picture);
        }
        for (final File file : List.of(picture, tileset))
        {
            if (!file.isFile())
            {
                throw new NoSuchFileException(file.getPath());
            }
        }
        if (!folder.isDirectory())
        {
            throw new NoSuchFileException(folder.getPath());
        }
    }

    /** The registry of the game. */
    private final EditorRegistry registry;

    /**
     * Creates an importer.
     *
     * @param registry The registry filled by the extensions of the launcher, the {@link EngineExtension} first: the
     *            formats, the resource roots and the level properties of the game (never {@code null}).
     * @throws IllegalArgumentException If the registry is {@code null}.
     * @since 11.0.0
     */
    public PictureImporter(EditorRegistry registry)
    {
        super();

        if (registry == null)
        {
            throw new IllegalArgumentException("Registry must not be null");
        }
        this.registry = registry;
    }

    /**
     * Imports a picture of a level into a folder.
     *
     * @param picture The picture ({@value #PNG}) (never {@code null}).
     * @param tileset The tileset file the level was drawn with (never {@code null}).
     * @param options The tile size, the tolerance and the background color (never {@code null}).
     * @param folder The folder receiving the level file, existing (never {@code null}).
     * @return The level file and the cells not found.
     * @throws IllegalArgumentException If an argument is {@code null}, the picture is not a {@value #PNG} file, or its
     *             size is not a whole multiple of the cell size of the tileset; nothing is written.
     * @throws NoSuchFileException If the picture or the tileset is not a file, or the folder is not a folder.
     * @throws java.nio.file.FileAlreadyExistsException If the folder holds the level file with other bytes; nothing is
     *             written.
     * @throws IOException If a file cannot be read or written; nothing is left written.
     * @throws com.b3dgs.lionengine.DefinitionException If the tileset is refused or the level would not be valid (a
     *             tileset key the folder does not hold, a level property the game requires); nothing is written.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image of the tileset is missing.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @since 11.0.0
     */
    public PictureReport importPicture(File picture, File tileset, Options options, File folder) throws IOException
    {
        check(picture, tileset, folder);
        if (options == null)
        {
            throw new IllegalArgumentException("Options must not be null");
        }
        final Path root = folder.getAbsoluteFile().toPath().normalize();
        final File source = tileset.getAbsoluteFile().toPath().normalize().toFile();
        final File fallback = source.toPath().startsWith(root) ? root.toFile() : source.getParentFile();
        final PictureMatch.Result result = PictureMatch.read(picture, source, fallback, registry.getRoots(), options);
        final String name = ImportedLevel.baseName(picture.getName());
        final List<LevelLayer> layers = List.of(new TileLayer(name,
                                                              result.tileset(),
                                                              result.columns(),
                                                              result.rows(),
                                                              result.tiles(),
                                                              result.orientations()));
        final Level level = new Level(result.columns(), result.rows(), options.tileSize(), layers, null, null);
        final ImportOutput output = new ImportOutput(folder, registry.getRoots());
        final String file = name + DataFiles.EXTENSION;
        output.add(file, new LevelWriter().write(level));
        output.check(registry);
        return new PictureReport(output.file(file), output.write(), result.columns(), result.rows(), result.missing());
    }

    /**
     * The options of an import.
     *
     * @param tileSize The side of a tile of the level, in meters, positive and finite
     *            ({@link TileMap#DEFAULT_TILE_SIZE} by default).
     * @param tolerance The tolerance per channel, from {@code 0} (default) to {@value PictureImporter#MAX_TOLERANCE}.
     * @param background The background color {@code 0xRRGGBB}, {@link PictureImporter#NO_BACKGROUND} for none (the
     *            default).
     * @since 11.0.0
     */
    public record Options(double tileSize, int tolerance, int background)
    {
        /** The default options: the default tile size, an exact match, no background. */
        public static final Options DEFAULT = new Options(TileMap.DEFAULT_TILE_SIZE, 0, NO_BACKGROUND);

        /**
         * Creates options.
         *
         * @param tileSize The tile size, in meters.
         * @param tolerance The tolerance per channel.
         * @param background The background color.
         * @throws IllegalArgumentException If the tile size is not positive and finite, the tolerance is outside
         *             {@code [0, 255]} or the background color is neither {@link PictureImporter#NO_BACKGROUND} nor
         *             in {@code [0, 0xFFFFFF]}.
         * @since 11.0.0
         */
        public Options
        {
            if (tileSize <= 0.0 || !Double.isFinite(tileSize))
            {
                throw new IllegalArgumentException("Tile size must be positive and finite: " + tileSize);
            }
            if (tolerance < 0 || tolerance > MAX_TOLERANCE)
            {
                throw new IllegalArgumentException("Tolerance must be from 0 to " + MAX_TOLERANCE + ": " + tolerance);
            }
            if (background != NO_BACKGROUND && (background < 0 || background > MAX_COLOR))
            {
                throw new IllegalArgumentException("Background color out of range: " + background);
            }
        }
    }
}
