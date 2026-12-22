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
        return new ImportCommand(registry, out, err).run(args);
    }

    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;

    /**
     * Creates the command.
     *
     * @param registry The registry of the formats, the resource roots and the import table.
     * @param out The standard output.
     * @param err The standard error.
     */
    private ImportCommand(EditorRegistry registry, PrintStream out, PrintStream err)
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
    private int run(List<String> args)
    {
        final CommandArguments arguments = CommandArguments.parse(args, List.of(LEVEL, TILE_SIZE));
        final String error = arguments.check(2, 2, "The file and the folder must be given");
        return error == null ? importLevel(arguments) : CommandArguments.refuse(err, error);
    }

    /**
     * Imports the level, reporting its review or its refusal.
     *
     * @param arguments The arguments: the source file, the folder and the options.
     * @return The exit code.
     */
    private int importLevel(CommandArguments arguments)
    {
        final String source = arguments.getPaths().get(0);
        int code = CommandLine.USAGE;
        try
        {
            final ImportReport report = new LevelImporter(registry).importLevel(new File(source),
                                                                                arguments.get(LEVEL),
                                                                                size(arguments.get(TILE_SIZE)),
                                                                                new File(arguments.getPaths().get(1)));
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
            refused("Cannot read or write: " + Diagnostics.describe(exception));
        }
        catch (final IllegalArgumentException | IllegalStateException | ResourceException
                     | ImageDecodingException exception)
        {
            refused(Diagnostics.describe(exception));
        }
        return code;
    }

    /**
     * Returns the tile size given.
     *
     * @param tileSize The tile size given, {@code null} if not.
     * @return The tile size, {@link TileMap#DEFAULT_TILE_SIZE} if not given.
     * @throws IllegalArgumentException If the tile size given is not a number.
     */
    private static double size(String tileSize)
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
