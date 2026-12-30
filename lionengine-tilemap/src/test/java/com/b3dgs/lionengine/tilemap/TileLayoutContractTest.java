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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Contract of {@link TileLayout}, held by {@link IsometricLayout} and {@link HexagonalLayout}: each point of the
 * drawn map is in one cell at most, the one whose outline holds it, and the depth lines hold each cell once
 * (REQ-MAP-026, ADR-0610).
 */
final class TileLayoutContractTest
{
    /** Step between two points tested, in pixels: never on an edge of a shape. */
    private static final double STEP = 0.5;
    /** Offset of the points tested, in pixels. */
    private static final double SHIFT = 0.23;
    /** Distance of a point just outside a side, in pixels. */
    private static final double OUTSIDE = 0.01;
    /** Divider of the offset on the vertical axis. */
    private static final double SKEW = 3.0;

    /**
     * Creates the test.
     */
    TileLayoutContractTest()
    {
        super();
    }

    /**
     * Gives the layouts under test.
     *
     * @return The layouts: every shape, stagger, even and odd size, and a map of one cell.
     */
    static List<TileLayout> layouts()
    {
        return List.of(new IsometricLayout(4, 7, 16, 8),
                       new IsometricLayout(6, 3, 8, 8),
                       new IsometricLayout(1, 1, 16, 8),
                       new HexagonalLayout(5, 4, 14, 12, 6, TileStagger.ODD_ROWS),
                       new HexagonalLayout(4, 5, 14, 12, 6, TileStagger.EVEN_ROWS),
                       new HexagonalLayout(5, 4, 12, 14, 6, TileStagger.ODD_COLUMNS),
                       new HexagonalLayout(4, 5, 12, 14, 6, TileStagger.EVEN_COLUMNS),
                       new HexagonalLayout(4, 6, 16, 8, 0, TileStagger.ODD_ROWS),
                       new HexagonalLayout(4, 6, 16, 8, 0, TileStagger.EVEN_COLUMNS),
                       new HexagonalLayout(3, 3, 8, 8, 8, TileStagger.ODD_ROWS),
                       new HexagonalLayout(1, 1, 14, 12, 6, TileStagger.EVEN_ROWS),
                       new HexagonalLayout(1, 3, 12, 14, 6, TileStagger.ODD_COLUMNS));
    }

    /**
     * Tells whether a convex outline, counter-clockwise, holds a point.
     *
     * @param xs The horizontal positions of the corners.
     * @param ys The vertical positions of the corners.
     * @param count The number of corners.
     * @param px The horizontal position of the point.
     * @param py The vertical position of the point.
     * @return {@code true} if it does.
     */
    private static boolean holds(int[] xs, int[] ys, int count, double px, double py)
    {
        boolean inside = true;
        for (int i = 0; i < count; i++)
        {
            final int next = (i + 1) % count;
            final double cross = (xs[next] - xs[i]) * (py - ys[i]) - (ys[next] - ys[i]) * (px - xs[i]);
            inside = inside && cross >= 0.0;
        }
        return inside;
    }

    /**
     * A point is in the cell whose outline holds it, in none when no outline does, around the map included.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testCellAtIsTheOutline(TileLayout layout)
    {
        final int[] xs = new int[TileLayout.MAX_OUTLINE];
        final int[] ys = new int[TileLayout.MAX_OUTLINE];
        for (double py = SHIFT / SKEW - 2.0; py < layout.getPixelHeight() + 2.0; py += STEP)
        {
            for (double px = SHIFT - 2.0; px < layout.getPixelWidth() + 2.0; px += STEP)
            {
                int expected = TileLayout.NONE;
                for (int cell = 0; cell < layout.getWidth() * layout.getHeight(); cell++)
                {
                    final int count = layout.getOutline(layout.getColumn(cell), layout.getRow(cell), xs, ys);
                    if (holds(xs, ys, count, px, py))
                    {
                        assertEquals(TileLayout.NONE, expected, "Outlines overlap");
                        expected = cell;
                    }
                }
                final String point = px + ", " + py;
                assertEquals(expected, layout.getCellAt(px, py), point);
            }
        }
    }

    /**
     * The boxes of the cells fill the size of the drawn map, and the outlines stay in their boxes.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testBoxes(TileLayout layout)
    {
        final int[] xs = new int[TileLayout.MAX_OUTLINE];
        final int[] ys = new int[TileLayout.MAX_OUTLINE];
        int right = 0;
        int top = 0;
        for (int cell = 0; cell < layout.getWidth() * layout.getHeight(); cell++)
        {
            final int tx = layout.getColumn(cell);
            final int ty = layout.getRow(cell);
            final int left = layout.getCellLeft(tx, ty);
            final int bottom = layout.getCellBottom(tx, ty);
            final int count = layout.getOutline(tx, ty, xs, ys);
            assertTrue(left >= 0 && bottom >= 0);
            assertEquals(left, Arrays.stream(xs, 0, count).min().orElseThrow());
            assertEquals(bottom, Arrays.stream(ys, 0, count).min().orElseThrow());
            assertEquals(left + layout.getCellWidth(), Arrays.stream(xs, 0, count).max().orElseThrow());
            assertEquals(bottom + layout.getCellHeight(), Arrays.stream(ys, 0, count).max().orElseThrow());
            right = Math.max(right, left + layout.getCellWidth());
            top = Math.max(top, bottom + layout.getCellHeight());
        }
        assertEquals(layout.getPixelWidth(), right);
        assertEquals(layout.getPixelHeight(), top);
    }

    /**
     * The depth lines hold each cell once, at the place of its box.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testDepthLines(TileLayout layout)
    {
        final int[] seen = new int[layout.getWidth() * layout.getHeight()];
        for (int line = 0; line < layout.getLineCount(); line++)
        {
            for (int i = 0; i < layout.getLineLength(line); i++)
            {
                final int cell = layout.getLineStart(line) + i * layout.getLineStep();
                final int tx = layout.getColumn(cell);
                final int ty = layout.getRow(cell);
                seen[cell]++;
                assertEquals(layout.getCellBottom(tx, ty), line * layout.getLineSpacing());
                assertEquals(layout.getCellLeft(tx, ty), layout.getLineLeft(line) + i * layout.getLineAdvance());
            }
        }
        final int[] once = new int[seen.length];
        Arrays.fill(once, 1);
        assertArrayEquals(once, seen);
    }

    /**
     * The neighbor behind a side is the cell just outside the middle of this side, and has the cell behind its own
     * opposite side.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testNeighbors(TileLayout layout)
    {
        final int[] xs = new int[TileLayout.MAX_OUTLINE];
        final int[] ys = new int[TileLayout.MAX_OUTLINE];
        for (int cell = 0; cell < layout.getWidth() * layout.getHeight(); cell++)
        {
            final int count = layout.getOutline(layout.getColumn(cell), layout.getRow(cell), xs, ys);
            assertEquals(count, layout.getSides().length);
            for (int side = 0; side < count; side++)
            {
                final int next = (side + 1) % count;
                final double px = (xs[side] + xs[next]) / 2.0 + Integer.signum(ys[next] - ys[side]) * OUTSIDE;
                final double py = (ys[side] + ys[next]) / 2.0 - Integer.signum(xs[next] - xs[side]) * OUTSIDE;
                final int neighbor = layout.getNeighbor(cell, side);
                assertEquals(layout.getCellAt(px, py), neighbor, cell + " side " + side);
                if (neighbor != TileLayout.NONE)
                {
                    assertEquals(cell, layout.getNeighbor(neighbor, (side + count / 2) % count));
                }
            }
        }
    }

    /**
     * Values that are not a number or far away are in no cell, and a cell outside the map is refused.
     *
     * @param layout The layout.
     */
    @ParameterizedTest
    @MethodSource("layouts")
    void testOutside(TileLayout layout)
    {
        final int[] corners = new int[TileLayout.MAX_OUTLINE];
        final int[] few = new int[TileLayout.MAX_OUTLINE - 1];
        final int width = layout.getWidth();
        final int cells = width * layout.getHeight();
        assertAll(() -> assertEquals(TileLayout.NONE, layout.getCellAt(Double.NaN, 1.0)),
                  () -> assertEquals(TileLayout.NONE, layout.getCellAt(1.0, Double.NaN)),
                  () -> assertEquals(TileLayout.NONE, layout.getCellAt(Double.POSITIVE_INFINITY, 1.0)),
                  () -> assertEquals(TileLayout.NONE, layout.getCellAt(-1.0e30, 1.0e30)),
                  () -> assertEquals(TileLayout.NONE, layout.getCellAt(1.0e30, 1.0e30)),
                  () -> assertThrows(IndexOutOfBoundsException.class, () -> layout.getCellLeft(width, 0)),
                  () -> assertThrows(IndexOutOfBoundsException.class, () -> layout.getCellBottom(0, -1)),
                  () -> assertThrows(IndexOutOfBoundsException.class,
                                     () -> layout.getOutline(-1, 0, corners, corners)),
                  () -> assertThrows(IllegalArgumentException.class, () -> layout.getOutline(0, 0, few, corners)),
                  () -> assertThrows(IllegalArgumentException.class, () -> layout.getOutline(0, 0, corners, null)),
                  () -> assertThrows(IndexOutOfBoundsException.class, () -> layout.getColumn(TileLayout.NONE)),
                  () -> assertThrows(IndexOutOfBoundsException.class,
                                     () -> layout.getRow(cells)));
    }

    /**
     * The known places of an isometric map: its first cell on the left, its nearest one at the bottom, its farthest
     * one at the top; the ground projected and back.
     */
    @Test
    void testIsometricPlaces()
    {
        final IsometricLayout layout = new IsometricLayout(4, 3, 16, 8);
        assertAll(() -> assertEquals(56, layout.getPixelWidth()),
                  () -> assertEquals(28, layout.getPixelHeight()),
                  () -> assertEquals(0, layout.getCellLeft(0, 0)),
                  () -> assertEquals(12, layout.getCellBottom(0, 0)),
                  () -> assertEquals(24, layout.getCellLeft(3, 0)),
                  () -> assertEquals(0, layout.getCellBottom(3, 0)),
                  () -> assertEquals(20, layout.getCellBottom(0, 2)),
                  () -> assertEquals(16.0, layout.toPixelX(1.5, 0.5)),
                  () -> assertEquals(12.0, layout.toPixelY(1.5, 0.5)),
                  () -> assertEquals(1.5, layout.toGridX(16.0, 12.0)),
                  () -> assertEquals(0.5, layout.toGridY(16.0, 12.0)));
    }

    /**
     * The known places of hexagonal maps, shifted by rows and by columns, with an odd side.
     */
    @Test
    void testHexagonalPlaces()
    {
        final HexagonalLayout rows = new HexagonalLayout(4, 3, 14, 12, 5, TileStagger.ODD_ROWS);
        final HexagonalLayout columns = new HexagonalLayout(4, 3, 12, 14, 6, TileStagger.EVEN_COLUMNS);
        assertAll(() -> assertEquals(5, rows.getSideLength()),
                  () -> assertEquals(TileStagger.ODD_ROWS, rows.getStagger()),
                  () -> assertEquals(63, rows.getPixelWidth()),
                  () -> assertEquals(28, rows.getPixelHeight()),
                  () -> assertEquals(21, rows.getCellLeft(1, 1)),
                  () -> assertEquals(8, rows.getCellBottom(1, 1)),
                  () -> assertEquals(39, columns.getPixelWidth()),
                  () -> assertEquals(49, columns.getPixelHeight()),
                  () -> assertEquals(18, columns.getCellLeft(2, 1)),
                  () -> assertEquals(21, columns.getCellBottom(2, 1)),
                  () -> assertEquals(14, columns.getCellBottom(1, 1)));
    }

    /**
     * Sizes that cannot be drawn are refused.
     */
    @Test
    void testRefused()
    {
        assertAll(() -> assertRefused(() -> new IsometricLayout(0, 1, 16, 8)),
                  () -> assertRefused(() -> new IsometricLayout(1, 1, 16, 0)),
                  () -> assertRefused(() -> new IsometricLayout(1, 1, 15, 8)),
                  () -> assertRefused(() -> new IsometricLayout(1, 1, 16, 7)),
                  () -> assertRefused(() -> new IsometricLayout(8193, 8192, 2, 2)),
                  () -> assertRefused(() -> new IsometricLayout(4096, 4096, 1_000_000, 2)),
                  () -> assertRefused(() -> new HexagonalLayout(1, 1, 14, 12, 6, null)),
                  () -> assertRefused(() -> new HexagonalLayout(1, 1, 14, 12, -1, TileStagger.ODD_ROWS)),
                  () -> assertRefused(() -> new HexagonalLayout(1, 1, 14, 12, 13, TileStagger.ODD_ROWS)),
                  () -> assertRefused(() -> new HexagonalLayout(1, 1, 12, 14, 13, TileStagger.ODD_COLUMNS)));
    }

    /**
     * Checks that a layout is refused.
     *
     * @param creation The creation of the layout.
     */
    private static void assertRefused(Executable creation)
    {
        assertThrows(IllegalArgumentException.class, creation);
    }
}
