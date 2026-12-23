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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Test the offer of the window after a save (ADR-0495, OQ-334), without a display: a level painted with a tile that
 * only its edited tileset has, saved before that tileset.
 */
final class DocumentSavesTest
{
    /** The offer for the tileset of the level. */
    private static final String OFFER = "others The file meadow.json is saved, but the engine refuses it until the "
                                        + "changes of tiles.json are saved too:\n"
                                        + "Tile 24";
    /** The end of the offer. */
    private static final String QUESTION = "\nSave the changes of tiles.json?";

    /** The key of the tileset. */
    private static final String TILESET = "tilemap/tileset/tiles.json";

    /**
     * Opens a project with a level and its tileset, the level painted with a tile of a row added to the tileset, the
     * level shown and nothing saved.
     *
     * @param folder The folder of the project, empty.
     * @param dialogs The dialogs of the window.
     * @return The shell.
     * @throws IOException If a file cannot be copied.
     */
    static EditorShell openPainted(Path folder, Dialogs dialogs) throws IOException
    {
        final File level = LevelFiles.copyMeadow(folder);
        final File tileset = Projects.getFile(folder, TILESET);
        Files.writeString(tileset.toPath(),
                          "{\"format\": \"lionengine.tileset\", \"version\": 1, \"image\": \""
                                            + LevelFiles.MEADOW_IMAGE
                                            + "\", \"cellWidth\": 32, \"cellHeight\": 32, \"columns\": 8, "
                                            + "\"rows\": 3}",
                          StandardCharsets.UTF_8);
        Files.writeString(level.toPath(),
                          Files.readString(level.toPath()).replace(LevelFiles.MEADOW_TILESET, TILESET),
                          StandardCharsets.UTF_8);
        final EditorShell shell = new EditorShell(LevelFiles.registry(), new EditorState(), dialogs);
        shell.openProject(List.of(folder.toFile()));
        shell.openFile(tileset);
        shell.openFile(level);
        shell.getWorkspace().apply(tileset, new OperationGroup(List.of(Operation.replace("/rows", 4L))));
        shell.getWorkspace().apply(level, paint("0 0 1 1 24 . . 3"));
        return shell;
    }

    /**
     * Creates the change of the lowest cells of the level.
     *
     * @param cells The cells.
     * @return The change.
     */
    private static OperationGroup paint(String cells)
    {
        return new OperationGroup(List.of(Operation.replace("/layers/0/rows/0", cells)));
    }

    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The folder of the project. */
    @TempDir
    private Path folder;
    /** The shell. */
    private EditorShell shell;
    /** The level file. */
    private File level;
    /** The tileset file. */
    private File tileset;
    /** The content of the tileset file at first. */
    private byte[] tiles;

    /**
     * Opens the project.
     *
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open() throws IOException
    {
        shell = openPainted(folder, dialogs);
        level = Projects.getFile(folder, LevelFiles.MEADOW);
        tileset = Projects.getFile(folder, TILESET);
        tiles = Files.readAllBytes(tileset.toPath());
    }

    /**
     * Closes the views of the tabs.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Checks that the tileset was offered once, and no other question asked.
     */
    private void assertOffered()
    {
        assertEquals(1, dialogs.getCalls().size(), dialogs.getCalls()::toString);
        final String offer = dialogs.getCalls().get(0);
        assertTrue(offer.startsWith(OFFER) && offer.endsWith(QUESTION), offer);
    }

    /**
     * Test the offer accepted: the tileset is saved too, no problem is left.
     */
    @Test
    void testAccepted()
    {
        dialogs.setSaveOthers(true);

        assertTrue(shell.save());

        assertOffered();
        assertFalse(shell.hasChanges());
        assertEquals(List.of(), shell.getWorkspace().getProblems());
        assertEquals(0, shell.getProblems().getTable().getRowCount());
    }

    /**
     * Test the offer declined: the level is saved, the tileset left changed and its file unchanged, the problem of the
     * level in the problems.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testDeclined() throws IOException
    {
        assertTrue(shell.save());

        assertOffered();
        final Workspace workspace = shell.getWorkspace();
        assertFalse(workspace.isChanged(level));
        assertTrue(workspace.isChanged(tileset));
        assertArrayEquals(workspace.getDocument(level).toBytes(), Files.readAllBytes(level.toPath()));
        assertArrayEquals(tiles, Files.readAllBytes(tileset.toPath()));
        assertEquals(1, shell.getProblems().getTable().getRowCount());
    }

    /**
     * Test the saves that offer nothing: every changed file, and the level while a file it does not need is changed.
     */
    @Test
    void testNoOffer()
    {
        assertTrue(shell.saveAll());

        final File dust = Projects.getFile(folder, "editor/particles/dust.json");
        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));
        shell.openFile(level);
        shell.getWorkspace().apply(level, paint("0 0 1 1 2 . . 3"));
        assertTrue(shell.save());

        assertTrue(shell.getWorkspace().isChanged(dust));
        assertEquals(List.of(), dialogs.getCalls());
    }

    /**
     * Test the tab of the level closed with a save, the offer accepted: the level and its tileset are written, the tab
     * closed.
     */
    @Test
    void testClosed()
    {
        dialogs.setSave(Answer.SAVE);
        dialogs.setSaveOthers(true);

        shell.close(level);

        assertEquals(2, dialogs.getCalls().size(), dialogs.getCalls()::toString);
        assertTrue(dialogs.getCalls().get(1).startsWith(OFFER), dialogs.getCalls()::toString);
        assertFalse(shell.getTabs().contains(level));
        assertFalse(shell.hasChanges());
    }

    /**
     * Test the offer accepted while the tileset changed on the disk too: the question on the version to keep is asked,
     * as at any save.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testAcceptedConflict() throws IOException
    {
        dialogs.setSaveOthers(true);
        Files.writeString(tileset.toPath(), new String(tiles, StandardCharsets.UTF_8) + '\n', StandardCharsets.UTF_8);

        assertTrue(shell.save());

        assertEquals(2, dialogs.getCalls().size(), dialogs.getCalls()::toString);
        assertEquals("reload tiles.json", dialogs.getCalls().get(1));
        assertFalse(shell.hasChanges());
        assertEquals(List.of(), shell.getWorkspace().getProblems());
    }
}
