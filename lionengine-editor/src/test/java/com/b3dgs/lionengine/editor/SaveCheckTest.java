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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;

/**
 * Test of {@link SaveCheck} and {@link BrokenFile} (ADR-0496, OQ-335): the files on the disk that a save breaks and
 * whose changes are not saved, on a tileset that loses its last rows and a level that used them.
 */
final class SaveCheckTest
{
    /** The rows of the tileset on the disk: 32 tiles. */
    private static final long ROWS = 4L;
    /** The rows of the tileset without its last one: 24 tiles. */
    private static final long LESS_ROWS = 3L;
    /** The first cells of the level with a tile of the last row. */
    private static final String LAST = "0 0 1 1 24 . . 3";
    /** The first cells of the level without it. */
    private static final String FIRST = "0 0 1 1 2 . . 3";
    /** The key of a second tileset. */
    private static final String SECOND = "tilemap/tileset/second.json";

    /**
     * Creates the change of the rows of a tileset.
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

    /**
     * Creates the change that adds to the level a layer of the second tileset, with a tile of its last row.
     *
     * @return The change.
     */
    private static OperationGroup addLayer()
    {
        final String layer = "{\"name\": \"front\", \"tileset\": \"" + SECOND
                             + "\", \"rows\": [\"0 0 1 1 25 . . 3\", \". . . . . . . .\", \". . . . . . . .\"]}";
        return new OperationGroup(List.of(Operation.add("/layers/1", new JsonReader().read(layer, "layer"))));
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
     * Opens the project, the level using on the disk a tile of the last row of its tileset.
     *
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open() throws IOException
    {
        AgentProject.copy(folder);
        tileset = AgentProject.writeTileset(folder, ROWS);
        level = folder.resolve(AgentProject.LEVEL).toFile();
        Files.writeString(level.toPath(), Files.readString(level.toPath()).replace(FIRST, LAST));
        final EditorRegistry registry = new EditorRegistry();
        AgentProject.register(registry);
        workspace = new Workspace(registry, List.of(folder.toFile()));
        workspace.open(level);
        workspace.open(tileset);
    }

    /**
     * Saves a file.
     *
     * @param file The file.
     * @return The check of the save.
     * @throws IOException If the file cannot be written.
     */
    private SaveCheck save(File file) throws IOException
    {
        final SaveCheck check = new SaveCheck(workspace, List.of(file));
        assertEquals(List.of(), check.findBroken(), "nothing is broken before the save");
        workspace.save(file);
        return check;
    }

    /**
     * Test the level broken by its tileset: found with its problem and itself as the file to save, nothing notified,
     * until it is saved.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testBroken() throws IOException
    {
        workspace.apply(level, paint(FIRST));
        workspace.apply(tileset, rows(LESS_ROWS));
        final SaveCheck check = save(tileset);
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);

        final List<BrokenFile> broken = check.findBroken();

        assertEquals(1, broken.size());
        assertEquals(level, broken.get(0).problem().file());
        assertTrue(broken.get(0).problem().message().contains("Tile 24"), broken.get(0).problem().message());
        assertEquals(List.of(level), broken.get(0).unsaved());
        assertEquals(List.of(), workspace.findUnsavedCauses(tileset), "the tileset needs nothing");
        assertTrue(recorder.getChanges().isEmpty());

        workspace.save(level);
        assertEquals(List.of(), check.findBroken());
        assertEquals(List.of(), workspace.getProblems());
    }

    /**
     * Test the files not broken by a save: a level it did not concern, one refused before it and one
     * closed.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testNotBroken() throws IOException
    {
        final File dust = folder.resolve(AgentProject.DUST).toFile();
        workspace.open(dust);
        workspace.apply(level, paint(FIRST));
        workspace.apply(dust, Projects.drag(6L));
        assertEquals(List.of(), save(dust).findBroken(), "the level does not read the particles");

        workspace.apply(tileset, rows(LESS_ROWS));
        save(tileset);
        workspace.apply(dust, Projects.drag(7L));
        assertEquals(List.of(), save(dust).findBroken(), "the level was refused before this save");
        workspace.apply(tileset, rows(2L));
        final SaveCheck check = save(tileset);
        assertEquals(List.of(), check.findBroken(), "the level was refused before this save of its tileset");

        workspace.close(level);
        assertEquals(List.of(), check.findBroken());
    }

    /**
     * Test a level without unsaved changes that its tileset breaks: not looked at, no save can repair it.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testNotChanged() throws IOException
    {
        workspace.apply(tileset, rows(LESS_ROWS));

        assertEquals(List.of(), save(tileset).findBroken());
        assertFalse(workspace.isChanged(level));
    }

    /**
     * Test a level broken by its tileset whose changes still use the tile: found, without a file to save.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testNotRepaired() throws IOException
    {
        workspace.apply(level, paint("0 0 1 1 25 . . 3"));
        workspace.apply(tileset, rows(LESS_ROWS));

        final List<BrokenFile> broken = save(tileset).findBroken();

        assertEquals(1, broken.size());
        assertEquals(List.of(), broken.get(0).unsaved());
    }

    /**
     * Test a level broken by its tileset whose changes need those of a second tileset: both are the files to save. The
     * level stays broken once the second one is saved, itself alone to save.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testRepairedByTwo() throws IOException
    {
        final File second = folder.resolve(SECOND).toFile();
        Files.writeString(second.toPath(), Files.readString(tileset.toPath()).replace("\"rows\": 4", "\"rows\": 3"));
        workspace.refresh();
        workspace.open(second);
        workspace.apply(second, rows(ROWS));
        workspace.apply(level, paint(FIRST));
        workspace.apply(level, addLayer());
        workspace.apply(tileset, rows(LESS_ROWS));
        final SaveCheck check = save(tileset);

        assertEquals(List.of(level, second), check.findBroken().get(0).unsaved());

        workspace.save(second);
        assertEquals(List.of(level), check.findBroken().get(0).unsaved());
    }

    /**
     * Test a save of two files, each breaking the level by itself: the level is found.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testTwoSaved() throws IOException
    {
        final File second = folder.resolve(SECOND).toFile();
        Files.copy(tileset.toPath(), second.toPath());
        workspace.refresh();
        workspace.open(second);
        workspace.apply(level, addLayer());
        workspace.save(level);
        workspace.apply(level, paint(FIRST));
        workspace.apply(level, new OperationGroup(List.of(Operation.remove("/layers/1"))));
        workspace.apply(tileset, rows(LESS_ROWS));
        workspace.apply(second, rows(LESS_ROWS));
        final SaveCheck check = new SaveCheck(workspace, List.of(tileset, second));
        workspace.save(tileset);
        workspace.save(second);

        assertEquals(List.of(level), check.findBroken().get(0).unsaved());
    }

    /**
     * Test a file to save that no longer exists on the disk: written again by its save, nothing broken.
     *
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testDeleted() throws IOException
    {
        workspace.apply(level, paint(FIRST));
        workspace.apply(tileset, rows(LESS_ROWS));
        Files.delete(tileset.toPath());

        assertEquals(List.of(), save(tileset).findBroken(), "the level was refused without its tileset");
        assertTrue(tileset.isFile());
    }

    /**
     * Test the arguments refused, and the list of a broken file, copied.
     */
    @Test
    void testArguments()
    {
        final List<File> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new SaveCheck(null, none));
        assertThrows(IllegalArgumentException.class, () -> new SaveCheck(workspace, null));
        final List<File> nothing = Arrays.asList((File) null);
        assertThrows(IllegalArgumentException.class, () -> new SaveCheck(workspace, nothing));
        final List<File> closed = List.of(folder.resolve(AgentProject.CRATE).toFile());
        assertThrows(IllegalStateException.class, () -> new SaveCheck(workspace, closed));

        final Problem problem = Problem.unlocated(level, "message");
        assertThrows(IllegalArgumentException.class, () -> new BrokenFile(null, none));
        assertThrows(IllegalArgumentException.class, () -> new BrokenFile(problem, null));
        final List<File> files = new ArrayList<>(List.of(level));
        final BrokenFile broken = new BrokenFile(problem, files);
        files.clear();
        assertEquals(List.of(level), broken.unsaved());
    }
}
