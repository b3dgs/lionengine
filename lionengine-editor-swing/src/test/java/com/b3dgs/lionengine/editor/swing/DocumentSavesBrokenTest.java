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
 * Test the offer of the window after a save that breaks another file on the disk (ADR-0496, OQ-335), without a
 * display: a tileset that lost a tile, saved before the level changed to stop using it.
 */
final class DocumentSavesBrokenTest
{
    /** The offer for the level. */
    private static final String OFFER = "others The file tiles.json is saved, but the engine now refuses meadow.json "
                                        + "on the disk until the changes of meadow.json are saved too:\n"
                                        + "meadow.json: Tile 24 at tx 4 outside the tileset "
                                        + "tilemap/tileset/tiles.json of 24 tiles\n"
                                        + "Save the changes of meadow.json?";
    /** The start of the offer for the rules of the tileset. */
    private static final String NEEDED = "others The file tiles.json is saved, but the engine refuses it until the "
                                         + "changes of rules.json are saved too:\n";
    /** The name of the rules file. */
    private static final String RULES = "rules.json";
    /** The cells of the level without the tile the tileset loses. */
    private static final String CELLS = "0 0 1 1 2 . . 3";
    /** The rows of the tileset without the last one. */
    private static final long LESS_ROWS = 3L;

    /**
     * Opens a project whose level uses, on the disk, a tile of the last row of its tileset; the level is then changed
     * to stop using it, and the tileset to lose that row. Nothing is saved since, the tileset is shown.
     *
     * @param folder The folder of the project, empty.
     * @param dialogs The dialogs of the window.
     * @return The shell.
     * @throws IOException If a file cannot be copied.
     */
    static EditorShell openReduced(Path folder, Dialogs dialogs) throws IOException
    {
        final EditorShell shell = DocumentSavesTest.openPainted(folder, dialogs);
        assertTrue(shell.saveAll());
        final File tileset = Projects.getFile(folder, DocumentSavesTest.TILESET);
        shell.getWorkspace().apply(Projects.getFile(folder, LevelFiles.MEADOW), DocumentSavesTest.paint(CELLS));
        shell.getWorkspace().apply(tileset, change("/rows", LESS_ROWS));
        shell.openFile(tileset);
        return shell;
    }

    /**
     * Creates a change of a number.
     *
     * @param pointer The pointer of the number.
     * @param value The number.
     * @return The change.
     */
    private static OperationGroup change(String pointer, long value)
    {
        return new OperationGroup(List.of(Operation.replace(pointer, value)));
    }

    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The folder of the project. */
    @TempDir
    private Path folder;
    /** The shell. */
    private EditorShell shell;
    /** The workspace. */
    private Workspace workspace;
    /** The level file. */
    private File level;
    /** The tileset file. */
    private File tileset;

    /**
     * Opens the project.
     *
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open() throws IOException
    {
        shell = openReduced(folder, dialogs);
        workspace = shell.getWorkspace();
        level = Projects.getFile(folder, LevelFiles.MEADOW);
        tileset = Projects.getFile(folder, DocumentSavesTest.TILESET);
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
     * Changes the tileset to name rules on its last tile, both files valid on the disk, then the rules to stop using
     * that tile and the tileset to lose its last row. Nothing is saved since.
     *
     * @throws IOException If a file cannot be written.
     */
    private void addRules() throws IOException
    {
        final File rules = folder.resolve(RULES).toFile();
        Files.writeString(rules.toPath(),
                          "{\"format\": \"lionengine.autotile\", \"version\": 1, \"rules\": "
                                          + "[{\"neighbors\": 0, \"care\": 0, \"tile\": 31}]}",
                          StandardCharsets.UTF_8);
        workspace.undo(tileset);
        workspace.apply(tileset, new OperationGroup(List.of(Operation.add("/autoTileRules", RULES))));
        workspace.save(tileset);
        workspace.refresh();
        workspace.open(rules);
        workspace.apply(rules, change("/rules/0/tile", 1L));
        workspace.apply(tileset, change("/rows", LESS_ROWS));
    }

    /**
     * Checks the offers made: what the tileset needs, then the others.
     *
     * @param others The offers that follow.
     */
    private void assertNeededThen(String... others)
    {
        final String first = dialogs.getCalls().get(0);
        assertTrue(first.startsWith(NEEDED) && first.endsWith("\nSave the changes of rules.json?"), first);
        assertEquals(List.of(others), dialogs.getCalls().subList(1, dialogs.getCalls().size()));
    }

    /**
     * Test the offer accepted: the level is saved too, the engine accepts every file of the disk.
     */
    @Test
    void testAccepted()
    {
        dialogs.setSaveOthers(true);

        assertTrue(shell.save());

        assertEquals(List.of(OFFER), dialogs.getCalls());
        assertFalse(shell.hasChanges());
        assertEquals(List.of(), new Workspace(workspace.getRegistry(), workspace.getFolders()).getProblems());
    }

    /**
     * Test the offer declined: the tileset is saved, the level left changed and its file unchanged; a second save of
     * the tileset, which does not break the level again, offers nothing.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testDeclined() throws IOException
    {
        final byte[] before = Files.readAllBytes(level.toPath());

        assertTrue(shell.save());

        assertEquals(List.of(OFFER), dialogs.getCalls());
        assertFalse(workspace.isChanged(tileset));
        assertTrue(workspace.isChanged(level));
        assertArrayEquals(before, Files.readAllBytes(level.toPath()));

        assertTrue(shell.save());
        assertEquals(1, dialogs.getCalls().size(), dialogs.getCalls()::toString);
    }

    /**
     * Test the saves that offer nothing: the level first then its tileset, and every changed file.
     */
    @Test
    void testNoOffer()
    {
        shell.openFile(level);
        assertTrue(shell.save());
        shell.openFile(tileset);
        assertTrue(shell.save());

        workspace.apply(level, DocumentSavesTest.paint("0 0 1 1 23 . . 3"));
        assertTrue(shell.saveAll());
        workspace.apply(tileset, change("/rows", 2L));
        workspace.apply(level, DocumentSavesTest.paint(CELLS));
        assertTrue(shell.saveAll());

        assertFalse(shell.hasChanges());
        assertEquals(List.of(), dialogs.getCalls());
    }

    /**
     * Test the save that breaks a level whose changes still use the tile: told, nothing offered since its save would
     * be refused.
     */
    @Test
    void testNotRepaired()
    {
        workspace.undo(tileset);
        workspace.undo(level);
        workspace.apply(level, change("/layers/1/objects/0/x", 2L));
        workspace.apply(tileset, change("/rows", LESS_ROWS));

        assertTrue(shell.save());

        assertEquals(List.of("error The file tiles.json is saved, but the engine now refuses meadow.json on the disk, "
                             + "and saving the changed files would not change that:\nmeadow.json: Tile 24 at tx 4 "
                             + "outside the tileset tilemap/tileset/tiles.json of 24 tiles"),
                     dialogs.getCalls());
        assertTrue(workspace.isChanged(level));
    }

    /**
     * Test one save that raises both offers, a tileset which needs its changed rules and breaks the level, both
     * accepted: what the tileset needs is asked first, then what it breaks, and every file is saved.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testBothAccepted() throws IOException
    {
        addRules();
        dialogs.setSaveOthers(true);

        assertTrue(shell.save());

        assertNeededThen(OFFER);
        assertFalse(shell.hasChanges());
        assertEquals(List.of(), new Workspace(workspace.getRegistry(), workspace.getFolders()).getProblems());
    }

    /**
     * Test one save that raises both offers, both declined: the level needs the rules too, which
     * the second question names again.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testBothDeclined() throws IOException
    {
        addRules();

        assertTrue(shell.save());

        assertNeededThen("others The file tiles.json is saved, but the engine now refuses meadow.json on the disk "
                         + "until the changes of meadow.json, rules.json are saved too:\n"
                         + "meadow.json: Tile outside the tileset: 31 (tiles: 24)\n"
                         + "Save the changes of meadow.json, rules.json?");
        assertFalse(workspace.isChanged(tileset));
        assertTrue(workspace.isChanged(level));
    }

    /**
     * Test the save of a tileset whose rules are both what it needs and what it breaks, the level saved before: asked
     * once.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testNeededAndBroken() throws IOException
    {
        addRules();
        workspace.save(level);

        assertTrue(shell.save());

        assertNeededThen();
        assertFalse(workspace.isChanged(tileset));
    }
}
