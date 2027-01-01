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
package com.b3dgs.lionengine.editor.swing.ground;

import java.io.IOException;
import java.io.InputStream;
import java.util.stream.IntStream;

import com.b3dgs.lionengine.editor.swing.GroundSurface;
import com.b3dgs.lionengine.editor.swing.GroundSurfaces;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tiles of a tileset as the ground brush sees them: how far the pixels of two tiles that touch are, and the surface
 * of each. A value is a tile, or {@link #getNone()} for an empty cell.
 */
final class GroundTiles
{
    /** An alpha under this one is transparent. */
    private static final int ALPHA = 0x80;
    /** Bits of a component. */
    private static final int BYTE = 0xFF;
    /** Shift of the alpha. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green. */
    private static final int GREEN_SHIFT = 8;
    /** The weight of the colors: two pixels that differ in color are less far than one with no pixel beside. */
    private static final double COLORS = 1.5 / (3 * BYTE);
    /** The most a component differs from the others of a plain tile. */
    private static final int PLAIN_LIMIT = 12;

    /** The tiles. */
    private final TilesetDefinition tileset;
    /** The picture. */
    private final PixelBuffer picture;
    /** The distance of each pair side by side: the left value first. */
    private final float[][] beside;
    /** The distance of each pair one over the other: the lower value first. */
    private final float[][] over;
    /** Where an actor stands. */
    private final GroundSurfaces surfaces;
    /** The tiles of one plain opaque color. */
    private final boolean[] plain;

    /**
     * Create the tiles.
     * 
     * @param tileset The tiles.
     * @param picture Their picture.
     * @param surfaces Where an actor stands on them.
     */
    GroundTiles(TilesetDefinition tileset, PixelBuffer picture, GroundSurfaces surfaces)
    {
        super();
        this.tileset = tileset;
        this.picture = picture;
        this.surfaces = surfaces;
        final int count = tileset.getTileCount();
        final int last = tileset.getGrid().cellWidth() - 1;
        beside = measure(new Side(last, 0, 0, 1), new Side(0, 0, 0, 1));
        over = measure(new Side(0, 0, 1, 0), new Side(0, tileset.getGrid().cellHeight() - 1, 1, 0));
        plain = new boolean[count + 1];
        for (int tile = 0; tile < count; tile++)
        {
            plain[tile] = findPlain(tile);
        }
    }

    /**
     * Read the tiles of a tileset file.
     * 
     * @param resources The resources.
     * @param key The key of the tileset file.
     * @param surfaces Where an actor stands on the tiles.
     * @return The tiles.
     * @throws IOException If the picture cannot be read.
     * @throws IllegalArgumentException If its cells are not square.
     */
    static GroundTiles read(Resources resources, ResourceKey key, GroundSurfaces surfaces) throws IOException
    {
        final TilesetDefinition tileset = new TilesetLoader(resources).read(key);
        if (tileset.getGrid().cellWidth() != tileset.getGrid().cellHeight())
        {
            throw new IllegalArgumentException("its cells are not square");
        }
        try (InputStream input = resources.open(tileset.getImage()))
        {
            return new GroundTiles(tileset, new PngDecoder().decode(input), surfaces);
        }
    }

    /**
     * Get the value of an empty cell.
     * 
     * @return The value, after the last tile.
     */
    int getNone()
    {
        return tileset.getTileCount();
    }

    /**
     * Get the tiles.
     * 
     * @return The definition.
     */
    TilesetDefinition getTileset()
    {
        return tileset;
    }

    /**
     * Get the surface of a cell.
     * 
     * @param value The value.
     * @param marks The marks.
     * @return The surface, {@code null} for none.
     */
    GroundSurface getSurface(int value, int marks)
    {
        return surfaces.get(tileset, value, marks);
    }

    /**
     * Tell whether the top of a value is inside a ground.
     * 
     * @param value The value.
     * @param over The one over it.
     * @return {@code true} if no actor can stand on it there.
     */
    boolean isInside(int value, int over)
    {
        return GroundSurface.isInside(tileset, value, over);
    }

    /**
     * Get the distance of two values side by side.
     * 
     * @param left The left one.
     * @param right The right one.
     * @return The distance, 0 for the same pixels.
     */
    float getBeside(int left, int right)
    {
        return beside[left][right];
    }

    /**
     * Get the distance of two values one over the other.
     * 
     * @param low The lower one.
     * @param high The upper one.
     * @return The distance, 0 for the same pixels.
     */
    float getOver(int low, int high)
    {
        return over[low][high];
    }

    /**
     * Tell whether a value is a tile of one opaque color, as the inside of a ground.
     * 
     * @param value The value.
     * @return {@code true} if it is.
     */
    boolean isPlain(int value)
    {
        return plain[value];
    }

    /**
     * Find whether a tile has one opaque color.
     * 
     * @param value The tile.
     * @return {@code true} if it has.
     */
    private boolean findPlain(int value)
    {
        final SheetGrid grid = tileset.getGrid();
        final int first = pixel(value, 0, 0);
        return IntStream.range(0, grid.cellWidth() * grid.cellHeight())
                        .map(i -> pixel(value, i % grid.cellWidth(), i / grid.cellWidth()))
                        .allMatch(other -> other >>> ALPHA_SHIFT >= ALPHA && differ(first, other) < PLAIN_LIMIT);
    }

    /**
     * Tell whether a pixel of two values is the same, or as transparent.
     * 
     * @param value The first value.
     * @param other The second one.
     * @param x The horizontal place in the tile.
     * @param y The vertical place in the tile, from its top.
     * @return {@code true} if it is.
     */
    boolean isLike(int value, int other, int x, int y)
    {
        final int first = value == getNone() ? 0 : pixel(value, x, y);
        final int second = other == getNone() ? 0 : pixel(other, x, y);
        final boolean here = first >>> ALPHA_SHIFT >= ALPHA;
        final boolean there = second >>> ALPHA_SHIFT >= ALPHA;
        return here == there && (!here || differ(first, second) < PLAIN_LIMIT);
    }

    /**
     * Get the picture of the tiles as colors.
     * 
     * @param tile The tile.
     * @param x The horizontal place in the tile.
     * @param y The vertical place in the tile, from its top.
     * @return The color, ARGB.
     */
    int pixel(int tile, int x, int y)
    {
        final SheetGrid grid = tileset.getGrid();
        final int column = tile % grid.columns();
        final int row = tile / grid.columns();
        return picture.getPixel(grid.margin() + column * (grid.cellWidth() + grid.spacing()) + x,
                                grid.margin() + row * (grid.cellHeight() + grid.spacing()) + y);
    }

    /**
     * Get how much two colors differ.
     * 
     * @param first The first one.
     * @param second The second one.
     * @return The sum of the differences of their components.
     */
    private static int differ(int first, int second)
    {
        return Math.abs((first >> RED_SHIFT & BYTE) - (second >> RED_SHIFT & BYTE))
               + Math.abs((first >> GREEN_SHIFT & BYTE) - (second >> GREEN_SHIFT & BYTE))
               + Math.abs((first & BYTE) - (second & BYTE));
    }

    /**
     * Measure every pair of values.
     * 
     * @param first The side of the first value that touches the second one.
     * @param second The side of the second value.
     * @return The distances, by first value then second one.
     */
    private float[][] measure(Side first, Side second)
    {
        final int count = tileset.getTileCount() + 1;
        final int[][] firsts = read(first);
        final int[][] seconds = read(second);
        return IntStream.range(0, count).parallel().mapToObj(i ->
        {
            final float[] row = new float[count];
            for (int j = 0; j < count; j++)
            {
                row[j] = distance(firsts[i], seconds[j]);
            }
            return row;
        }).toArray(float[][]::new);
    }

    /**
     * Get the distance of two sides.
     * 
     * @param first The colors of the first one.
     * @param second The colors of the second one.
     * @return The distance.
     */
    private static float distance(int[] first, int[] second)
    {
        double sum = 0.0;
        for (int i = 0; i < first.length; i++)
        {
            final boolean here = first[i] >>> ALPHA_SHIFT >= ALPHA;
            final boolean there = second[i] >>> ALPHA_SHIFT >= ALPHA;
            if (here && there)
            {
                sum += differ(first[i], second[i]) * COLORS;
            }
            else if (here || there)
            {
                sum += 1.0;
            }
        }
        return (float) (sum / first.length);
    }

    /**
     * Read a side of every value.
     * 
     * @param side The side.
     * @return The colors, by value.
     */
    private int[][] read(Side side)
    {
        final int count = tileset.getTileCount();
        final int length = tileset.getGrid().cellWidth();
        final int[][] colors = new int[count + 1][length];
        for (int tile = 0; tile < count; tile++)
        {
            for (int i = 0; i < length; i++)
            {
                colors[tile][i] = pixel(tile, side.x + side.right * i, side.y + side.down * i);
            }
        }
        return colors;
    }

    /**
     * A side of a tile.
     * 
     * @param x The horizontal place of its first pixel.
     * @param y The vertical place of its first pixel, from the top.
     * @param right The pixels to the right for each step.
     * @param down The pixels down for each step.
     */
    private record Side(int x, int y, int right, int down)
    {
        // Data only.
    }
}
