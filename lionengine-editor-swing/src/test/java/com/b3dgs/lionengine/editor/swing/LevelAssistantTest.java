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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Test the assistant of the brush in the level tab without display (ADR-0447, issue #1387): the tiles seen next to the
 * cell last under the pointer listed best first, one put as one group undone as one; a tile in an orientation never
 * seen making pairs drawn in red, accepted, then seen; the toggle hiding them; another layer listing nothing.
 */
final class LevelAssistantTest
{
    /** The index of the tile layer of the meadow. */
    private static final int GROUND = 0;
    /** The index of the object layer of the meadow. */
    private static final int THINGS = LevelObjectsTest.THINGS;
    /** A column of the meadow whose bottom cell is empty. */
    private static final int EMPTY_COLUMN = 5;

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The registry. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, new EditorState(), dialogs);
    /** The level file. */
    private File file;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, the brush selected on its ground.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
        file = LevelFiles.copyMeadow(temp);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(file);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(file));
        assertNotNull(tab, dialogs.getCalls()::toString);
        tab.getView().setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        tab.getView().iterate();
        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.BRUSH);
        return tab;
    }

    /**
     * Returns the ground of the document of the meadow.
     *
     * @return The ground, as the engine reads it.
     */
    private TileLayer ground()
    {
        final JsonObject root = shell.getWorkspace().getDocument(file).getRoot();
        return (TileLayer) new LevelEdits(root).getLevel().layers().get(GROUND);
    }

    /**
     * Moves the pointer over a cell.
     *
     * @param tab The tab.
     * @param tx The column.
     * @param ty The row.
     */
    private static void hover(LevelTab tab, int tx, int ty)
    {
        final double size = tab.getPreview().getLevel().tileSize();
        final Point point = LevelObjectsTest.at(tab, (tx + 0.5) * size, (ty + 0.5) * size);
        tab.getCanvas().hover(point.x, point.y);
    }

    /**
     * Test the tiles offered at the bottom-left cell made empty after the brush learnt the meadow, as the brush suggests
     * them, its tile of the meadow among them; the best one put as one group, undone as one.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testOffer(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final BrushAssistant assistant = tab.getSides().getAssistant();
        assertEquals(BrushAssistant.NO_CELL, assistant.getCellText());
        final int tile = ground().getTile(0, 0);
        assertTrue(tab.post(edits -> edits.setCells(GROUND, List.of(new LevelEdits.Cell(0, 0, -1, 0)))));
        hover(tab, 0, 0);
        assertTrue(assistant.getCellText().startsWith(BrushAssistant.TILES_FOR), assistant::getCellText);

        final Level level = tab.getPreview().getLevel();
        final LevelBrush brush = tab.getSides().getTools().getBrush().getLearnt();
        final List<LevelBrush.TileChoice> expected = brush.suggest(level, GROUND, 0, 0);
        assertEquals(expected, assistant.getChoices());
        assertEquals(expected.size(), assistant.getLabels().size());
        assertTrue(expected.stream().anyMatch(choice -> choice.tile() == tile), expected::toString);
        assertEquals(BrushAssistant.label(expected.get(0)), assistant.getLabels().get(0));

        assistant.setSelected(0);
        assertTrue(assistant.put());
        assertEquals(expected.get(0).tile(), ground().getTile(0, 0));
        assertEquals(expected.get(0).orientation(), ground().getOrientation(0, 0));
        shell.undo();
        assertEquals(-1, ground().getTile(0, 0));
        assistant.setSelected(-1);
        assertFalse(assistant.put(), "nothing selected");

        tab.getLayers().select(THINGS);
        assistant.follow(THINGS, new TileCell(0, 0));
        assertEquals(BrushAssistant.NO_CELL, assistant.getCellText());
        assertTrue(assistant.getChoices().isEmpty());
        assertFalse(assistant.accept());
    }

    /**
     * Test the unseen pairs: a tile turned in an orientation never seen makes pairs drawn in red; accepted, they are
     * seen; the toggle hides them.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testUnseen(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final BrushAssistant assistant = tab.getSides().getAssistant();
        final int tile = ground().getTile(0, 0);
        assertTrue(tab.post(edits -> edits.setCells(GROUND,
                                                     List.of(new LevelEdits.Cell(EMPTY_COLUMN,
                                                                                 0,
                                                                                 tile,
                                                                                 TileOrientation.ROTATE_180)))));
        final Level level = tab.getPreview().getLevel();
        final List<LevelBrush.UnseenPair> unseen = assistant.getUnseen(level, GROUND);
        assertTrue(unseen.contains(new LevelBrush.UnseenPair(EMPTY_COLUMN - 1, 0, TileAdjacency.HORIZONTAL)),
                   unseen::toString);
        assertNotNull(LevelFiles.paint(tab));

        hover(tab, EMPTY_COLUMN, 0);
        assertTrue(assistant.getCellText().endsWith(BrushAssistant.UNSEEN), assistant::getCellText);
        assertTrue(assistant.accept());
        assertFalse(assistant.getCellText().endsWith(BrushAssistant.UNSEEN), assistant::getCellText);
        final List<LevelBrush.UnseenPair> after = assistant.getUnseen(level, GROUND);
        assertFalse(after.contains(new LevelBrush.UnseenPair(EMPTY_COLUMN - 1, 0, TileAdjacency.HORIZONTAL)));
        assertFalse(after.contains(new LevelBrush.UnseenPair(EMPTY_COLUMN, 0, TileAdjacency.HORIZONTAL)));

        assistant.setUnseen(false);
        assertTrue(assistant.getUnseen(level, GROUND).isEmpty());
        assertTrue(assistant.getUnseen(level, THINGS).isEmpty());
    }

    /**
     * Test the assistant while the tileset as edited refuses the level: the refusal shown, no tile offered, then the
     * tiles offered again once the edit is undone (OQ-330, ADR-0491).
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTilesetEdited(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final BrushAssistant assistant = tab.getSides().getAssistant();
        final File tileset = Projects.getFile(temp, LevelFiles.MEADOW_TILESET);
        shell.getWorkspace().open(tileset);
        hover(tab, 0, 0);
        final List<LevelBrush.TileChoice> offered = assistant.getChoices();
        assertFalse(offered.isEmpty());

        shell.getWorkspace()
             .apply(tileset,
                    new OperationGroup(List.of(Operation.remove("/tiles"), Operation.replace("/columns", 1L))));
        hover(tab, 0, 0);
        assertTrue(tab.getRefusal().isVisible());
        assertTrue(assistant.getChoices().isEmpty());

        shell.getWorkspace().undo(tileset);
        hover(tab, 0, 0);
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(offered, assistant.getChoices());
    }
}
