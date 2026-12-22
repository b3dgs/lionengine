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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;

/**
 * Test the {@link Workspace} with the files changed on the disk and a save refused by the round trip
 * (desktop-editor.md batch 1, decision 10, ADR-0361).
 */
final class WorkspaceDiskTest
{
    /** The drag after the change. */
    private static final long NEW_DRAG = 6L;
    /** The drag of the file written on the disk. */
    private static final long DISK_DRAG = 2L;
    /** The member of the drag. */
    private static final String DRAG = "drag";

    /**
     * Test that a file changed on the disk is opened again when its document is unchanged.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testReloadedWhenUnchanged(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        final EditDocument document = workspace.open(dust);
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);

        assertEquals(List.of(), workspace.checkDisk());
        Files.writeString(dust.toPath(), Projects.DRAG_TWO, StandardCharsets.UTF_8);

        assertEquals(List.of(), workspace.checkDisk());

        final EditDocument reloaded = workspace.getDocument(dust);
        assertNotSame(document, reloaded);
        assertEquals(DISK_DRAG, reloaded.getRoot().get(DRAG).asLong());
        assertFalse(workspace.isChanged(dust));
        assertEquals(List.of("RELOADED dust.json"), recorder.getChanges());
    }

    /**
     * Test that a file changed on the disk while its document is changed is a question asked once, answered by a
     * reload.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testConflictWhenChanged(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        final EditDocument document = workspace.open(dust);
        workspace.apply(dust, Projects.drag(NEW_DRAG));
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);
        Files.writeString(dust.toPath(), Projects.DRAG_TWO, StandardCharsets.UTF_8);

        assertEquals(List.of(dust.getAbsoluteFile()), workspace.checkDisk());
        assertEquals(List.of(), workspace.checkDisk());
        assertSame(document, workspace.getDocument(dust));
        assertEquals(NEW_DRAG, document.getRoot().get(DRAG).asLong());

        final EditDocument reloaded = workspace.reload(dust);

        assertEquals(DISK_DRAG, reloaded.getRoot().get(DRAG).asLong());
        assertFalse(workspace.isChanged(dust));
        assertEquals(List.of("CONFLICT dust.json", "RELOADED dust.json"), recorder.getChanges());

        workspace.removeListener(recorder);
        workspace.close(dust);
        assertEquals(2, recorder.getChanges().size());
    }

    /**
     * Test that a document whose file becomes invalid on the disk is closed, the file given its problem.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testClosedWhenInvalid(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        workspace.open(dust);
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);
        Files.writeString(dust.toPath(), Projects.BROKEN, StandardCharsets.UTF_8);

        assertEquals(List.of(), workspace.checkDisk());

        assertEquals(List.of("PROBLEM dust.json", "CLOSED dust.json"), recorder.getChanges());
        assertNull(workspace.getDocument(dust));
        assertEquals("$.drag", workspace.getFile(dust).problem().path());
        assertEquals(1, workspace.getProblems().size());
    }

    /**
     * Test that a reload of a file that became invalid closes its document.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testReloadInvalid(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        workspace.open(dust);
        workspace.apply(dust, Projects.drag(NEW_DRAG));
        Files.writeString(dust.toPath(), Projects.BROKEN, StandardCharsets.UTF_8);

        assertNull(workspace.reload(dust));

        assertEquals(List.of(), workspace.getOpened());
        assertTrue(workspace.getFile(dust).hasProblem());
    }

    /**
     * Test that a deleted file is left to the next save, which writes it again.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testDeleted(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        final EditDocument document = workspace.open(dust);
        Files.delete(dust.toPath());

        assertEquals(List.of(), workspace.checkDisk());

        assertSame(document, workspace.getDocument(dust));

        workspace.save(dust);

        assertArrayEquals(document.toBytes(), Files.readAllBytes(dust.toPath()));
    }

    /**
     * Test that a save whose bytes the reader refuses leaves the file unchanged and the document changed, and that a
     * file which cannot be read is a problem without location.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveRefused(@TempDir Path temp) throws IOException
    {
        final File file = Projects.write(temp, "a.json", Projects.DRAG_TWO);
        final AtomicBoolean refuse = new AtomicBoolean();
        final EditorRegistry registry = new EditorRegistry();
        registry.addFormat("lionengine.particles", data ->
        {
            if (refuse.get())
            {
                throw new DefinitionException("refused", "test", "check");
            }
        });
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));
        workspace.open(file);
        workspace.apply(file, Projects.drag(NEW_DRAG));
        refuse.set(true);

        final DefinitionException error = assertThrows(DefinitionException.class, () -> workspace.save(file));

        assertEquals("check", error.getParameter());
        assertEquals(Projects.DRAG_TWO, Files.readString(file.toPath(), StandardCharsets.UTF_8));
        assertTrue(workspace.isChanged(file));
    }

    /**
     * Test a save over a file changed on the disk that no check told: refused with the file, nothing written, the
     * conflict notified; the next save writes over it (ADR-0469).
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveConflict(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        workspace.open(dust);
        workspace.apply(dust, Projects.drag(NEW_DRAG));
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);
        Files.writeString(dust.toPath(), Projects.DRAG_TWO, StandardCharsets.UTF_8);

        final SaveConflictException error = assertThrows(SaveConflictException.class, workspace::saveAll);

        assertEquals(workspace.getFile(dust).file(), error.getFile());
        assertEquals(Projects.DRAG_TWO, Files.readString(dust.toPath(), StandardCharsets.UTF_8));
        assertEquals(List.of("CONFLICT dust.json"), recorder.getChanges());
        assertTrue(workspace.isChanged(dust));
        assertEquals(1, workspace.saveAll());
        assertArrayEquals(workspace.getDocument(dust).toBytes(), Files.readAllBytes(dust.toPath()));
    }

    /**
     * Test the files created and deleted while the project is opened: added in name order, dropped, one change
     * notified, the opened documents and the journal kept; a refresh that finds nothing notifies nothing (ADR-0469).
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testRefresh(@TempDir Path temp) throws IOException
    {
        final File first = Projects.write(temp, "a.json", Projects.DRAG_TWO);
        final File opened = Projects.write(temp, "c.json", Projects.DRAG_TWO);
        final Workspace workspace = Projects.engine(temp.toFile());
        final EditDocument document = workspace.open(opened);
        workspace.apply(opened, Projects.drag(NEW_DRAG));
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);

        assertEquals(List.of(), workspace.refresh());
        assertEquals(List.of(), recorder.getChanges());

        final File added = Projects.write(temp, "b.json", Projects.BROKEN);
        Files.delete(first.toPath());
        Files.delete(opened.toPath());

        assertEquals(List.of(added), workspace.refresh());

        assertEquals(List.of(added, opened), workspace.getFiles().stream().map(ProjectFile::file).toList());
        assertEquals(1, workspace.getProblems().size());
        assertNull(workspace.getFile(first));
        assertEquals(List.of("FILES " + temp.toFile().getName()), recorder.getChanges());
        assertSame(document, workspace.getDocument(opened));
        assertEquals(1, workspace.getJournal().size());
        workspace.save(opened);
        assertTrue(opened.isFile());
    }

    /**
     * Test a file refused because it names a missing file: checked again when that file is created.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testRefreshChecksProblems(@TempDir Path temp) throws IOException
    {
        final File sheet = Projects.write(temp, "sheet.json", """
            {
              "format": "lionengine.sheet",
              "version": 1,
              "image": "hero.png",
              "cellWidth": 16,
              "cellHeight": 16
            }
            """);
        final Workspace workspace = Projects.engine(temp.toFile());
        assertTrue(workspace.getFile(sheet).hasProblem());
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);
        Files.copy(new File(Projects.EXAMPLES, "hero.png").toPath(), temp.resolve("hero.png"));

        workspace.refresh();
        assertTrue(workspace.getFile(sheet).hasProblem());
        Projects.write(temp, "other.json", "{}");
        workspace.refresh();

        assertFalse(workspace.getFile(sheet).hasProblem(), () -> workspace.getProblems().toString());
        assertEquals(List.of("FILES " + temp.toFile().getName(), "PROBLEM sheet.json"), recorder.getChanges());
    }

    /**
     * Test a refresh stopped by an unexpected exception of the reader of a game: the files listed before stay, and the
     * next refresh lists the new one.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testRefreshReaderBroken(@TempDir Path temp) throws IOException
    {
        final File first = Projects.write(temp, "a.json", Projects.DRAG_TWO);
        final AtomicBoolean broken = new AtomicBoolean();
        final EditorRegistry registry = new EditorRegistry();
        registry.addFormat("lionengine.particles", data ->
        {
            if (broken.get())
            {
                throw new UnsupportedOperationException("broken reader");
            }
        });
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));
        final File added = Projects.write(temp, "b.json", Projects.DRAG_TWO);
        broken.set(true);

        assertThrows(UnsupportedOperationException.class, workspace::refresh);
        assertEquals(1, workspace.getFiles().size());
        assertTrue(workspace.canOpen(first));

        broken.set(false);
        assertEquals(List.of(added), workspace.refresh());
    }
}
