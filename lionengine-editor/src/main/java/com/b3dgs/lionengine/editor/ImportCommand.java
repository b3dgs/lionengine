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
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.NoSuchFileException;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The command {@code import <file> [--level <name>] [--tile-size <meters>] <folder>}: imports a Tiled map or a level
 * of an LDtk project into the level format of the engine, once (REQ-EDIT-010, REQ-EDIT-008, ADR-0341,
 * level-format.md, "The importers and the command import", decision 18).
 *
 * <p>
 * The {@link LevelImporter} writes the level and its tileset files into the folder, which exists, never over an
 * existing file of other bytes. Each line to review goes to the standard output, as
 * {@code source: object N type "name": property = text (reason)} or {@code source: tileset sheet: reason}, then a
 * summary line {@code Imported source into level: W files written, R lines to review.}. Options: {@code --level}, the
 * identifier of the level of an LDtk project, required for one and refused for a Tiled map; {@code --tile-size}, the
 * side of a tile of the level in meters, {@link TileMap#DEFAULT_TILE_SIZE} by default; each at most once, before,
 * between or after the file and the folder. Exit codes as {@code validate} and {@code apply}:
 * {@link CommandLine#SUCCESS} imported with nothing to review, {@link CommandLine#INVALID} imported with lines to
 * review, {@link CommandLine#USAGE} refused (the message on the standard error) or an input or output error, nothing
 * written.
 * </p>
 */
final class ImportCommand
{
    /** The option of the LDtk level. */
    static final String LEVEL = "--level";
    /** The option of the tile size. */
    static final String TILE_SIZE = "--tile-size";
    /** The line after a refused import. */
    static final String NOTHING_WRITTEN = "Import refused, nothing written.";
    /** The prefix of an option. */
    private static final String OPTION = "--";

    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;
    /** The source file, {@code null} until read. */
    private String source;
    /** The folder, {@code null} until read. */
    private String folder;
    /** The identifier of the LDtk level, {@code null} if not given. */
    private String levelName;
    /** The tile size, {@code null} if not given. */
    private String tileSize;

    /**
     * Creates the command.
     *
     * @param registry The registry of the formats, the resource roots and the import table.
     * @param out The standard output.
     * @param err The standard error.
     */
    ImportCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param args The arguments after the command: the source file, the folder and the options.
     * @return The exit code.
     */
    int run(List<String> args)
    {
        final String error = parse(args);
        final int code;
        if (error != null)
        {
            err.println(error);
            err.println(CommandLine.HELP);
            code = CommandLine.USAGE;
        }
        else
        {
            code = importLevel();
        }
        return code;
    }

    /**
     * Reads the arguments.
     *
     * @param args The arguments after the command.
     * @return The usage error, {@code null} if the arguments are valid.
     */
    private String parse(List<String> args)
    {
        String error = null;
        final int count = args.size();
        int i = 0;
        while (error == null && i < count)
        {
            final String arg = args.get(i);
            if (arg.startsWith(OPTION))
            {
                error = option(arg, i + 1 < count ? args.get(i + 1) : null);
                i += 2;
            }
            else
            {
                error = positional(arg);
                i++;
            }
        }
        if (error == null && folder == null)
        {
            error = "The file and the folder must be given";
        }
        return error;
    }

    /**
     * Reads an option.
     *
     * @param name The option.
     * @param value Its value, {@code null} if it is the last argument.
     * @return The usage error, {@code null} if the option is valid.
     */
    private String option(String name, String value)
    {
        String error = null;
        if (value == null)
        {
            error = "Missing value of " + name;
        }
        else if (LEVEL.equals(name) && levelName == null)
        {
            levelName = value;
        }
        else if (TILE_SIZE.equals(name) && tileSize == null)
        {
            tileSize = value;
        }
        else
        {
            error = "Unknown or repeated option: " + name;
        }
        return error;
    }

    /**
     * Reads the file or the folder.
     *
     * @param arg The argument.
     * @return The usage error, {@code null} if the argument is expected.
     */
    private String positional(String arg)
    {
        String error = null;
        if (source == null)
        {
            source = arg;
        }
        else if (folder == null)
        {
            folder = arg;
        }
        else
        {
            error = "Extra argument: " + arg;
        }
        return error;
    }

    /**
     * Imports the level, reporting its review or its refusal.
     *
     * @return The exit code.
     */
    private int importLevel()
    {
        int code = CommandLine.USAGE;
        try
        {
            final ImportReport report = new LevelImporter(registry).importLevel(new File(source),
                                                                                levelName,
                                                                                size(),
                                                                                new File(folder));
            for (final String line : report.review())
            {
                out.println(line);
            }
            out.println("Imported " + source + " into " + report.level().getPath() + ": " + report.written().size()
                        + " files written, " + report.review().size() + " lines to review.");
            code = report.hasReview() ? CommandLine.INVALID : CommandLine.SUCCESS;
        }
        catch (final DefinitionException exception)
        {
            final String file = exception.getSource() == null ? source : exception.getSource();
            refused(Diagnostics.line(file, exception));
        }
        catch (final FileAlreadyExistsException exception)
        {
            refused("File already exists with other bytes, not written over: ", exception);
        }
        catch (final NoSuchFileException exception)
        {
            refused("No such file or folder: ", exception);
        }
        catch (final IOException exception)
        {
            refused("Cannot read or write: " + ValidateCommand.describe(exception));
        }
        catch (final IllegalArgumentException | IllegalStateException | ResourceException
                     | ImageDecodingException exception)
        {
            refused(ValidateCommand.describe(exception));
        }
        return code;
    }

    /**
     * Returns the tile size given.
     *
     * @return The tile size, {@link TileMap#DEFAULT_TILE_SIZE} if not given.
     * @throws IllegalArgumentException If the tile size given is not a number.
     */
    private double size()
    {
        double size = TileMap.DEFAULT_TILE_SIZE;
        if (tileSize != null)
        {
            try
            {
                size = Double.parseDouble(tileSize);
            }
            catch (final NumberFormatException exception)
            {
                throw new IllegalArgumentException("Not a tile size: " + tileSize, exception);
            }
        }
        return size;
    }

    /**
     * Reports a refused import.
     *
     * @param message The reason.
     */
    private void refused(String message)
    {
        err.println(message);
        err.println(NOTHING_WRITTEN);
    }

    /**
     * Reports an import refused for a file.
     *
     * @param reason The reason, followed by the file.
     * @param exception The exception of the file.
     */
    private void refused(String reason, FileSystemException exception)
    {
        refused(reason + exception.getFile());
    }
}
