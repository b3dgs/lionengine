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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.view.level.LevelItem;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * Test the drawings of the game over the view of a level without display (ADR-0445, issue #1389): each drawing of the
 * registry called at each paint with the level shown and the selected object, drawing in meters through the view; the
 * toggle {@code Game} of the tab hiding them; a drawing that throws skipped, its message kept; the pen refused outside
 * a drawing.
 */
final class LevelDrawingsTest
{
    /** The index of the object layer of the meadow. */
    private static final int THINGS = LevelObjectsTest.THINGS;
    /** The color of the drawing: opaque red. */
    private static final int RED = 0xFFFF0000;

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The registry. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, new EditorState(), dialogs);
    /** The selected objects given to the drawing, one per call. */
    private final List<LevelObject> selections = new ArrayList<>();
    /** The levels given to the drawing, one per call. */
    private final List<Level> levels = new ArrayList<>();
    /** The levels shown given to the drawing, one per call. */
    private final List<LevelShown> shownList = new ArrayList<>();
    /** The pen of the last call. */
    private LevelPen last;
    /** {@code true} to make the second drawing throw. */
    private boolean failing;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, the drawings of the game registered first.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
        registry.getLevels().addDrawing((shown, pen) ->
        {
            shownList.add(shown);
            levels.add(shown.level());
            selections.add(shown.selected());
            last = pen;
            pen.setColor(RED);
            pen.fillRectangle(0.0, 0.0, 1.0, 1.0);
            pen.rectangle(1.0, 0.0, 2.0, 1.0);
            pen.line(0.0, 0.0, 3.0, 1.0);
            pen.circle(4.0, 1.0, 0.5);
            pen.text("path", 0.0, 2.0);
            pen.fillRectangle(0.0, 0.0, -1.0, 1.0);
            pen.setColor(0);
            pen.fillRectangle(0.0, 0.0, 9.0, 9.0);
        });
        registry.getLevels().addDrawing((shown, pen) ->
        {
            if (failing)
            {
                throw new IllegalStateException("broken type");
            }
        });
        final File level = LevelFiles.copyMeadow(temp);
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
     * Test the drawings: called at each paint with the level shown and no selection, then the selected object, the
     * same instance as in the level; the bottom-left cell filled in red through the view; hidden by the toggle.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testDrawings(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        assertTrue(tab.getControls().isGame(), "on at first");
        final BufferedImage image = LevelFiles.paint(tab);
        assertEquals(1, levels.size());
        assertSame(tab.getPreview().getLevel(), levels.get(0));
        assertNull(selections.get(0));
        assertEquals(LevelFiles.MEADOW, shownList.get(0).key().path());
        assertTrue(shownList.get(0).resources().exists(shownList.get(0).key()), "the level read through its resources");
        final Rectangle cell = tab.getCanvas().getOverlay().getCellBounds(tab.getView(), 0, 0);
        assertEquals(RED, image.getRGB(cell.x + cell.width / 2, cell.y + cell.height / 2));
        assertNull(tab.getCanvas().getOverlay().getGame().getFailure());

        tab.getSides().getTools().getObjects().select(new LevelItem(THINGS, false, 0));
        LevelFiles.paint(tab);
        final Level level = tab.getPreview().getLevel();
        final LevelObject object = ((ObjectLayer) level.layers().get(THINGS)).objects().get(0);
        assertSame(object, selections.get(1));

        tab.getControls().setGame(false);
        assertFalse(tab.getControls().isGame());
        final BufferedImage hidden = LevelFiles.paint(tab);
        assertEquals(2, levels.size(), "not called while hidden");
        assertNotEquals(RED, hidden.getRGB(cell.x + cell.width / 2, cell.y + cell.height / 2));
    }

    /**
     * Test the resources a drawing is given (ADR-0449): the level file as edited, a group not saved included; the same
     * resources while the level shown is the same, new ones once it changes.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testResources(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        LevelFiles.paint(tab);
        LevelFiles.paint(tab);
        assertSame(shownList.get(0).resources(), shownList.get(1).resources(), "kept while the level is the same");

        assertTrue(tab.post(edits -> edits.setCells(0, List.of(new LevelEdits.Cell(5, 0, 0, 0)))));
        tab.getView().iterate();
        LevelFiles.paint(tab);
        final LevelShown after = shownList.get(shownList.size() - 1);
        assertNotSame(shownList.get(0).resources(), after.resources(), "given again once the level changed");
        final byte[] bytes = after.resources().readBytes(after.key(), JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
        final TileLayer ground = (TileLayer) new LevelEdits(new JsonReader().read(bytes, "level").asObject()).getLevel()
                                                                                                         .layers()
                                                                                                         .get(0);
        assertEquals(0, ground.getTile(5, 0), "the level as edited, not saved");
    }

    /**
     * Test a drawing that throws: skipped for the paint, its message kept and the other drawings drawn; the pen refused
     * once the drawing returned.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFailure(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        failing = true;
        final BufferedImage image = LevelFiles.paint(tab);
        final GameDrawings game = tab.getCanvas().getOverlay().getGame();
        assertEquals("broken type", game.getFailure());
        final Rectangle cell = tab.getCanvas().getOverlay().getCellBounds(tab.getView(), 0, 0);
        assertEquals(RED, image.getRGB(cell.x + cell.width / 2, cell.y + cell.height / 2));
        failing = false;
        LevelFiles.paint(tab);
        assertNull(game.getFailure());

        final LevelPen pen = last;
        assertThrows(IllegalStateException.class, () -> pen.setColor(RED));
        assertThrows(IllegalStateException.class, () -> pen.line(0.0, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> pen.text(null, 0.0, 0.0));
    }
}
