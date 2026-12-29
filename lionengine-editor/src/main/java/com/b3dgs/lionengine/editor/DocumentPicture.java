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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCells;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The pictures of the data files of a project (editor-agents.md, "The command render", ADR-0414): the formats drawn,
 * the size of a picture when none is given, and the picture of a document drawn by the {@link EditorPictures} of the
 * registry.
 */
final class DocumentPicture
{
    /** Largest width and height of a picture, in pixels. */
    static final int MAX_SIZE = 4096;
    /** Width of a picture other than a level when none is given, in pixels. */
    static final int DEFAULT_WIDTH = 320;
    /** Height of a picture other than a level when none is given, in pixels. */
    static final int DEFAULT_HEIGHT = 240;
    /** The most fixed steps run before the picture: one hour at the default rate, as a playtest (ADR-0469). */
    static final int MAX_STEPS = PlaytestSchema.getMaxSteps(LoopConfig.DEFAULT_UPDATE_RATE);
    /** Refusal of a launcher without pictures. */
    static final String NO_PICTURES = "No pictures: the launcher gives no views of the engine";

    /**
     * Gives the reason why a format has no picture.
     *
     * @param registry The registry of the editor (never {@code null}).
     * @param format The format, {@code null} for none.
     * @return The reason, {@code null} if the format is drawn.
     */
    static String getRefusal(EditorRegistry registry, String format)
    {
        final EditorPictures pictures = registry.getPictures();
        String refusal = null;
        if (pictures == null)
        {
            refusal = NO_PICTURES;
        }
        else if (!pictures.isDrawn(registry, format))
        {
            refusal = "No picture of the format " + format;
        }
        return refusal;
    }

    /**
     * Returns the size of the picture of a document, each side not given having its default: that of the whole level
     * at scale 1, clamped to [1, {@value #MAX_SIZE}], or {@value #DEFAULT_WIDTH} x {@value #DEFAULT_HEIGHT} for any
     * other format.
     *
     * @param workspace The workspace of the file (never {@code null}).
     * @param file The data file, opened in the workspace (never {@code null}).
     * @param width The width given, {@code 0} if not.
     * @param height The height given, {@code 0} if not.
     * @return The width and the height, in pixels.
     * @throws IllegalArgumentException If the file is not opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the level reader refuses the level or a tileset it names.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset of the level cannot be read.
     */
    static int[] getSize(Workspace workspace, File file, int width, int height)
    {
        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalArgumentException("File not opened: " + file);
        }
        final int[] size =
        {
            width > 0 ? width : DEFAULT_WIDTH, height > 0 ? height : DEFAULT_HEIGHT
        };
        final boolean whole = width > 0 && height > 0;
        if (!whole && LevelReader.FORMAT.equals(document.getFormat()))
        {
            final EditorRegistry registry = workspace.getRegistry();
            final Level level = LevelReader.read(document.getRoot(),
                                                 registry.getLevels().getProperties(),
                                                 null,
                                                 new TilesetLoader(workspace.getEditedResources(file)));
            final double pixels = registry.getPixelsPerMeter();
            final LevelCells cells = new LevelCells(level);
            size[0] = width > 0 ? width : clamp(cells.getWidth() * pixels);
            size[1] = height > 0 ? height : clamp(cells.getHeight() * pixels);
        }
        return size;
    }

    /**
     * Draws the picture of a document of a workspace with the pictures of its registry.
     *
     * @param workspace The workspace of the file (never {@code null}).
     * @param file The data file, opened in the workspace (never {@code null}).
     * @param width The width in pixels, in [1, {@value #MAX_SIZE}].
     * @param height The height in pixels, in [1, {@value #MAX_SIZE}].
     * @param steps The fixed steps of the view run before the frame (positive or zero).
     * @return The pixels of the frame, opaque.
     * @throws IllegalArgumentException If the file is not opened or of a format without picture, a level refused, or
     *             the launcher gave no pictures.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader of the format refuses the document, or a file it
     *             names.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file it names cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image it names cannot be decoded.
     */
    static PixelBuffer draw(Workspace workspace, File file, int width, int height, int steps)
    {
        final EditDocument document = workspace.getDocument(file);
        final EditorRegistry registry = workspace.getRegistry();
        final String refusal = getRefusal(registry, document == null ? null : document.getFormat());
        if (refusal != null)
        {
            throw new IllegalArgumentException(refusal);
        }
        final Resources resources = workspace.getEditedResources(file);
        return registry.getPictures().draw(document, registry, resources, width, height, steps);
    }

    /**
     * Clamps a size in pixels to [1, {@value #MAX_SIZE}].
     *
     * @param pixels The size.
     * @return The whole size, rounded.
     */
    private static int clamp(double pixels)
    {
        return (int) Math.clamp(Math.round(pixels), 1L, MAX_SIZE);
    }

    /**
     * Private constructor.
     */
    private DocumentPicture()
    {
        throw new UnsupportedOperationException();
    }
}
