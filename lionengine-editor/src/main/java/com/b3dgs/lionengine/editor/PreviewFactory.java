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
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Creates the view of a document of a format (ADR-0480): a game registers one for a format of its own
 * ({@link EditorRegistry#addPreview(String, PreviewFactory)}). The tab of a document of the format shows it beside the
 * inspector; the command {@code render} and the agent server draw it.
 *
 * <p>
 * A document that changes has its view created again, the last one closed: a view reads its document once.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface PreviewFactory
{
    /**
     * Creates the view of a document.
     *
     * @param document The document, at its current revision (never {@code null}).
     * @param registry The registry of the editor (never {@code null}).
     * @param resources The resources its file is read with, which give the other files as edited (never {@code null}).
     * @param textures The texture store of the render backend of the view (never {@code null}); the scene releases what
     *            it creates there when it is closed.
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @return The view (never {@code null}), closed by the editor.
     * @throws IllegalArgumentException If the document cannot be shown.
     * @throws com.b3dgs.lionengine.DefinitionException If the document or a file it names is refused.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file it names cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image it names cannot be decoded.
     */
    ViewScene create(EditDocument document,
                     EditorRegistry registry,
                     Resources resources,
                     TextureStore textures,
                     int width,
                     int height);
}
