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
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * Resources serving the content of an open document, so that a preview reads the document as it is, not the file on the
 * disk ({@link SheetPreview}, {@link ObjectPreview}).
 */
final class PreviewResources
{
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
