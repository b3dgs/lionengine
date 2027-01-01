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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.view.level.LevelItem;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * Test the objects and the shapes of the level tab without display (level-format.md, "Level tab",
 * ADR-0391): select and move an object, a shape and a point of a shape, each move one group; place the definition of
 * the palette and remove it; draw a point, a rectangle, a polygon and a polyline, the polygon read back by the engine;
 * the overlay of the shapes, the markers and the selection.
 */
final class LevelObjectsTest
{
    /** The index of the object layer of the meadow. */
    static final int THINGS = 1;
    /** The index of the coin of points 10 in the object layer of the meadow. */
    static final int COIN = 1;
    /** The index of the crate in the object layer of the meadow. */
    static final int CRATE = 0;
    /** The index of the rectangle of the exit in the object layer of the meadow. */
    private static final int EXIT = 1;
    /** The index of the polygon of the pond in the object layer of the meadow. */
    private static final int POND = 2;
    /** The shapes of the meadow. */
    private static final int SHAPES = 4;
    /** The objects of the meadow. */
    private static final int OBJECTS = 3;
    /** Precision of the positions, in meters. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Returns the point of the view over a position of the level.
     *
     * @param tab The tab.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The point, in AWT units of the view.
     */
    static Point at(LevelTab tab, double x, double y)
    {
        return new Point(tab.getView().toComponentX(tab.getPreview().toFrameX(x)),
                         tab.getView().toComponentY(tab.getPreview().toFrameY(y)));
    }

    /**
     * Clicks the left button at a position of the level, its press and its release.
     *
     * @param tab The tab.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param clicks The number of clicks.
     * @return {@code true} if the press did something.
     */
    static boolean click(LevelTab tab, double x, double y, int clicks)
    {
        final Point point = at(tab, x, y);
        final boolean pressed = tab.getCanvas().press(point.x, point.y, clicks, false);
        tab.getCanvas().release(point.x, point.y, false);
        return pressed;
    }

    /**
     * Drags the left button from a position of the level to another.
     *
     * @param tab The tab.
     * @param from The position of the press, in meters.
     * @param to The position of the release, in meters.
     * @param free {@code true} for positions that do not snap.
     * @return {@code true} if a group was applied.
     */
    static boolean drag(LevelTab tab, double[] from, double[] to, boolean free)
    {
        final Point first = at(tab, from[0], from[1]);
        final Point last = at(tab, to[0], to[1]);
        tab.getCanvas().press(first.x, first.y, 1, free);
        tab.getCanvas().drag(last.x, last.y, free);
        return tab.getCanvas().release(last.x, last.y, free);
    }

    /**
     * Returns an object of the object layer of a level document.
     *
     * @param root The root of the document.
     * @param index The index of the object.
     * @return The object.
     */
    static JsonObject object(JsonObject root, int index)
    {
        return layer(root).get("objects").asArray().get(index).asObject();
    }

    /**
     * Returns the object layer of a level document.
     *
     * @param root The root of the document.
     * @return The layer.
     */
    private static JsonObject layer(JsonObject root)
    {
        return root.get("layers").asArray().get(THINGS).asObject();
    }

    /**
     * Returns the coordinates of a shape of the object layer of a level, as the engine reads it.
     *
     * @param root The root of the document.
     * @param index The index of the shape.
     * @return The shape.
     */
    private static LevelShape shape(JsonObject root, int index)
    {
        final Level level = new LevelEdits(root).getLevel();
        return ((ObjectLayer) level.layers().get(THINGS)).shapes().get(index);
    }

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(LevelFiles.registry(), new EditorState(), dialogs);
    /** The level file. */
    private File level;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, its view sized to twice the logical frame and
     * drawn once, its object layer selected.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
        level = LevelFiles.copyMeadow(temp);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, dialogs.getCalls()::toString);
        tab.getView().setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        tab.getView().iterate();
        return tab;
    }

    /**
     * Returns the root of the document of the meadow.
     *
     * @return The root.
     */
    private JsonObject root()
    {
        return shell.getWorkspace().getDocument(level).getRoot();
    }

    /**
     * Test the select tool on an object: a click selects it, its layer and its inspector shown; a drag moves it to a
     * position snapped to half a tile, one group undone as one; a free drag does not snap; a click on an empty place
     * selects nothing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testMoveObject(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(0);
        tab.getControls().setTool(LevelTool.SELECT);

        assertTrue(click(tab, 3.6, 2.1, 1));
        assertEquals(new LevelItem(THINGS, false, COIN), tab.getSides().getTools().getObjects().getSelection());
        assertEquals(THINGS, tab.getLayers().getLayer());
        assertTrue(tab.getSides().isObjectShown());
        assertTrue(tab.getSides().isDefinitionsShown());

        assertTrue(drag(tab, new double[] {3.5, 2.0}, new double[] {5.3, 1.1}, false));
        assertEquals(5.5, object(root(), COIN).get("x").asDouble(), EPSILON);
        assertEquals(1.0, object(root(), COIN).get("y").asDouble(), EPSILON);
        assertEquals(new LevelItem(THINGS, false, COIN), tab.getSides().getTools().getObjects().getSelection());
        shell.undo();
        assertEquals(3.5, object(root(), COIN).get("x").asDouble(), EPSILON);
        assertFalse(shell.canUndo());

        assertTrue(drag(tab, new double[] {3.5, 2.0}, new double[] {4.25, 2.0}, true));
        assertEquals(4.25, object(root(), COIN).get("x").asDouble(), 1.0 / LevelFiles.MEADOW_PIXELS_PER_METER);
        assertFalse(drag(tab, new double[] {4.25, 2.0}, new double[] {4.25, 2.0}, true));

        assertFalse(click(tab, 1.5, 2.5, 1));
        assertNull(tab.getSides().getTools().getObjects().getSelection());
        assertFalse(tab.getSides().isObjectShown());
    }

    /**
     * Test the select tool on shapes: a drag moves a rectangle by a translation snapped to half a tile, a drag of a
     * point of the selected polygon moves that point; each one group.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testMoveShape(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getControls().setTool(LevelTool.SELECT);

        assertTrue(drag(tab, new double[] {7.2, 1.2}, new double[] {6.1, 1.2}, false));
        assertEquals(new LevelItem(THINGS, true, EXIT), tab.getSides().getTools().getObjects().getSelection());
        assertFalse(tab.getSides().isObjectShown());
        assertEquals(List.of(6.0, 1.0, 1.0, 2.0), shape(root(), EXIT).coordinates());

        assertTrue(click(tab, 5.0, 0.0, 1));
        assertEquals(new LevelItem(THINGS, true, POND), tab.getSides().getTools().getObjects().getSelection());
        assertTrue(drag(tab, new double[] {5.0, 0.0}, new double[] {4.4, 0.6}, false));
        assertEquals(List.of(4.5, 0.5, 7.0, 0.0, 6.0, 0.5), shape(root(), POND).coordinates());
        shell.undo();
        assertEquals(List.of(5.0, 0.0, 7.0, 0.0, 6.0, 0.5), shape(root(), POND).coordinates());
    }

    /**
     * Test the place tool and the removal: the definitions of the object layer offered, the selected one placed at the
     * pointer snapped then selected, one group; the selection removed by the key {@code Delete}, one group.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPlaceAndRemove(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final DefinitionPalette definitions = tab.getSides().getChoices().getDefinitions();
        assertEquals(List.of("editor/objects/crate.json", "examples:coin"), LevelFiles.rows(definitions.getList()));
        assertEquals("editor/objects/crate.json", definitions.getDefinition().file().path());
        assertTrue(definitions.select("examples:coin"));
        assertFalse(definitions.select("examples:none"));
        tab.getControls().setTool(LevelTool.PLACE);

        assertTrue(click(tab, 1.1, 2.1, 1));
        assertEquals(OBJECTS + 1, layer(root()).get("objects").asArray().size());
        assertEquals("examples:coin", object(root(), OBJECTS).get("id").asString());
        assertEquals(1.0, object(root(), OBJECTS).get("x").asDouble(), EPSILON);
        assertEquals(new LevelItem(THINGS, false, OBJECTS), tab.getSides().getTools().getObjects().getSelection());
        assertTrue(tab.getSides().isObjectShown());

        tab.getView().getActionMap().get(LevelKeys.REMOVE).actionPerformed(null);
        assertEquals(OBJECTS, layer(root()).get("objects").asArray().size());
        assertNull(tab.getSides().getTools().getObjects().getSelection());
        assertFalse(tab.getCanvas().remove());
        shell.undo();
        assertEquals(OBJECTS + 1, layer(root()).get("objects").asArray().size());

        tab.getLayers().select(0);
        assertFalse(tab.getSides().isDefinitionsShown());
        assertEquals(LevelTool.PAINT, tab.getControls().getTool());
    }

    /**
     * Test the shape tools: a point, the rectangle of a drag and a polyline, each named by a question, then selected;
     * a polygon of three clicks ended by a double click read back by the engine; a polygon of two points and a cancel
     * add nothing; {@code Escape} drops the shape in progress.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testShapes(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        questions.setText("lake");
        tab.getControls().setTool(LevelTool.POLYGON);
        assertTrue(click(tab, 1.0, 0.1, 1));
        assertTrue(click(tab, 2.1, 0.0, 1));
        assertTrue(click(tab, 2.0, 1.1, 1));
        assertNotNull(tab.getSides().getTools().getObjects().getPendingShape());
        assertTrue(click(tab, 2.0, 1.1, 2));
        final LevelShape lake = ((ObjectLayer) tab.getPreview().getLevel().layers().get(THINGS)).shapes().get(SHAPES);
        assertEquals(new LevelShape("lake", LevelShape.Kind.POLYGON, List.of(1.0, 0.0, 2.0, 0.0, 2.0, 1.0)), lake);
        assertEquals(lake, shape(root(), SHAPES));
        assertEquals(new LevelItem(THINGS, true, SHAPES), tab.getSides().getTools().getObjects().getSelection());

        assertTrue(click(tab, 1.0, 0.0, 1));
        assertFalse(click(tab, 2.0, 0.0, 2));
        assertTrue(click(tab, 1.0, 0.0, 1));
        tab.getView().getActionMap().get(LevelKeys.CANCEL).actionPerformed(null);
        assertNull(tab.getSides().getTools().getObjects().getPendingShape());

        tab.getControls().setTool(LevelTool.RECTANGLE);
        questions.setText("zone");
        assertTrue(drag(tab, new double[] {2.0, 2.0}, new double[] {0.9, 1.1}, false));
        assertEquals(List.of(1.0, 1.0, 1.0, 1.0), shape(root(), SHAPES + 1).coordinates());
        assertFalse(drag(tab, new double[] {2.0, 2.0}, new double[] {2.0, 1.0}, false));

        tab.getControls().setTool(LevelTool.POLYLINE);
        questions.setText("path");
        assertTrue(click(tab, 0.0, 2.0, 1));
        assertTrue(click(tab, 1.0, 2.0, 1));
        assertTrue(click(tab, 1.0, 2.0, 2));
        assertEquals(LevelShape.Kind.POLYLINE, shape(root(), SHAPES + 2).kind());

        tab.getControls().setTool(LevelTool.POINT);
        questions.setText(null);
        assertFalse(click(tab, 0.5, 0.5, 1));
        questions.setText("spawn");
        assertTrue(click(tab, 0.5, 0.5, 1));
        assertEquals(List.of(0.5, 0.5), shape(root(), SHAPES + 2 + 1).coordinates());
        assertTrue(questions.getQuestions()
                            .containsAll(List.of("text polygon 5", "text rectangle 6", "text polyline 7", "text point 8")),
                   questions.getQuestions()::toString);
    }

    /**
     * Test the overlay: the shapes, the markers of the objects of registry ids and the selection drawn over the view.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testOverlay(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getSides().getTools().getObjects().select(new LevelItem(THINGS, false, CRATE));
        final BufferedImage image = LevelFiles.paint(tab);

        assertTrue(isNear(image, ObjectOverlay.SHAPE, at(tab, 0.5, 1.0)));
        assertTrue(isNear(image, ObjectOverlay.MARKER, at(tab, 3.5, 2.0)));
        assertTrue(isNear(image, ObjectOverlay.SELECTED, at(tab, 6.0, 1.0)));
        assertFalse(isNear(image, ObjectOverlay.SELECTED, at(tab, 3.5, 2.0)));
    }

    /**
     * Tells whether an image has a color near a point.
     *
     * @param image The image.
     * @param color The color.
     * @param point The point.
     * @return {@code true} if a pixel at most {@value ObjectOverlay#RADIUS} pixels away on each axis has the color.
     */
    private static boolean isNear(BufferedImage image, Color color, Point point)
    {
        boolean found = false;
        for (int y = point.y - ObjectOverlay.RADIUS; y <= point.y + ObjectOverlay.RADIUS && !found; y++)
        {
            for (int x = point.x - ObjectOverlay.RADIUS; x <= point.x + ObjectOverlay.RADIUS && !found; x++)
            {
                found = image.getRGB(x, y) == color.getRGB();
            }
        }
        return found;
    }
}
