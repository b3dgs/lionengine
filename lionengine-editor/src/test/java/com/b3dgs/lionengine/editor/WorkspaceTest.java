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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the {@link Workspace}: the project, the documents, the journal of the session and saving (desktop-editor.md,
 * "The project and its files", "Documents and journal" and "Saving", ADR-0361).
 */
final class WorkspaceTest
{
    /** The drag of the dust file. */
    private static final long OLD_DRAG = 4L;
    /** The drag after the change. */
    private static final long NEW_DRAG = 6L;
    /** A drag below zero, refused by the particle reader. */
    private static final long NEGATIVE_DRAG = -1L;
    /** The precision of the drag read. */
    private static final double PRECISION = 0.0;

    /**
     * Reads the drag of a particle file with the engine reader.
     *
     * @param folder The folder of the file.
     * @return The drag.
     */
    private static double readDrag(Path folder)
    {
        return new ParticleLoader(new Resources(new FileProvider(folder.toFile()))).load(new ResourceKey(Projects.DUST))
                             .getDrag();
    }

    /**
     * Test the work of a user from end to end: the folder of the particle files of the examples opened, a file opened,
     * a group applied, undone and redone, saved, and the engine reads the saved file with the value.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testExamplesParticles(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        final Projects.Recorder recorder = new Projects.Recorder();
        workspace.addListener(recorder);

        final ProjectFile file = workspace.getFile(dust);
        assertEquals(ParticleLoader.FORMAT, file.format());
        assertFalse(file.hasProblem());
        assertTrue(workspace.canOpen(dust));
        assertEquals(List.of(), workspace.getProblems());

        final EditDocument document = workspace.open(dust);
        assertSame(document, workspace.open(dust));
        assertEquals(Projects.DUST, document.getKey().path());
        assertFalse(workspace.isChanged(dust));

        workspace.apply(dust, Projects.drag(NEW_DRAG));
        assertTrue(workspace.isChanged(dust));
        assertTrue(workspace.hasChanges());
        workspace.undo(dust);
        assertEquals(OLD_DRAG, document.getRoot().get("drag").asLong());
        assertFalse(workspace.isChanged(dust));
        workspace.redo(dust);
        assertEquals(NEW_DRAG, document.getRoot().get("drag").asLong());
        assertEquals(OLD_DRAG, readDrag(temp), PRECISION);

        workspace.save(dust);

        assertFalse(workspace.isChanged(dust));
        assertFalse(workspace.hasChanges());
        assertEquals(NEW_DRAG, readDrag(temp), PRECISION);
        assertArrayEquals(document.toBytes(), Files.readAllBytes(dust.toPath()));
        assertEquals(3, workspace.getJournal().size());
        assertEquals(List.of("OPENED dust.json", "CHANGED dust.json", "CHANGED dust.json", "CHANGED dust.json",
                             "SAVED dust.json"),
                     recorder.getChanges());
    }

    /**
     * Test that the opening tells each file checked, from none to all.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testProgress(@TempDir Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        final List<String> steps = new ArrayList<>();
        final List<File> folders = List.of(temp.toFile());
        final EditorRegistry registry = Projects.engine(temp.toFile()).getRegistry();

        final Workspace workspace = new Workspace(registry,
                                                  folders,
                                                  (done, total) -> steps.add(done + "/" + total));

        final int count = workspace.getFiles().size();
        assertTrue(count > 0);
        assertEquals(count + 1, steps.size());
        assertEquals("0/" + count, steps.getFirst());
        assertEquals(count + "/" + count, steps.getLast());
        assertThrows(IllegalArgumentException.class, () -> new Workspace(registry, folders, null));
    }

    /**
     * Test that the journal of the session, written to a file, is applied by the command {@code apply} to another copy
     * of the project.
     *
     * @param temp The folder of the project, of its copy and of the journal.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testJournalApplied(@TempDir Path temp) throws IOException
    {
        final Path project = temp.resolve("project");
        final Path copy = temp.resolve("copy");
        final File dust = Projects.copyExamples(project);
        Projects.copyExamples(copy);
        final Workspace workspace = Projects.engine(project.toFile());
        workspace.open(dust);
        workspace.apply(dust, Projects.drag(NEW_DRAG));
        final File journal = temp.resolve("session.json").toFile();

        workspace.writeJournal(journal);
        final Launch launch = Launch.engine("apply", journal.getPath(), copy.toString());

        assertEquals(CommandLine.SUCCESS, launch.code(), launch.out() + launch.err());
        assertEquals(NEW_DRAG, readDrag(copy), PRECISION);
    }

    /**
     * Test that a group the document refuses changes nothing, adds nothing to the journal and names its field.
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testRefusedGroup(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        final EditDocument document = workspace.open(dust);
        final OperationGroup group = Projects.drag(NEGATIVE_DRAG);

        final DefinitionException error = assertThrows(DefinitionException.class, () -> workspace.apply(dust, group));

        assertEquals("$.drag", error.getPath());
        assertEquals("drag", error.getParameter());
        assertEquals(0, document.getRevision());
        assertFalse(workspace.isChanged(dust));
        assertEquals(0, workspace.getJournal().size());
        assertFalse(document.canUndo());
    }

    /**
     * Test the replay rule on a group made elsewhere: applied on its base, as one more group of the journal, and told
     * to the listeners; skipped on another content without a test that passes; refused by the check of the format; an
     * unknown file is an error (ADR-0468).
     *
     * @param temp The copy of the folder.
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testReplay(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = Projects.engine(temp.toFile());
        final EditDocument document = workspace.open(dust);
        final Projects.Recorder changes = new Projects.Recorder();
        workspace.addListener(changes);
        final String key = document.getKey().path();
        final JournalGroup group = new JournalGroup(key, 0, document.getHash(), Projects.drag(NEW_DRAG));

        assertEquals(ReplayResult.Status.APPLIED, workspace.replay(dust, group).status());
        assertEquals(1, workspace.getJournal().size());
        assertEquals(List.of("CHANGED dust.json"), changes.getChanges());

        final ReplayResult.Entry skipped = workspace.replay(dust, group);
        assertEquals(ReplayResult.Status.SKIPPED, skipped.status());
        assertEquals("the base differs and the group has no test", skipped.reason());
        final ReplayResult.Entry refused = workspace.replay(dust,
                                                            new JournalGroup(key,
                                                                             1,
                                                                             document.getHash(),
                                                                             Projects.drag(NEGATIVE_DRAG)));
        assertEquals(ReplayResult.Status.REFUSED, refused.status());
        assertEquals(1, workspace.getJournal().size());
        assertEquals(1, changes.getChanges().size());
        final File other = temp.resolve("other.json").toFile();
        assertThrows(IllegalStateException.class, () -> workspace.replay(other, group));
    }

    /**
     * Test that a file the engine reader refuses is a problem and is not opened.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testInvalidFileNotOpened(@TempDir Path temp) throws IOException
    {
        final File broken = Projects.write(temp, "broken.json", Projects.BROKEN);
        final Workspace workspace = Projects.engine(temp.toFile());

        final Problem problem = workspace.getProblems().get(0);
        assertEquals(1, workspace.getProblems().size());
        assertEquals(broken.getAbsoluteFile(), problem.file());
        assertEquals(4, problem.line());
        assertEquals("$.drag", problem.path());
        assertEquals("drag", problem.parameter());
        assertEquals("Below the minimum 0.0: -1.0", problem.message());
        assertFalse(workspace.canOpen(broken));

        assertThrows(DefinitionException.class, () -> workspace.open(broken));
        assertEquals(List.of(), workspace.getOpened());
    }

    /**
     * Test the files of formats the registry does not know, of no format, and not valid JSON: listed, the last one
     * with a problem, none of them opened.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testOtherFiles(@TempDir Path temp) throws IOException
    {
        final File unknown = Projects.write(temp, "a.json", "{\"format\": \"game.unknown\", \"version\": 1}");
        final File none = Projects.write(temp, "b.json", "[1, 2]");
        final File syntax = Projects.write(temp, "c.json", "{");
        final Workspace workspace = Projects.engine(temp.toFile());

        assertEquals(List.of(new ProjectFile(unknown.getAbsoluteFile(), "game.unknown", null),
                             new ProjectFile(none.getAbsoluteFile(), null, null)),
                     workspace.getFiles().subList(0, 2));
        assertFalse(workspace.getFile(syntax).hasFormat());
        assertTrue(workspace.getFile(syntax).hasProblem());
        assertFalse(workspace.canOpen(unknown));
        assertFalse(workspace.canOpen(none));
        assertFalse(workspace.canOpen(syntax));
        assertFalse(workspace.canOpen(temp.resolve("missing.json").toFile()));

        final DefinitionException error = assertThrows(DefinitionException.class, () -> workspace.open(unknown));
        assertEquals("$", error.getPath());
        assertThrows(DefinitionException.class, () -> workspace.open(none));
    }

    /**
     * Test the files of a project: data files and auto-tiling rules files named {@code *.autotile}, in name order, a
     * file under two folders listed once, the folders left out.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testFiles(@TempDir Path temp) throws IOException
    {
        final File rules = Projects.write(temp, "levels/ground.autotile", "{\"format\": \"lionengine.autotile\"}");
        final File dust = Projects.write(temp, "particles/dust.json", Projects.DRAG_TWO);
        Projects.write(temp, "target/out.json", Projects.DRAG_TWO);
        Projects.write(temp, ".hidden/out.json", Projects.DRAG_TWO);
        Projects.write(temp, "notes.txt", "text");
        final Workspace workspace = Projects.engine(temp.toFile(), temp.resolve("particles").toFile());

        assertEquals(List.of(temp.toFile().getAbsoluteFile(), temp.resolve("particles").toFile().getAbsoluteFile()),
                     workspace.getFolders());
        assertEquals(2, workspace.getFiles().size());
        assertEquals(rules.getAbsoluteFile(), workspace.getFiles().get(0).file());
        assertEquals("lionengine.autotile", workspace.getFiles().get(0).format());
        assertTrue(workspace.getFiles().get(0).hasProblem());
        assertEquals(dust.getAbsoluteFile(), workspace.getFiles().get(1).file());
        assertEquals(Projects.DUST, workspace.open(dust).getKey().path());
        assertNull(workspace.getFile(temp.resolve("notes.txt").toFile()));
    }

    /**
     * Test the resources of a file (object-editors.md, "Data of the game", ADR-0370): under a resource root, those of
     * the folder of the root, the key of its document found in them; outside any root, those of the folder of the
     * project; a file that is not a data file of the project refused.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testResources(@TempDir Path temp) throws IOException
    {
        final File inRoot = Projects.write(temp, "game/data/" + Projects.DUST, Projects.DRAG_TWO);
        final File outside = Projects.write(temp, "other/dust.json", Projects.DRAG_TWO);
        final File notes = Projects.write(temp, "notes.txt", "text");
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addRoot("game/data");
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));

        final Resources root = workspace.getResources(inRoot);
        final Resources project = workspace.getResources(outside);

        assertTrue(root.exists(workspace.open(inRoot).getKey()));
        assertTrue(root.exists(new ResourceKey(Projects.DUST)));
        assertFalse(root.exists(new ResourceKey("other/dust.json")));
        assertTrue(project.exists(new ResourceKey("other/dust.json")));
        assertTrue(project.exists(new ResourceKey("game/data/" + Projects.DUST)));
        assertThrows(IllegalArgumentException.class, () -> workspace.getResources(notes));
        assertThrows(IllegalArgumentException.class, () -> workspace.getResources(null));
    }

    /**
     * Test that save all saves the changed documents only, and that a closed document is dropped.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveAllAndClose(@TempDir Path temp) throws IOException
    {
        final File first = Projects.write(temp, "a.json", Projects.DRAG_TWO);
        final File second = Projects.write(temp, "b.json", Projects.DRAG_TWO);
        final Workspace workspace = Projects.engine(temp.toFile());
        workspace.open(first);
        workspace.open(second);
        workspace.apply(second, Projects.drag(NEW_DRAG));

        assertEquals(1, workspace.saveAll());

        assertEquals(Projects.DRAG_TWO, Files.readString(first.toPath(), StandardCharsets.UTF_8));
        assertTrue(Files.readString(second.toPath(), StandardCharsets.UTF_8).contains("\"drag\": 6"));
        assertEquals(0, workspace.saveAll());
        assertEquals(List.of(first.getAbsoluteFile(), second.getAbsoluteFile()), workspace.getOpened());

        workspace.close(first);

        assertNull(workspace.getDocument(first));
        assertEquals(List.of(second.getAbsoluteFile()), workspace.getOpened());
        assertThrows(IllegalStateException.class, () -> workspace.save(first));
        assertThrows(IllegalStateException.class, () -> workspace.close(first));
    }

    /**
     * Test the arguments refused.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testArguments(@TempDir Path temp) throws IOException
    {
        final File file = Projects.write(temp, "a.json", Projects.DRAG_TWO);
        final File folder = temp.toFile();
        final EditorRegistry registry = new EditorRegistry();
        final List<File> folders = List.of(folder);
        final List<File> empty = List.of();
        final List<File> notFolder = List.of(file);
        final Workspace workspace = new Workspace(registry, folders);
        final File other = temp.resolve("other.json").toFile();

        assertThrows(IllegalArgumentException.class, () -> new Workspace(null, folders));
        assertThrows(IllegalArgumentException.class, () -> new Workspace(registry, null));
        assertThrows(IllegalArgumentException.class, () -> new Workspace(registry, empty));
        assertThrows(IllegalArgumentException.class, () -> new Workspace(registry, notFolder));
        assertThrows(IllegalArgumentException.class, () -> workspace.getFile(null));
        assertThrows(IllegalArgumentException.class, () -> workspace.open(other));
        assertThrows(IllegalArgumentException.class, () -> workspace.addListener(null));
        assertThrows(IllegalStateException.class, () -> workspace.isChanged(file));
        assertThrows(IllegalStateException.class, () -> workspace.undo(file));
    }

    /**
     * Test a listener removing itself while a change is delivered: nothing is thrown, the listeners after it get the
     * change, and it gets no later one (ADR-0469).
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testListenerRemovedWhileNotified(@TempDir Path temp) throws IOException
    {
        final File file = Projects.write(temp, "a.json", Projects.DRAG_TWO);
        final Workspace workspace = Projects.engine(temp.toFile());
        final Projects.Recorder first = new Projects.Recorder();
        final Projects.Recorder last = new Projects.Recorder();
        workspace.addListener(new WorkspaceListener()
        {
            @Override
            public void notifyWorkspaceChanged(WorkspaceChange change, File changed)
            {
                first.notifyWorkspaceChanged(change, changed);
                workspace.removeListener(this);
            }
        });
        workspace.addListener(last);

        workspace.open(file);
        workspace.close(file);

        assertEquals(List.of("OPENED a.json"), first.getChanges());
        assertEquals(List.of("OPENED a.json", "CLOSED a.json"), last.getChanges());
    }

    /**
     * Test the resources of a view: they give a document as it is at each reading, those of a playtest as it was when
     * they were asked, both the file once it is closed or for another file (ADR-0480).
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testLiveResources(@TempDir Path folder) throws IOException
    {
        final File dust = Projects.write(folder, "dust.json", Projects.DRAG_TWO);
        final Workspace workspace = Projects.engine(folder.toFile());
        final Resources live = workspace.getLiveResources(dust);
        final Resources edited = workspace.getEditedResources(dust);
        workspace.open(dust);
        workspace.apply(dust, Projects.drag(5L));

        assertEquals(5L, drag(live));
        assertEquals(2L, drag(edited));
        assertEquals(5L, drag(workspace.getEditedResources(dust)));
        assertFalse(live.exists(new ResourceKey("other.json")));
        workspace.close(dust);
        assertEquals(2L, drag(live));
        final File missing = folder.resolve("other.json").toFile();
        assertThrows(IllegalArgumentException.class, () -> workspace.getLiveResources(missing));
    }

    /**
     * Reads the drag of the dust.
     *
     * @param resources The resources.
     * @return The drag.
     */
    private static long drag(Resources resources)
    {
        return resources.readJson(new ResourceKey("dust.json"), new JsonReader()).asObject().get("drag").asLong();
    }
}
