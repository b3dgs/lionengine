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

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;

/**
 * The launcher of the desktop editor (desktop-editor.md decision 12, ADR-0363): one {@code main} for the window and
 * the command line. Given a command of the command line ({@code schema}, {@code validate}, {@code apply},
 * {@code help}), it runs it as {@link EditorLauncher#run(String[], EditorExtension...)} does and exits with its code;
 * given no argument, or only existing folders (the folders of a project), it opens the window, on that project if
 * folders are given. Without a display (AWT headless) the arguments always go to the command line, which prints its
 * usage for none.
 *
 * <p>
 * A game launcher stays one line, this launcher in place of {@link EditorLauncher}:
 * {@code SwingLauncher.run(args, new EngineExtension(), new GameExtension())}. The extensions fill the registry on
 * the calling thread; the window is then created on the Swing event thread, which drives the workspace from there on.
 * </p>
 *
 * @since 11.0.0
 */
public final class SwingLauncher
{
    /**
     * Opens the window, or runs a command, with the extension of the engine modules.
     *
     * @param args The folders of a project, or a command and its arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        run(args, new EngineExtension());
    }

    /**
     * Opens the window, or runs a command and exits the process with its code: the {@code main} of a game launcher.
     *
     * @param args The folders of a project, or a command and its arguments (never {@code null}).
     * @param extensions The extensions, the {@link EngineExtension} first (never {@code null}, no {@code null}
     *            element).
     * @throws IllegalArgumentException If an argument or an extension is {@code null}.
     * @since 11.0.0
     */
    public static void run(String[] args, EditorExtension... extensions)
    {
        if (isWindow(args, GraphicsEnvironment.isHeadless()))
        {
            final EditorRegistry registry = register(extensions);
            final List<File> folders = getFolders(args);
            final File state = new File(EditorState.getFolder(), EditorState.FILE);
            EventQueue.invokeLater(() -> EditorWindow.open(registry, folders, state, SwingDialogs::new));
        }
        else
        {
            EditorLauncher.run(args, extensions);
        }
    }

    /**
     * Tells whether arguments open the window.
     *
     * @param args The arguments.
     * @param headless {@code true} without a display.
     * @return {@code true} with a display, when every argument names an existing folder (none included).
     * @throws IllegalArgumentException If the arguments or one of them is {@code null}.
     */
    static boolean isWindow(String[] args, boolean headless)
    {
        if (args == null)
        {
            throw new IllegalArgumentException("Arguments must not be null");
        }
        boolean folders = true;
        for (final String arg : args)
        {
            if (arg == null)
            {
                throw new IllegalArgumentException("Argument must not be null");
            }
            folders = folders && new File(arg).isDirectory();
        }
        return !headless && folders;
    }

    /**
     * Returns the folders named by arguments.
     *
     * @param args The arguments, each an existing folder.
     * @return The folders.
     */
    static List<File> getFolders(String[] args)
    {
        final List<File> folders = new ArrayList<>(args.length);
        for (final String arg : args)
        {
            folders.add(new File(arg));
        }
        return folders;
    }

    /**
     * Fills a registry with extensions, in order.
     *
     * @param extensions The extensions.
     * @return The registry.
     * @throws IllegalArgumentException If the extensions or one of them is {@code null}.
     */
    static EditorRegistry register(EditorExtension... extensions)
    {
        if (extensions == null)
        {
            throw new IllegalArgumentException("Extensions must not be null");
        }
        final EditorRegistry registry = new EditorRegistry();
        for (final EditorExtension extension : extensions)
        {
            if (extension == null)
            {
                throw new IllegalArgumentException("Extension must not be null");
            }
            extension.register(registry);
        }
        return registry;
    }

    /**
     * Private constructor.
     */
    private SwingLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
