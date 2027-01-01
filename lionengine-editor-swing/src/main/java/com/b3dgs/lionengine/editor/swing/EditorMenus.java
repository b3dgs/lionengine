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

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.KeyStroke;

/**
 * The menus of the window (desktop-editor.md, "The window", ADR-0363): File (open a project, recent projects,
 * close, save, save all, export the journal, import a level (ADR-0391), quit), Edit (undo, redo of the document
 * shown), View (the light and the dark theme, the file tree and the problems shown), Help (about, with the FlatLaf
 * notice). Open, close, save, save all, quit, undo and redo have the usual keys of the system, with the menu shortcut
 * key of the toolkit (Ctrl on Linux and Windows, Command on macOS); redo is that key with Shift and Z on macOS, with Y
 * elsewhere.
 */
final class EditorMenus
{
    /** The text of the about box, with the notice of FlatLaf. */
    static final String ABOUT = """
        LionEngine Editor 11.0.0
        Copyright (C) 2013-2026 Byron 3D Games Studio, GPL-3.0-or-later.

        Look and feel: FlatLaf, Copyright (C) 2019-2026 FormDev Software,
        licensed under the Apache License, Version 2.0
        (https://www.apache.org/licenses/LICENSE-2.0).""";
    /** The name of the item opening a project. */
    static final String OPEN = "open";
    /** The name of the item closing the tab shown. */
    static final String CLOSE = "close";
    /** The name of the item saving the document shown. */
    static final String SAVE = "save";
    /** The name of the item saving every changed document. */
    static final String SAVE_ALL = "saveAll";
    /** The name of the item exporting the journal. */
    static final String JOURNAL = "journal";
    /** The name of the item importing a level. */
    static final String IMPORT = "import";
    /** The name of the item importing a level from a picture. */
    static final String IMPORT_PICTURE = "importPicture";
    /** The name of the item showing the stage map. */
    static final String STAGE_MAP = "stageMap";
    /** The name of the item closing the window. */
    static final String QUIT = "quit";
    /** The name of the item undoing. */
    static final String UNDO = "undo";
    /** The name of the item redoing. */
    static final String REDO = "redo";
    /** The name of the item showing the file tree. */
    static final String TREE = "tree";
    /** The name of the item showing the problems. */
    static final String PROBLEMS = "problems";
    /** The name of the item showing the about box. */
    static final String ABOUT_ITEM = "about";
    /** Name of the item that attaches to a game (ADR-0404). */
    static final String ATTACH = "attach";
    /** Name of the item that searches the games of the local network. */
    static final String SEARCH = "search";
    /** Name of the item that detaches from the game. */
    static final String DETACH = "detach";
    /** Name of the item that sends the project's version of the document shown. */
    static final String SEND = "sendProjectVersion";
    /** Name of the item that pauses the game. */
    static final String PAUSE = "pause";
    /** Name of the item that resumes the game. */
    static final String RESUME = "resume";
    /** Name of the item that runs one step of the game. */
    static final String STEP = "step";
    /** The name of the item playing from the cursor. */
    static final String PLAY_FROM = "playFromCursor";
    /** The name of the item finding a file by its name. */
    static final String QUICK_OPEN = "quickOpen";
    /** The name of the item moving to the search field of the project panel. */
    static final String SEARCH_FILES = "searchFiles";
    /** The name of the item switching between the light and the dark theme. */
    static final String THEME = "theme";
    /** The name of the item listing the keys. */
    static final String KEYS = "keys";
    /** Prefix of the names of the items of the sizes of the texts, followed by the percents. */
    static final String TEXT_SIZE = "textSize";
    /** Prefix of the names of the items of the slowdowns, followed by the slowdown. */
    static final String SLOWDOWN = "slowdown";
    /** The icons, by name of item. */
    private static final Map<String, EditorIcon> ICONS = Map.ofEntries(Map.entry(OPEN, EditorIcon.OPEN),
                                                                       Map.entry(CLOSE, EditorIcon.CLOSE),
                                                                       Map.entry(SAVE, EditorIcon.SAVE),
                                                                       Map.entry(SAVE_ALL, EditorIcon.SAVE_ALL),
                                                                       Map.entry(UNDO, EditorIcon.UNDO),
                                                                       Map.entry(REDO, EditorIcon.REDO),
                                                                       Map.entry(QUICK_OPEN, EditorIcon.SEARCH),
                                                                       Map.entry(SEARCH_FILES, EditorIcon.FILTER),
                                                                       Map.entry(STAGE_MAP, EditorIcon.MAP),
                                                                       Map.entry(THEME, EditorIcon.THEME),
                                                                       Map.entry(ATTACH, EditorIcon.LINK),
                                                                       Map.entry(PLAY_FROM, EditorIcon.PLAY_HERE),
                                                                       Map.entry(PAUSE, EditorIcon.PAUSE),
                                                                       Map.entry(RESUME, EditorIcon.PLAY),
                                                                       Map.entry(STEP, EditorIcon.STEP),
                                                                       Map.entry(KEYS, EditorIcon.HELP));
    /** The keys of the views, after those of the menus. */
    private static final String VIEW_KEYS = """

            Over a picture: the wheel changes the zoom
            Over a level: the wheel moves it, sideways with Shift, and zooms with %s; the middle button drags it
            In a level: Delete removes the selection, Escape cancels, a letter takes a tool (its tool tip tells which)
            In the tiles: the arrow keys choose the next tile""";
    /** The separator of the folder names of a recent project. */
    private static final String FOLDERS = ", ";

    /**
     * Returns the label of a recent project.
     *
     * @param project The folders of the project.
     * @return The names of its folders.
     */
    static String getLabel(List<File> project)
    {
        final StringBuilder label = new StringBuilder();
        for (final File folder : project)
        {
            if (!label.isEmpty())
            {
                label.append(FOLDERS);
            }
            label.append(folder.getName());
        }
        return label.toString();
    }

    /** The menu bar. */
    private final JMenuBar bar = new JMenuBar();
    /** The items, by name. */
    private final Map<String, AbstractButton> items = new HashMap<>();
    /** The menu of the recent projects. */
    private final JMenu recent = new JMenu("Recent projects");
    /** The shell. */
    private final EditorShell shell;
    /** The menu shortcut key. */
    private final int mask;

    /**
     * Creates the menus.
     *
     * @param shell The shell (never {@code null}).
     * @param mask The menu shortcut key of the toolkit, as an extended modifier ({@link InputEvent}).
     * @param mac {@code true} on macOS, for the key of redo.
     * @param quit Closes the window after the question on its changes (never {@code null}).
     * @param theme Switches the theme (never {@code null}).
     */
    EditorMenus(EditorShell shell, int mask, boolean mac, Runnable quit, Consumer<String> theme)
    {
        super();
        this.shell = shell;
        this.mask = mask;

        bar.add(createFile(quit));
        bar.add(createEdit(mac));
        bar.add(createView(theme));
        bar.add(createGame());
        final JMenu help = new JMenu("Help");
        help.add(item(KEYS, "Keyboard shortcuts", KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), this::showKeys));
        help.add(item(ABOUT_ITEM, "About", null, () -> shell.getDialogs().showAbout(ABOUT)));
        bar.add(help);
        update();
    }

    /**
     * Updates the menus from the shell: the items enabled, the recent projects, the theme and the panels shown.
     */
    void update()
    {
        final boolean project = shell.getWorkspace() != null;
        items.get(CLOSE).setEnabled(shell.getTabs().getShown() != null);
        items.get(SAVE).setEnabled(shell.canSave());
        items.get(SAVE_ALL).setEnabled(shell.hasChanges());
        items.get(JOURNAL).setEnabled(project);
        items.get(IMPORT).setEnabled(project);
        items.get(IMPORT_PICTURE).setEnabled(project);
        items.get(STAGE_MAP).setEnabled(project);
        items.get(QUICK_OPEN).setEnabled(project);
        items.get(SEARCH_FILES).setEnabled(project);
        items.get(UNDO).setEnabled(shell.canUndo());
        items.get(REDO).setEnabled(shell.canRedo());
        updateGame();
        final EditorState state = shell.getState();
        items.get(state.getTheme()).setSelected(true);
        items.get(TEXT_SIZE + state.getTextSize()).setSelected(true);
        items.get(TREE).setSelected(state.isTreeShown());
        items.get(PROBLEMS).setSelected(state.isProblemsShown());
        recent.removeAll();
        for (final List<File> folders : state.getRecent())
        {
            final JMenuItem item = new JMenuItem(getLabel(folders));
            item.setToolTipText(folders.toString());
            item.addActionListener(event -> shell.openProject(folders));
            recent.add(item);
        }
        recent.setEnabled(recent.getItemCount() > 0);
    }

    /**
     * Returns an item.
     *
     * @param name The name of the item: {@code open}, {@code close}, {@code save}, {@code saveAll}, {@code journal},
     *            {@code import}, {@code importPicture}, {@code stageMap}, {@code quit}, {@code undo}, {@code redo},
     *            {@code light}, {@code dark}, {@code tree}, {@code problems} or {@code about}.
     * @return The item.
     */
    AbstractButton getItem(String name)
    {
        return items.get(name);
    }

    /**
     * Returns the key of an item.
     *
     * @param name The name of the item.
     * @return The key, {@code null} for none.
     */
    KeyStroke getKey(String name)
    {
        return items.get(name) instanceof final JMenuItem item ? item.getAccelerator() : null;
    }

    /**
     * Returns the menu of the recent projects.
     *
     * @return The menu.
     */
    JMenu getRecent()
    {
        return recent;
    }

    /**
     * Returns the menu bar.
     *
     * @return The menu bar.
     */
    JMenuBar getBar()
    {
        return bar;
    }

    /**
     * Creates the menu File.
     *
     * @param quit Closes the window.
     * @return The menu.
     */
    private JMenu createFile(Runnable quit)
    {
        final JMenu file = new JMenu("File");
        file.add(item(OPEN, "Open project...", key(KeyEvent.VK_O, 0), shell::chooseProject));
        recent.setName("recent");
        file.add(recent);
        file.add(item(QUICK_OPEN, "Find a file...", key(KeyEvent.VK_P, 0), () -> QuickOpen.show(shell)));
        file.addSeparator();
        file.add(item(CLOSE, "Close", key(KeyEvent.VK_W, 0), shell::closeShown));
        file.add(item(SAVE, "Save", key(KeyEvent.VK_S, 0), shell::save));
        file.add(item(SAVE_ALL, "Save all", key(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK), shell::saveAll));
        file.add(item(JOURNAL, "Export journal...", null, shell::exportJournal));
        file.add(item(IMPORT, "Import level...", null, shell::importLevel));
        file.add(item(IMPORT_PICTURE, "Import level from picture...", null, shell::importPicture));
        file.addSeparator();
        file.add(item(QUIT, "Quit", key(KeyEvent.VK_Q, 0), quit));
        return file;
    }

    /**
     * Creates the menu Edit.
     *
     * @param mac {@code true} on macOS.
     * @return The menu.
     */
    private JMenu createEdit(boolean mac)
    {
        final JMenu edit = new JMenu("Edit");
        edit.add(item(UNDO, "Undo", key(KeyEvent.VK_Z, 0), shell::undo));
        final KeyStroke redo = mac ? key(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK) : key(KeyEvent.VK_Y, 0);
        edit.add(item(REDO, "Redo", redo, shell::redo));
        edit.addSeparator();
        edit.add(item(SEARCH_FILES,
                      "Search in the project panel",
                      key(KeyEvent.VK_F, 0),
                      () -> shell.getLayout().getProject().focusSearch()));
        return edit;
    }

    /**
     * Updates the items of the menu Game from the state of the attachment.
     */
    private void updateGame()
    {
        final GameControls game = shell.getGame();
        final boolean attached = game.isAttached();
        items.get(ATTACH).setEnabled(game.canAttach());
        items.get(SEARCH).setEnabled(game.canAttach());
        items.get(DETACH).setEnabled(game.isActive());
        items.get(SEND).setEnabled(game.isDifferent(shell.getTabs().getShown()));
        items.get(PAUSE).setEnabled(attached && !game.isPaused());
        items.get(RESUME).setEnabled(attached && game.isPaused());
        items.get(STEP).setEnabled(attached && game.isPaused());
        for (final int slowdown : GameControls.SLOWDOWNS)
        {
            final AbstractButton item = items.get(SLOWDOWN + slowdown);
            item.setEnabled(attached);
            item.setSelected(game.getSlowdown() == slowdown);
        }
    }

    /**
     * Creates the menu Game: attach, search, detach, the project's version, the controls of the simulation (ADR-0404).
     *
     * @return The menu.
     */
    private JMenu createGame()
    {
        final GameControls game = shell.getGame();
        final JMenu menu = new JMenu("Game");
        menu.add(item(ATTACH, "Attach...", null, game::attach));
        menu.add(item(SEARCH, "Search games...", null, game::search));
        menu.add(item(DETACH, "Detach", null, game::detach));
        menu.add(item(SEND, "Send project version", null, game::sendShown));
        menu.addSeparator();
        menu.add(item(PLAY_FROM,
                      "Play from cursor",
                      KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0),
                      () -> PlayCursor.playShown(shell.getTabs())));
        menu.addSeparator();
        menu.add(item(PAUSE, "Pause", null, game::pause));
        menu.add(item(RESUME, "Resume", null, game::resume));
        menu.add(item(STEP, "Step", null, game::step));
        final ButtonGroup slowdowns = new ButtonGroup();
        for (final int slowdown : GameControls.SLOWDOWNS)
        {
            final String text = slowdown == 1 ? "Normal speed" : "Slowdown 1/" + slowdown;
            final JRadioButtonMenuItem item = register(SLOWDOWN + slowdown, new JRadioButtonMenuItem(text));
            item.addActionListener(event -> game.setSlowdown(slowdown));
            slowdowns.add(item);
            menu.add(item);
        }
        return menu;
    }

    /**
     * Creates the menu View.
     *
     * @param theme Switches the theme.
     * @return The menu.
     */
    private JMenu createView(Consumer<String> theme)
    {
        final JMenu view = new JMenu("View");
        final ButtonGroup themes = new ButtonGroup();
        final JRadioButtonMenuItem light = register(EditorState.LIGHT, new JRadioButtonMenuItem("Light theme"));
        final JRadioButtonMenuItem dark = register(EditorState.DARK, new JRadioButtonMenuItem("Dark theme"));
        light.addActionListener(event -> theme.accept(EditorState.LIGHT));
        dark.addActionListener(event -> theme.accept(EditorState.DARK));
        themes.add(light);
        themes.add(dark);
        view.add(item(THEME, "Switch between light and dark", null, () -> theme.accept(getOtherTheme())));
        view.add(light);
        view.add(dark);
        view.add(createTextSizes(theme));
        view.addSeparator();
        view.add(register(TREE, new JCheckBoxMenuItem("File tree"))).addActionListener(event -> setPanels());
        view.add(register(PROBLEMS, new JCheckBoxMenuItem("Problems"))).addActionListener(event -> setPanels());
        view.addSeparator();
        view.add(item(STAGE_MAP, "Stage map", null, () -> StageMapPanel.show(shell)));
        return view;
    }

    /**
     * Creates the menu of the sizes of the texts.
     *
     * @param theme Switches the theme, which the size applies to.
     * @return The menu.
     */
    private JMenu createTextSizes(Consumer<String> theme)
    {
        final JMenu menu = new JMenu("Text size");
        final ButtonGroup sizes = new ButtonGroup();
        for (final Integer size : EditorState.TEXT_SIZES)
        {
            final JRadioButtonMenuItem item = register(TEXT_SIZE + size, new JRadioButtonMenuItem(size + " %"));
            item.addActionListener(event ->
            {
                shell.getState().setTextSize(size.intValue());
                Themes.setTextSize(size.intValue());
                theme.accept(shell.getState().getTheme());
            });
            sizes.add(item);
            menu.add(item);
        }
        return menu;
    }

    /**
     * Returns the theme that is not in use.
     *
     * @return The other theme.
     */
    private String getOtherTheme()
    {
        return EditorState.DARK.equals(shell.getState().getTheme()) ? EditorState.LIGHT : EditorState.DARK;
    }

    /**
     * Shows the keys of the menus, then those of the views.
     */
    private void showKeys()
    {
        final StringBuilder text = new StringBuilder();
        for (final Component menu : bar.getComponents())
        {
            for (final Component item : ((JMenu) menu).getMenuComponents())
            {
                final KeyStroke key = item.getName() == null ? null : getKey(item.getName());
                if (key != null)
                {
                    text.append(EditorToolBar.getText(key)).append("  ").append(items.get(item.getName()).getText());
                    text.append('\n');
                }
            }
        }
        final String zoom = InputEvent.getModifiersExText(mask);
        shell.getDialogs().showKeys(text.append(String.format(VIEW_KEYS, zoom)).toString());
    }

    /**
     * Shows the panels checked.
     */
    private void setPanels()
    {
        shell.setPanels(items.get(TREE).isSelected(), items.get(PROBLEMS).isSelected());
    }

    /**
     * Returns the key of an item.
     *
     * @param code The key code.
     * @param modifiers The modifiers added to the menu shortcut key.
     * @return The key.
     */
    private KeyStroke key(int code, int modifiers)
    {
        return KeyStroke.getKeyStroke(code, mask | modifiers);
    }

    /**
     * Creates an item.
     *
     * @param name The name of the item.
     * @param text The text.
     * @param key The key, {@code null} for none.
     * @param task The task run when chosen.
     * @return The item, registered.
     */
    private JMenuItem item(String name, String text, KeyStroke key, Runnable task)
    {
        final JMenuItem item = new JMenuItem(text);
        item.setAccelerator(key);
        item.setIcon(ICONS.get(name));
        item.addActionListener(event -> task.run());
        register(name, item);
        return item;
    }

    /**
     * Registers an item by its name.
     *
     * @param <T> The type of the item.
     * @param name The name.
     * @param item The item.
     * @return The item.
     */
    private <T extends AbstractButton> T register(String name, T item)
    {
        item.setName(name);
        items.put(name, item);
        return item;
    }
}
