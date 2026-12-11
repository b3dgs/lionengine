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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * Reads a sprite sheet definition file ({@value SheetLoader#FORMAT}) with the {@link SheetLoader} of the engine, which
 * also checks the frames and the grid against the image: the image is loaded from the resources of the file, by an
 * image cache over a {@link HeadlessTextures}, with the decoders of the engine for {@code png} and {@code gif} and the
 * {@link ImageIoDecoder} for {@code jpg}, {@code jpeg} and {@code bmp}.
 *
 * <p>
 * An image that is missing, cannot be read or cannot be decoded is an error of the file, located at its
 * {@value #IMAGE} member. The image is released after the check.
 * </p>
 */
final class SheetReader implements FormatReader
{
    /** The member of the image. */
    static final String IMAGE = "image";
    /** The extensions the ImageIO decoder reads, which the decoders of the engine do not. */
    private static final String[] IMAGE_IO = {"jpg", "jpeg", "bmp"};

    /**
     * Creates the reader.
     */
    SheetReader()
    {
        super();
    }

    @Override
    public void read(DataFile file)
    {
        final ImageCache cache = new ImageCache(file.resources(), new HeadlessTextures());
        final ImageIoDecoder decoder = new ImageIoDecoder();
        for (final String extension : IMAGE_IO)
        {
            cache.setDecoder(extension, decoder);
        }
        final SheetGroup group = new SheetGroup(cache);
        try
        {
            new SheetLoader(file.resources()).load(group, file.key());
        }
        catch (final ResourceException | ImageDecodingException exception)
        {
            final DefinitionException error = new DefinitionException(exception.getMessage(),
                                                                      image(file.root()),
                                                                      null,
                                                                      IMAGE);
            error.initCause(exception);
            throw error;
        }
        finally
        {
            group.release();
        }
    }

    /**
     * Returns the value of the image member of a sheet file, to locate an error of its image.
     *
     * @param root The root of the file.
     * @return The value of {@value #IMAGE}, the root if the file has none.
     */
    private static JsonValue image(JsonValue root)
    {
        JsonValue value = null;
        if (root.getKind() == JsonValue.Kind.OBJECT)
        {
            value = root.asObject().get(IMAGE);
        }
        return value == null ? root : value;
    }
}
