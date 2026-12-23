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

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The arguments of a command of the command line: its paths in order and its options, each a name starting with
 * {@code --} followed by its value, given once, before, between or after the paths (editor-command-line.md, "Commands
 * and exit codes").
 */
final class CommandArguments
{
    /** Start of an option. */
    private static final String OPTION = "--";

    /**
     * Reads the arguments of a command.
     *
     * @param args The arguments, without the name of the command.
     * @param options The names of the options the command takes.
     * @return The arguments, with the first error found if any.
     */
    static CommandArguments parse(List<String> args, List<String> options)
    {
        final CommandArguments arguments = new CommandArguments();
        final int count = args.size();
        int i = 0;
        while (arguments.error == null && i < count)
        {
            final String arg = args.get(i);
            if (arg.startsWith(OPTION))
            {
                arguments.option(options, arg, i + 1 < count ? args.get(i + 1) : null);
                i += 2;
            }
            else
            {
                arguments.paths.add(arg);
                i++;
            }
        }
        return arguments;
    }

    /**
     * Refuses the arguments of a command: the error, then the usage.
     *
     * @param err The standard error.
     * @param error The error.
     * @return The exit code {@link CommandLine#USAGE}.
     */
    static int refuse(PrintStream err, String error)
    {
        err.println(error);
        err.println(CommandLine.HELP);
        return CommandLine.USAGE;
    }

    /** The paths, in order. */
    private final List<String> paths = new ArrayList<>();
    /** The values of the options given, by name. */
    private final Map<String, String> values = new HashMap<>();
    /** The first error, {@code null} if none. */
    private String error;

    /**
     * Creates empty arguments.
     */
    private CommandArguments()
    {
        super();
    }

    /**
     * Gives the error of the arguments.
     *
     * @param fewest The fewest paths the command takes.
     * @param most The most paths the command takes.
     * @param missing The error of another number of paths.
     * @return The first error, {@code null} if the arguments can be used.
     */
    String check(int fewest, int most, String missing)
    {
        final boolean counted = paths.size() >= fewest && paths.size() <= most;
        return error != null || counted ? error : missing;
    }

    /**
     * Returns the paths.
     *
     * @return The paths, in order.
     */
    List<String> getPaths()
    {
        return List.copyOf(paths);
    }

    /**
     * Returns the value of an option.
     *
     * @param name The name of the option.
     * @return The value, {@code null} if the option is not given.
     */
    String get(String name)
    {
        return values.get(name);
    }

    /**
     * Reads an option.
     *
     * @param options The names of the options the command takes.
     * @param name The name given.
     * @param value The value given, {@code null} if none follows.
     */
    private void option(List<String> options, String name, String value)
    {
        if (value == null)
        {
            error = "Missing value of " + name;
        }
        else if (!options.contains(name) || values.putIfAbsent(name, value) != null)
        {
            error = "Unknown or repeated option: " + name;
        }
    }
}
