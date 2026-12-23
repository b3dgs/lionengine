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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.text.BadLocationException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.ProjectFile;

/**
 * Test the {@link EditorShell} without a display (desktop-editor.md, "The window" and "Tests", ADR-0363): the project
 * in the tree and the problems, a document in a tab, undo, redo and save, a refused file shown as text, the questions
 * on closing, the files changed on the disk and the journal.
 */
final class EditorShellTest
{
    /** The precision of the drag read. */
    private static final double PRECISION = 0.0;

    /**
     * Finds a component by its name in a tree of components.
     *
     * @param component The root.
     * @param type The type of the component.
     * @param <T> The type of the component.
     * @return The first component of the type, {@code null} if none.
     */
    static <T extends Component> T find(Component component, Class<T> type)
    {
        T found = null;
        if (type.isInstance(component))
        {
            found = type.cast(component);
        }
        else if (component instanceof final Container container)
        {
            for (int i = 0; i < container.getComponentCount() && found == null; i++)
            {
                found = find(container.getComponent(i), type);
            }
        }
        return found;
    }

    /**
     * Returns the texts of the labels of a component.
     *
     * @param component The component.
     * @return The texts, in order, one per line.
     */
    static String getLabels(Component component)
    {
        final StringBuilder text = new StringBuilder();
        if (component instanceof final JLabel label)
        {
            text.append(label.getText()).append('\n');
        }
        else if (component instanceof final Container container)
        {
            for (int i = 0; i < container.getComponentCount(); i++)
            {
                text.append(getLabels(container.getComponent(i)));
            }
        }
        return text.toString();
    }

    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The editor's state. */
    private final EditorState state = new EditorState();
    /** The shell. */
    private final EditorShell shell = new EditorShell(Projects.engine(), state, dialogs);

    /**
     * Closes the views of the tabs of a particle file.
     */
    @AfterEach
    void closeViews()
    {
        shell.closeViews();
    }

    /**
     * Returns the drag shown by the inspector of a particle file.
     *
     * @param file The particle file shown.
     * @return The value of the spinner of its drag.
     */
    private double getDrag(File file)
    {
        final Component drag = KindsFile.find(shell.getTabs().getContent(file), "/drag");
        return ((Number) ((JSpinner) drag).getValue()).doubleValue();
    }

    /**
     * Test the project: its files in the tree with their format and the mark of a problem, the problems with their
     * line, and the recent projects.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testProject(@TempDir Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        final int[] changes = new int[1];
        shell.setChanged(() -> changes[0]++);

        assertTrue(shell.openProject(List.of(temp.toFile())));

        final String name = temp.toFile().getName();
        assertEquals(name + "\n"
                     + "  hero.json (lionengine.sheet)\n"
                     + "  hero.png.provenance.json (lionengine.provenance)\n"
                     + "  objects\n"
                     + "    ball.json (lionengine.object)\n"
                     + "    crate.json (lionengine.object)\n"
                     + "    hero.json (lionengine.object)\n"
                     + "    provenance.json (lionengine.provenance)\n"
                     + "    wedge.json (lionengine.object)\n"
                     + "  particles\n"
                     + "    broken.json (lionengine.particles) - invalid\n"
                     + "    dust.json (lionengine.particles)\n"
                     + "    provenance.json (lionengine.provenance)\n"
                     + "  provenance.json (lionengine.provenance)\n",
                     shell.getTree().getText());
        assertEquals("a.json (" + ProjectTree.NO_FORMAT + ")", ProjectTree.getLabel(new ProjectFile(new File("a.json"),
                                                                                                    null,
                                                                                                    null)));
        assertEquals(1, shell.getProblems().getTable().getRowCount());
        assertEquals(name + "/particles/broken.json", shell.getProblems().getTable().getValueAt(0, 0));
        assertEquals(Integer.toString(Projects.BROKEN_LINE), shell.getProblems().getTable().getValueAt(0, 1));
        assertEquals(List.of(List.of(temp.toFile().getAbsoluteFile().toPath().normalize().toFile())),
                     state.getRecent());
        assertTrue(changes[0] > 0);
        assertTrue(shell.getContent().isVisible());
    }

    /**
     * Test a project that cannot be opened: the error is shown and nothing is opened.
     *
     * @param temp A folder.
     */
    @Test
    void testProjectRefused(@TempDir Path temp)
    {
        assertFalse(shell.openProject(List.of(temp.resolve("missing").toFile())));
        assertNull(shell.getWorkspace());
        assertEquals(1, dialogs.getCalls().size());
        assertTrue(dialogs.getCalls().get(0).startsWith("error Not a folder"));
        assertFalse(shell.openProject(List.of()));
        dialogs.setFolders(List.of());
        shell.chooseProject();
        assertNull(shell.getWorkspace());
    }

    /**
     * Test a document: opened in a tab with its inspector, changed, undone, redone and saved, the tab marked while it
     * is changed; the engine reads the saved file.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testDocument(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        dialogs.setFolders(List.of(temp.toFile()));
        shell.chooseProject();
        assertTrue(shell.getTree().open(dust));
        shell.openFile(dust);

        assertEquals(List.of(dust), shell.getTabs().getFiles());
        assertEquals(dust, shell.getTabs().getShown());
        assertEquals("dust.json", shell.getTabs().getTitle(dust));
        assertEquals(4.0, getDrag(dust), PRECISION);
        assertFalse(shell.canUndo());
        assertFalse(shell.canSave());

        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));
        assertEquals("*dust.json", shell.getTabs().getTitle(dust));
        assertEquals(6.0, getDrag(dust), PRECISION);
        assertTrue(shell.canSave());
        assertTrue(shell.hasChanges());

        shell.undo();
        assertEquals("dust.json", shell.getTabs().getTitle(dust));
        assertFalse(shell.canUndo());
        assertTrue(shell.canRedo());
        shell.redo();
        assertFalse(shell.canRedo());
        assertTrue(shell.save());

        final EditDocument document = shell.getWorkspace().getDocument(dust);
        assertEquals("dust.json", shell.getTabs().getTitle(dust));
        assertEquals(Projects.NEW_DRAG, document.getRoot().get("drag").asLong());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), PRECISION);
        assertFalse(shell.hasChanges());
        assertEquals(List.of("folders"), dialogs.getCalls());
    }

    /**
     * Test a file the engine reader refuses: shown read-only as text at the line of its problem, from the problems.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     * @throws BadLocationException If the line is not in the text.
     */
    @Test
    void testRefusedFileAsText(@TempDir Path temp) throws IOException, BadLocationException
    {
        Projects.copyExamples(temp);
        final File broken = Projects.getFile(temp, Projects.BROKEN);
        shell.openProject(List.of(temp.toFile()));

        shell.getProblems().open(0);
        shell.getProblems().open(1);

        assertEquals(List.of(broken), shell.getTabs().getFiles());
        final JTextArea text = find(shell.getTabs().getContent(broken), JTextArea.class);
        assertFalse(text.isEditable());
        assertEquals(text.getLineStartOffset(Projects.BROKEN_LINE - 1), text.getCaretPosition());
        assertNull(shell.getWorkspace().getDocument(broken));
        assertFalse(shell.canUndo());
        assertFalse(shell.canRedo());
        assertFalse(shell.canSave());

        shell.openFile(broken);
        assertEquals(1, shell.getTabs().getFiles().size());
        shell.closeShown();
        assertEquals(List.of(), shell.getTabs().getFiles());
        shell.closeShown();
    }

    /**
     * Test the question on closing a changed document: cancel keeps it, save saves and closes it, discard drops its
     * changes.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testCloseChanged(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));

        shell.close(dust);
        assertEquals(List.of(dust), shell.getTabs().getFiles());

        dialogs.setSave(Answer.SAVE);
        shell.closeShown();
        assertEquals(List.of(), shell.getTabs().getFiles());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), PRECISION);

        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.OLD_DRAG));
        dialogs.setSave(Answer.DISCARD);
        shell.close(dust);
        assertEquals(List.of(), shell.getTabs().getFiles());
        assertEquals(List.of(), shell.getWorkspace().getOpened());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), PRECISION);
        assertEquals(List.of("save dust.json", "save dust.json", "save dust.json"), dialogs.getCalls());
    }

    /**
     * Test the question on closing the project or the window: cancel stops, save saves every changed document,
     * discard goes on.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testAskClose(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        assertTrue(shell.askClose());
        assertTrue(shell.saveAll());
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));

        assertFalse(shell.askClose());
        assertFalse(shell.openProject(List.of(temp.toFile())));
        dialogs.setSave(Answer.SAVE);
        assertTrue(shell.askClose());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), PRECISION);

        shell.getWorkspace().apply(dust, Projects.drag(Projects.OLD_DRAG));
        dialogs.setSave(Answer.DISCARD);
        assertTrue(shell.openProject(List.of(temp.toFile())));
        assertEquals(List.of(), shell.getTabs().getFiles());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), PRECISION);
        assertEquals(List.of("save " + EditorShell.CHANGED_DOCUMENTS,
                             "save " + EditorShell.CHANGED_DOCUMENTS,
                             "save " + EditorShell.CHANGED_DOCUMENTS,
                             "save " + EditorShell.CHANGED_DOCUMENTS),
                     dialogs.getCalls());
    }

    /**
     * Test the files changed on the disk: an unchanged document is opened again silently, a changed one after the
     * question, kept when the answer is no.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or written.
     */
    @Test
    void testCheckDisk(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        shell.checkDisk();
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        final String text = Files.readString(dust.toPath(), StandardCharsets.UTF_8);

        Files.writeString(dust.toPath(), text.replace("\"drag\": 4", "\"drag\": 5"), StandardCharsets.UTF_8);
        shell.checkDisk();
        assertEquals(5.0, getDrag(dust), PRECISION);

        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));
        Files.writeString(dust.toPath(), text.replace("\"drag\": 4", "\"drag\": 3"), StandardCharsets.UTF_8);
        shell.checkDisk();
        assertEquals(Projects.NEW_DRAG, shell.getWorkspace().getDocument(dust).getRoot().get("drag").asLong());

        Files.writeString(dust.toPath(), text.replace("\"drag\": 4", "\"drag\": 2"), StandardCharsets.UTF_8);
        dialogs.setReload(true);
        shell.checkDisk();
        assertEquals(2L, shell.getWorkspace().getDocument(dust).getRoot().get("drag").asLong());
        assertEquals("dust.json", shell.getTabs().getTitle(dust));
        assertEquals(List.of("reload dust.json", "reload dust.json"), dialogs.getCalls());
    }

    /**
     * Test the journal exported to the file chosen, nothing written when cancelled.
     *
     * @param temp The copy of the project and the journal.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testExportJournal(@TempDir Path temp) throws IOException
    {
        final Path project = temp.resolve("project");
        final File dust = Projects.copyExamples(project);
        final File journal = temp.resolve("session.json").toFile();
        shell.exportJournal();
        shell.openProject(List.of(project.toFile()));
        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));

        shell.exportJournal();
        assertFalse(journal.exists());
        dialogs.setJournal(journal);
        shell.exportJournal();

        assertTrue(Files.readString(journal.toPath(), StandardCharsets.UTF_8).contains("particles/dust.json"));
        dialogs.setJournal(temp.resolve("missing").resolve("session.json").toFile());
        shell.exportJournal();
        assertEquals(List.of("journal", "journal", "journal"), dialogs.getCalls().subList(0, 3));
        assertTrue(dialogs.getCalls().get(3).startsWith("error "));
    }

    /**
     * Test the panels shown and hidden, and the layout kept in the editor's state.
     */
    @Test
    void testPanels()
    {
        final JTree tree = shell.getTree().getComponent();
        shell.setPanels(false, true);

        assertFalse(tree.isVisible());
        assertTrue(shell.getProblems().getComponent().isVisible());
        assertFalse(state.isTreeShown());
        assertTrue(state.isProblemsShown());
        assertEquals(EditorState.DEFAULT_TREE_DIVIDER, state.getTreeDivider());

        shell.setPanels(true, false);
        assertTrue(tree.isVisible());
        assertFalse(shell.getProblems().getComponent().isVisible());
        shell.storeLayout();
        assertEquals(EditorState.DEFAULT_PROBLEMS_DIVIDER, state.getProblemsDivider());
    }

    /**
     * Test the inspector of a document in its tab: a change of its spinner posted through the workspace, the tab
     * marked and the rows shown again after an undo of the shell.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testInspector(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        shell.addInspector("unused", (model, row) -> new JLabel());
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        final InspectorPanel inspector = TabContents.getInspector(shell.getTabs().getContent(dust));

        ((JSpinner) KindsFile.find(inspector.getComponent(), "/drag")).setValue(Double.valueOf(5.0));

        assertEquals("*dust.json", shell.getTabs().getTitle(dust));
        assertEquals(5.0, getDrag(dust), PRECISION);
        assertTrue(shell.canUndo());
        shell.undo();
        assertEquals(4.0, getDrag(dust), PRECISION);
        assertEquals(inspector, TabContents.getInspector(shell.getTabs().getContent(dust)));
    }

    /**
     * Test saving a document whose file changed on the disk while the window kept the focus: the question is asked
     * first; the version of the disk taken is not a save, the document kept is written over it (ADR-0469).
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be read or written.
     */
    @Test
    void testSaveConflict(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        final String text = Files.readString(dust.toPath(), StandardCharsets.UTF_8);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));
        Files.writeString(dust.toPath(), text.replace("\"drag\": 4", "\"drag\": 5"), StandardCharsets.UTF_8);
        dialogs.setReload(true);

        assertFalse(shell.save());

        assertEquals(5.0, getDrag(dust), PRECISION);
        assertEquals(5.0, Projects.readDrag(temp), PRECISION);

        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));
        Files.writeString(dust.toPath(), text.replace("\"drag\": 4", "\"drag\": 3"), StandardCharsets.UTF_8);
        dialogs.setReload(false);

        assertTrue(shell.saveAll());

        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), PRECISION);
        assertFalse(shell.hasChanges());
        assertEquals(List.of("reload dust.json", "reload dust.json"), dialogs.getCalls());
    }
}
