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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs a command of the editor from its arguments (REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md, "Commands
 * and exit codes").
 *
 * <p>
 * Commands: {@code schema <folder>}, {@code validate <path>...}, {@code apply <journal> <folder>...},
 * {@code import <file> [--level <name>] [--tile-size <meters>] <folder>}, {@code import-picture} (ADR-0438),
 * {@code pack <resources> <output> <packing>...} (ADR-0568), {@code render} (ADR-0414), {@code playtest} (ADR-0420),
 * {@code serve <folder>...} (ADR-0415), {@code help}. Exit
 * codes: {@link #SUCCESS}, {@link #INVALID} (a data file is invalid, a group of a journal was not applied, an imported
 * level has lines to review), {@link #USAGE} (no command, an unknown command, missing or extra arguments, a missing
 * path, a file that cannot be read or written, an import refused). The usage goes to the standard error, except for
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
          validate <path>...  Checks each data file (*.json) of the files and folders with its format reader,
                              every file read from the disk.
          apply <journal> <folder>...
                              Applies the groups of an operation journal to the data files under the folders.
          import <file> [--level <name>] [--tile-size <meters>] <folder>
                              Imports a Tiled map (*.tmj) or a level of an LDtk project (*.ldtk) into a level file
                              and its tileset files in the folder, never over an existing file.
          import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>]
                         [--background <#rrggbb>] <folder>
                              Imports a level from a picture (*.png) drawn with the tileset into a level file in
                              the folder, each cell found among the tiles, never over an existing file.
          pack <resources> <output> <packing>...
                              Packs the images and the trimmed sprite sheets that each packing file lists in the
                              folder of the resources into an atlas file and its pages, under the output folder,
                              over those of the last run.
          render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...
                              Draws a level, an object, a sprite sheet, a particle file or a theme of the project
                              as the window shows it, into a PNG (default size: the whole level, or 320x240).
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

    /** The fewest arguments of the commands {@code import-picture} and {@code render}. */
    private static final int THREE = 3;
    /** The commands, by name. */
    private static final Map<String, Entry> COMMANDS = createCommands();

    /**
     * Creates the commands.
     *
     * @return The commands, by name.
     */
    private static Map<String, Entry> createCommands()
    {
        final Map<String, Entry> commands = new HashMap<>();
        commands.put("help", new Entry(0, 0, (args, registry, in, out, err) -> help(out)));
        commands.put("schema",
                     new Entry(1,
                               1,
                               (args, registry, in, out, err) ->
                                       new SchemaCommand(registry, out, err).run(new File(args.get(0)))));
        commands.put("validate",
                     new Entry(1,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> new ValidateCommand(registry, out, err).run(args)));
        commands.put("apply",
                     new Entry(2,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) ->
                                       new ApplyCommand(registry, out, err).run(args.get(0),
                                                                                args.subList(1, args.size()))));
        commands.put("import",
                     new Entry(2,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> ImportCommand.run(args, registry, out, err)));
        commands.put("import-picture",
                     new Entry(THREE,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> PictureCommand.run(args, registry, out, err)));
        commands.put("pack",
                     new Entry(THREE,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> PackCommand.run(args, out, err)));
        commands.put("render",
                     new Entry(THREE,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> RenderCommand.run(args, registry, out, err)));
        commands.put("playtest",
                     new Entry(2,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> PlaytestCommand.run(args, registry, out, err)));
        commands.put("serve",
                     new Entry(1,
                               Integer.MAX_VALUE,
                               (args, registry, in, out, err) -> new ServeCommand(registry, out, err).run(args, in)));
        return Map.copyOf(commands);
    }

    /**
     * Prints the usage.
     *
     * @param out The standard output.
     * @return The exit code {@link #SUCCESS}.
     */
    private static int help(PrintStream out)
    {
        out.println(HELP);
        return SUCCESS;
    }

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
        final List<String> arguments = Arrays.asList(args).subList(Math.min(1, args.length), args.length);
        final int count = arguments.size();
        final Entry entry = args.length > 0 ? COMMANDS.get(args[0]) : null;
        final int code;
        if (entry == null || count < entry.fewest() || count > entry.most())
        {
            err.println(HELP);
            code = USAGE;
        }
        else
        {
            code = entry.command().run(arguments, registry, in, out, err);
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

    /**
     * Runs a command.
     */
    @FunctionalInterface
    private interface Command
    {
        /**
         * Runs the command.
         *
         * @param args The arguments after the command.
         * @param registry The registry, filled by the extensions.
         * @param in The standard input.
         * @param out The standard output.
         * @param err The standard error.
         * @return The exit code.
         */
        int run(List<String> args, EditorRegistry registry, InputStream in, PrintStream out, PrintStream err);
    }

    /**
     * A command and the number of arguments under or over which the usage is printed.
     *
     * @param fewest The fewest arguments.
     * @param most The most arguments.
     * @param command The command.
     */
    private record Entry(int fewest, int most, Command command)
    {
        // Data only.
    }
}
