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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

import javax.swing.JFrame;
import javax.swing.WindowConstants;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.EditorRegistry;

/**
 * The window of the desktop editor (desktop-editor.md, "The window", ADR-0363): the {@link EditorShell} with its
 * {@link EditorMenus} and its {@link EditorToolBar}, the theme and the layout of the editor's state, the files of the
 * opened documents checked on the disk each time the window regains the focus ({@code Workspace.checkDisk}), and the
 * question on the changed documents when it closes, after which the editor's state is written.
 *
 * <p>
 * Created and used on the Swing event thread. Needs a display.
 * </p>
 */
final class EditorWindow
{
    /** The title of the window. */
    static final String TITLE = "LionEngine Editor";

    /**
     * Opens the window: reads the editor's state, installs its theme, shows the window, then opens the project if
     * folders are given. A state file that cannot be read is reported and replaced by the defaults when the window
     * closes.
     *
     * @param registry The registry, filled by the extensions (never {@code null}).
     * @param folders The folders of the project, empty for none.
     * @param stateFile The file of the editor's state (never {@code null}).
     * @param dialogs Creates the dialogs of the window (never {@code null}).
     * @return The window shown.
     */
    static EditorWindow open(EditorRegistry registry,
                             List<File> folders,
                             File stateFile,
                             Function<Component, Dialogs> dialogs)
    {
        return open(registry, folders, stateFile, dialogs, Map.of());
    }

    /**
     * Opens the window, with the components of the inspectors of the extensions bound before the project is opened.
     *
     * @param registry The registry, filled by the extensions (never {@code null}).
     * @param folders The folders of the project, empty for none.
     * @param stateFile The file of the editor's state (never {@code null}).
     * @param dialogs Creates the dialogs of the window (never {@code null}).
     * @param inspectors The components of the inspectors, by name (never {@code null}).
     * @return The window shown.
     */
    static EditorWindow open(EditorRegistry registry,
                             List<File> folders,
                             File stateFile,
                             Function<Component, Dialogs> dialogs,
                             Map<String, CustomInspector> inspectors)
    {
        return open(registry, folders, stateFile, dialogs, inspectors, List.of());
    }

    /**
     * Opens the window, with the components of the inspectors and the tools of the game bound before the project is
     * opened.
     *
     * @param registry The registry, filled by the extensions (never {@code null}).
     * @param folders The folders of the project, empty for none.
     * @param stateFile The file of the editor's state (never {@code null}).
     * @param dialogs Creates the dialogs of the window (never {@code null}).
     * @param inspectors The components of the inspectors, by name (never {@code null}).
     * @param tools What creates the tools of the game in a level tab (never {@code null}).
     * @return The window shown.
     */
    static EditorWindow open(EditorRegistry registry,
                             List<File> folders,
                             File stateFile,
                             Function<Component, Dialogs> dialogs,
                             Map<String, CustomInspector> inspectors,
                             List<GameToolFactory> tools)
    {
        EditorState state;
        Exception error = null;
        try
        {
            state = EditorState.read(stateFile);
        }
        catch (final IOException | DefinitionException exception)
        {
            state = new EditorState();
            error = exception;
        }
        Themes.setTextSize(state.getTextSize());
        Themes.install(state.getTheme());
        final EditorWindow window = new EditorWindow(registry, state, stateFile, dialogs);
        inspectors.forEach(window.shell::addInspector);
        tools.forEach(window.shell::addTool);
        window.frame.setVisible(true);
        if (error != null)
        {
            window.shell.getDialogs().showError(error);
        }
        if (!folders.isEmpty())
        {
            window.shell.openProject(folders);
        }
        return window;
    }

    /**
     * Tells whether the system is macOS.
     *
     * @return {@code true} on macOS.
     */
    private static boolean isMac()
    {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");
    }

    /** The frame. */
    private final JFrame frame = new JFrame(TITLE);
    /** The file of the editor's state. */
    private final File stateFile;
    /** The shell. */
    private final EditorShell shell;
    /** The menus. */
    private final EditorMenus menus;
    /** The tool bar. */
    private final EditorToolBar toolBar;

    /**
     * Creates the window, not shown.
     *
     * @param registry The registry.
     * @param state The editor's state.
     * @param stateFile The file of the editor's state.
     * @param dialogs Creates the dialogs of the window.
     */
    private EditorWindow(EditorRegistry registry,
                         EditorState state,
                         File stateFile,
                         Function<Component, Dialogs> dialogs)
    {
        super();
        this.stateFile = stateFile;
        shell = new EditorShell(registry, state, dialogs.apply(frame));
        final int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        menus = new EditorMenus(shell, mask, isMac(), this::close, this::setTheme);
        shell.setChanged(this::update);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.setJMenuBar(menus.getBar());
        frame.add(shell.getLayout().getComponent());
        toolBar = new EditorToolBar(menus);
        frame.add(toolBar.getComponent(), BorderLayout.NORTH);
        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setSize(Math.min(state.getWidth(), screen.width), Math.min(state.getHeight(), screen.height));
        frame.setLocationRelativeTo(null);
        if (state.isMaximized())
        {
            frame.setExtendedState(Frame.MAXIMIZED_BOTH);
        }
        frame.addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent event)
            {
                close();
            }
        });
        frame.addWindowFocusListener(new WindowAdapter()
        {
            @Override
            public void windowGainedFocus(WindowEvent event)
            {
                shell.checkDisk();
            }
        });
    }

    /**
     * Closes the window after the question on the changed documents, then closes the views, then writes the editor's
     * state.
     *
     * @return {@code true} if closed, {@code false} if the question was cancelled or a save failed.
     */
    boolean close()
    {
        final boolean close = shell.askClose();
        if (close)
        {
            shell.getGame().detach();
            shell.closeViews();
            final EditorState state = shell.getState();
            shell.storeLayout();
            state.setMaximized((frame.getExtendedState() & Frame.MAXIMIZED_BOTH) == Frame.MAXIMIZED_BOTH);
            if (!state.isMaximized())
            {
                state.setSize(frame.getWidth(), frame.getHeight());
            }
            try
            {
                state.write(stateFile);
            }
            catch (final IOException exception)
            {
                shell.getDialogs().showError(exception);
            }
            frame.dispose();
        }
        return close;
    }

    /**
     * Returns the frame.
     *
     * @return The frame.
     */
    JFrame getFrame()
    {
        return frame;
    }

    /**
     * Returns the shell.
     *
     * @return The shell.
     */
    EditorShell getShell()
    {
        return shell;
    }

    /**
     * Returns the menus.
     *
     * @return The menus.
     */
    EditorMenus getMenus()
    {
        return menus;
    }

    /**
     * Switches the theme, kept in the editor's state.
     *
     * @param theme The theme.
     */
    private void setTheme(String theme)
    {
        shell.getState().setTheme(theme);
        Themes.switchTo(theme);
        menus.update();
    }

    /**
     * Updates the menus and the title after a change.
     */
    private void update()
    {
        menus.update();
        toolBar.update();
        final String project = shell.getWorkspace() == null
                ? ""
                : " - " + EditorMenus.getLabel(shell.getWorkspace().getFolders());
        frame.setTitle(TITLE + project);
    }
}
