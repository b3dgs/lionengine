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

import java.io.File;
import java.io.InputStream;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;

/**
 * Runs a command of the editor from its arguments (REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md,
 * "Syntax").
 *
 * <p>
 * Commands: {@code schema <folder>}, {@code validate <path>...}, {@code apply <journal> <folder>...},
 * {@code import <file> [--level <name>] [--tile-size <meters>] <folder>}, {@code import-picture} (ADR-0438),
 * {@code help}. Exit codes: {@link #SUCCESS},
 * {@link #INVALID} (a data file is invalid, a group of a journal was not applied, an imported level has lines to
 * review), {@link #USAGE} (no command, an unknown command, missing or extra arguments, a missing path, a file that
 * cannot be read or written, an import refused). The usage goes to the standard error, except for
 * {@code help}, which writes it to the standard output.
 * </p>
 */
final class CommandLine
{
    /** Exit code of a command that succeeded. */
    static final int SUCCESS = 0;
    /** Exit code of a data file that is invalid. */
    static final int INVALID = 1;
    /** Exit code of a usage, input or output error. */
    static final int USAGE = 2;
    /** Usage of the command line. */
    static final String HELP = """
        Usage: editor <command> [arguments]
        Commands:
          schema <folder>     Writes the JSON Schema (draft 2020-12) of each format and trait into the folder.
          validate <path>...  Checks each data file (*.json) of the files and folders with its format reader.
          apply <journal> <folder>...
                              Applies the groups of an operation journal to the data files under the folders.
          import <file> [--level <name>] [--tile-size <meters>] <folder>
                              Imports a Tiled map (*.tmj) or a level of an LDtk project (*.ldtk) into a level file
                              and its tileset files in the folder, never over an existing file.
          import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>]
                         [--background <#rrggbb>] <folder>
                              Imports a level from a picture (*.png) drawn with the tileset into a level file in
                              the folder, each cell found among the tiles, never over an existing file.
          render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...
                              Draws a level, an object, a sprite sheet or a particle file of the project as the
                              window shows it, into a PNG (default size: the whole level, or 320x240).
          playtest <script> [--report <file>] [--frames <folder>] <folder>...
                              Runs a level of the game headless with the input script, through the playtest hook of
                              the launcher, and writes its report (default: the standard output) and the pictures
                              the script asks (default: next to the report).
          serve <folder>...   Serves the Model Context Protocol over the standard input and output for an agent, on
                              the project of the folders, until the end of the input.
          help                Prints this usage.
        Exit codes: 0 success, 1 an invalid data file, a group not applied, an imported level to review, a cell
        of a picture not found or a playtest expectation failed, 2 a usage, input or output error, an import
        refused or no playtest hook, nothing written.""";

    /** The schema command. */
    private static final String SCHEMA = "schema";
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** The apply command. */
    private static final String APPLY = "apply";
    /** The import command. */
    private static final String IMPORT = "import";
    /** The import-picture command. */
    private static final String IMPORT_PICTURE = "import-picture";
    /** The render command. */
    private static final String RENDER = "render";
    /** The serve command. */
    private static final String SERVE = "serve";
    /** The command playtest. */
    private static final String PLAYTEST = "playtest";
    /** The help command. */
    private static final String HELP_COMMAND = "help";

    /**
     * Runs a command.
     *
     * @param args The arguments: the command, then its arguments.
     * @param registry The registry, filled by the extensions.
     * @param in The standard input.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code.
     */
    static int run(String[] args, EditorRegistry registry, InputStream in, PrintStream out, PrintStream err)
    {
        final String command = args.length > 0 ? args[0] : "";
        final int code;
        if (HELP_COMMAND.equals(command) && args.length == 1)
        {
            out.println(HELP);
            code = SUCCESS;
        }
        else
        {
            code = runCommand(command, args, registry, in, out, err);
        }
        return code;
    }

    /**
     * Runs a command other than {@code help}.
     *
     * @param command The command.
     * @param args The arguments: the command, then its arguments.
     * @param registry The registry, filled by the extensions.
     * @param in The standard input.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code, {@link #USAGE} with the usage on the standard error for an unknown command or a wrong
     *         number of arguments.
     */
    private static int runCommand(String command,
                                  String[] args,
                                  EditorRegistry registry,
                                  InputStream in,
                                  PrintStream out,
                                  PrintStream err)
    {
        final int code;
        if (SCHEMA.equals(command) && args.length == 2)
        {
            code = new SchemaCommand(registry, out, err).run(new File(args[1]));
        }
        else if (VALIDATE.equals(command) && args.length > 1)
        {
            code = new ValidateCommand(registry, out, err).run(Arrays.asList(args).subList(1, args.length));
        }
        else if (APPLY.equals(command) && args.length > 2)
        {
            code = new ApplyCommand(registry, out, err).run(args[1], Arrays.asList(args).subList(2, args.length));
        }
        else if (SERVE.equals(command) && args.length > 1)
        {
            code = new ServeCommand(registry, out, err).run(Arrays.asList(args).subList(1, args.length), in);
        }
        else
        {
            code = runFileCommand(command, args, registry, out, err);
        }
        return code;
    }

    /**
     * Runs a command that writes files from a file of a project: {@code import} or {@code render}.
     *
     * @param command The command.
     * @param args The arguments: the command, then its arguments.
     * @param registry The registry, filled by the extensions.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code, {@link #USAGE} with the usage on the standard error for an unknown command or a wrong
     *         number of arguments.
     */
    private static int runFileCommand(String command,
                                      String[] args,
                                      EditorRegistry registry,
                                      PrintStream out,
                                      PrintStream err)
    {
        final int code;
        final List<String> arguments = Arrays.asList(args).subList(Math.min(1, args.length), args.length);
        if (IMPORT.equals(command) && arguments.size() > 1)
        {
            code = new ImportCommand(registry, out, err).run(arguments);
        }
        else if (IMPORT_PICTURE.equals(command) && arguments.size() > 2)
        {
            code = PictureCommand.run(registry, out, err, arguments);
        }
        else if (RENDER.equals(command) && arguments.size() > 2)
        {
            code = new RenderCommand(registry, out, err).run(arguments);
        }
        else if (PLAYTEST.equals(command) && arguments.size() > 1)
        {
            code = PlaytestCommand.run(registry, out, err, arguments);
        }
        else
        {
            err.println(HELP);
            code = USAGE;
        }
        return code;
    }

    /**
     * Private constructor.
     */
    private CommandLine()
    {
        throw new UnsupportedOperationException();
    }
}
