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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The command {@code render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...}
 * (editor-agents.md decision 1, ADR-0414): the data file found in the project of the folders, drawn by the view of
 * the window for its format ({@link DocumentPicture}) and written as a PNG by the {@link PngEncoder} of
 * {@code graphics}.
 *
 * <p>
 * Exit codes: {@link CommandLine#SUCCESS} written; {@link CommandLine#INVALID} the file is invalid, its problem
 * printed on the standard output as {@code validate} prints it; {@link CommandLine#USAGE} a usage, input or output
 * error (a launcher without pictures, a file outside the project, a format without picture, a size out of
 * [1, {@value DocumentPicture#MAX_SIZE}], more steps than one hour at the default rate, an output that cannot be
 * written), on the standard error. Nothing is written unless the picture is drawn.
 * </p>
 */
final class RenderCommand
{
    /** The size option. */
    static final String OPTION_SIZE = "--size";
    /** The steps option. */
    static final String OPTION_STEPS = "--steps";
    /** Positional arguments at least: the file, the output and a folder. */
    private static final int FEWEST = 3;
    /** Separator of a message. */
    private static final String COLON = ": ";
    /** End of the refusal of a number out of its range, before the value given. */
    private static final String RANGE_END = "]: ";
    /** Separator of the width and the height. */
    private static final char BY = 'x';

    /**
     * Runs the command.
     *
     * @param args The arguments after the command name.
     * @param registry The registry, filled by the extensions.
     * @param out The standard output.
     * @param err The standard error.
     * @return The exit code.
     */
    static int run(List<String> args, EditorRegistry registry, PrintStream out, PrintStream err)
    {
        return new RenderCommand(registry, out, err).run(args);
    }

    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;
    /** The paths: the file, the output, then the folders. */
    private List<String> paths = List.of();
    /** The width given, {@code 0} for the default. */
    private int width;
    /** The height given, {@code 0} for the default. */
    private int height;
    /** The steps. */
    private int steps;

    /**
     * Creates the command.
     *
     * @param registry The registry, filled by the extensions.
     * @param out The standard output.
     * @param err The standard error.
     */
    private RenderCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param args The arguments after the command name.
     * @return The exit code.
     */
    private int run(List<String> args)
    {
        final CommandArguments arguments = CommandArguments.parse(args, List.of(OPTION_SIZE, OPTION_STEPS));
        String error = arguments.check(FEWEST, Integer.MAX_VALUE, "The file, the output and a folder must be given");
        if (error == null)
        {
            paths = arguments.getPaths();
            error = readSize(arguments.get(OPTION_SIZE));
        }
        if (error == null)
        {
            error = readSteps(arguments.get(OPTION_STEPS));
        }
        return error == null ? render() : CommandArguments.refuse(err, error);
    }

    /**
     * Reads the size.
     *
     * @param value The value, as {@code 320x240}, {@code null} if not given.
     * @return The error, {@code null} if none.
     */
    private String readSize(String value)
    {
        String error = null;
        if (value != null)
        {
            final int by = Math.max(0, value.indexOf(BY));
            width = parseCount(value.substring(0, by));
            height = parseCount(value.substring(Math.min(by + 1, value.length())));
            if (!isSide(width) || !isSide(height))
            {
                error = "Size not <width>x<height> in [1, " + DocumentPicture.MAX_SIZE + RANGE_END + value;
            }
        }
        return error;
    }

    /**
     * Reads the steps.
     *
     * @param value The value, {@code null} if not given.
     * @return The error, {@code null} if none.
     */
    private String readSteps(String value)
    {
        String error = null;
        if (value != null)
        {
            steps = parseCount(value);
            if (steps < 0 || steps > DocumentPicture.MAX_STEPS)
            {
                error = "Steps not in [0, " + DocumentPicture.MAX_STEPS + RANGE_END + value;
            }
        }
        return error;
    }

    /**
     * Tells whether a side is in [1, {@value DocumentPicture#MAX_SIZE}].
     *
     * @param side The side.
     * @return {@code true} if it is.
     */
    private static boolean isSide(int side)
    {
        return side >= 1 && side <= DocumentPicture.MAX_SIZE;
    }

    /**
     * Reads a count of digits.
     *
     * @param value The value.
     * @return The count, {@code -1} if not digits or too large.
     */
    private static int parseCount(String value)
    {
        int count = -1;
        if (!value.isEmpty() && value.chars().allMatch(Character::isDigit))
        {
            try
            {
                count = Integer.parseInt(value);
            }
            catch (final NumberFormatException exception)
            {
                count = -1;
            }
        }
        return count;
    }

    /**
     * Draws and writes the picture.
     *
     * @return The exit code.
     */
    private int render()
    {
        final String source = paths.get(0);
        final File file = new File(source);
        int code = CommandLine.USAGE;
        try
        {
            final List<File> folders = new ArrayList<>();
            for (final String folder : paths.subList(2, paths.size()))
            {
                folders.add(new File(folder));
            }
            final Workspace workspace = new Workspace(registry, folders);
            final ProjectFile data = workspace.getFile(file);
            if (registry.getPictures() == null)
            {
                err.println(DocumentPicture.NO_PICTURES);
            }
            else if (data == null)
            {
                err.println("Not a data file of the project" + COLON + source);
            }
            else if (data.hasProblem())
            {
                out.println(Diagnostics.line(source, data.problem()));
                code = CommandLine.INVALID;
            }
            else if (DocumentPicture.getRefusal(registry, data.format()) != null)
            {
                err.println(DocumentPicture.getRefusal(registry, data.format()) + COLON + source);
            }
            else
            {
                code = draw(workspace, file, source);
            }
        }
        catch (final IllegalArgumentException exception)
        {
            err.println(Diagnostics.describe(exception));
        }
        return code;
    }

    /**
     * Draws the picture of a file without problem and writes it.
     *
     * @param workspace The workspace.
     * @param file The file.
     * @param source The file as given.
     * @return The exit code.
     */
    private int draw(Workspace workspace, File file, String source)
    {
        int code = CommandLine.INVALID;
        try
        {
            final EditDocument document = workspace.open(file);
            final int[] drawn = DocumentPicture.getSize(workspace, file, width, height);
            final PixelBuffer picture = DocumentPicture.draw(workspace, file, drawn[0], drawn[1], steps);
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            new PngEncoder().encode(picture, bytes);
            code = write(bytes.toByteArray());
        }
        catch (final DefinitionException exception)
        {
            out.println(Diagnostics.line(exception.getSource() == null ? source : exception.getSource(), exception));
        }
        catch (final ResourceException | ImageDecodingException | IllegalArgumentException exception)
        {
            out.println(source + COLON + Diagnostics.describe(exception));
        }
        catch (final IOException exception)
        {
            err.println("Cannot read " + source + COLON + Diagnostics.describe(exception));
            code = CommandLine.USAGE;
        }
        return code;
    }

    /**
     * Writes the PNG.
     *
     * @param png The bytes.
     * @return The exit code.
     */
    private int write(byte[] png)
    {
        final String output = paths.get(1);
        int code;
        try
        {
            Files.write(new File(output).toPath(), png);
            out.println("Wrote " + output + '.');
            code = CommandLine.SUCCESS;
        }
        catch (final IOException exception)
        {
            err.println("Cannot write " + output + COLON + Diagnostics.describe(exception));
            code = CommandLine.USAGE;
        }
        return code;
    }
}
