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
import java.awt.event.InputEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PlayStart;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * Test play from the cursor without display (ADR-0446, issue #1388): the hook of the game called by the item of the
 * menu {@code Game} with the key of the level, its resources as edited (a cell painted and not saved read back by the
 * game) and the middle of the bottom of the cell last under the pointer, kept when the pointer leaves the view; the
 * refusals shown below the view: no cell, no hook, the game refusing.
 */
final class LevelPlayFromTest
{
    /** The index of the tile layer of the meadow. */
    private static final int GROUND = 0;
    /** A column of the meadow whose bottom cell is empty. */
    private static final int EMPTY_COLUMN = 5;
    /** The tile painted. */
    private static final int TILE = 0;

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The registry. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, new EditorState(), dialogs);
    /** The starts given to the game. */
    private final List<PlayStart> starts = new ArrayList<>();
    /** The tile of the bottom cell of {@link #EMPTY_COLUMN} the game read from the level of each start. */
    private final List<Integer> read = new ArrayList<>();

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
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
     * Records a start, the level read from its resources as the game reads it.
     *
     * @param start The start.
     */
    private void play(PlayStart start)
    {
        starts.add(start);
        final byte[] bytes = start.resources().readBytes(start.level(), JsonReader.DEFAULT_MAX_DOCUMENT_SIZE);
        final JsonObject root = new JsonReader().read(bytes, start.level().toString()).asObject();
        final TileLayer ground = (TileLayer) new LevelEdits(root).getLevel().layers().get(GROUND);
        read.add(Integer.valueOf(ground.getTile(EMPTY_COLUMN, 0)));
    }

    /**
     * Test play from the cursor through the menu: refused before the pointer is over the level; then the hook called
     * with the level key, the edited level and the middle of the bottom of the cell, the cell kept once the pointer
     * left the view.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPlayFrom(@TempDir Path temp) throws IOException
    {
        registry.getLevels().setPlayFrom(this::play);
        final LevelTab tab = open(temp);
        final EditorMenus menus = new EditorMenus(shell, InputEvent.CTRL_DOWN_MASK, false, starts::clear, t ->
        {
            // No theme
        });
        menus.getItem(EditorMenus.PLAY_FROM).doClick(0);
        assertTrue(starts.isEmpty());
        assertEquals(PlayCursor.NOT_PLAYED + PlayCursor.NO_CURSOR, tab.getRefusal().getText());
        assertTrue(tab.getRefusal().isVisible());

        assertTrue(tab.post(edits -> edits.setCells(GROUND, List.of(new LevelEdits.Cell(EMPTY_COLUMN, 0, TILE, 0)))));
        final double size = tab.getPreview().getLevel().tileSize();
        final Point point = LevelObjectsTest.at(tab, 3.5 * size, 1.5 * size);
        tab.getCanvas().hover(point.x, point.y);
        assertEquals(new TileCell(3, 1), tab.getCanvas().getCursor());
        final Point outside = LevelObjectsTest.at(tab, -3.0 * size, 1.5 * size);
        tab.getCanvas().hover(outside.x, outside.y);
        assertEquals(new TileCell(3, 1), tab.getCanvas().getCursor(), "kept outside the level");

        menus.getItem(EditorMenus.PLAY_FROM).doClick(0);
        assertEquals(1, starts.size());
        final PlayStart start = starts.get(0);
        assertEquals(LevelFiles.MEADOW, start.level().toString());
        assertEquals(3.5 * size, start.x(), 1E-9);
        assertEquals(1.0 * size, start.y(), 1E-9);
        assertEquals(List.of(Integer.valueOf(TILE)), read, "the level as edited, not saved");
        assertFalse(tab.getRefusal().isVisible());
    }

    /**
     * Test the refusals: no hook given by the game; a hook that refuses the level, its message shown; no level tab
     * shown.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final Point point = LevelObjectsTest.at(tab, 0.5, 0.5);
        tab.getCanvas().hover(point.x, point.y);
        assertFalse(tab.playFromCursor());
        assertEquals(PlayCursor.NOT_PLAYED + PlayCursor.NO_HOOK, tab.getRefusal().getText());

        registry.getLevels().setPlayFrom(start ->
        {
            throw new IllegalStateException("no music");
        });
        assertFalse(PlayCursor.playShown(shell.getTabs()));
        assertEquals(PlayCursor.NOT_PLAYED + "no music", tab.getRefusal().getText());

        registry.getLevels().setPlayFrom(starts::add);
        assertTrue(PlayCursor.playShown(shell.getTabs()));
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(1, starts.size());
        assertFalse(PlayCursor.playShown(new EditorShell(registry, new EditorState(), dialogs).getTabs()), "no level tab shown");
    }
}
