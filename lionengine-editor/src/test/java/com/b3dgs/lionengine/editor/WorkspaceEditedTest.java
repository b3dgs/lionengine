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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * Test of the check of a document of the {@link Workspace} against the other documents as edited (ADR-0491, OQ-330): a
 * group and a save read them edited, an opening reads the files, a save writes only its file.
 */
final class WorkspaceEditedTest
{
    /** The rows of the tileset on the disk: 24 tiles. */
    private static final long ROWS = 3L;
    /** The rows of the tileset edited: 32 tiles. */
    private static final long MORE_ROWS = 4L;
    /** The first cells of the level painted with a tile only the edited tileset has. */
    private static final String PAINTED = "0 0 1 1 24 . . 3";
    /** The part of the refusal of the level. */
    private static final String OUTSIDE = "Tile 24";

    /**
     * Creates the change of the rows of the tileset.
     *
     * @param rows The rows.
     * @return The change.
     */
    private static OperationGroup rows(long rows)
    {
        return new OperationGroup(List.of(Operation.replace("/rows", rows)));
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

    /** The folder of the project. */
    @TempDir
    private Path folder;
    /** The level file. */
    private File level;
    /** The tileset file. */
    private File tileset;
    /** The workspace. */
    private Workspace workspace;

    /**
     * Opens the project, the level first, its tileset of 24 tiles.
     *
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open() throws IOException
    {
        AgentProject.copy(folder);
        tileset = AgentProject.writeTileset(folder, ROWS);
        level = folder.resolve(AgentProject.LEVEL).toFile();
        final EditorRegistry registry = new EditorRegistry();
        AgentProject.register(registry);
        workspace = new Workspace(registry, List.of(folder.toFile()));
        workspace.open(level);
        workspace.open(tileset);
    }

    /**
     * Test a level painted with a tile that only the edited tileset has: refused before the edit, accepted after it,
     * refused again once the edit is undone.
     */
    @Test
    void testApply()
    {
        final OperationGroup painted = paint(PAINTED);
        final DefinitionException before = assertThrows(DefinitionException.class,
                                                        () -> workspace.apply(level, painted));
        assertTrue(before.getMessage().contains(OUTSIDE), before.getMessage());

        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, painted);

        assertTrue(workspace.isChanged(level));
        workspace.undo(level);
        workspace.undo(tileset);
        assertThrows(DefinitionException.class, () -> workspace.redo(level));
    }

    /**
     * Test the save of the level while its tileset is not saved: only the level is written, and it has the problem of
     * its file until the tileset is saved.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveBeforeTileset() throws IOException
    {
        final byte[] tiles = Files.readAllBytes(tileset.toPath());
        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, paint(PAINTED));

        workspace.save(level);

        assertArrayEquals(workspace.getDocument(level).toBytes(), Files.readAllBytes(level.toPath()));
        assertArrayEquals(tiles, Files.readAllBytes(tileset.toPath()));
        assertFalse(workspace.isChanged(level));
        assertTrue(workspace.isChanged(tileset));
        assertEquals(1, workspace.getProblems().size());
        final String message = workspace.getFile(level).problem().message();
        assertTrue(message.contains(OUTSIDE), message);
        assertEquals(List.of(), workspace.checkDisk());
        assertNotNull(workspace.getDocument(level));

        workspace.save(tileset);

        assertEquals(List.of(), workspace.getProblems());
    }

    /**
     * Test the problem of a level saved before its tileset, then closed: gone too once the tileset is saved.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveThenClosed() throws IOException
    {
        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, paint(PAINTED));
        workspace.save(level);
        workspace.close(level);
        assertFalse(workspace.canOpen(level));

        workspace.save(tileset);

        assertTrue(workspace.canOpen(level));
    }

    /**
     * Test the save of all, the level opened before its tileset: both are written, no problem is left.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveAll() throws IOException
    {
        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, paint(PAINTED));

        assertEquals(2, workspace.saveAll());

        assertFalse(workspace.hasChanges());
        assertEquals(List.of(), workspace.getProblems());
    }

    /**
     * Test the save of a level whose tileset as edited no longer has its tile: refused, the file unchanged.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSaveRefused() throws IOException
    {
        final byte[] before = Files.readAllBytes(level.toPath());
        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, paint(PAINTED));
        workspace.undo(tileset);

        assertThrows(DefinitionException.class, () -> workspace.save(level));

        assertArrayEquals(before, Files.readAllBytes(level.toPath()));
        assertTrue(workspace.isChanged(level));
    }

    /**
     * Test the opening of a level its tileset as edited refuses: opened, opened again from the disk and followed on
     * the disk as its file is valid, a group refused until the tileset is undone.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testOpenReadsFiles() throws IOException
    {
        workspace.close(level);
        workspace.apply(tileset, new OperationGroup(List.of(Operation.replace("/columns", 1L))));

        workspace.open(level);
        assertNotNull(workspace.reload(level));
        Files.writeString(level.toPath(), Files.readString(level.toPath()).replace("0 0 1 1 2", "0 0 1 1 4"));
        assertEquals(List.of(), workspace.checkDisk());
        final OperationGroup painted = paint("0 0 0 0 0 0 0 0");
        assertThrows(DefinitionException.class, () -> workspace.apply(level, painted));

        workspace.undo(tileset);
        workspace.apply(level, painted);
        assertTrue(workspace.isChanged(level));
    }

    /**
     * Test the causes of the problem of a level saved before its tileset: the tileset alone, not a file the level needs
     * as it is on the disk; none once the level no longer needs it, or for a file without problem (ADR-0495).
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testUnsavedCauses() throws IOException
    {
        final File crate = folder.resolve(AgentProject.CRATE).toFile();
        workspace.open(crate);
        final Operation move = Operation.replace("/traits/lionengine:transformable/x", -2.0);
        workspace.apply(crate, new OperationGroup(List.of(move)));
        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, paint(PAINTED));
        assertEquals(List.of(), workspace.findUnsavedCauses(level), "the file on the disk has no problem yet");

        workspace.save(level);

        assertEquals(List.of(tileset), workspace.findUnsavedCauses(level));
        assertEquals(List.of(), workspace.findUnsavedCauses(tileset));
        assertTrue(workspace.isChanged(tileset));

        workspace.close(tileset);
        assertEquals(List.of(), workspace.findUnsavedCauses(level), "no change is left to save");
        final File other = new File(folder.toFile(), "missing.json");
        assertThrows(IllegalArgumentException.class, () -> workspace.findUnsavedCauses(other));
    }

    /**
     * Test the causes of the problem of a level that needs the changes of two tilesets: both, until one is saved.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testUnsavedCausesOfTwo() throws IOException
    {
        final String second = "tilemap/tileset/second.json";
        final File copy = folder.resolve(second).toFile();
        Files.copy(tileset.toPath(), copy.toPath());
        workspace.refresh();
        workspace.open(copy);
        final String cells = "\"0 0 1 1 25 . . 3\", \". . . . . . . .\", \". . . . . . . .\"";
        final String layer = "{\"name\": \"front\", \"tileset\": \"" + second + "\", \"rows\": [" + cells + "]}";
        workspace.apply(copy, rows(MORE_ROWS));
        workspace.apply(tileset, rows(MORE_ROWS));
        workspace.apply(level, paint(PAINTED));
        workspace.apply(level,
                        new OperationGroup(List.of(Operation.add("/layers/1", new JsonReader().read(layer, "layer")))));
        workspace.save(level);

        assertEquals(List.of(tileset, copy), workspace.findUnsavedCauses(level));

        workspace.save(tileset);
        assertEquals(List.of(copy), workspace.findUnsavedCauses(level));

        workspace.save(copy);
        assertEquals(List.of(), workspace.findUnsavedCauses(level));
        assertEquals(List.of(), workspace.getProblems());
    }
}
