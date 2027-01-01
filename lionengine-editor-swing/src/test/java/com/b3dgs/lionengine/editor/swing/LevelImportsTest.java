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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.InputEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelMarker;

/**
 * Test the import of a level from the menu of the window without display (level-format.md, "Import of Tiled and LDtk",
 * ADR-0391): the same importer as the command, its questions, its report shown, the new files listed and the level
 * imported opened; a cancel and a refusal write nothing.
 */
final class LevelImportsTest
{
    /** The question of the tile size, as recorded by the dialogs. */
    private static final String TILE_SIZE = "text " + LevelImports.TILE_SIZE + " 1.0";

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(LevelFiles.hillsRegistry(), new EditorState(), dialogs);

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Copies the hills into a project and opens it.
     *
     * @param temp The folder of the project.
     * @return The Tiled map of the copy.
     * @throws IOException If a file cannot be copied.
     */
    private File open(Path temp) throws IOException
    {
        final File map = LevelFiles.copyHills(temp);
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        assertTrue(shell.openProject(List.of(temp.toFile())));
        return map;
    }

    /**
     * Test the import of the hills from the menu: the questions, the report, the project listing the level written
     * with its other documents and its journal kept (ADR-0469), the level opened in its tab with the runner the import
     * table names.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testImport(@TempDir Path temp) throws IOException
    {
        final EditorMenus menus = new EditorMenus(shell, InputEvent.CTRL_DOWN_MASK, false,
                                                  () -> dialogs.getCalls().add("quit"),
                                                  name -> dialogs.getCalls().add(name));
        shell.setChanged(menus::update);
        assertFalse(menus.getItem(EditorMenus.IMPORT).isEnabled());
        Files.writeString(temp.resolve("dust.json"),
                          "{\"format\": \"lionengine.particles\", \"version\": 1, \"drag\": 2}");
        final File map = open(temp);
        assertTrue(menus.getItem(EditorMenus.IMPORT).isEnabled());
        dialogs.setImport(map, temp.toFile());
        dialogs.setTexts("1.0");
        final File other = Projects.getFile(temp, "dust.json");
        shell.openFile(other);
        final Workspace workspace = shell.getWorkspace();
        workspace.apply(other, Projects.drag(Projects.NEW_DRAG));

        menus.getItem(EditorMenus.IMPORT).doClick(0);

        final File level = Projects.getFile(temp, LevelFiles.HILLS_LEVEL);
        assertTrue(level.isFile());
        final List<String> calls = dialogs.getCalls();
        assertEquals(List.of("import", TILE_SIZE, "importFolder " + temp.toFile().getName()),
                     calls.subList(0, 2 + 1),
                     calls::toString);
        assertTrue(calls.get(2 + 1).startsWith("report Imported " + LevelFiles.HILLS + " into "), calls::toString);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, calls::toString);
        final List<LevelMarker> markers = tab.getPreview().getMarkers();
        assertEquals(1, markers.size());
        assertEquals(LevelFiles.RUNNER, markers.get(0).object().id());
        assertSame(workspace, shell.getWorkspace());
        assertTrue(workspace.isChanged(other));
        assertEquals(1, workspace.getJournal().size());
        assertTrue(shell.getLayout().getProject().getTree().getText().contains("hills"), shell.getLayout().getProject().getTree()::getText);
    }

    /**
     * Test the cancels: no source, no tile size, no folder; nothing asked after a cancel, nothing written.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testCancel(@TempDir Path temp) throws IOException
    {
        final File map = open(temp);
        assertFalse(shell.importLevel());
        assertEquals(List.of("import"), dialogs.getCalls());

        dialogs.setImport(map, null);
        dialogs.getCalls().clear();
        assertFalse(shell.importLevel());
        assertEquals(List.of("import", TILE_SIZE), dialogs.getCalls());

        dialogs.setTexts("1.0");
        dialogs.getCalls().clear();
        assertFalse(shell.importLevel());
        assertEquals(List.of("import", TILE_SIZE, "importFolder " + temp.toFile().getName()), dialogs.getCalls());
        assertFalse(Files.exists(temp.resolve(LevelFiles.HILLS_LEVEL)));
    }

    /**
     * Test the refusals: a tile size that is not a number and an LDtk project that does not exist, shown as errors,
     * nothing written; no import without a project.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        assertFalse(shell.importLevel());
        assertTrue(dialogs.getCalls().isEmpty());
        final File map = open(temp);
        dialogs.setImport(map, temp.toFile());
        dialogs.setTexts("abc");
        assertFalse(shell.importLevel());
        assertEquals("error " + LevelImports.REFUSED + LevelImports.ERROR_TILE_SIZE + "abc",
                     dialogs.getCalls().get(dialogs.getCalls().size() - 1));

        dialogs.setImport(temp.resolve("world.ldtk").toFile(), temp.toFile());
        dialogs.setTexts("Level_0", "1.0");
        dialogs.getCalls().clear();
        assertFalse(shell.importLevel());
        assertEquals("text " + LevelImports.LEVEL + " ", dialogs.getCalls().get(1));
        assertTrue(dialogs.getCalls().get(dialogs.getCalls().size() - 1).startsWith("error " + LevelImports.REFUSED),
                   dialogs.getCalls()::toString);
        assertFalse(Files.exists(temp.resolve(LevelFiles.HILLS_LEVEL)));
    }
}
