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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;

import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.view.ViewPictures;

/**
 * The agent server of the editor: an agent reads and changes the data files of a project through the tools of the
 * Model Context Protocol, with the checks and the undo of a person in the window (editor-agents.md decisions 2 to 5,
 * REQ-EDIT-010, ADR-0415, ADR-0416).
 *
 * <p>
 * {@code serve <folder>...} reads JSON-RPC 2.0 messages, one per line, on its standard input and writes one answer per
 * request on its standard output (nothing else is written there: the log goes to the standard error), until the end of
 * its input. An agent client starts the launcher of its game with {@code serve} and the folders of the game data as the
 * command of a server of the stdio transport, sends {@code initialize}, then lists the tools ({@code tools/list}) and
 * calls them ({@code tools/call}): {@code list_files}, {@code read_file}, {@code get_schema}, {@code validate},
 * {@code level_objects}, then {@code apply} (a group of RFC 6902 operations checked by the engine reader of the
 * format), {@code undo}, {@code redo}, {@code render} (the PNG of the edited state) and {@code save}: nothing is
 * written until then. A launcher registers what its game gives, here the game data of the levels of
 * {@link LevelPreviewExample}, so that the server reads them as the game does.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelServerExample
{
    /**
     * Private constructor.
     */
    private LevelServerExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Serves the project of a folder until the end of the input.
     *
     * @param folder The project folder.
     * @param in The messages of the agent, one per line.
     * @param out The answers, one per line.
     * @param err The log of the server.
     * @return The exit code of the command: {@code 0}, or {@code 2} on a usage, input or output error.
     */
    public static int serve(File folder, InputStream in, PrintStream out, PrintStream err)
    {
        // #region agent-server
        final String[] args =
        {
            "serve", folder.getPath()
        };
        return EditorLauncher.launch(args,
                                     in,
                                     out,
                                     err,
                                     registry -> registry.setPictures(new ViewPictures()),
                                     new EngineExtension(),
                                     LevelServerExample::register);
        // #endregion agent-server
    }

    /**
     * The extension of the game: the game data of its levels.
     *
     * @param registry The registry.
     */
    private static void register(EditorRegistry registry)
    {
        LevelPreviewData.register(registry);
    }
}
