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

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The command {@code serve <folder>...} (editor-agents.md, "The protocol of serve", ADR-0415): the {@link AgentServer}
 * of the project of the folders over the standard input and output, until the end of the input. The log goes to the
 * standard error: the files of the project when it starts, and the changed documents not saved when it ends.
 *
 * <p>
 * Exit codes: {@link CommandLine#SUCCESS} at the end of the input; {@link CommandLine#USAGE} a folder that does not
 * exist, or an input that cannot be read.
 * </p>
 */
final class ServeCommand
{
    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;

    /**
     * Creates the command.
     *
     * @param registry The registry, filled by the extensions.
     * @param out The standard output.
     * @param err The standard error.
     */
    ServeCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param folders The folders of the project.
     * @param in The standard input.
     * @return The exit code.
     */
    int run(List<String> folders, InputStream in)
    {
        final List<File> files = new ArrayList<>();
        for (final String folder : folders)
        {
            files.add(new File(folder));
        }
        final Workspace workspace = open(files);
        return workspace == null ? CommandLine.USAGE : serve(workspace, in);
    }

    /**
     * Opens the project.
     *
     * @param folders The folders of the project.
     * @return The workspace, {@code null} if a folder is missing, said with the usage on the standard error.
     */
    private Workspace open(List<File> folders)
    {
        Workspace workspace = null;
        try
        {
            workspace = new Workspace(registry, folders);
        }
        catch (final IllegalArgumentException exception)
        {
            err.println(Problem.describe(exception));
            err.println(CommandLine.HELP);
        }
        return workspace;
    }

    /**
     * Serves a project until the end of the input, then names the files left changed.
     *
     * @param workspace The workspace.
     * @param in The standard input.
     * @return The exit code.
     */
    private int serve(Workspace workspace, InputStream in)
    {
        int code = CommandLine.USAGE;
        err.println("Serving " + workspace.getFiles().size() + " data files of " + workspace.getFolders().size()
                    + " folders.");
        try
        {
            final AgentServer server = new AgentServer(workspace, out, err);
            server.serve(new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
            code = CommandLine.SUCCESS;
        }
        catch (final IOException exception)
        {
            err.println("Cannot read the input: " + Problem.describe(exception));
        }
        for (final File file : workspace.getOpened())
        {
            if (workspace.isChanged(file))
            {
                err.println("Not saved: " + AgentFiles.path(workspace, file));
            }
        }
        return code;
    }
}
