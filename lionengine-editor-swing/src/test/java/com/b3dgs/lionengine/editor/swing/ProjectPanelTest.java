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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Tests the project panel and what finds a file: {@link ProjectPanel}, {@link KindsMenu}, {@link QuickOpen},
 * {@link SearchWords}, {@link FileNames}.
 */
final class ProjectPanelTest
{
    /** The files opened. */
    private final List<File> opened = new ArrayList<>();
    /** The state. */
    private final EditorState state = new EditorState();
    /** The pictures. */
    private final Thumbnails thumbnails = new Thumbnails(state);
    /** The panel. */
    private final ProjectPanel panel = new ProjectPanel(state, thumbnails, opened::add).bind();
    /** The folder of the project. */
    @TempDir
    private Path temp;
    /** The project. */
    private Workspace workspace;

    /**
     * Returns the item of a menu.
     *
     * @param menu The menu.
     * @param name The name of the item.
     * @return The item.
     */
    private static JMenuItem getItem(JPopupMenu menu, String name)
    {
        return (JMenuItem) KindsFile.find(menu, name);
    }

    /**
     * Opens the project.
     *
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open() throws IOException
    {
        Projects.copyExamples(temp);
        workspace = new Workspace(Projects.engine(), List.of(temp.toFile()));
        thumbnails.setExecutor(task ->
        {
            // No picture
        });
        panel.setProject(workspace);
    }

    /**
     * Returns the names of the files shown, without the folders.
     *
     * @return The names, in order.
     */
    private List<String> getShown()
    {
        return panel.getTree().getText().lines().map(String::strip).toList();
    }

    /**
     * Test the files shown first, without the technical ones, and the count.
     */
    @Test
    void testFirst()
    {
        assertFalse(getShown().contains("provenance"));
        assertEquals("7 files, 4 hidden by the filter", panel.getCount());
        assertNull(panel.getTree().getSelected());
    }

    /**
     * Test the search: by a part of the name, of the folder or of the name of the format, every match unfolded.
     */
    @Test
    void testSearch()
    {
        panel.getSearch().setText("DUST");
        assertEquals("1 file, 10 hidden by the filter", panel.getCount());
        assertTrue(getShown().contains("dust"));

        panel.getSearch().setText("objects wed");
        assertTrue(getShown().contains("wedge"));

        panel.getSearch().setText("sprite sheet");
        assertEquals(List.of(temp.toFile().getName(), "hero"), getShown());

        panel.getSearch().setText("nothing at all");
        assertEquals("0 files, 11 hidden by the filter", panel.getCount());
        panel.getSearch().setText("");
        assertEquals("7 files, 4 hidden by the filter", panel.getCount());
    }

    /**
     * Test the kinds: hidden and shown by the menu, one alone, then the default; a file with a problem always shown.
     */
    @Test
    void testKinds()
    {
        final JPopupMenu menu = KindsMenu.create(panel, state);
        final JMenuItem objects = getItem(menu, FormatKind.OBJECT.name());
        assertEquals("Objects (4)", objects.getText());
        assertTrue(objects.isSelected());

        objects.doClick(0);
        assertFalse(getShown().contains("wedge"));
        assertTrue(state.getHiddenKinds().contains(FormatKind.OBJECT));

        panel.showKind(FormatKind.OBJECT);
        assertTrue(getShown().contains("wedge"));
        assertFalse(getShown().contains("dust"));
        assertTrue(getShown().contains("broken"));

        getItem(menu, KindsMenu.DEFAULT).doClick(0);
        assertEquals("7 files, 4 hidden by the filter", panel.getCount());
        assertEquals(4, panel.countKinds().get(FormatKind.OBJECT).intValue());
        assertTrue(KindsMenu.count(null).isEmpty());
    }

    /**
     * Test the files grouped by kind.
     */
    @Test
    void testGroup()
    {
        ((JToggleButton) KindsFile.find(panel.getComponent(), ProjectPanel.NAME_GROUP)).doClick(0);

        assertTrue(state.isGrouped());
        assertEquals("""
            Sprites (1)
              hero
            Objects (4)
              ball
              crate
              hero
              wedge
            Effects (2)
              broken
              dust
            """, panel.getTree().getText());
    }

    /**
     * Test the folders: folded and unfolded together, those of a folder alone joined in one line.
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testFolders() throws IOException
    {
        panel.getTree().collapseAll();
        assertEquals(1, panel.getTree().getComponent().getRowCount());
        panel.getTree().expandAll();
        assertTrue(panel.getTree().getComponent().getRowCount() > 1);

        final Path deep = Files.createDirectories(temp.resolve("a/b/c"));
        Files.copy(temp.resolve(Projects.DUST), deep.resolve("smoke.json"));
        workspace.checkDisk();
        panel.setProject(new Workspace(Projects.engine(), List.of(temp.toFile())));
        assertTrue(getShown().contains("a/b/c"), getShown()::toString);
        assertTrue(getShown().contains("smoke"));
    }

    /**
     * Test the drawing of an entry: its tool tip tells the path, the format and the problem.
     */
    @Test
    void testCells()
    {
        final TreeCells cells = new TreeCells(file -> null, file -> "a <b>");
        final ProjectFile broken = workspace.getFile(Projects.getFile(temp, Projects.BROKEN));
        final TreeEntry entry = new TreeEntry(broken.file(), FormatKind.EFFECT, broken, "broken");
        final var tree = panel.getTree().getComponent();
        final var node = new DefaultMutableTreeNode(entry);

        final JLabel label = (JLabel) cells.getTreeCellRendererComponent(tree, node, false, false, true, 0, false);

        assertEquals("broken", label.getText());
        assertEquals(EditorIcon.EFFECT, label.getIcon());
        assertEquals("broken, with a problem", label.getAccessibleContext().getAccessibleName());
        assertTrue(label.getToolTipText().contains("a &lt;b>"), label.getToolTipText());
        assertTrue(label.getToolTipText().contains("Below the minimum"), label.getToolTipText());
        assertNull(cells.getTip(TreeEntry.ofKind(FormatKind.TEXT, 2)));
        assertEquals("Texts (2)", TreeEntry.ofKind(FormatKind.TEXT, 2).toString());
    }

    /**
     * Test a file opened by its name: the first match selected, moved by the arrows, chosen with the enter key.
     */
    @Test
    void testQuickOpen()
    {
        final int[] left = new int[1];
        final QuickOpen quick = new QuickOpen(workspace, () -> left[0]++);
        assertEquals(7, quick.getList().getModel().getSize());

        quick.getField().setText("none like this");
        quick.move(1);
        quick.choose();
        assertNull(quick.getChosen());

        quick.getField().setText("obj");
        quick.move(1);
        quick.move(-1);
        quick.move(1);
        quick.choose();
        assertEquals("crate.json", quick.getChosen().getName());
        assertEquals(1, left[0]);
        assertNotNull(quick.getComponent());
        quick.getField().setText("sprite");
        assertEquals("hero.json", quick.getList().getModel().getElementAt(0).file().getName());
        final FileCells cells = new FileCells(workspace);
        final String text = cells.getText(workspace.getFile(quick.getChosen()));
        assertTrue(text.startsWith("crate   -   ") && text.contains("/objects   -   "), text);
    }

    /**
     * Test the names of the files, told apart when two are alike.
     */
    @Test
    void testNames()
    {
        final File hero = Projects.getFile(temp, "objects/hero.json");
        assertEquals("hero", FileNames.getShort(hero));
        assertEquals("a.txt", FileNames.getShort(new File("a.txt")));
        assertEquals("objects/hero", FileNames.getInFolder(hero));
        assertEquals("hero", FileNames.getInFolder(new File("hero.json")));
        assertEquals("objects/hero", FileNames.getUnique(workspace.getFiles(), hero));
        assertEquals("ball", FileNames.getUnique(workspace.getFiles(), Projects.getFile(temp, "objects/ball.json")));
        assertEquals(EditorIcon.OBJECT, FileNames.getIcon(workspace, hero));
        assertNull(FileNames.getIcon(workspace, new File("none.json")));
    }

    /**
     * Test the words searched.
     */
    @Test
    void testWords()
    {
        final SearchWords words = new SearchWords();
        assertFalse(words.isSearching());
        assertTrue(words.matches("anything"));
        assertTrue(words.setText(" Hero  WALK "));
        assertFalse(words.setText("hero walk"));
        assertTrue(words.isSearching());
        assertTrue(words.matches("The walk of the hero"));
        assertFalse(words.matches("The hero"));
    }
}
