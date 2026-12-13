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
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Reads a file that puts a sheet in a {@link SheetGroup}, with the loader of the engine, which also checks the frames
 * or the tiles and the grid against the image: a sprite sheet definition file ({@value SheetLoader#FORMAT}) with the
 * {@link SheetLoader} ({@link #sheets()}), a tileset file ({@value TilesetLoader#FORMAT}) with the
 * {@link TilesetLoader} ({@link #tilesets()}, ADR-0384). The image is loaded from the resources of the file, by an
 * image cache over a {@link HeadlessTextures}, with the decoders of the engine for {@code png} and {@code gif} and the
 * {@link ImageIoDecoder} for {@code jpg}, {@code jpeg} and {@code bmp}.
 *
 * <p>
 * A resource the file names (its image, the rules file of a tileset) that is missing or cannot be read is an error of
 * the file, located at the member that names it ({@link KeyErrors}); an image that cannot be decoded is an error
 * located at its {@value #IMAGE} member. The image is released after the check.
 * </p>
 */
final class SheetReader implements FormatReader
{
    /** The member of the image. */
    static final String IMAGE = "image";
    /** The extensions the ImageIO decoder reads, which the decoders of the engine do not. */
    private static final String[] IMAGE_IO = {"jpg", "jpeg", "bmp"};

    /**
     * Returns the reader of the sprite sheet files.
     *
     * @return The reader, over the {@link SheetLoader}.
     */
    static SheetReader sheets()
    {
        return new SheetReader((resources, group, key) -> new SheetLoader(resources).load(group, key));
    }

    /**
     * Returns the reader of the tileset files.
     *
     * @return The reader, over the {@link TilesetLoader}.
     */
    static SheetReader tilesets()
    {
        return new SheetReader((resources, group, key) -> new TilesetLoader(resources).load(group, key));
    }

    /** The loader of the format. */
    private final Loader loader;

    /**
     * Creates the reader.
     *
     * @param loader The loader of the format.
     */
    private SheetReader(Loader loader)
    {
        super();

        this.loader = loader;
    }

    /**
     * Creates a sheet group over headless textures, its images decoded by the decoders of the engine for {@code png}
     * and {@code gif} and the {@link ImageIoDecoder} for {@code jpg}, {@code jpeg} and {@code bmp}: the group of a
     * check, or of an import (level-format.md decision 14).
     *
     * @param resources The resources the images are read from.
     * @return The group, owned by the caller, who releases it ({@link SheetGroup#release()}).
     */
    static SheetGroup group(Resources resources)
    {
        final ImageCache cache = new ImageCache(resources, new HeadlessTextures());
        final ImageIoDecoder decoder = new ImageIoDecoder();
        for (final String extension : IMAGE_IO)
        {
            cache.setDecoder(extension, decoder);
        }
        return new SheetGroup(cache);
    }

    @Override
    public void read(DataFile file)
    {
        final SheetGroup group = group(file.resources());
        try
        {
            loader.load(file.resources(), group, file.key());
        }
        catch (final ResourceException exception)
        {
            throw KeyErrors.of(file.root(), exception);
        }
        catch (final ImageDecodingException exception)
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

    /**
     * Loads a file of the format into a group.
     */
    @FunctionalInterface
    private interface Loader
    {
        /**
         * Loads a file into a group.
         *
         * @param resources The resources of the file.
         * @param group The group receiving the sheet.
         * @param key The key of the file.
         */
        void load(Resources resources, SheetGroup group, ResourceKey key);
    }
}
