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
import com.b3dgs.lionengine.graphics.AtlasBuilder;
import com.b3dgs.lionengine.graphics.AtlasLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Checks a packing file, and an atlas file, with the images and the sheets they name (REQ-ATLAS-006, ADR-0568). The
 * folders of a packing file are read by the command {@code pack} only.
 */
final class PackingReader
{
    /**
     * Checks a packing file.
     *
     * @param file The file.
     * @throws DefinitionException If the file is not valid, or names an image or a sheet that is not.
     */
    static void readPacking(DataFile file)
    {
        final PackingList list = PackingList.read(file.root());
        final ImageCache cache = EditorImages.createCache(file.resources());
        final AtlasBuilder builder = new AtlasBuilder(file.resources(), cache, list.pageSize());
        check(file.root(), () -> add(builder, list));
    }

    /**
     * Checks an atlas file.
     *
     * @param file The file.
     * @throws DefinitionException If the file is not valid, or a page is missing or not valid.
     */
    static void readAtlas(DataFile file)
    {
        final ImageCache cache = EditorImages.createCache(file.resources());
        check(file.root(), () -> new AtlasLoader(file.resources()).load(cache, file.key()).release());
    }

    /**
     * Adds the images and the sheets a packing file names.
     *
     * @param builder The builder.
     * @param list The content of the file.
     */
    static void add(AtlasBuilder builder, PackingList list)
    {
        for (final ResourceKey image : list.images())
        {
            builder.addImage(image);
        }
        for (final ResourceKey sheet : list.sheets())
        {
            builder.addSheet(sheet);
        }
    }

    /**
     * Runs a check and gives its error a place in the file.
     *
     * @param root The root of the file.
     * @param check The check.
     * @throws DefinitionException If it fails.
     */
    private static void check(JsonValue root, Runnable check)
    {
        try
        {
            check.run();
        }
        catch (final ResourceException exception)
        {
            throw KeyErrors.of(root, exception);
        }
        catch (final ImageDecodingException | IllegalArgumentException exception)
        {
            final DefinitionException error = new DefinitionException(exception.getMessage(), root, null, null);
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Private constructor.
     */
    private PackingReader()
    {
        throw new UnsupportedOperationException();
    }
}
