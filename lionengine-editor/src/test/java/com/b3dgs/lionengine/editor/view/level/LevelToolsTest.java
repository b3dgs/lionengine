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
package com.b3dgs.lionengine.editor.view.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Test the gestures of a level without a toolkit (ADR-0480): the tools of the tiles, the brush, the marks, the blocks,
 * the objects and the shapes, each one group of the document applied through the workspace.
 */
final class LevelToolsTest
{
    /** The row above the ground, empty at the columns 0 to 5. */
    private static final double ROW = 1.5;
    /** A tile. */
    private static final int TILE = 4;

    /** The folder of the project. */
    @TempDir
    private Path folder;

    /**
     * Opens the level.
     *
     * @return The front end.
     * @throws IOException If a file cannot be copied.
     */
    private GestureBench open() throws IOException
    {
        return new GestureBench(folder, null);
    }

    /**
     * Creates a pointer of a tool, the modifier not held.
     *
     * @param tool The tool.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The pointer.
     */
    private static LevelPress at(LevelTool tool, double x, double y)
    {
        return GestureBench.at(tool, x, y, 1, false);
    }

    /**
     * A paint takes each cell crossed, an erase empties them, a fill takes the rectangle cut to the level, a pick
     * selects the tile and its orientation; one undo takes a gesture back.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTiles() throws IOException
    {
        final GestureBench bench = open();
        bench.select(TILE, TileOrientation.FLIP_HORIZONTAL);
        bench.getTools().press(at(LevelTool.PAINT, 0.5, ROW));
        bench.getTools().drag(at(LevelTool.PAINT, 3.5, ROW));
        assertTrue(bench.getTools().isActive());
        assertEquals(List.of(new TileCell(0, 1), new TileCell(1, 1), new TileCell(2, 1), new TileCell(3, 1)),
                     bench.getTools().getPainter().getStroke());
        assertTrue(bench.getTools().release(at(LevelTool.PAINT, 3.5, ROW)));
        assertFalse(bench.getTools().isActive());
        assertEquals(TILE, bench.getGround().getTile(3, 1));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, bench.getGround().getOrientation(0, 1));

        bench.select(0, TileOrientation.NONE);
        assertTrue(bench.getTools().press(at(LevelTool.PICK, 2.5, ROW)));
        assertEquals(TILE, bench.getTile());
        assertEquals(TileOrientation.FLIP_HORIZONTAL, bench.getOrientation());

        assertTrue(bench.gesture(at(LevelTool.ERASE, 0.5, ROW), at(LevelTool.ERASE, 1.5, ROW)));
        assertEquals(TileMap.EMPTY, bench.getGround().getTile(1, 1));
        assertFalse(bench.getTools().press(at(LevelTool.PICK, 0.5, ROW)), "an empty cell");
        bench.getWorkspace().undo(bench.getFile());
        bench.follow();
        assertEquals(TILE, bench.getGround().getTile(1, 1));

        bench.getTools().press(at(LevelTool.FILL, 6.5, 2.5));
        bench.getTools().drag(at(LevelTool.FILL, 9.5, 1.5));
        assertEquals(new TileArea(6, 1, 2, 2), bench.getTools().getPainter().getFill());
        assertTrue(bench.getTools().release(at(LevelTool.FILL, 9.5, 1.5)));
        assertEquals(TILE, bench.getGround().getTile(7, 2));
        assertFalse(bench.getTools().press(at(LevelTool.PAINT, -0.5, ROW)), "outside the level");
        assertFalse(bench.getTools().press(GestureBench.on(GestureBench.THINGS, LevelTool.PAINT, 0.5, ROW, 1, false)));
    }

    /**
     * A tileset without rules paints the tile given with the auto-tiling on; a cancel drops the gesture.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testAutoTilingAndCancel() throws IOException
    {
        final GestureBench bench = open();
        bench.setAutoTiling(true);
        bench.select(TILE, TileOrientation.NONE);
        assertTrue(bench.gesture(at(LevelTool.PAINT, 0.5, ROW), at(LevelTool.PAINT, 0.5, ROW)));
        assertEquals(TILE, bench.getGround().getTile(0, 1));

        bench.getTools().press(at(LevelTool.PAINT, 4.5, ROW));
        bench.getTools().cancel();
        assertFalse(bench.getTools().release(at(LevelTool.PAINT, 4.5, ROW)));
        assertEquals(TileMap.EMPTY, bench.getGround().getTile(4, 1));
    }

    /**
     * The brush shows the classes of the tileset and paints one on the cells crossed, the same tiles for the same seed.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testBrush() throws IOException
    {
        final GestureBench bench = open();
        final BrushTools brush = bench.getTools().getBrush();
        assertTrue(brush.show(GestureBench.GROUND));
        assertFalse(brush.show(GestureBench.THINGS));
        assertNotNull(bench.getClasses().shown);
        assertEquals(0, brush.getSkipped());
        bench.getClasses().selected = LevelBrush.ANY;
        for (int i = 0; i < bench.getClasses().shown.getCount(); i++)
        {
            if (bench.getClasses().shown.getCollision(i) == TileCollision.SOLID)
            {
                bench.getClasses().selected = i;
            }
        }
        brush.setSeed(2L);
        bench.getTools().press(at(LevelTool.BRUSH, 5.5, 0.5));
        assertTrue(brush.isActive());
        assertEquals(List.of(new TileCell(5, 0)), brush.getStroke());
        assertNull(brush.getRectangle());
        assertTrue(bench.getTools().release(at(LevelTool.BRUSH, 5.5, 0.5)), bench::getRefused);
        assertNotEquals(TileMap.EMPTY, bench.getGround().getTile(5, 0));
        assertEquals(List.of(new TileCell(5, 0)), brush.getReported(), "no pair learnt fits its neighbors");
        assertEquals(BrushTools.REPORTED + "1 (5, 0)", bench.getClasses().report);
        bench.getTools().press(at(LevelTool.BRUSH, -0.5, 0.5));
        assertEquals("", bench.getClasses().report);
        bench.getTools().close();
    }

    /**
     * The brush learns with the tileset as edited, its classes and its size, and learns nothing while the level is
     * refused by it (OQ-330, ADR-0491).
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testBrushEditedTileset() throws IOException
    {
        final GestureBench bench = open();
        final Workspace workspace = bench.getWorkspace();
        final File tileset = folder.resolve(GestureBench.TILESET).toFile();
        final ResourceKey key = new ResourceKey(GestureBench.TILESET);
        final BrushTools brush = bench.getTools().getBrush();
        workspace.open(tileset);
        assertEquals(TileCollision.ONE_WAY, collision(brush.getLearnt().getAdjacency(key), 12));

        workspace.apply(tileset, new OperationGroup(List.of(Operation.replace("/tiles/12/collision", "solid"))));
        assertEquals(TileCollision.SOLID, collision(brush.getLearnt().getAdjacency(key), 12));

        workspace.undo(tileset);
        workspace.apply(tileset,
                        new OperationGroup(List.of(Operation.remove("/tiles"),
                                                   Operation.replace("/rows", 3L))));
        assertEquals(TileCollision.EMPTY, collision(brush.getLearnt().getAdjacency(key), 12));
        assertEquals(0, brush.getSkipped());

        workspace.apply(tileset, new OperationGroup(List.of(Operation.replace("/columns", 1L))));
        assertNull(brush.getLearnt().getAdjacency(key));
        assertEquals(1, brush.getSkipped());
        assertTrue(brush.show(GestureBench.GROUND));
        bench.getTools().close();
    }

    /**
     * Returns the collision of a tile in what the brush learnt.
     *
     * @param adjacency The pairs learnt.
     * @param tile The tile.
     * @return Its collision.
     */
    private static TileCollision collision(TileAdjacency adjacency, int tile)
    {
        final TileClasses learnt = adjacency.getClasses();
        return learnt.getCollision(learnt.classOf(TileClasses.valueOf(tile, 0)));
    }

    /**
     * The marks tool adds the selected mark to the cells crossed, and removes it with the modifier held.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testMarks() throws IOException
    {
        final GestureBench bench = open();
        bench.setMark(2);
        assertTrue(bench.gesture(at(LevelTool.MARKS, 0.5, 0.5), at(LevelTool.MARKS, 1.5, 0.5)));
        assertEquals(4, bench.getGround().getMarks(1, 0));
        final LevelPress free = GestureBench.at(LevelTool.MARKS, 1.5, 0.5, 1, true);
        bench.getTools().press(free);
        assertEquals(List.of(new TileCell(1, 0)), bench.getTools().getCells().getStroke());
        assertTrue(bench.getTools().release(free));
        assertEquals(0, bench.getGround().getMarks(1, 0));
        assertEquals(4, bench.getGround().getMarks(0, 0));
        assertFalse(bench.getTools().press(at(LevelTool.MARKS, 9.5, 0.5)));
    }

    /**
     * A rectangle selected is cut into a new blocks file, then offered and put elsewhere; a cut without selection, a
     * cancel and a text without name change nothing.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testBlocks() throws IOException
    {
        final GestureBench bench = open();
        final BlockTools blocks = bench.getTools().getBlocks();
        assertFalse(bench.getBlocks().cutEnabled);
        assertTrue(blocks.show(GestureBench.GROUND));
        assertFalse(blocks.cut());
        assertEquals(BlockTools.ERROR_SELECTION, bench.getBlocks().refusal);

        final LevelPress press = GestureBench.on(GestureBench.GROUND, LevelTool.SELECT, 0.5, 2.5, 1, false);
        final LevelPress release = GestureBench.on(GestureBench.GROUND, LevelTool.SELECT, 1.5, 2.5, 1, false);
        assertFalse(bench.gesture(press, release), "a selection applies no group");
        assertEquals(new TileArea(0, 2, 2, 1), blocks.getSelection());
        assertTrue(bench.getBlocks().cutEnabled);
        bench.answer(BlockTools.NEW_FILE);
        bench.answer("");
        assertFalse(blocks.cut());
        bench.answer(BlockTools.NEW_FILE);
        bench.answer("tilemap/new-blocks.json");
        bench.answer(" ; ; ; ; ");
        assertFalse(blocks.cut());
        assertTrue(bench.getBlocks().refusal.endsWith(BlockCut.ERROR_TEXT), bench.getBlocks().refusal);
        bench.answer(BlockTools.NEW_FILE);
        bench.answer("tilemap/new-blocks.json");
        bench.answer("top; ground; ground; ; ");
        assertTrue(blocks.cut());
        assertEquals("", bench.getBlocks().refusal);
        assertEquals(List.of("tilemap/new-blocks.json"), bench.getBlocks().keys);
        assertEquals("top", bench.getBlocks().getSelected().getName());

        bench.answer("tilemap/new-blocks.json");
        bench.answer("again; ; ; ; ");
        assertTrue(blocks.cut());
        assertEquals(2, bench.getBlocks().shown.size());
        final int first = bench.getGround().getTile(0, 2);
        assertTrue(bench.getTools().press(at(LevelTool.BLOCK, 3.5, 1.5)), bench::getRefused);
        assertEquals(first, bench.getGround().getTile(3, 1));
        assertFalse(bench.getTools().press(at(LevelTool.BLOCK, -1.5, 1.5)));
        blocks.cancel();
        assertNull(blocks.getSelection());
    }

    /**
     * The select tool picks an object, a drag moves it snapped to half a tile, free to the pointer; the selection is
     * removed.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testObjects() throws IOException
    {
        final GestureBench bench = open();
        final ObjectTools objects = bench.getTools().getObjects();
        assertFalse(bench.getTools().remove(), "nothing selected");
        assertTrue(bench.getTools().press(at(LevelTool.SELECT, 3.5, 2.0)));
        assertEquals(new LevelItem(GestureBench.THINGS, false, 1), objects.getSelection());
        bench.getTools().point(at(LevelTool.SELECT, 4.6, 2.1));
        assertEquals(4.5, objects.getMovedObject()[0]);
        assertTrue(bench.getTools().release(at(LevelTool.SELECT, 4.6, 2.1)));
        assertEquals(4.5, bench.getThings().objects().get(1).x());

        final LevelPress from = GestureBench.at(LevelTool.SELECT, 4.5, 2.0, 1, true);
        assertTrue(bench.gesture(from, GestureBench.at(LevelTool.SELECT, 4.75, 2.0, 1, true)));
        assertEquals(4.75, bench.getThings().objects().get(1).x());
        final int count = bench.getThings().objects().size();
        assertTrue(bench.getTools().remove());
        assertEquals(count - 1, bench.getThings().objects().size());
        assertNull(objects.getSelection());
        assertTrue(bench.getSelections() > 1);

        assertFalse(bench.getTools().press(at(LevelTool.PLACE, 1.5, 1.5)), "no definition selected");
        bench.setDefinition(new LevelObject(new ResourceKey("editor/objects/crate.json"), null, null, 0.0, 0.0, null));
        assertTrue(bench.getTools().press(at(LevelTool.PLACE, 1.6, 1.4)), bench::getRefused);
        assertEquals(1.5, bench.getThings().objects().get(count - 1).x());
        assertEquals(new LevelItem(GestureBench.THINGS, false, count - 1), objects.getSelection());
    }

    /**
     * The shape tools add a point, the rectangle of a drag and a polygon closed by a double click, each named by a
     * question; a cancel adds nothing; the select tool moves a shape or one of its points.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testShapes() throws IOException
    {
        final GestureBench bench = open();
        final int count = bench.getThings().shapes().size();
        bench.answer("");
        assertFalse(bench.getTools().press(at(LevelTool.POINT, 2.5, 1.5)));
        assertEquals(count, bench.getThings().shapes().size());
        bench.answer("mark");
        assertTrue(bench.getTools().press(at(LevelTool.POINT, 2.5, 1.5)), bench::getRefused);
        assertEquals(ObjectTools.SHAPE_NAME + ": point " + (count + 1), bench.getQuestions().get(1));

        bench.getTools().press(at(LevelTool.RECTANGLE, 1.0, 1.0));
        bench.getTools().point(at(LevelTool.RECTANGLE, 3.0, 2.0));
        assertEquals(LevelShape.Kind.RECTANGLE, bench.getTools().getObjects().getPendingShape().kind());
        bench.answer("zone");
        assertTrue(bench.getTools().release(at(LevelTool.RECTANGLE, 3.0, 2.0)), bench::getRefused);
        assertEquals(List.of(1.0, 1.0, 2.0, 1.0), bench.getThings().shapes().get(count + 1).coordinates());

        bench.getTools().press(at(LevelTool.POLYGON, 0.0, 2.0));
        bench.getTools().press(at(LevelTool.POLYGON, 1.0, 2.0));
        assertEquals(LevelShape.Kind.POLYLINE, bench.getTools().getObjects().getPendingShape().kind());
        bench.getTools().press(at(LevelTool.POLYGON, 1.0, 3.0));
        bench.answer("roof");
        assertTrue(bench.getTools().press(GestureBench.at(LevelTool.POLYGON, 1.0, 3.0, 2, false)), bench::getRefused);
        assertEquals("roof", bench.getThings().shapes().get(count + 2).name());

        bench.getTools().getObjects().select(new LevelItem(GestureBench.THINGS, true, count + 1));
        assertTrue(bench.gesture(at(LevelTool.SELECT, 3.0, 2.0), at(LevelTool.SELECT, 4.0, 3.0)), bench::getRefused);
        assertEquals(List.of(1.0, 1.0, 3.0, 2.0), bench.getThings().shapes().get(count + 1).coordinates());
        assertTrue(bench.getTools().remove());
        assertEquals(count + 2, bench.getThings().shapes().size());
    }

    /**
     * The tools need the level opened; a group the document refuses is told, and a gesture without group is told
     * apart.
     *
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRefusals() throws IOException
    {
        final GestureBench bench = open();
        final LevelEdit none = edits -> null;
        final LevelEdit invalid = edits ->
        {
            throw new IllegalArgumentException("Refused");
        };
        assertEquals("", none.apply(bench.getWorkspace(), bench.getFile()));
        assertEquals("Refused", invalid.apply(bench.getWorkspace(), bench.getFile()));
        assertNull(LevelEdit.addObjects(2, "more").apply(bench.getWorkspace(), bench.getFile()));
        assertNull(LevelEdit.addTiles(0, "back", GestureBench.TILESET, bench.getLevel())
                            .apply(bench.getWorkspace(), bench.getFile()));
        assertThrows(IllegalArgumentException.class, () -> new LevelChoices(bench, null, null, null, null));
    }
}
