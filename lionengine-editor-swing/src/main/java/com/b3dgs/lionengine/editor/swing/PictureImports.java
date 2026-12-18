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
package com.b3dgs.lionengine.editor.swing;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PictureImporter;
import com.b3dgs.lionengine.editor.PictureReport;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The import of a level from a picture from the menu of the window (REQ-EDIT-016, ADR-0438): the picture, its tileset,
 * the tile size, the tolerance, the background color and the folder asked in turn, then the {@link PictureImporter} of
 * the command {@code import-picture}; the cells not found shown in a report, a refusal shown as an error, nothing
 * written. Thread: the Swing event thread.
 */
final class PictureImports
{
    /** The question of the picture. */
    static final String PICTURE = "Picture of the level to import";
    /** The question of the tileset. */
    static final String TILESET = "Tileset the picture was drawn with";
    /** The question of the tolerance. */
    static final String TOLERANCE = "Tolerance per channel, from 0 to 255";
    /** The question of the background color. */
    static final String BACKGROUND = "Background color #rrggbb of the empty cells, empty for none";
    /** The extension of a picture. */
    private static final String PNG = "png";
    /** The extension of a tileset. */
    private static final String JSON = "json";
    /** The prefix of a color. */
    private static final String HASH = "#";
    /** The separator of the coordinates of a cell. */
    private static final String COMMA = ", ";
    /** The radix of a color. */
    private static final int HEX = 16;

    /**
     * Imports a picture, each question asked in turn.
     *
     * @param registry The registry of the game.
     * @param dialogs The dialogs.
     * @return The level file written, absolute and normalized, {@code null} when cancelled or refused.
     */
    static File importPicture(EditorRegistry registry, Dialogs dialogs)
    {
        final File picture = dialogs.chooseFile(PICTURE, PNG, null);
        final File folder = picture == null ? null : picture.getAbsoluteFile().getParentFile();
        final File tileset = folder == null ? null : dialogs.chooseFile(TILESET, JSON, folder);
        final String size = tileset == null
                            ? null
                            : dialogs.askText(LevelImports.TILE_SIZE, String.valueOf(TileMap.DEFAULT_TILE_SIZE));
        final String tolerance = size == null ? null : dialogs.askText(TOLERANCE, "0");
        final String background = tolerance == null ? null : dialogs.askText(BACKGROUND, "");
        final File output = background == null
                            ? null
                            : dialogs.chooseImportFolder(tileset.getAbsoluteFile().getParentFile());
        File level = null;
        if (output != null)
        {
            try
            {
                final int accepted = Integer.parseInt(tolerance.strip());
                final PictureImporter.Options options = new PictureImporter.Options(parse(size),
                                                                                     accepted,
                                                                                     color(background));
                final PictureReport report = new PictureImporter(registry).importPicture(picture,
                                                                                         tileset,
                                                                                         options,
                                                                                         output);
                dialogs.showReport(describe(picture, report));
                level = report.level().getAbsoluteFile().toPath().normalize().toFile();
            }
            catch (final IOException | DefinitionException | ResourceException | ImageDecodingException
                         | IllegalArgumentException | IllegalStateException exception)
            {
                dialogs.showError(new IOException(LevelImports.REFUSED + exception.getMessage(), exception));
            }
        }
        return level;
    }

    /**
     * Describes an import.
     *
     * @param picture The picture.
     * @param report The report of the import.
     * @return The summary, then a line per cell not found.
     */
    static String describe(File picture, PictureReport report)
    {
        final StringBuilder text = new StringBuilder("Imported ").append(picture.getName())
                                                                .append(" into ")
                                                                .append(report.level().getPath())
                                                                .append(": ")
                                                                .append(report.written().size())
                                                                .append(" files written, ")
                                                                .append(report.notFound().size())
                                                                .append(" cells not found.");
        for (final PictureReport.Cell cell : report.notFound())
        {
            text.append(System.lineSeparator())
                .append("Cell ")
                .append(cell.tx())
                .append(COMMA)
                .append(cell.ty())
                .append(" not found at ")
                .append(cell.x())
                .append(COMMA)
                .append(cell.y());
        }
        return text.toString();
    }

    /**
     * Reads a tile size.
     *
     * @param text The text typed.
     * @return The tile size.
     * @throws IllegalArgumentException If it is not a number.
     */
    private static double parse(String text)
    {
        try
        {
            return Double.parseDouble(text.strip());
        }
        catch (final NumberFormatException exception)
        {
            throw new IllegalArgumentException(LevelImports.ERROR_TILE_SIZE + text, exception);
        }
    }

    /**
     * Reads a background color.
     *
     * @param text The text typed: empty for none, else {@code #rrggbb}.
     * @return The color, {@link PictureImporter#NO_BACKGROUND} for none.
     * @throws IllegalArgumentException If it is not a color.
     */
    private static int color(String text)
    {
        final String typed = text.strip().toLowerCase(Locale.ROOT);
        final int color;
        if (typed.isEmpty())
        {
            color = PictureImporter.NO_BACKGROUND;
        }
        else if (typed.startsWith(HASH))
        {
            color = Integer.parseInt(typed.substring(HASH.length()), HEX);
        }
        else
        {
            throw new IllegalArgumentException("Not a color #rrggbb: " + text);
        }
        return color;
    }

    /**
     * Private constructor.
     */
    private PictureImports()
    {
        throw new UnsupportedOperationException();
    }
}
