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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Test the import of a level from a picture (REQ-EDIT-016, ADR-0438): a picture drawn from a known level, its tiles
 * over a background color, each tile distinct in each orientation used, gives that level cell for cell; a cell changed
 * in the picture is reported and empty, found again within a tolerance; a picture of another size refused; a level
 * file never written over; the exit codes of the command.
 */
final class PictureImporterTest
{
    /** The side of a tile, in pixels. */
    private static final int CELL = 4;
    /** The number of tiles of the tileset. */
    private static final int TILES = 5;
    /** The background color. */
    private static final int BACKGROUND = 0x10_2030;
    /** The tileset file. */
    private static final String TILESET = "tiles.json";
    /** The picture. */
    private static final String PICTURE = "yard.png";
    /** The tile of each cell of the known level, rows from the bottom, {@link TileMap#EMPTY} for none. */
    private static final int[] LEVEL_TILES = {0, 0, 2, 3, TileMap.EMPTY, 2};
    /** The orientation of each cell of the known level. */
    private static final int[] LEVEL_ORIENTATIONS = {TileOrientation.NONE,
                                                     TileOrientation.ROTATE_270,
                                                     TileOrientation.FLIP_VERTICAL,
                                                     TileOrientation.NONE,
                                                     TileOrientation.NONE,
                                                     TileOrientation.NONE};
    /** The width of the known level, in cells. */
    private static final int WIDTH = 3;
    /** The height of the known level, in cells. */
    private static final int HEIGHT = 2;

    /**
     * Returns a pixel of a tile upright.
     *
     * @param tile The tile: {@code 0} opaque, each pixel its own color; {@code 1} the left half of tile {@code 2};
     *            {@code 2} the pixels of the left half and of the bottom row opaque; {@code 3} one color; {@code 4}
     *            transparent.
     * @param x The column of the pixel.
     * @param y The row of the pixel, from the top.
     * @return The pixel.
     */
    private static int pixel(int tile, int x, int y)
    {
        final int unique = 0xFF00_0000 | tile << 20 | x << 12 | y << 4;
        final int pixel;
        if (tile == 0)
        {
            pixel = unique;
        }
        else if (tile == 1)
        {
            pixel = x < CELL / 2 ? pixel(2, x, y) : 0;
        }
        else if (tile == 2)
        {
            pixel = x < CELL / 2 || y == CELL - 1 ? unique : 0;
        }
        else if (tile == 3)
        {
            pixel = 0xFF80_8080;
        }
        else
        {
            pixel = 0;
        }
        return pixel;
    }

    /**
     * Writes a PNG file.
     *
     * @param file The file.
     * @param pixels The pixels.
     * @throws IOException If the file cannot be written.
     */
    private static void png(Path file, PixelBuffer pixels) throws IOException
    {
        try (OutputStream output = Files.newOutputStream(file))
        {
            new PngEncoder().encode(pixels, output);
        }
    }

    /**
     * Writes the tileset, its image and the picture of the known level, its tiles over the background.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    private static void write(Path folder) throws IOException
    {
        final PixelBuffer image = new PixelBuffer(CELL * TILES, CELL);
        for (int tile = 0; tile < TILES; tile++)
        {
            for (int y = 0; y < CELL; y++)
            {
                for (int x = 0; x < CELL; x++)
                {
                    image.setPixel(tile * CELL + x, y, pixel(tile, x, y));
                }
            }
        }
        png(folder.resolve("tiles.png"), image);
        Files.writeString(folder.resolve(TILESET), """
            {"format": "lionengine.tileset", "version": 1, "image": "tiles.png", "cellWidth": 4, "cellHeight": 4,
             "columns": 5, "rows": 1}
            """, StandardCharsets.UTF_8);
        png(folder.resolve(PICTURE), picture());
    }

    /**
     * Draws the picture of the known level.
     *
     * @return The picture.
     */
    private static PixelBuffer picture()
    {
        final PixelBuffer picture = new PixelBuffer(WIDTH * CELL, HEIGHT * CELL);
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int index = ty * WIDTH + tx;
                draw(picture, tx, HEIGHT - 1 - ty, LEVEL_TILES[index], LEVEL_ORIENTATIONS[index]);
            }
        }
        return picture;
    }

    /**
     * Draws a tile in a cell of a picture over the background, as the engine draws an orientation: the diagonal flip
     * first, then the horizontal one, then the vertical one.
     *
     * @param picture The picture.
     * @param column The column of the cell.
     * @param row The row of the cell, from the top.
     * @param tile The tile, {@link TileMap#EMPTY} for the background only.
     * @param orientation The orientation.
     */
    private static void draw(PixelBuffer picture, int column, int row, int tile, int orientation)
    {
        for (int y = 0; y < CELL; y++)
        {
            for (int x = 0; x < CELL; x++)
            {
                int sx = (orientation & TileOrientation.FLIP_HORIZONTAL) == 0 ? x : CELL - 1 - x;
                int sy = (orientation & TileOrientation.FLIP_VERTICAL) == 0 ? y : CELL - 1 - y;
                if (TileOrientation.isDiagonal(orientation))
                {
                    final int swap = sx;
                    sx = sy;
                    sy = swap;
                }
                final int pixel = tile == TileMap.EMPTY ? 0 : pixel(tile, sx, sy);
                picture.setPixel(column * CELL + x, row * CELL + y, pixel == 0 ? 0xFF00_0000 | BACKGROUND : pixel);
            }
        }
    }

    /**
     * Returns a registry with the engine formats.
     *
     * @return The registry.
     */
    private static EditorRegistry registry()
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        return registry;
    }

    /**
     * Test the import of the picture of the known level: the level file written into the folder of the tileset, its
     * tile layer named after the picture with the tile and the orientation of each cell, the most specific tile winning
     * and the lowest orientation of a tile that matches in several; a second import writes nothing; a level file of
     * other bytes is not written over.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testImport(@TempDir Path folder) throws IOException
    {
        write(folder);
        final PictureImporter importer = new PictureImporter(registry());
        final PictureImporter.Options options = new PictureImporter.Options(2.0, 0, BACKGROUND);

        final PictureReport report = importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                            folder.resolve(TILESET).toFile(),
                                                            options,
                                                            folder.toFile());

        assertEquals(folder.resolve("yard.json").toFile(), report.level());
        assertEquals(List.of(report.level()), report.written());
        assertEquals(WIDTH, report.width());
        assertEquals(HEIGHT, report.height());
        assertFalse(report.hasNotFound());
        final Level level = LevelReader.load(new Resources(new FileProvider(folder.toFile())),
                                             new ResourceKey("yard.json"),
                                             null,
                                             null);
        assertEquals(2.0, level.tileSize());
        final TileLayer layer = (TileLayer) level.layers().get(0);
        assertEquals("yard", layer.name());
        assertEquals(new ResourceKey(TILESET), layer.tileset());
        for (int ty = 0; ty < HEIGHT; ty++)
        {
            for (int tx = 0; tx < WIDTH; tx++)
            {
                final int index = ty * WIDTH + tx;
                assertEquals(LEVEL_TILES[index], layer.getTile(tx, ty), "tile of " + tx + ", " + ty);
                assertEquals(LEVEL_ORIENTATIONS[index], layer.getOrientation(tx, ty), "orientation of " + tx);
            }
        }

        final PictureReport again = importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                           folder.resolve(TILESET).toFile(),
                                                           options,
                                                           folder.toFile());
        assertEquals(List.of(), again.written());
        Files.writeString(report.level().toPath(), "{}", StandardCharsets.UTF_8);
        assertThrows(FileAlreadyExistsException.class,
                     () -> importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                  folder.resolve(TILESET).toFile(),
                                                  options,
                                                  folder.toFile()));
    }

    /**
     * Test a cell changed in the picture: reported with its cell and its position in the picture, and empty; found
     * again within a tolerance; without the background color, the background cell matches nothing and is reported.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testNotFound(@TempDir Path folder) throws IOException
    {
        write(folder);
        final PixelBuffer picture = picture();
        picture.setPixel(1, 1, picture.getPixel(1, 1) + 3);
        png(folder.resolve(PICTURE), picture);
        final PictureImporter importer = new PictureImporter(registry());

        final PictureReport report = importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                            folder.resolve(TILESET).toFile(),
                                                            new PictureImporter.Options(1.0, 0, BACKGROUND),
                                                            folder.resolve("out").toFile().getParentFile());

        assertEquals(List.of(new PictureReport.Cell(0, 1, 0, 0)), report.notFound());
        assertTrue(report.hasNotFound());
        final TileLayer layer = (TileLayer) LevelReader.load(new Resources(new FileProvider(folder.toFile())),
                                                             new ResourceKey("yard.json"),
                                                             null,
                                                             null)
                                                       .layers()
                                                       .get(0);
        assertEquals(TileMap.EMPTY, layer.getTile(0, 1));
        assertEquals(TileMap.EMPTY, layer.getTile(1, 1));

        Files.delete(report.level().toPath());
        final PictureReport tolerated = importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                               folder.resolve(TILESET).toFile(),
                                                               new PictureImporter.Options(1.0, 3, BACKGROUND),
                                                               folder.toFile());
        assertFalse(tolerated.hasNotFound());

        Files.delete(report.level().toPath());
        final PictureReport plain = importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                           folder.resolve(TILESET).toFile(),
                                                           new PictureImporter.Options(1.0, 3, -1),
                                                           folder.toFile());
        assertEquals(List.of(new PictureReport.Cell(1, 1, CELL, 0)), plain.notFound());
    }

    /**
     * Test the refusals: a picture of another size, nothing written; a file that is not a picture; missing files;
     * options out of range.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefused(@TempDir Path folder) throws IOException
    {
        write(folder);
        png(folder.resolve("odd.png"), new PixelBuffer(CELL + 1, CELL));
        final PictureImporter importer = new PictureImporter(registry());
        final PictureImporter.Options options = PictureImporter.Options.DEFAULT;

        final IllegalArgumentException size = assertThrows(IllegalArgumentException.class,
                                                           () -> importer.importPicture(folder.resolve("odd.png")
                                                                                              .toFile(),
                                                                                        folder.resolve(TILESET)
                                                                                              .toFile(),
                                                                                        options,
                                                                                        folder.toFile()));
        assertTrue(size.getMessage().contains("5 x 4 is not a whole multiple of the cell size 4 x 4"),
                   size.getMessage());
        assertFalse(Files.exists(folder.resolve("odd.json")));
        assertThrows(IllegalArgumentException.class,
                     () -> importer.importPicture(folder.resolve(TILESET).toFile(),
                                                  folder.resolve(TILESET).toFile(),
                                                  options,
                                                  folder.toFile()));
        assertThrows(NoSuchFileException.class,
                     () -> importer.importPicture(folder.resolve("none.png").toFile(),
                                                  folder.resolve(TILESET).toFile(),
                                                  options,
                                                  folder.toFile()));
        assertThrows(NoSuchFileException.class,
                     () -> importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                  folder.resolve(TILESET).toFile(),
                                                  options,
                                                  folder.resolve("none").toFile()));
        assertThrows(IllegalArgumentException.class,
                     () -> importer.importPicture(folder.resolve(PICTURE).toFile(),
                                                  folder.resolve(TILESET).toFile(),
                                                  null,
                                                  folder.toFile()));
        assertThrows(IllegalArgumentException.class,
                     () -> importer.importPicture(null, null, options, folder.toFile()));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter(null));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter.Options(0.0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter.Options(Double.NaN, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter.Options(1.0, -1, -1));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter.Options(1.0, 256, -1));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter.Options(1.0, 0, 0x100_0000));
        assertThrows(IllegalArgumentException.class, () -> new PictureImporter.Options(1.0, 0, -2));
        assertThrows(IllegalArgumentException.class, () -> new PictureReport(null, List.of(), 0, 0, List.of()));
    }

    /**
     * Test the command {@code import-picture}: {@code 0} every cell found, {@code 1} with cells not found listed,
     * {@code 2} refused or a usage error, nothing written.
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testCommand(@TempDir Path folder) throws IOException
    {
        write(folder);
        final String picture = folder.resolve(PICTURE).toString();
        final String tileset = folder.resolve(TILESET).toString();

        final Launch found = Launch.engine("import-picture",
                                           picture,
                                           tileset,
                                           "--background",
                                           "#102030",
                                           "--tile-size",
                                           "0.5",
                                           "--tolerance",
                                           "0",
                                           folder.toString());
        assertEquals(CommandLine.SUCCESS, found.code(), found.err());
        assertTrue(found.out().contains("1 files written, 0 cells not found."), found.out());

        final Launch missing = Launch.engine("import-picture", picture, tileset, folder.resolve("other").toString());
        assertEquals(CommandLine.USAGE, missing.code());
        assertTrue(missing.err().contains(ImportCommand.NOTHING_WRITTEN), missing.err());

        Files.delete(folder.resolve("yard.json"));
        final Launch notFound = Launch.engine("import-picture", picture, tileset, folder.toString());
        assertEquals(CommandLine.INVALID, notFound.code(), notFound.err());
        assertTrue(notFound.out().contains(PictureCommand.describe(picture, new PictureReport.Cell(1, 1, CELL, 0))),
                   notFound.out());
        assertTrue(notFound.out().contains("1 cells not found."), notFound.out());

        final Launch exists = Launch.engine("import-picture", picture, tileset, "--tile-size", "2", folder.toString());
        assertEquals(CommandLine.USAGE, exists.code());
        assertTrue(exists.err().contains("not written over"), exists.err());

        for (final String[] args : List.of(new String[] {"import-picture", picture, tileset, "--background", "red",
                                                         folder.toString()},
                                           new String[] {"import-picture", picture, tileset, "--tolerance", "x",
                                                         folder.toString()},
                                           new String[] {"import-picture", picture, tileset, "--depth", "1",
                                                         folder.toString()},
                                           new String[] {"import-picture", picture, tileset, folder.toString(), "x"},
                                           new String[] {"import-picture", picture, tileset, folder.toString(),
                                                         "--tile-size"},
                                           new String[] {"import-picture", folder.resolve("none.png").toString(),
                                                         tileset, folder.toString()},
                                           new String[] {"import-picture", picture, folder.resolve("tiles.png")
                                                                                          .toString(),
                                                         folder.toString()}))
        {
            final Launch refused = Launch.engine(args);
            assertEquals(CommandLine.USAGE, refused.code(), String.join(" ", args));
        }
    }

    /**
     * Test the import of a level of 212 by 15 cells over a tileset of 256 tiles of 16 pixels, each tile its own
     * pixels: every cell found (the time of this import is recorded in ADR-0438, no budget).
     *
     * @param folder The folder.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testLargePicture(@TempDir Path folder) throws IOException
    {
        final int side = 16;
        final int count = 256;
        final int columns = 212;
        final int rows = 15;
        final PixelBuffer image = new PixelBuffer(side * side, side * side);
        for (int tile = 0; tile < count; tile++)
        {
            for (int y = 0; y < side; y++)
            {
                for (int x = 0; x < side; x++)
                {
                    final int pixel = 0xFF00_0000 | tile << 8 | x << 4 | y;
                    image.setPixel(tile % side * side + x, tile / side * side + y, pixel);
                }
            }
        }
        png(folder.resolve("big.png"), image);
        Files.writeString(folder.resolve("big.json"), """
            {"format": "lionengine.tileset", "version": 1, "image": "big.png", "cellWidth": 16, "cellHeight": 16,
             "columns": 16, "rows": 16}
            """, StandardCharsets.UTF_8);
        final PixelBuffer picture = new PixelBuffer(columns * side, rows * side);
        for (int row = 0; row < rows; row++)
        {
            for (int column = 0; column < columns; column++)
            {
                final int tile = (row * columns + column) * 7 % count;
                for (int y = 0; y < side; y++)
                {
                    for (int x = 0; x < side; x++)
                    {
                        picture.setPixel(column * side + x, row * side + y, image.getPixel(tile % side * side + x,
                                                                                         tile / side * side + y));
                    }
                }
            }
        }
        png(folder.resolve("long.png"), picture);

        final PictureReport report = new PictureImporter(registry()).importPicture(folder.resolve("long.png").toFile(),
                                                                                   folder.resolve("big.json").toFile(),
                                                                                   PictureImporter.Options.DEFAULT,
                                                                                   folder.toFile());

        assertFalse(report.hasNotFound(), () -> report.notFound().toString());
        assertEquals(columns, report.width());
        assertEquals(rows, report.height());
    }
}
