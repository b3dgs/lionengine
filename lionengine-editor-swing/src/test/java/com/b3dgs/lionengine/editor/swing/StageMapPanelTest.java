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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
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

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.StageMap;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.PlaceItem;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the tab of the stage map without display (REQ-EDIT-015, ADR-0438): shown from the menu View once a project is
 * opened, a box per level and an arrow per exit, the problems listed; a double click on a box opens its level, on an
 * arrow the level of the exit with the exit selected; the map built again when a document changes.
 */
final class StageMapPanelTest
{
    /** The index of the object layer of the meadow. */
    private static final int THINGS = LevelObjectsTest.THINGS;
    /** The level of the meadow, the start level. */
    private static final String MEADOW = LevelFiles.MEADOW;
    /** The level the exit of the meadow leads to. */
    private static final String CAVE = "level/cave.json";
    /** The entry of the cave, before its objects. */
    private static final String CAVE_ENTRY = """
                                             "entries": [{"name": "door", "point": [1.0, 1.0]}], "objects": [""";
    /** The exit of the meadow to the cave, before its objects. */
    private static final String EXIT = """
                                       "exits": [{"name": "east", "area": [7.0, 0.0, 1.0, 3.0],
                                                  "level": "level/cave.json", "entry": "door", "transition": "CUT"}],
                                       "objects": [""";
    /** A level the reader refuses. */
    private static final String BROKEN = "level/broken.json";
    /** The objects member of the level. */
    private static final String OBJECTS = "\"objects\": [";

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The registry, the meadow its start level. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell;
    /** The menus, following the shell. */
    private final EditorMenus menus;

    /**
     * Creates the test.
     */
    StageMapPanelTest()
    {
        registry.getLevels().setStartLevels(List.of(new ResourceKey(MEADOW)));
        shell = new EditorShell(registry, new EditorState(), dialogs);
        menus = new EditorMenus(shell, InputEvent.CTRL_DOWN_MASK, false, () -> dialogs.getCalls().add("quit"), name ->
        {
            // No theme
        });
        shell.setChanged(menus::update);
    }

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Writes the meadow with an exit to the cave, and the cave, then opens the project.
     *
     * @param temp The folder of the project.
     * @return The meadow level file.
     * @throws IOException If a file cannot be written.
     */
    private File open(Path temp) throws IOException
    {
        final File meadow = LevelFiles.copyMeadow(temp);
        final String text = Files.readString(meadow.toPath(), StandardCharsets.UTF_8);
        Files.writeString(meadow.toPath(), text.replace(OBJECTS, EXIT), StandardCharsets.UTF_8);
        Files.writeString(temp.resolve(CAVE), text.replace(OBJECTS, CAVE_ENTRY), StandardCharsets.UTF_8);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        assertTrue(shell.openProject(List.of(temp.toFile())));
        return meadow;
    }

    /**
     * Returns the center of a box.
     *
     * @param box The box.
     * @return The center, {@code x, y}.
     */
    private static int[] center(Rectangle box)
    {
        return new int[]
        {
            (int) box.getCenterX(), (int) box.getCenterY()
        };
    }

    /**
     * Test the tab: the menu disabled without project; a box per level, the meadow first, an arrow for its exit, the
     * cave listed without exit; the same tab shown again; drawn; a double click on the cave opens it, on the arrow the
     * meadow with its exit selected; a single click or a click on nothing opens nothing; the exit removed builds the
     * map again, the cave then not reached.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testStageMap(@TempDir Path temp) throws IOException
    {
        assertFalse(menus.getItem(EditorMenus.STAGE_MAP).isEnabled());
        assertNull(StageMapPanel.show(shell));
        final File meadow = open(temp);
        assertTrue(menus.getItem(EditorMenus.STAGE_MAP).isEnabled());

        menus.getItem(EditorMenus.STAGE_MAP).doClick(0);

        final StageMapPanel panel = (StageMapPanel) shell.getFollower();
        assertNotNull(panel);
        assertTrue(panel.isShown());
        assertSame(panel.getComponent(), shell.getTabs().getContent(panel.getKey()));
        final StageMap map = panel.getMap();
        assertEquals(2, map.getNodes().size());
        assertEquals(0, map.getNode(MEADOW).column());
        assertEquals(1, map.getNode(CAVE).column());
        assertEquals(1, map.getEdges().size());
        assertEquals(List.of(CAVE + ": " + StageMap.NO_EXIT), List.of(panel.getProblems().toArray()));
        assertSame(panel, StageMapPanel.show(shell));

        final StageMapView view = panel.getView();
        view.setSize(view.getPreferredSize());
        final BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        view.paint(g);
        g.dispose();
        assertNotNull(view.getBox(MEADOW));

        final int[] cave = center(view.getBox(CAVE));
        assertFalse(view.click(cave[0], cave[1], 1));
        assertFalse(view.click(0, 0, 2));
        view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_CLICKED, 0L, 0, cave[0], cave[1], 2, false));
        final File caveFile = Projects.getFile(temp, CAVE);
        assertTrue(shell.getTabs().contains(caveFile), dialogs.getCalls()::toString);

        final Line2D arrow = view.getArrow(0);
        final int x = (int) Math.round((arrow.getX1() + arrow.getX2()) / 2.0);
        final int y = (int) Math.round((arrow.getY1() + arrow.getY2()) / 2.0);
        assertSame(map.getEdges().get(0), view.getEdge(x, y));
        assertTrue(view.click(x, y, 2));
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(meadow));
        assertNotNull(tab);
        assertEquals(new PlaceItem(LevelTool.EXIT, THINGS, 0), tab.getSides().getTools().getPlaces().getSelection());

        shell.getTabs().select(panel.getKey());
        final LevelEdits edits = new LevelEdits(shell.getWorkspace().getDocument(meadow).getRoot());
        shell.getWorkspace().apply(meadow, edits.removeExit(THINGS, 0));
        assertNotSame(map, panel.getMap());
        assertTrue(panel.getMap().getEdges().isEmpty());
        assertTrue(List.of(panel.getProblems().toArray()).contains(CAVE + ": " + StageMap.NOT_REACHED),
                   () -> List.of(panel.getProblems().toArray()).toString());
    }

    /**
     * Test the tab closed: not followed any more, shown again as a new tab from the menu.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testClosed(@TempDir Path temp) throws IOException
    {
        final File meadow = open(temp);
        final StageMapPanel panel = StageMapPanel.show(shell);
        assertNotNull(panel);
        shell.closeShown();
        assertFalse(panel.isShown());
        final StageMap map = panel.getMap();
        shell.openFile(meadow);
        final LevelEdits edits = new LevelEdits(shell.getWorkspace().getDocument(meadow).getRoot());
        shell.getWorkspace().apply(meadow, edits.removeExit(THINGS, 0));
        assertSame(map, panel.getMap());

        final StageMapPanel shown = StageMapPanel.show(shell);
        assertNotSame(panel, shown);
        assertTrue(shown.isShown());
        assertTrue(shown.getMap().getEdges().isEmpty());
    }

    /**
     * Test a level the reader refuses: its box shown, its tooltip giving its message; the tooltip of another box its
     * key, none outside the boxes.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        Files.createDirectories(temp.resolve("level"));
        Files.writeString(temp.resolve(BROKEN), """
            {"format": "lionengine.level", "version": 1, "width": 0, "height": 1, "layers": []}
            """, StandardCharsets.UTF_8);
        open(temp);
        final StageMapPanel panel = StageMapPanel.show(shell);
        final StageMapView view = panel.getView();
        view.setSize(view.getPreferredSize());
        assertTrue(panel.getMap().getNode(BROKEN).isRefused());

        final int[] broken = center(view.getBox(BROKEN));
        final String tip = view.getToolTipText(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0L, 0, broken[0], broken[1], 0, false));
        assertTrue(tip.startsWith(BROKEN + ": "), tip);
        final int[] meadow = center(view.getBox(MEADOW));
        assertEquals(MEADOW, view.getToolTipText(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0L, 0, meadow[0], meadow[1], 0, false)));
        assertNull(view.getToolTipText(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0L, 0, 0, 0, 0, false)));
        assertNull(new StageMapView().getToolTipText(new MouseEvent(view, MouseEvent.MOUSE_MOVED, 0L, 0, 0, 0, 0, false)));
    }
}
