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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JMenuItem;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test the {@link EditorMenus} without a display (desktop-editor.md, "The window" and "Tests", ADR-0363): the keys, the
 * items enabled from the shell, the items run, the recent projects, the theme and the panels.
 */
final class EditorMenusTest
{
    /** The menu shortcut key of the test. */
    private static final int MASK = InputEvent.CTRL_DOWN_MASK;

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
    /** The themes chosen. */
    private final List<String> themes = new ArrayList<>();
    /** The quits asked. */
    private final int[] quits = new int[1];

    /**
     * Creates the menus of the shell.
     *
     * @param mac {@code true} for the keys of macOS.
     * @return The menus, updated after each change of the shell.
     */
    private EditorMenus create(boolean mac)
    {
        final EditorMenus menus = new EditorMenus(shell, MASK, mac, () -> quits[0]++, themes::add);
        shell.setChanged(menus::update);
        return menus;
    }

    /**
     * Test the menus and the keys of the system.
     */
    @Test
    void testKeys()
    {
        final EditorMenus menus = create(false);

        assertEquals(List.of("File", "Edit", "View", "Game", "Help"),
                     List.of(menus.getBar().getMenu(0).getText(),
                             menus.getBar().getMenu(1).getText(),
                             menus.getBar().getMenu(2).getText(),
                             menus.getBar().getMenu(3).getText(),
                             menus.getBar().getMenu(4).getText()));
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_O, MASK), getKey(menus, EditorMenus.OPEN));
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_S, MASK), getKey(menus, EditorMenus.SAVE));
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_S, MASK | InputEvent.SHIFT_DOWN_MASK),
                     getKey(menus, EditorMenus.SAVE_ALL));
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_Z, MASK), getKey(menus, EditorMenus.UNDO));
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_Y, MASK), getKey(menus, EditorMenus.REDO));
        assertEquals(KeyStroke.getKeyStroke(KeyEvent.VK_Z, MASK | InputEvent.SHIFT_DOWN_MASK),
                     getKey(create(true), EditorMenus.REDO));
        assertFalse(menus.getItem(EditorMenus.SAVE).isEnabled());
        assertFalse(menus.getItem(EditorMenus.JOURNAL).isEnabled());
        assertFalse(menus.getRecent().isEnabled());
        assertTrue(menus.getItem(EditorState.LIGHT).isSelected());
    }

    /**
     * Test the items run on a document: enabled from the shell, undo, redo and save, the recent projects.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testDocument(@TempDir Path temp) throws IOException
    {
        final EditorMenus menus = create(false);
        final File dust = Projects.copyExamples(temp);
        dialogs.setFolders(List.of(temp.toFile()));
        menus.getItem(EditorMenus.OPEN).doClick(0);
        shell.openFile(dust);
        shell.getWorkspace().apply(dust, Projects.drag(Projects.NEW_DRAG));

        assertTrue(menus.getItem(EditorMenus.SAVE).isEnabled());
        assertTrue(menus.getItem(EditorMenus.SAVE_ALL).isEnabled());
        assertTrue(menus.getItem(EditorMenus.UNDO).isEnabled());
        assertFalse(menus.getItem(EditorMenus.REDO).isEnabled());
        assertTrue(menus.getItem(EditorMenus.JOURNAL).isEnabled());
        assertTrue(menus.getItem(EditorMenus.CLOSE).isEnabled());
        assertEquals(1, menus.getRecent().getItemCount());
        assertEquals(temp.toFile().getName(), menus.getRecent().getItem(0).getText());

        menus.getItem(EditorMenus.UNDO).doClick(0);
        assertFalse(menus.getItem(EditorMenus.UNDO).isEnabled());
        assertTrue(menus.getItem(EditorMenus.REDO).isEnabled());
        menus.getItem(EditorMenus.REDO).doClick(0);
        menus.getItem(EditorMenus.SAVE).doClick(0);
        assertFalse(menus.getItem(EditorMenus.SAVE).isEnabled());
        assertEquals(Projects.NEW_DRAG, Projects.readDrag(temp), 0.0);

        shell.getWorkspace().apply(dust, Projects.drag(Projects.OLD_DRAG));
        menus.getItem(EditorMenus.SAVE_ALL).doClick(0);
        assertEquals(Projects.OLD_DRAG, Projects.readDrag(temp), 0.0);
        menus.getItem(EditorMenus.JOURNAL).doClick(0);
        menus.getItem(EditorMenus.CLOSE).doClick(0);
        assertEquals(List.of(), shell.getTabs().getFiles());
        menus.getRecent().getItem(0).doClick(0);
        menus.getItem(EditorMenus.ABOUT_ITEM).doClick(0);
        menus.getItem(EditorMenus.QUIT).doClick(0);

        assertEquals(1, quits[0]);
        assertEquals(List.of("folders", "journal", "about"), dialogs.getCalls());
    }

    /**
     * Test the theme and the panels chosen.
     */
    @Test
    void testView()
    {
        final EditorMenus menus = create(false);

        menus.getItem(EditorState.DARK).doClick(0);
        menus.getItem(EditorState.LIGHT).doClick(0);
        menus.getItem(EditorMenus.TREE).doClick(0);
        assertFalse(state.isTreeShown());
        menus.getItem(EditorMenus.PROBLEMS).doClick(0);
        assertFalse(state.isProblemsShown());
        menus.getItem(EditorMenus.TREE).doClick(0);

        assertTrue(state.isTreeShown());
        assertEquals(List.of(EditorState.DARK, EditorState.LIGHT), themes);
        assertEquals("a, b", EditorMenus.getLabel(List.of(new File("a"), new File("b"))));
    }

    /**
     * Returns the key of an item.
     *
     * @param menus The menus.
     * @param name The name of the item.
     * @return The key.
     */
    private static KeyStroke getKey(EditorMenus menus, String name)
    {
        return ((JMenuItem) menus.getItem(name)).getAccelerator();
    }
}
