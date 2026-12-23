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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The pictures of the documents of a project, drawn by the views of the engine the window shows for their format
 * (editor-agents.md, "The command render", ADR-0414): the command {@code render} and the agent server draw a file of
 * the formats that have a view through the pictures of the {@link EditorRegistry}. The views live in a sub-package of
 * the editor, which the commands of this package cannot name, so a launcher gives them
 * ({@link EditorRegistry#setPictures(EditorPictures)}).
 *
 * @since 11.0.0
 */
public interface EditorPictures
{
    /**
     * Tells whether a format has a picture.
     *
     * @param registry The registry of the editor, which gives the views of the formats of the game (never
     *            {@code null}).
     * @param format The format, {@code null} for none.
     * @return {@code true} if {@link #draw} draws a document of this format.
     */
    boolean isDrawn(EditorRegistry registry, String format);

    /**
     * Draws the picture of a document, its current state, after a number of fixed steps of its view, on the calling
     * thread, which needs no display; everything the view loads is released before it returns.
     *
     * @param document The document, of a format drawn ({@link #isDrawn}, never {@code null}).
     * @param registry The registry of the editor (never {@code null}).
     * @param resources The resources the file is read with (never {@code null}).
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param steps The fixed steps of the view run before the frame (positive or zero).
     * @return The pixels of the frame, opaque.
     * @throws IllegalArgumentException If an argument is invalid, the format has no view, or the level is refused.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader of the format refuses the document, or a file it
     *             names.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file it names cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image it names cannot be decoded.
     */
    PixelBuffer draw(EditDocument document,
                     EditorRegistry registry,
                     Resources resources,
                     int width,
                     int height,
                     int steps);
}
