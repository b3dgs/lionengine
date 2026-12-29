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
package com.b3dgs.lionengine.level;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.HexagonalLayout;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileStagger;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Tests of {@link LevelGrid} and {@link LevelCells}: the member of the file read, written and refused, the views of the
 * maps, the cells in meters of each shape (REQ-MAP-028, ADR-0612).
 */
final class LevelGridTest
{
    /** Tolerance of the positions. */
    private static final double DELTA = 1.0e-9;
    /** The members of a hexagonal grid. */
    private static final String HEXAGONS = "\"shape\": \"HEXAGONAL\", \"cellWidth\": 32, \"cellHeight\": 28,"
                                           + " \"sideLength\": 14, \"stagger\": \"EVEN_COLUMNS\"";
    /** The members of an isometric grid. */
    private static final String DIAMONDS = "\"shape\": \"ISOMETRIC\", \"cellWidth\": 64, \"cellHeight\": 32";

    /**
     * Returns the text of a level of 3 by 2 cells of 2 meters, of two layers of tilesets of two cell sizes.
     *
     * @param grid The members of its grid.
     * @return The text.
     */
    private static String text(String grid)
    {
        final String rows = "\", \"rows\": [\"0 . 1\", \". 1 .\"]}";
        return "{\"format\": \"lionengine.level\", \"version\": 1, \"width\": 3, \"height\": 2, \"tileSize\": 2.0,"
               + " \"grid\": {"
               + grid
               + "}, \"layers\": [{\"name\": \"ground\", \"tileset\": \""
               + LevelTilesetsTest.TILESET.path()
               + rows
               + ", {\"name\": \"walls\", \"tileset\": \""
               + LevelTilesetsTest.OTHER.path()
               + rows
               + "]}";
    }

    /**
     * Reads a level without its tilesets.
     *
     * @param grid The members of its grid.
     * @return The level.
     */
    private static Level read(String grid)
    {
        return LevelReader.read(LevelReaderTest.json(text(grid)), null, null);
    }

    /**
     * Creates an empty level.
     *
     * @param tileSize The width of a cell, in meters.
     * @param grid The grid.
     * @return The level, of 5 by 4 cells.
     */
    private static Level level(double tileSize, LevelGrid grid)
    {
        return new Level(5, 4, tileSize, List.of(), null, null, grid);
    }

    /**
     * Creates the test.
     */
    LevelGridTest()
    {
        super();
    }

    /**
     * A grid read, written and read again is the same; the default stagger and side length are filled in.
     */
    @Test
    void testRoundTrip()
    {
        final Level hexagons = read(HEXAGONS);
        final Level diamonds = read(DIAMONDS);
        assertEquals(LevelGrid.hexagonal(32, 28, 14, TileStagger.EVEN_COLUMNS), hexagons.grid());
        assertEquals(LevelGrid.isometric(64, 32), diamonds.grid());
        assertEquals(LevelGrid.hexagonal(64, 32, 0, TileStagger.ODD_ROWS),
                     read(DIAMONDS.replace("ISOMETRIC", "HEXAGONAL")).grid());
        assertNotEquals(hexagons, diamonds);
        for (final Level level : List.of(hexagons, diamonds))
        {
            final String written = new String(new LevelWriter().write(level), StandardCharsets.UTF_8);
            final Level again = LevelReader.read(LevelReaderTest.json(written), null, null);
            assertEquals(level, again);
            assertEquals(level.hashCode(), again.hashCode());
        }
    }

    /**
     * A square level is written without grid, and is the default of the model.
     */
    @Test
    void testSquare()
    {
        final Level level = level(1.5, null);
        assertSame(LevelGrid.SQUARE, level.grid());
        assertTrue(level.grid().isSquare());
        assertNull(level.grid().createLayout(5, 4));
        assertEquals(level, new Level(5, 4, 1.5, List.of(), null, null));
        assertFalse(new String(new LevelWriter().write(level), StandardCharsets.UTF_8).contains("grid"));
    }

    /**
     * Values without meaning are refused, located in the grid of the file.
     *
     * @param grid The members of the grid.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "\"shape\": \"SQUARE\", \"cellWidth\": 32, \"cellHeight\": 32",
        "\"shape\": \"ISOMETRIC\", \"cellWidth\": 33, \"cellHeight\": 32",
        "\"shape\": \"ISOMETRIC\", \"cellHeight\": 32",
        "\"shape\": \"ISOMETRIC\", \"cellWidth\": 32, \"cellHeight\": 32, \"sideLength\": 8",
        "\"shape\": \"ISOMETRIC\", \"cellWidth\": 32, \"cellHeight\": 32, \"stagger\": \"ODD_ROWS\"",
        "\"shape\": \"HEXAGONAL\", \"cellWidth\": 32, \"cellHeight\": 32, \"sideLength\": 40",
        "\"shape\": \"HEXAGONAL\", \"cellWidth\": 32, \"cellHeight\": 32, \"other\": 1"
    })
    void testRefused(String grid)
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> read(grid));
        assertTrue(error.getPath().startsWith("$.grid"), error.getMessage());
    }

    /**
     * The model refuses a size for square cells, a stagger for diamonds and hexagons without stagger.
     */
    @Test
    void testModelRefused()
    {
        assertAll(() -> assertThrows(IllegalArgumentException.class,
                                     () -> new LevelGrid(GridShape.SQUARE, 16, 16, 0, null)),
                  () -> assertThrows(IllegalArgumentException.class,
                                     () -> new LevelGrid(GridShape.ISOMETRIC, 16, 16, 0, TileStagger.ODD_ROWS)),
                  () -> assertThrows(IllegalArgumentException.class, () -> new LevelGrid(null, 16, 16, 0, null)),
                  () -> assertThrows(IllegalArgumentException.class, () -> LevelGrid.hexagonal(16, 16, 8, null)));
    }

    /**
     * The maps of a level that is not square have a view each, over one layout, with tilesets of two cell sizes; those
     * of a square level have none, and refuse the two sizes.
     */
    @Test
    void testViews()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(LevelTilesetsTest.TILESET, LevelTilesetsTest.tileset(LevelTilesetsTest.IMAGE, 64, 32, 2));
        provider.put(LevelTilesetsTest.IMAGE, PngWriter.rgba(128, 32, new int[128 * 32]).write());
        provider.put(LevelTilesetsTest.OTHER, LevelTilesetsTest.tileset(LevelTilesetsTest.OTHER_IMAGE, 64, 96, 2));
        provider.put(LevelTilesetsTest.OTHER_IMAGE, PngWriter.rgba(128, 96, new int[128 * 96]).write());
        final Resources resources = new Resources(provider);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        final Level level = LevelReader.read(LevelReaderTest.json(text(DIAMONDS)),
                                             null,
                                             null,
                                             new TilesetLoader(resources));

        final LevelMaps maps = LevelMaps.create(level, group, resources);

        assertEquals(2, maps.getViews().size());
        assertSame(maps.getLayers().getMap("walls"), maps.getView("walls").getMap());
        assertSame(maps.getView("ground").getLayout(), maps.getView("walls").getLayout());
        assertTrue(maps.getView("walls").getLayout() instanceof IsometricLayout);
        assertThrows(IllegalArgumentException.class, () -> maps.getView("other"));
        checkHeights(maps);
        maps.getLayers().close();
        final Level square = new Level(3, 2, 2.0, level.layers(), null, null);
        assertThrows(IllegalArgumentException.class, () -> LevelMaps.create(square, group, resources));
        final Level one = new Level(3, 2, 2.0, level.layers().subList(0, 1), null, null);
        final LevelMaps plain = LevelMaps.create(one, group, resources);
        assertTrue(plain.getViews().isEmpty());
        assertThrows(IllegalStateException.class, () -> plain.getView("ground"));
        final TileHeights heights = new TileHeights(3, 2, 8, new int[6]);
        assertThrows(IllegalStateException.class, () -> plain.setHeights(heights));
        plain.setHeights(null);
        plain.getLayers().close();
        group.release();
    }

    /**
     * Heights given to the maps raise every view, none make them flat, and those of another size change nothing.
     *
     * @param maps The maps of an isometric level of 3 by 2 cells, flat.
     */
    private static void checkHeights(LevelMaps maps)
    {
        assertNull(maps.getView("ground").getMap().getTileset().getStagger());
        maps.setHeights(new TileHeights(3, 2, 8, new int[] {0, 2, 0, 0, 0, 0}));
        assertEquals(16, maps.getView("ground").getHeight(1, 0));
        assertEquals(16, maps.getView("walls").getHeight(1, 0));
        final TileHeights other = new TileHeights(2, 3, 8, new int[6]);
        assertThrows(IllegalArgumentException.class, () -> maps.setHeights(other));
        assertEquals(16, maps.getView("ground").getHeight(1, 0));
        maps.setHeights(null);
        assertEquals(0, maps.getView("walls").getHeight(1, 0));
    }

    /**
     * Returns the text of a level with heights.
     *
     * @param grid The members of its grid.
     * @param step The pixels of a step.
     * @param rows The rows, as a JSON array.
     * @return The text.
     */
    private static String raised(String grid, String step, String rows)
    {
        return text(grid).replace("\"layers\"",
                                  "\"heights\": {\"step\": " + step + ", \"rows\": " + rows + "}, \"layers\"");
    }

    /**
     * Heights read, written and read again are the same, and make a level another one.
     */
    @Test
    void testHeights()
    {
        final String text = raised(DIAMONDS, "8", "[\". 1 12\", \". . 3\"]");
        final Level level = LevelReader.read(LevelReaderTest.json(text), null, null);
        assertEquals(new TileHeights(3, 2, 8, new int[] {0, 1, 12, 0, 0, 3}), level.heights());
        final Level flat = read(DIAMONDS);
        assertNull(flat.heights());
        assertNotEquals(flat, level);
        final String written = new String(new LevelWriter().write(level), StandardCharsets.UTF_8);
        assertTrue(written.contains("\". 1 12\""), written);
        final Level again = LevelReader.read(LevelReaderTest.json(written), null, null);
        assertEquals(level, again);
        assertEquals(level.hashCode(), again.hashCode());
        assertFalse(new String(new LevelWriter().write(flat), StandardCharsets.UTF_8).contains("heights"));
    }

    /**
     * Heights that are not valid are refused, located in the file.
     *
     * @param step The pixels of a step.
     * @param rows The rows.
     * @param path The path of the error.
     */
    @ParameterizedTest
    @CsvSource(quoteCharacter = '~', delimiter = '|', value =
    {
        "0|[\". . .\", \". . .\"]|$.heights.step", "8|[\". . .\"]|$.heights.rows",
        "8|[\". . .\", \". .\"]|$.heights.rows[1]", "8|[\". 0 .\", \". . .\"]|$.heights.rows[0]",
        "8|[\". 01 .\", \". . .\"]|$.heights.rows[0]", "8|[\". -1 .\", \". . .\"]|$.heights.rows[0]",
        "8|[\". 1a .\", \". . .\"]|$.heights.rows[0]", "8|[\". 1234567890 .\", \". . .\"]|$.heights.rows[0]",
        "8|[\".  .\", \". . .\"]|$.heights.rows[0]", "8|[\". 999999999 .\", \". . .\"]|$.heights.step"
    })
    void testHeightsRefused(String step, String rows, String path)
    {
        final JsonValue root = LevelReaderTest.json(raised(DIAMONDS, step, rows));
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));
        assertEquals(path, error.getPath());
    }

    /**
     * A square grid has no heights, in a file and in the model, nor a level the heights of another size.
     */
    @Test
    void testHeightsOfOther()
    {
        final String square = raised(DIAMONDS, "8", "[\". . .\", \". . .\"]")
                                                                                 .replace("\"grid\": {" + DIAMONDS
                                                                                          + "}, ",
                                                                                          "");
        final JsonValue root = LevelReaderTest.json(square);
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> LevelReader.read(root, null, null));
        assertTrue(error.getMessage().startsWith(Level.ERROR_HEIGHTS), error.getMessage());
        final List<LevelLayer> none = List.of();
        final LevelGrid grid = LevelGrid.isometric(64, 32);
        final TileHeights heights = new TileHeights(5, 4, 8, new int[20]);
        assertThrows(IllegalArgumentException.class,
                     () -> new Level(5, 4, 1.0, none, null, null, null, heights));
        assertThrows(IllegalArgumentException.class,
                     () -> new Level(4, 4, 1.0, none, null, null, grid, heights));
        assertThrows(IllegalArgumentException.class,
                     () -> new Level(5, 5, 1.0, none, null, null, grid, heights));
    }

    /**
     * The center, the outline and the cell at a position follow the raised ground.
     */
    @Test
    void testRaisedCells()
    {
        final int[] steps = new int[20];
        steps[4] = 2;
        final Level level = new Level(5,
                                      4,
                                      2.0,
                                      List.of(),
                                      null,
                                      null,
                                      LevelGrid.isometric(64, 32),
                                      new TileHeights(5, 4, 16, steps));
        final LevelCells cells = new LevelCells(level);
        final LevelCells flat = new LevelCells(level(2.0, LevelGrid.isometric(64, 32)));
        final double x = flat.getCenterX(4, 0);
        final double y = flat.getCenterY(4, 0);
        assertEquals(y + 1.0, cells.getCenterY(4, 0), DELTA);
        assertEquals(4, cells.getCellAt(x, y + 1.0));
        assertEquals(LevelCells.NONE, cells.getCellAt(x, y));
        assertEquals(flat.getCenterY(3, 0), cells.getCenterY(3, 0), DELTA);
        assertEquals(flat.getHeight(), cells.getHeight(), DELTA);

        final double[] xs = new double[LevelCells.MAX_OUTLINE];
        final double[] ys = new double[LevelCells.MAX_OUTLINE];
        assertEquals(4, cells.getOutline(4, 0, xs, ys));
        assertEquals(y + 1.0, Arrays.stream(ys, 0, 4).average().orElseThrow(), DELTA);
    }

    /**
     * On each shape, the center of a cell is in it, its outline is around it, and the size holds every outline.
     *
     * @param shape The shape.
     */
    @ParameterizedTest
    @EnumSource(GridShape.class)
    void testCells(GridShape shape)
    {
        final LevelGrid grid = switch (shape)
        {
            case SQUARE -> LevelGrid.SQUARE;
            case ISOMETRIC -> LevelGrid.isometric(64, 32);
            case HEXAGONAL -> LevelGrid.hexagonal(64, 56, 28, TileStagger.ODD_ROWS);
        };
        final Level level = level(2.0, grid);
        final LevelCells cells = new LevelCells(level);
        final double[] xs = new double[LevelCells.MAX_OUTLINE];
        final double[] ys = new double[LevelCells.MAX_OUTLINE];
        double right = 0.0;
        double top = 0.0;
        for (int cell = 0; cell < 20; cell++)
        {
            final int tx = cells.getColumn(cell);
            final int ty = cells.getRow(cell);
            final double x = cells.getCenterX(tx, ty);
            final double y = cells.getCenterY(tx, ty);
            assertEquals(cell, cells.getCellAt(x, y));
            final int count = cells.getOutline(tx, ty, xs, ys);
            assertEquals(shape == GridShape.HEXAGONAL ? 6 : 4, count);
            assertEquals(x, Arrays.stream(xs, 0, count).average().orElseThrow(), DELTA);
            assertEquals(y, Arrays.stream(ys, 0, count).average().orElseThrow(), DELTA);
            assertEquals(2.0,
                         Arrays.stream(xs, 0, count).max().orElseThrow()
                              - Arrays.stream(xs, 0, count).min().orElseThrow(),
                         DELTA);
            right = Math.max(right, Arrays.stream(xs, 0, count).max().orElseThrow());
            top = Math.max(top, Arrays.stream(ys, 0, count).max().orElseThrow());
        }
        assertEquals(right, cells.getWidth(), DELTA);
        assertEquals(top, cells.getHeight(), DELTA);
        assertEquals(LevelCells.NONE, cells.getCellAt(-0.1, 1.0));
        assertEquals(LevelCells.NONE, cells.getCellAt(1.0, cells.getHeight() + 0.1));
        assertEquals(shape == GridShape.SQUARE, cells.getLayout() == null);
        assertEquals(shape == GridShape.HEXAGONAL, cells.getLayout() instanceof HexagonalLayout);
    }

    /**
     * The outline of a square goes around it from its bottom-left corner.
     */
    @Test
    void testSquareOutline()
    {
        final double[] xs = new double[LevelCells.MAX_OUTLINE];
        final double[] ys = new double[LevelCells.MAX_OUTLINE];
        assertEquals(4, new LevelCells(level(0.5, null)).getOutline(2, 1, xs, ys));
        assertArrayEquals(new double[] {1.0, 1.5, 1.5, 1.0}, Arrays.copyOf(xs, 4), DELTA);
        assertArrayEquals(new double[] {0.5, 0.5, 1.0, 1.0}, Arrays.copyOf(ys, 4), DELTA);
    }
}
