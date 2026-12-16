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
import java.util.Set;

import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The pictures of the data files of a project (editor-agents.md decision 1, ADR-0414): the formats drawn, the size of
 * a picture when none is given, and the picture of a document drawn by the {@link EditorPictures} of the registry.
 */
final class DocumentPicture
{
    /** Largest width and height of a picture, in pixels. */
    static final int MAX_SIZE = 4096;
    /** Width of a picture other than a level when none is given, in pixels. */
    static final int DEFAULT_WIDTH = 320;
    /** Height of a picture other than a level when none is given, in pixels. */
    static final int DEFAULT_HEIGHT = 240;
    /** The formats drawn, those the window previews. */
    private static final Set<String> FORMATS = Set.of(LevelReader.FORMAT,
                                                      ObjectDefinition.FORMAT,
                                                      SheetLoader.FORMAT,
                                                      ParticleLoader.FORMAT);
    /** Refusal of a launcher without pictures. */
    static final String NO_PICTURES = "No pictures: the launcher gives no views of the engine";

    /**
     * Tells whether a format has a picture.
     *
     * @param format The format, {@code null} for none.
     * @return {@code true} for a level, an object definition, a sprite sheet or a particle file.
     */
    static boolean isDrawn(String format)
    {
        return format != null && FORMATS.contains(format);
    }

    /**
     * Returns the size of the picture of a document when none is given: the whole level at scale 1, each side clamped
     * to [1, {@value #MAX_SIZE}], or {@value #DEFAULT_WIDTH} x {@value #DEFAULT_HEIGHT} for any other format.
     *
     * @param document The document (never {@code null}).
     * @param registry The registry of the editor (never {@code null}).
     * @param resources The resources of the file (never {@code null}).
     * @return The width and the height, in pixels.
     * @throws com.b3dgs.lionengine.DefinitionException If the level reader refuses the level or a tileset it names.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset of the level cannot be read.
     */
    static int[] getDefaultSize(EditDocument document, EditorRegistry registry, Resources resources)
    {
        final int[] size =
        {
            DEFAULT_WIDTH, DEFAULT_HEIGHT
        };
        if (LevelReader.FORMAT.equals(document.getFormat()))
        {
            final Level level = LevelReader.read(document.getRoot(),
                                                 registry.getLevelProperties(),
                                                 null,
                                                 new TilesetLoader(resources));
            final double pixels = level.tileSize() * registry.getPixelsPerMeter();
            size[0] = clamp(level.width() * pixels);
            size[1] = clamp(level.height() * pixels);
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
        if (document == null || !isDrawn(document.getFormat()))
        {
            throw new IllegalArgumentException("No picture of " + file);
        }
        final EditorRegistry registry = workspace.getRegistry();
        final EditorPictures pictures = registry.getPictures();
        if (pictures == null)
        {
            throw new IllegalArgumentException(NO_PICTURES);
        }
        return pictures.draw(document, registry, workspace.getResources(file), width, height, steps);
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
