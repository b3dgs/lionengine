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
package com.b3dgs.lionengine.editor.view;

import java.io.ByteArrayInputStream;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * What the previews of the files that name images read through: the image cache of a preview, with the decoders of
 * the {@code validate} command, and resources serving the content of an open document, so that a preview reads the
 * document as it is, not the file on the disk ({@link SheetPreview}, {@link ObjectPreview}).
 */
final class PreviewResources
{
    /** The image extensions read by the ImageIO decoder, which the decoders of the engine do not read. */
    private static final String[] IMAGE_IO =
    {
        "jpg", "jpeg", "bmp"
    };

    /**
     * Creates the image cache of a preview: the decoders of the engine for {@code png} and {@code gif} and the
     * {@link ImageIoDecoder} for {@code jpg}, {@code jpeg} and {@code bmp}, as the {@code validate} command reads them.
     *
     * @param resources The resources of the file, which serve its images.
     * @param textures The texture store of the render backend of the view.
     * @return The image cache, owned by the calling thread (ADR-0055).
     */
    static ImageCache createCache(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final ImageIoDecoder decoder = new ImageIoDecoder();
        for (final String extension : IMAGE_IO)
        {
            cache.setDecoder(extension, decoder);
        }
        return cache;
    }

    /**
     * Returns resources that serve the content of a document under its key.
     *
     * @param document The document.
     * @return The resources, read only, serving the canonical bytes of the document at this call.
     */
    static Resources serve(EditDocument document)
    {
        final StreamProvider provider = new StreamProvider();
        final byte[] bytes = document.toBytes();
        provider.register(document.getKey(), () -> new ByteArrayInputStream(bytes));
        return new Resources(provider);
    }

    /**
     * Private constructor.
     */
    private PreviewResources()
    {
        throw new UnsupportedOperationException();
    }
}
