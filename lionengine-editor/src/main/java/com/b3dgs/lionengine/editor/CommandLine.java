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
import java.io.PrintStream;
import java.util.Arrays;

/**
 * Runs a command of the editor from its arguments (REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md,
 * "Syntax").
 *
 * <p>
 * Commands: {@code schema <folder>}, {@code validate <path>...}, {@code apply <journal> <folder>...}, {@code help}.
 * Exit codes: {@link #SUCCESS}, {@link #INVALID} (a data file is invalid, a group of a journal was not applied),
 * {@link #USAGE} (no command, an unknown command, missing or extra arguments, a missing path, a file that cannot be
 * read or written). The usage goes to the standard error, except for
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
          help                Prints this usage.
        Exit codes: 0 success, 1 an invalid data file or a group not applied, 2 a usage, input or output error.""";

    /** The schema command. */
    private static final String SCHEMA = "schema";
    /** The validate command. */
    private static final String VALIDATE = "validate";
    /** The apply command. */
    private static final String APPLY = "apply";
    /** The help command. */
    private static final String HELP_COMMAND = "help";

    /**
     * Runs a command.
     *
     * @param args The arguments: the command, then its arguments.
     * @param registry The registry, filled by the extensions.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code.
     */
    static int run(String[] args, EditorRegistry registry, PrintStream out, PrintStream err)
    {
        final String command = args.length > 0 ? args[0] : "";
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
        else if (HELP_COMMAND.equals(command) && args.length == 1)
        {
            out.println(HELP);
            code = SUCCESS;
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
