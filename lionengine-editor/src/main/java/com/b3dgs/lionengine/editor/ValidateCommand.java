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
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * The command {@code validate <path>...}: checks every data file of the paths with the engine's reader of its format
 * (REQ-EDIT-010, ADR-0337 decision 1, editor-command-line.md).
 *
 * <p>
 * Each file is read by the strict {@link JsonReader}; a file that is not valid JSON is an error. A file whose root is
 * an object with a text member {@value Configuration#FORMAT} naming a format of the registry is read by the reader of
 * that format; any other file is skipped and counted, by format. Each error is reported on the standard output, one
 * line per file ({@link Diagnostics}), then a summary line. Exit code {@link CommandLine#SUCCESS} when no file has an
 * error, {@link CommandLine#INVALID} when one has, {@link CommandLine#USAGE} when a path is missing or a file cannot be
 * read.
 * </p>
 */
final class ValidateCommand
{
    /** Label of the files without format. */
    static final String NO_FORMAT = "without a format";

    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;
    /** The JSON reader. */
    private final JsonReader reader = new JsonReader();
    /** The number of skipped files by format, {@link #NO_FORMAT} for those without one. */
    private final Map<String, Integer> skipped = new TreeMap<>();
    /** The number of files read. */
    private int checked;
    /** The number of files given to the reader of their format. */
    private int validated;
    /** The number of files with an error. */
    private int errors;
    /** Whether a file could not be read. */
    private boolean failed;

    /**
     * Creates the command.
     *
     * @param registry The registry of the formats.
     * @param out The standard output.
     * @param err The standard error.
     */
    ValidateCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param paths The files and folders, at least one.
     * @return The exit code.
     */
    int run(List<String> paths)
    {
        final List<File> files = new ArrayList<>();
        boolean missing = false;
        final int count = paths.size();
        for (int i = 0; i < count; i++)
        {
            final File path = new File(paths.get(i));
            if (path.exists())
            {
                DataFiles.collect(path, files);
            }
            else
            {
                err.println("No such file or folder: " + paths.get(i));
                missing = true;
            }
        }
        final int code;
        if (missing)
        {
            code = CommandLine.USAGE;
        }
        else
        {
            final int size = files.size();
            for (int i = 0; i < size; i++)
            {
                check(files.get(i));
            }
            out.println(summary());
            code = exitCode();
        }
        return code;
    }

    /**
     * Checks a file.
     *
     * @param file The file.
     */
    private void check(File file)
    {
        final String source = file.getPath();
        try
        {
            final byte[] bytes = Files.readAllBytes(file.toPath());
            checked++;
            read(file, source, bytes);
        }
        catch (final IOException exception)
        {
            err.println("Cannot read " + source + ": " + describe(exception));
            failed = true;
        }
    }

    /**
     * Describes an input error for the report.
     *
     * @param exception The error.
     * @return Its message, its class name if it has none.
     */
    private static String describe(IOException exception)
    {
        final String message = exception.getMessage();
        return message == null ? exception.getClass().getName() : message;
    }

    /**
     * Reads a file with the reader of its format, reporting its error.
     *
     * @param file The file.
     * @param source The name of the file in the reports.
     * @param bytes The content of the file.
     */
    private void read(File file, String source, byte[] bytes)
    {
        try
        {
            final JsonValue root = reader.read(bytes, source);
            final String format = formatOf(root);
            final FormatReader formatReader = registry.getReader(format);
            if (formatReader == null)
            {
                skipped.merge(format == null ? NO_FORMAT : format, Integer.valueOf(1), Integer::sum);
            }
            else
            {
                validated++;
                formatReader.read(DataFiles.open(file, source, root, registry.getRoots()));
            }
        }
        catch (final DefinitionException exception)
        {
            errors++;
            out.println(Diagnostics.line(source, exception));
        }
    }

    /**
     * Returns the summary line.
     *
     * @return The line: the files checked, validated, with an error and skipped by format.
     */
    private String summary()
    {
        final StringBuilder text = new StringBuilder("Checked ").append(checked)
                                                                .append(" files: ")
                                                                .append(validated)
                                                                .append(" validated, ")
                                                                .append(errors)
                                                                .append(" with errors, ");
        int count = 0;
        for (final Integer files : skipped.values())
        {
            count += files.intValue();
        }
        text.append(count).append(" skipped");
        if (!skipped.isEmpty())
        {
            final StringBuilder parts = new StringBuilder();
            for (final Map.Entry<String, Integer> entry : skipped.entrySet())
            {
                if (!parts.isEmpty())
                {
                    parts.append(", ");
                }
                parts.append(entry.getValue()).append(' ').append(entry.getKey());
            }
            text.append(" (").append(parts).append(')');
        }
        return text.append('.').toString();
    }

    /**
     * Returns the exit code of the files checked.
     *
     * @return {@link CommandLine#USAGE} if a file could not be read, {@link CommandLine#INVALID} if one has an error,
     *         {@link CommandLine#SUCCESS} otherwise.
     */
    private int exitCode()
    {
        final int code;
        if (failed)
        {
            code = CommandLine.USAGE;
        }
        else if (errors > 0)
        {
            code = CommandLine.INVALID;
        }
        else
        {
            code = CommandLine.SUCCESS;
        }
        return code;
    }

    /**
     * Returns the format of a file.
     *
     * @param root The root value of the file.
     * @return The text of its member {@value Configuration#FORMAT}, {@code null} if the root is not an object or has
     *         no such text member.
     */
    private static String formatOf(JsonValue root)
    {
        String format = null;
        if (root.getKind() == JsonValue.Kind.OBJECT)
        {
            final JsonValue value = root.asObject().get(Configuration.FORMAT);
            if (value != null && value.getKind() == JsonValue.Kind.STRING)
            {
                format = value.asString();
            }
        }
        return format;
    }
}
