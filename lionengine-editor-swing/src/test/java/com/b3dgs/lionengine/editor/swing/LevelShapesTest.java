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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.TileArea;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.level.LevelGrid;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Test the tab of a level whose cells are not square, without display (level-format.md, "Level tab", REQ-MAP-028): the
 * cell under the pointer, inside and outside the level, painted, filled and selected on an isometric level and on
 * hexagonal ones; the grid, the gestures and the families of the debug drawing drawn over its cells.
 */
final class LevelShapesTest
{
    /** An isometric grid of diamonds twice as wide as high. */
    private static final String ISOMETRIC = "{\"shape\": \"ISOMETRIC\", \"cellWidth\": 32, \"cellHeight\": 16}";
    /** A hexagonal grid of odd rows moved to the right. */
    private static final String ROWS = "{\"shape\": \"HEXAGONAL\", \"cellWidth\": 32, \"cellHeight\": 32, "
                                       + "\"sideLength\": 16, \"stagger\": \"ODD_ROWS\"}";
    /** A hexagonal grid of odd columns moved up. */
    private static final String COLUMNS = "{\"shape\": \"HEXAGONAL\", \"cellWidth\": 32, \"cellHeight\": 32, "
                                          + "\"sideLength\": 16, \"stagger\": \"ODD_COLUMNS\"}";
    /** Level properties without any. */
    private static final JsonObject NONE = new JsonReader().read("{}", "none.json").asObject();
    /** The columns of the meadow. */
    private static final int WIDTH = 8;
    /** The rows of the meadow. */
    private static final int HEIGHT = 3;
    /** The tile with four solid sides ({@link LevelMarkersTest#SIDED}). */
    private static final int SIDED_TILE = 30;
    /** The tile painted. */
    private static final int TILE = 4;

    /** The shell. */
    private final EditorShell shell = new EditorShell(LevelFiles.registry(), new EditorState(), new FakeDialogs());
    /** Time of the clock of the views, in nanoseconds. */
    private long nanos;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level with a grid.
     *
     * @param temp The folder of the copy.
     * @param grid The grid.
     * @return The tab, its tile layer selected.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp, String grid) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        final String text = Files.readString(level.toPath(), StandardCharsets.UTF_8);
        final String member = "\"height\": 3,";
        assertTrue(text.contains(member));
        Files.writeString(level.toPath(), text.replace(member, member + "\n  \"grid\": " + grid + ","));
        final Path tileset = temp.resolve(LevelFiles.MEADOW_TILESET);
        final String tiles = Files.readString(tileset, StandardCharsets.UTF_8);
        Files.writeString(tileset, tiles.replace("\"tiles\": [", LevelMarkersTest.SIDED), StandardCharsets.UTF_8);
        shell.setClock(() -> nanos);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab);
        tab.getView().setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        tab.getLayers().select(0);
        run(tab);
        run(tab);
        return tab;
    }

    /**
     * Runs a frame of a view.
     *
     * @param tab The tab.
     */
    private void run(LevelTab tab)
    {
        tab.getView().iterate();
        nanos += LevelTabTest.FRAME_NANOS;
    }

    /**
     * Returns a row of the tile layer of the meadow.
     *
     * @param temp The folder of the copy.
     * @param row The row, from the bottom.
     * @return The text of the row.
     */
    private String row(Path temp, int row)
    {
        final JsonObject root = shell.getWorkspace().getDocument(Projects.getFile(temp, LevelFiles.MEADOW)).getRoot();
        return LevelTabTest.row(root, 0, row);
    }

    /**
     * Test every cell under the pointer, painted by a drag as one group and filled as a rectangle of cells.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testIsometric(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, ISOMETRIC);
        checkCells(tab);
        tab.getPalette().select(TILE, TileOrientation.NONE);

        assertTrue(LevelTabTest.drag(tab, new int[] {0, 1}, new int[] {3, 1}));
        assertEquals("4 4 4 4 . . 5h .", row(temp, 1));
        tab.getControls().setTool(LevelTool.FILL);
        assertTrue(LevelTabTest.drag(tab, new int[] {5, 2}, new int[] {7, 1}));
        assertEquals("4 4 4 4 . 4 4 4", row(temp, 1));
        assertTrue(row(temp, 2).endsWith("4 4 4"));
        shell.undo();
        shell.undo();
        assertEquals(". . . . . . 5h .", row(temp, 1));
        checkDrawn(tab);
    }

    /**
     * Test every cell under the pointer on a hexagonal level by rows, and a row painted.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRows(@TempDir Path temp) throws IOException
    {
        final LevelTab rows = open(temp, ROWS);
        checkCells(rows);
        checkDrawn(rows);
        rows.getPalette().select(TILE, TileOrientation.NONE);
        assertTrue(LevelTabTest.drag(rows, new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 1}));
        assertEquals("4 4 4 . . . 5h .", row(temp, 1));
    }

    /**
     * Test every cell under the pointer on a hexagonal level by columns.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testColumns(@TempDir Path temp) throws IOException
    {
        final LevelTab columns = open(temp, COLUMNS);
        checkCells(columns);
        checkDrawn(columns);
    }

    /**
     * Test the heights tool: a drag raises the cells crossed by a step as one group, the pointer finds the raised
     * cells, the modifier lowers them, and a square level has no heights.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testHeights(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, ISOMETRIC);
        tab.getControls().setTool(LevelTool.HEIGHTS);
        final BufferedImage flat = LevelFiles.paint(tab);
        assertTrue(LevelTabTest.drag(tab, new int[] {2, 0}, new int[] {4, 0}));
        final TileHeights heights = tab.getPreview().getLevel().heights();
        assertEquals(8, heights.getStep());
        assertEquals(1, heights.getSteps(2, 0));
        assertEquals(1, heights.getSteps(3, 0));
        assertEquals(1, heights.getSteps(4, 0));
        assertEquals(0, heights.getSteps(5, 0));
        run(tab);
        assertNotEquals(0, LevelMarkersTest.differences(flat, LevelFiles.paint(tab)));

        final Point point = LevelTabTest.center(tab, 3, 0);
        tab.getCanvas().hover(point.x, point.y);
        assertEquals(new TileCell(3, 0), tab.getCanvas().getOverlay().getHover());
        assertTrue(LevelTabTest.drag(tab, new int[] {3, 0}, new int[] {3, 0}));
        assertEquals(2, tab.getPreview().getLevel().heights().getSteps(3, 0));
        tab.getCanvas().press(point.x, point.y - 8, 1, true);
        tab.getCanvas().release(point.x, point.y - 8);
        assertEquals(1, tab.getPreview().getLevel().heights().getSteps(3, 0));
        shell.undo();
        shell.undo();
        shell.undo();
        assertNull(tab.getPreview().getLevel().heights());
    }

    /**
     * Test the cell of a position outside the level: the cells the grid would have there on every side.
     */
    @Test
    void testOutside()
    {
        final Level square = new Level(WIDTH, HEIGHT, 1.0, List.of(), NONE, null);
        assertEquals(new TileCell(-1, 3), CellPointer.find(square, -0.5, 3.5));
        assertEquals(new TileCell(-WIDTH, 2 * HEIGHT), CellPointer.find(square, -1000.0, 1000.0));
        final Level isometric = new Level(WIDTH, HEIGHT, 1.0, List.of(), NONE, null, LevelGrid.isometric(32, 16));
        assertEquals(new TileCell(-WIDTH, 2 * HEIGHT), CellPointer.find(isometric, 0.0, 1000.0));
    }

    /**
     * Checks that the center of each cell shown gives the cell, also from a cell of the ring around the level, and that
     * a gesture going outside the level keeps to the cells the grid would have there.
     *
     * @param tab The tab.
     */
    private static void checkCells(LevelTab tab)
    {
        final LevelPreview preview = tab.getPreview();
        final Level level = preview.getLevel();
        final LevelCells cells = preview.getCells();
        for (int ty = -1; ty <= HEIGHT; ty++)
        {
            for (int tx = -1; tx <= WIDTH; tx++)
            {
                final int column = Math.floorMod(tx, 2);
                final int row = Math.floorMod(ty, 2);
                final double right = (tx - column) / 2.0;
                final double up = (ty - row) / 2.0;
                final double x = cells.getCenterX(column, row)
                                 + right * (cells.getCenterX(2, 0) - cells.getCenterX(0, 0))
                                 + up * (cells.getCenterX(0, 2) - cells.getCenterX(0, 0));
                final double y = cells.getCenterY(column, row)
                                 + right * (cells.getCenterY(2, 0) - cells.getCenterY(0, 0))
                                 + up * (cells.getCenterY(0, 2) - cells.getCenterY(0, 0));
                assertEquals(new TileCell(tx, ty), CellPointer.find(level, x, y));
            }
        }
        final Point point = LevelTabTest.center(tab, 2, 1);
        tab.getCanvas().hover(point.x, point.y);
        assertEquals(new TileCell(2, 1), tab.getCanvas().getOverlay().getHover());
    }

    /**
     * Checks that the grid, a rectangle of cells, the cell under the pointer and the families of the debug drawing are
     * drawn on the cells, not on their boxes.
     *
     * @param tab The tab.
     */
    private static void checkDrawn(LevelTab tab)
    {
        final CellShapes shapes = new CellShapes(tab.getPreview());
        assertFalse(shapes.isSquare());
        final Polygon cell = (Polygon) shapes.getCell(tab.getView(), 1, 1);
        final Rectangle bounds = cell.getBounds();
        assertFalse(cell.contains(bounds.x + 1, bounds.y + 1));
        assertTrue(shapes.getArea(tab.getView(), new TileArea(0, 0, 2, 2)).contains(bounds.getCenterX(),
                                                                                    bounds.getCenterY()));

        tab.getCanvas().hover(-1, -1);
        assertTrue(tab.post(edits -> edits.setCells(0, List.of(new LevelEdits.Cell(0, 1, SIDED_TILE, 0)))));
        final BufferedImage plain = LevelFiles.paint(tab);
        final Point center = LevelTabTest.center(tab, 1, 1);
        tab.getCanvas().hover(center.x, center.y);
        final BufferedImage hovered = LevelFiles.paint(tab);
        assertEquals(LevelOverlay.MARK.getRGB(), hovered.getRGB(cell.xpoints[0], cell.ypoints[0]));
        assertEquals(plain.getRGB(center.x, center.y), hovered.getRGB(center.x, center.y));
        tab.getCanvas().hover(-1, -1);

        tab.getControls().setFamily(FamiliesOverlay.SIDES, true);
        tab.getControls().setFamily(FamiliesOverlay.FLOORS, true);
        final boolean sides = cell.npoints == 4;
        assertEquals(sides, LevelMarkersTest.differences(plain, LevelFiles.paint(tab)) != 0);
        tab.getControls().setFamily(FamiliesOverlay.SIDES, false);
        tab.getControls().setFamily(FamiliesOverlay.FLOORS, false);
        assertTrue(tab.post(edits -> edits.setMarks(0, List.of(new LevelEdits.Mark(1, 1, 1)))));
        tab.getControls().setFamily(FamiliesOverlay.MARKS, true);
        assertNotEquals(plain.getRGB(center.x, center.y), LevelFiles.paint(tab).getRGB(center.x, center.y));
        tab.getControls().setFamily(FamiliesOverlay.MARKS, false);
    }
}
