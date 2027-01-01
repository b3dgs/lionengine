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

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.FormatKind;

/**
 * Tests what surrounds the documents of the window (desktop-editor.md, "The window"): the tool bar, the status bar, the
 * welcome page, the theme, the size of the texts and the keys. Headless.
 */
final class EditorChromeTest
{
    /** The name of the control key, which macOS writes as a sign. */
    private static final String CONTROL = InputEvent.getModifiersExText(InputEvent.CTRL_DOWN_MASK);
    /** The dialogs. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The state. */
    private final EditorState state = new EditorState();
    /** The shell. */
    private final EditorShell shell = new EditorShell(Projects.engine(), state, dialogs);
    /** The themes chosen. */
    private final List<String> themes = new ArrayList<>();
    /** The menus. */
    private final EditorMenus menus = new EditorMenus(shell, InputEvent.CTRL_DOWN_MASK, false, () ->
    {
        // Nothing to quit
    }, themes::add);

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Test the tool bar: the buttons follow the items of the menus, their tool tips tell the keys.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testToolBar(@TempDir Path temp) throws IOException
    {
        final EditorToolBar bar = new EditorToolBar(menus);
        shell.setChanged(() ->
        {
            menus.update();
            bar.update();
        });
        final JButton save = bar.getButton(EditorMenus.SAVE);
        assertFalse(save.isEnabled());
        assertEquals("Save (" + CONTROL + "+S)", save.getToolTipText());
        assertEquals("Save (" + CONTROL + "+S)", save.getAccessibleContext().getAccessibleName());

        final File dust = Projects.copyExamples(temp);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));
        assertTrue(save.isEnabled());
        save.doClick(0);

        assertFalse(save.isEnabled());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), 0.0);
        bar.getButton(EditorMenus.THEME).doClick(0);
        assertEquals(List.of(EditorState.DARK), themes);
        assertEquals("F1", EditorToolBar.getText(KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0)));
    }

    /**
     * Test the keys told by the help: those of the menus, then those of the views.
     */
    @Test
    void testKeys()
    {
        menus.getItem(EditorMenus.KEYS).doClick(0);

        final String keys = dialogs.getCalls().get(0);
        assertTrue(keys.contains(CONTROL + "+S  Save"), keys);
        assertTrue(keys.contains("zooms with " + CONTROL), keys);
    }

    /**
     * Test the size of the texts chosen in the menu, kept by the state.
     */
    @Test
    void testTextSize()
    {
        final int large = EditorState.TEXT_SIZES.get(1).intValue();
        try
        {
            menus.getItem(EditorMenus.TEXT_SIZE + large).doClick(0);
            assertEquals(large, state.getTextSize());
        }
        finally
        {
            Themes.setTextSize(EditorState.TEXT_SIZES.get(0).intValue());
        }
        state.setTextSize(1);
        assertEquals(EditorState.TEXT_SIZES.get(0).intValue(), state.getTextSize());
    }

    /**
     * Test the status bar: the number of problems, which shows and hides them, and the path of the document.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testStatus(@TempDir Path temp) throws IOException
    {
        final StatusBar status = shell.getLayout().getStatus();
        assertEquals(StatusBar.NO_PROBLEM, status.getProblems());

        final File dust = Projects.copyExamples(temp);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);

        assertEquals("1 problem", status.getProblems());
        final String path = temp.toFile().getName() + "/" + Projects.DUST;
        assertTrue(EditorShellTest.getLabels(status.getComponent()).contains(path));
        ((JButton) KindsFile.find(status.getComponent(), StatusBar.NAME_PROBLEMS)).doClick(0);
        assertTrue(state.isProblemsShown());
        status.setProblems(2);
        assertEquals("2 problems", status.getProblems());
    }

    /**
     * Test the welcome page: the recent projects first, then the kinds of the files of the project, which filter them.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testWelcome(@TempDir Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        final WelcomePage page = new WelcomePage();
        final List<Object> calls = new ArrayList<>();
        final List<File> folders = List.of(temp.toFile());
        page.showProjects(List.of(folders, List.of(new File("a"), new File("b"))),
                          () -> calls.add("open"),
                          calls::add);
        ((JButton) KindsFile.find(page.getComponent(), WelcomePage.NAME_OPEN)).doClick(0);
        ((JButton) KindsFile.find(page.getComponent(), WelcomePage.NAME_RECENT + 0)).doClick(0);
        assertEquals(List.of("open", folders), calls);
        assertEquals("a...", ((JButton) KindsFile.find(page.getComponent(), WelcomePage.NAME_RECENT + 1)).getText());

        shell.openProject(folders);
        final String name = WelcomePage.NAME_KIND + FormatKind.OBJECT.name();
        assertNull(KindsFile.find(shell.getLayout().getComponent(), WelcomePage.NAME_KIND + FormatKind.TECHNICAL.name()));
        ((JButton) KindsFile.find(shell.getLayout().getComponent(), name)).doClick(0);
        assertFalse(state.getHiddenKinds().contains(FormatKind.OBJECT));
        assertTrue(state.getHiddenKinds().contains(FormatKind.SPRITE));
    }

    /**
     * Test the rows of the inspector: as wide as their scroll pane, the focus kept by its name.
     */
    @Test
    void testRows()
    {
        final RowsPanel rows = new RowsPanel();
        rows.setPreferredSize(new Dimension(100, 200));
        final Rectangle view = new Rectangle(0, 0, 50, 60);

        assertTrue(rows.getScrollableTracksViewportWidth());
        assertFalse(rows.getScrollableTracksViewportHeight());
        assertTrue(rows.getScrollableUnitIncrement(view, 1, 1) > 0);
        assertTrue(rows.getScrollableBlockIncrement(view, 1, 1) > rows.getScrollableUnitIncrement(view, 1, 1));
        assertEquals(200, rows.getPreferredScrollableViewportSize().height);
        assertNull(rows.getFocused());
        rows.add(new JTextField());
        rows.focus("none");
        assertNull(rows.getFocused());
        assertNotNull(rows.getComponent(0));
    }

    /**
     * Test the first place of the side of a tab, then its width kept when the tab grows.
     */
    @Test
    void testSideSplit()
    {
        final SideSplit split = new SideSplit(new JPanel(), new JPanel());
        split.setSize(1200, 600);
        split.doLayout();
        final int side = split.getRightComponent().getWidth();

        assertTrue(side > 0 && side <= 600, () -> String.valueOf(side));
        final Graphics2D graphics = new BufferedImage(1200, 600, BufferedImage.TYPE_INT_ARGB).createGraphics();
        split.paint(graphics);
        graphics.dispose();
        split.setSize(1500, 600);
        split.doLayout();
        assertEquals(side, split.getRightComponent().getWidth());
    }
}
