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
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The match of the cells of a picture against the tiles of a tileset in each orientation (REQ-EDIT-016, ADR-0438):
 * the pixels of alpha {@code 0} of a tile not compared; a cell matches a tile when each other pixel is within the
 * tolerance on each channel, alpha included; among several matches the tile with the most opaque pixels, then the
 * lowest tile, then the lowest orientation; a cell whose pixels all have the background color is empty; a cell that
 * matches nothing is empty and reported. A cell is compared with a tile only while its pixels agree.
 */
final class PictureMatch
{
    /** The mask of one channel. */
    private static final int CHANNEL = 0xFF;
    /** The bits of a byte. */
    private static final int BYTE = 8;
    /** The number of channels of a pixel. */
    private static final int CHANNELS = 4;
    /** The mask of the color of a pixel, alpha left out. */
    private static final int RGB = 0xFF_FFFF;

    /** The separator of a size. */
    private static final String BY = " x ";

    /**
     * Reads a picture and its tileset, then matches the cells of the picture.
     *
     * @param picture The picture file.
     * @param tileset The tileset file, read with the resources of its resource root.
     * @param fallback The folder serving the tileset when no folder holding it is a resource root.
     * @param roots The resource roots of the registry.
     * @param options The tolerance and the background color.
     * @return The cells matched.
     * @throws IOException If the picture cannot be read.
     * @throws IllegalArgumentException If the size of the picture is not a whole multiple of the cell size.
     */
    static Result read(File picture, File tileset, File fallback, List<String> roots, PictureImporter.Options options)
        throws IOException
    {
        final PixelBuffer pixels;
        try (InputStream input = Files.newInputStream(picture.toPath()))
        {
            pixels = new PngDecoder().decode(input);
        }
        final DataFiles.Location location = DataFiles.locate(tileset, fallback, roots);
        final Resources resources = new Resources(new FileProvider(location.folder()));
        final ResourceKey key = DataFiles.key(tileset, location.folder(), roots);
        final SheetGroup group = SheetReader.group(resources);
        try
        {
            final int tileCount = new TilesetLoader(resources).load(group, key).getTileCount();
            final PictureMatch match = new PictureMatch(group.get(key),
                                                        tileCount,
                                                        options.tolerance(),
                                                        options.background());
            match.checkSize(pixels, picture);
            return match.match(key, pixels);
        }
        finally
        {
            group.release();
        }
    }

    /** The width of a cell, in pixels. */
    private final int width;
    /** The height of a cell, in pixels. */
    private final int height;
    /** The pixels of each tile in each orientation, at {@code tile * COUNT + orientation}, {@code null} if none. */
    private final int[][] tiles;
    /** The opaque pixels of each tile. */
    private final int[] opaque;
    /** The tolerance per channel. */
    private final int tolerance;
    /** The background color, {@link PictureImporter#NO_BACKGROUND} for none. */
    private final int background;

    /**
     * Prepares the tiles of a tileset in each orientation.
     *
     * @param sheet The sheet of the tileset, with its image.
     * @param count The number of tiles.
     * @param tolerance The tolerance per channel, from {@code 0} to {@code 255}.
     * @param background The background color {@code 0xRRGGBB}, {@link PictureImporter#NO_BACKGROUND} for none.
     */
    PictureMatch(SpriteSheet sheet, int count, int tolerance, int background)
    {
        super();

        width = sheet.getCellWidth();
        height = sheet.getCellHeight();
        this.tolerance = tolerance;
        this.background = background;
        final PixelBuffer image = sheet.getImage().copyToBuffer();
        tiles = new int[count * TileOrientation.COUNT][];
        opaque = new int[count];
        for (int tile = 0; tile < count; tile++)
        {
            final int[] upright = cell(image, sheet.getCellX(tile), sheet.getCellY(tile));
            for (final int pixel : upright)
            {
                opaque[tile] += pixel >>> (BYTE * (CHANNELS - 1)) == 0 ? 0 : 1;
            }
            for (int orientation = 0; orientation < TileOrientation.COUNT; orientation++)
            {
                if (width == height || !TileOrientation.isDiagonal(orientation))
                {
                    tiles[tile * TileOrientation.COUNT + orientation] = orient(upright, orientation);
                }
            }
        }
    }

    /**
     * Matches each cell of a picture.
     *
     * @param tileset The key of the tileset.
     * @param picture The picture, its size a whole multiple of the cell size.
     * @return The tiles, the orientations and the cells not found, rows from the bottom.
     */
    Result match(ResourceKey tileset, PixelBuffer picture)
    {
        final int columns = picture.getWidth() / width;
        final int rows = picture.getHeight() / height;
        final int[] found = new int[columns * rows];
        final int[] orientations = new int[columns * rows];
        final List<PictureReport.Cell> missing = new ArrayList<>();
        for (int row = 0; row < rows; row++)
        {
            matchRow(picture, row, rows, found, orientations, missing);
        }
        return new Result(tileset, columns, rows, found, orientations, missing);
    }

    /**
     * Checks that the size of a picture is a whole multiple of the cell size.
     *
     * @param pixels The picture.
     * @param picture The picture file, named in the error.
     * @throws IllegalArgumentException If it is not.
     */
    private void checkSize(PixelBuffer pixels, File picture)
    {
        if (pixels.getWidth() % width != 0 || pixels.getHeight() % height != 0)
        {
            throw new IllegalArgumentException("Picture size " + pixels.getWidth() + BY + pixels.getHeight()
                                               + " is not a whole multiple of the cell size " + width + BY + height
                                               + ": " + picture);
        }
    }

    /**
     * Matches the cells of a row of a picture.
     *
     * @param picture The picture.
     * @param row The row, from the top.
     * @param rows The height of the picture, in cells.
     * @param found The tile of each cell, rows from the bottom, written.
     * @param orientations The orientation of each cell, written.
     * @param missing The cells not found, added.
     */
    private void matchRow(PixelBuffer picture,
                          int row,
                          int rows,
                          int[] found,
                          int[] orientations,
                          List<PictureReport.Cell> missing)
    {
        final int columns = picture.getWidth() / width;
        for (int column = 0; column < columns; column++)
        {
            final int[] cell = cell(picture, column * width, row * height);
            final int ty = rows - 1 - row;
            final int index = ty * columns + column;
            found[index] = TileMap.EMPTY;
            if (!isBackground(cell))
            {
                final int best = best(cell);
                if (best < 0)
                {
                    missing.add(new PictureReport.Cell(column, ty, column * width, row * height));
                }
                else
                {
                    found[index] = best / TileOrientation.COUNT;
                    orientations[index] = best % TileOrientation.COUNT;
                }
            }
        }
    }

    /**
     * Finds the best tile of a cell.
     *
     * @param cell The pixels of the cell.
     * @return The tile times {@link TileOrientation#COUNT} plus the orientation, {@code -1} if none matches.
     */
    private int best(int[] cell)
    {
        int best = -1;
        int most = 0;
        for (int i = 0; i < tiles.length; i++)
        {
            final int tile = i / TileOrientation.COUNT;
            if (tiles[i] != null && opaque[tile] > most && matches(tiles[i], cell))
            {
                best = i;
                most = opaque[tile];
            }
        }
        return best;
    }

    /**
     * Tells whether a cell matches a tile.
     *
     * @param tile The pixels of the tile.
     * @param cell The pixels of the cell.
     * @return {@code true} if each opaque pixel of the tile is within the tolerance.
     */
    private boolean matches(int[] tile, int[] cell)
    {
        boolean same = true;
        for (int i = 0; same && i < tile.length; i++)
        {
            same = tile[i] >>> (BYTE * (CHANNELS - 1)) == 0 || isClose(tile[i], cell[i]);
        }
        return same;
    }

    /**
     * Tells whether two pixels are within the tolerance on each channel.
     *
     * @param first The first pixel.
     * @param second The second pixel.
     * @return {@code true} if close.
     */
    private boolean isClose(int first, int second)
    {
        boolean close = true;
        for (int channel = 0; close && channel < CHANNELS; channel++)
        {
            final int shift = channel * BYTE;
            close = Math.abs((first >>> shift & CHANNEL) - (second >>> shift & CHANNEL)) <= tolerance;
        }
        return close;
    }

    /**
     * Tells whether every pixel of a cell has the background color.
     *
     * @param cell The pixels of the cell.
     * @return {@code true} if a background is given and every pixel has its color.
     */
    private boolean isBackground(int[] cell)
    {
        boolean all = background != PictureImporter.NO_BACKGROUND;
        for (int i = 0; all && i < cell.length; i++)
        {
            all = (cell[i] & RGB) == background;
        }
        return all;
    }

    /**
     * Copies the pixels of a cell.
     *
     * @param image The image.
     * @param x The left of the cell, in pixels.
     * @param y The top of the cell, in pixels.
     * @return Its pixels, row-major from the top-left.
     */
    private int[] cell(PixelBuffer image, int x, int y)
    {
        final int[] pixels = new int[width * height];
        for (int py = 0; py < height; py++)
        {
            for (int px = 0; px < width; px++)
            {
                pixels[py * width + px] = image.getPixel(x + px, y + py);
            }
        }
        return pixels;
    }

    /**
     * Returns the pixels of a tile drawn in an orientation: the diagonal flip first, then the horizontal one, then the
     * vertical one.
     *
     * @param upright The pixels of the tile upright.
     * @param orientation The orientation, its diagonal bit only for square tiles.
     * @return The pixels drawn.
     */
    private int[] orient(int[] upright, int orientation)
    {
        final int[] drawn = new int[upright.length];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                int sx = (orientation & TileOrientation.FLIP_HORIZONTAL) == 0 ? x : width - 1 - x;
                int sy = (orientation & TileOrientation.FLIP_VERTICAL) == 0 ? y : height - 1 - y;
                if (TileOrientation.isDiagonal(orientation))
                {
                    final int swap = sx;
                    sx = sy;
                    sy = swap;
                }
                drawn[y * width + x] = upright[sy * width + sx];
            }
        }
        return drawn;
    }

    /**
     * The cells of a picture matched.
     *
     * @param tileset The key of the tileset.
     * @param columns The width of the level, in cells.
     * @param rows The height of the level, in cells.
     * @param tiles The tile of each cell, rows from the bottom.
     * @param orientations The orientation of each cell.
     * @param missing The cells not found.
     */
    record Result(ResourceKey tileset,
                  int columns, int rows, int[] tiles, int[] orientations, List<PictureReport.Cell> missing)
    {
        @Override
        public boolean equals(Object object)
        {
            return object instanceof Result(ResourceKey key,
                                            int columnCount,
                                            int rowCount,
                                            int[] found,
                                            int[] turned,
                                            List<PictureReport.Cell> lost)
                   && tileset.equals(key)
                   && columns == columnCount
                   && rows == rowCount
                   && Arrays.equals(tiles, found)
                   && Arrays.equals(orientations, turned)
                   && missing.equals(lost);
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(tileset, columns, rows, Arrays.hashCode(tiles), Arrays.hashCode(orientations), missing);
        }

        @Override
        public String toString()
        {
            return "Result[tileset=" + tileset + ", columns=" + columns + ", rows=" + rows + ", tiles="
                   + Arrays.toString(tiles) + ", orientations=" + Arrays.toString(orientations) + ", missing="
                   + missing + "]";
        }
    }
}
