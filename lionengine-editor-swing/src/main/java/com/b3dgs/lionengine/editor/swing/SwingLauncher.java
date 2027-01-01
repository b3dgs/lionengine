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
import java.util.Map;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.ViewPictures;

/**
 * The launcher of the desktop editor (desktop-editor.md, "Launcher", ADR-0363): one {@code main} for the window and
 * the command line. Given a command of the command line ({@code schema}, {@code validate}, {@code apply},
 * {@code import}, {@code import-picture}, {@code render}, {@code playtest}, {@code serve}, {@code help}), it runs it as
 * {@link EditorLauncher#run(String[], EditorExtension...)} does, the pictures of the views of the engine given to its
 * registry ({@link ViewPictures}, ADR-0414), and exits with its code; given no argument, or only existing folders (the
 * folders of a project), it opens the window, on that project if
 * folders are given. Without a display (AWT headless) the arguments always go to the command line, which prints its
 * usage for none.
 *
 * <p>
 * A game launcher stays one line, this launcher in place of {@link EditorLauncher}:
 * {@code SwingLauncher.run(args, new GameExtension())}. The extensions fill the registry on
 * the calling thread; the window is then created on the Swing event thread, which drives the workspace from there on.
 * </p>
 *
 * <p>
 * A game that registers an inspector of its own ({@link EditorRegistry#addInspector(com.b3dgs.lionengine.Schema,
 * String)}) gives its Swing component to {@link #run(String[], Map, EditorExtension...)}, by the name it registered:
 * {@code SwingLauncher.run(args, Map.of("fuse", component), new GameExtension())}.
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
        run(args);
    }

    /**
     * Opens the window, or runs a command and exits the process with its code: the {@code main} of a game launcher.
     *
     * @param args The folders of a project, or a command and its arguments (never {@code null}).
     * @param extensions The extensions after that of the engine, in order (never {@code null}, no {@code null}
     *            element).
     * @throws IllegalArgumentException If an argument or an extension is {@code null}.
     * @since 11.0.0
     */
    public static void run(String[] args, EditorExtension... extensions)
    {
        run(args, Map.of(), extensions);
    }

    /**
     * Opens the window, or runs a command and exits the process with its code, with the Swing components of the
     * inspectors the extensions register: the {@code main} of a game launcher that extends the inspector (the
     * components are used by the window only, a command of the command line ignores them).
     *
     * @param args The folders of a project, or a command and its arguments (never {@code null}).
     * @param inspectors The components of the inspectors, by the name given to
     *            {@link EditorRegistry#addInspector(com.b3dgs.lionengine.Schema, String)} or
     *            {@link EditorRegistry#addInspector(com.b3dgs.lionengine.Parameter.Type, String)} (never
     *            {@code null}, no {@code null} key or component).
     * @param extensions The extensions after that of the engine, in order (never {@code null}, no {@code null}
     *            element).
     * @throws IllegalArgumentException If an argument, a component or an extension is {@code null}.
     * @since 11.0.0
     */
    public static void run(String[] args, Map<String, CustomInspector> inspectors, EditorExtension... extensions)
    {
        run(args, inspectors, List.of(), extensions);
    }

    /**
     * Opens the window, or runs a command and exits the process with its code, with the Swing components of the
     * inspectors and the tools of the game in the level tab ({@link GameTool}), both used by the window only.
     *
     * @param args The folders of a project, or a command and its arguments (never {@code null}).
     * @param inspectors The components of the inspectors, by name (never {@code null}, no {@code null} key or
     *            component).
     * @param tools What creates the tools of the game, in the order of their toggles (never {@code null}, no
     *            {@code null} element).
     * @param extensions The extensions after that of the engine, in order (never {@code null}, no {@code null}
     *            element).
     * @throws IllegalArgumentException If an argument, a component, a tool or an extension is {@code null}.
     * @since 11.0.0
     */
    public static void run(String[] args,
                           Map<String, CustomInspector> inspectors,
                           List<GameToolFactory> tools,
                           EditorExtension... extensions)
    {
        checkInspectors(inspectors);
        Checks.notNull(tools, "Tools");
        for (final GameToolFactory tool : tools)
        {
            Checks.notNull(tool, "Tool");
        }
        if (isWindow(args, GraphicsEnvironment.isHeadless()))
        {
            final EditorRegistry registry = EditorLauncher.createRegistry(withPictures(extensions));
            final List<File> folders = getFolders(args);
            final File state = new File(EditorState.getFolder(), EditorState.FILE);
            EventQueue.invokeLater(() -> EditorWindow.open(registry,
                                                           folders,
                                                           state,
                                                           SwingDialogs::new,
                                                           inspectors,
                                                           tools));
        }
        else
        {
            EditorLauncher.run(args, withPictures(extensions));
        }
    }

    /**
     * Checks the components of the inspectors.
     *
     * @param inspectors The components, by name.
     * @throws IllegalArgumentException If the components, a name or a component is {@code null}.
     */
    static void checkInspectors(Map<String, CustomInspector> inspectors)
    {
        Checks.notNull(inspectors, "Inspectors");
        for (final Map.Entry<String, CustomInspector> entry : inspectors.entrySet())
        {
            Checks.notNull(entry.getKey(), "Inspector name");
            Checks.notNull(entry.getValue(), "Inspector");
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
        Checks.notNull(args, "Arguments");
        boolean folders = true;
        for (final String arg : args)
        {
            Checks.notNull(arg, "Argument");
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
     * Gives the extensions of the launcher after the {@link ViewPictures}, which the command {@code render} and the
     * agent server draw with (ADR-0414): a game may replace them.
     *
     * @param extensions The extensions of the launcher.
     * @return The extensions, the pictures first.
     * @throws IllegalArgumentException If {@code extensions} is {@code null}.
     */
    static EditorExtension[] withPictures(EditorExtension... extensions)
    {
        Checks.notNull(extensions, "Extensions");
        final EditorExtension[] all = new EditorExtension[extensions.length + 1];
        all[0] = new ViewPictures();
        System.arraycopy(extensions, 0, all, 1, extensions.length);
        return all;
    }

    /**
     * Private constructor.
     */
    private SwingLauncher()
    {
        throw new UnsupportedOperationException();
    }
}
