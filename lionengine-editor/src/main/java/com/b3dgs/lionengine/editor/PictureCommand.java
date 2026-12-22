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
import java.nio.file.NoSuchFileException;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The command {@code import-picture <picture> <tileset> [--tile-size <meters>] [--tolerance <0-255>]
 * [--background <#rrggbb>] <folder>}: imports a level from a picture and its tileset, once (REQ-EDIT-016, ADR-0438).
 *
 * <p>
 * The {@link PictureImporter} writes the level file into the folder, which exists, never over an existing file of
 * other bytes. Each cell not found goes to the standard output, as
 * {@code picture: cell tx, ty not found at x, y}, then a summary line
 * {@code Imported picture into level: W files written, N cells not found.}. Options: {@code --tile-size}, the side of
 * a tile in meters, {@link TileMap#DEFAULT_TILE_SIZE} by default; {@code --tolerance}, per channel, {@code 0} by
 * default; {@code --background}, the color of the empty cells, none by default; each at most once, anywhere.
 * Exit codes as {@code import}: {@link CommandLine#SUCCESS} every cell found, {@link CommandLine#INVALID} imported
 * with cells not found, {@link CommandLine#USAGE} refused (the message on the standard error) or an input or output
 * error, nothing written.
 * </p>
 */
final class PictureCommand
{
    /** The option of the tolerance. */
    static final String TOLERANCE = "--tolerance";
    /** The option of the background color. */
    static final String BACKGROUND = "--background";
    /** The prefix of a color. */
    private static final String HASH = "#";
    /** The radix of a color. */
    private static final int HEX = 16;
    /** The number of hexadecimal digits of a color. */
    private static final int DIGITS = 6;
    /** The separator of the coordinates of a cell. */
    private static final String COMMA = ", ";
    /** The number of files given. */
    private static final int FILES = 3;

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
        return new PictureCommand(registry, out, err).run(args);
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
     * @param registry The registry of the formats and the resource roots.
     * @param out The standard output.
     * @param err The standard error.
     */
    private PictureCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        super();

        this.registry = registry;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs the command.
     *
     * @param args The arguments after the command: the picture, the tileset, the folder and the options.
     * @return The exit code.
     */
    private int run(List<String> args)
    {
        final CommandArguments arguments = CommandArguments.parse(args,
                                                                  List.of(ImportCommand.TILE_SIZE,
                                                                          TOLERANCE,
                                                                          BACKGROUND));
        final String error = arguments.check(FILES, FILES, "The picture, the tileset and the folder must be given");
        return error == null ? importPicture(arguments) : CommandArguments.refuse(err, error);
    }

    /**
     * Imports the picture, reporting the cells not found or the refusal.
     *
     * @param arguments The arguments: the picture, the tileset, the folder and the options.
     * @return The exit code.
     */
    private int importPicture(CommandArguments arguments)
    {
        int code = CommandLine.USAGE;
        final List<String> paths = arguments.getPaths();
        final String picture = paths.get(0);
        try
        {
            final PictureReport report = new PictureImporter(registry).importPicture(new File(picture),
                                                                                     new File(paths.get(1)),
                                                                                     options(arguments),
                                                                                     new File(paths.get(2)));
            for (final PictureReport.Cell cell : report.notFound())
            {
                out.println(describe(picture, cell));
            }
            out.println("Imported " + picture + " into " + report.level().getPath() + ": " + report.written().size()
                        + " files written, " + report.notFound().size() + " cells not found.");
            code = report.hasNotFound() ? CommandLine.INVALID : CommandLine.SUCCESS;
        }
        catch (final DefinitionException exception)
        {
            final String file = exception.getSource() == null ? picture : exception.getSource();
            refused(Diagnostics.line(file, exception));
        }
        catch (final FileAlreadyExistsException exception)
        {
            refused("File already exists with other bytes, not written over: " + Diagnostics.describe(exception));
        }
        catch (final NoSuchFileException exception)
        {
            refused("No such file or folder: " + Diagnostics.describe(exception));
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
     * Returns the options given.
     *
     * @param arguments The arguments.
     * @return The options, the defaults for those not given.
     * @throws IllegalArgumentException If an option is not a number or out of range.
     */
    private static PictureImporter.Options options(CommandArguments arguments)
    {
        final PictureImporter.Options defaults = PictureImporter.Options.DEFAULT;
        final String tileSize = arguments.get(ImportCommand.TILE_SIZE);
        final String tolerance = arguments.get(TOLERANCE);
        final String background = arguments.get(BACKGROUND);
        try
        {
            final double size = tileSize == null ? defaults.tileSize() : Double.parseDouble(tileSize);
            final int accepted = tolerance == null ? defaults.tolerance() : Integer.parseInt(tolerance);
            final int fill = background == null ? defaults.background() : color(background);
            return new PictureImporter.Options(size, accepted, fill);
        }
        catch (final NumberFormatException exception)
        {
            throw new IllegalArgumentException("Not a number: " + exception.getMessage(), exception);
        }
    }

    /**
     * Returns the background color given.
     *
     * @param background The color given.
     * @return The color {@code 0xRRGGBB}.
     * @throws IllegalArgumentException If it is not {@code #rrggbb}.
     */
    private static int color(String background)
    {
        final String text = background.strip().toLowerCase(Locale.ROOT);
        if (!text.startsWith(HASH) || text.length() != HASH.length() + DIGITS)
        {
            throw new IllegalArgumentException("Not a color #rrggbb: " + background);
        }
        return Integer.parseInt(text.substring(HASH.length()), HEX);
    }

    /**
     * Describes a cell not found.
     *
     * @param picture The picture.
     * @param cell The cell.
     * @return The line of the cell.
     */
    static String describe(String picture, PictureReport.Cell cell)
    {
        return picture + ": cell " + cell.tx() + COMMA + cell.ty() + " not found at " + cell.x() + COMMA + cell.y();
    }

    /**
     * Reports a refused import.
     *
     * @param message The reason.
     */
    private void refused(String message)
    {
        err.println(message);
        err.println(ImportCommand.NOTHING_WRITTEN);
    }
}
