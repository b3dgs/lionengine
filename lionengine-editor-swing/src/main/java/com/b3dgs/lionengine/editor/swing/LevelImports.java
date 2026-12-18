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
import com.b3dgs.lionengine.editor.ImportReport;
import com.b3dgs.lionengine.editor.LevelImporter;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The import of a level from the menu of the window (level-format.md "The importers and the command import",
 * decisions 15 and 18, ADR-0386, ADR-0391): the same importer as the command {@code import} ({@link LevelImporter}),
 * with the same questions: the Tiled map or the LDtk project, the identifier of the LDtk level, the tile size
 * ({@link TileMap#DEFAULT_TILE_SIZE} offered) and the folder receiving the files (the folder of the source offered).
 * Its report is shown: the files written and the lines left to review, one per line; a refusal is shown as an error,
 * nothing written. Thread: the Swing event thread.
 */
final class LevelImports
{
    /** The question of the identifier of an LDtk level. */
    static final String LEVEL = "Identifier of the LDtk level";
    /** The question of the tile size. */
    static final String TILE_SIZE = "Side of a tile of the level, in meters";
    /** The text before the message of a refused import. */
    static final String REFUSED = "Import refused, nothing written: ";
    /** The error start of a tile size that is not a number. */
    static final String ERROR_TILE_SIZE = "Not a tile size: ";

    /**
     * Asks the source, the options and the folder of an import, then imports the level and shows the report.
     *
     * @param registry The registry of the editor: the formats, the resource roots, the import table and the object
     *            kinds of the game (never {@code null}).
     * @param dialogs The questions and messages (never {@code null}).
     * @return The level file written, absolute and normalized; {@code null} if cancelled or refused.
     */
    static File importLevel(EditorRegistry registry, Dialogs dialogs)
    {
        final File source = dialogs.chooseImport();
        final boolean ldtk = source != null && source.getName().toLowerCase(Locale.ROOT).endsWith(LevelImporter.LDTK);
        final String level = ldtk ? dialogs.askText(LEVEL, "") : null;
        final boolean asked = source != null && (!ldtk || level != null);
        final String size = asked ? dialogs.askText(TILE_SIZE, String.valueOf(TileMap.DEFAULT_TILE_SIZE)) : null;
        final File folder = size == null ? null : dialogs.chooseImportFolder(source.getAbsoluteFile().getParentFile());
        final ImportReport report = folder == null
                                    ? null
                                    : importLevel(registry, dialogs, new Request(source, level, size, folder));
        return report == null ? null : report.level().getAbsoluteFile().toPath().normalize().toFile();
    }

    /**
     * Imports a level from a picture, the other import of the menu File ({@link PictureImports}, ADR-0438).
     *
     * @param registry The registry of the editor (never {@code null}).
     * @param dialogs The questions and messages (never {@code null}).
     * @return The level file written, absolute and normalized; {@code null} if cancelled or refused.
     */
    static File importPicture(EditorRegistry registry, Dialogs dialogs)
    {
        return PictureImports.importPicture(registry, dialogs);
    }

    /**
     * Returns the text of the report of an import.
     *
     * @param source The source imported.
     * @param report The report.
     * @return The text: the files written and the count of the lines to review, then each line to review.
     */
    static String describe(File source, ImportReport report)
    {
        final StringBuilder text = new StringBuilder("Imported ").append(source.getName())
                                                                .append(" into ")
                                                                .append(report.level().getPath())
                                                                .append(": ")
                                                                .append(report.written().size())
                                                                .append(" files written, ")
                                                                .append(report.review().size())
                                                                .append(" lines to review.");
        for (final String line : report.review())
        {
            text.append(System.lineSeparator()).append(line);
        }
        return text.toString();
    }

    /**
     * Imports a level and shows its report, or its refusal.
     *
     * @param registry The registry of the editor.
     * @param dialogs The questions and messages.
     * @param request The answers to the questions.
     * @return The report, {@code null} if refused.
     */
    private static ImportReport importLevel(EditorRegistry registry, Dialogs dialogs, Request request)
    {
        ImportReport report = null;
        try
        {
            report = new LevelImporter(registry).importLevel(request.source(),
                                                             request.level(),
                                                             parse(request.size()),
                                                             request.folder());
            dialogs.showReport(describe(request.source(), report));
        }
        catch (final IOException | DefinitionException | ResourceException | ImageDecodingException
                     | IllegalArgumentException | IllegalStateException exception)
        {
            dialogs.showError(new IOException(REFUSED + exception.getMessage(), exception));
        }
        return report;
    }

    /**
     * Returns a tile size typed.
     *
     * @param text The text.
     * @return The tile size, in meters.
     * @throws IllegalArgumentException If the text is not a number.
     */
    private static double parse(String text)
    {
        try
        {
            return Double.parseDouble(text.strip());
        }
        catch (final NumberFormatException exception)
        {
            throw new IllegalArgumentException(ERROR_TILE_SIZE + text, exception);
        }
    }

    /**
     * Private constructor.
     */
    private LevelImports()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The answers to the questions of an import.
     *
     * @param source The Tiled map or the LDtk project.
     * @param level The identifier of the LDtk level, {@code null} for a Tiled map.
     * @param size The tile size typed.
     * @param folder The folder receiving the files.
     */
    private record Request(File source, String level, String size, File folder)
    {
        // Data only.
    }
}
