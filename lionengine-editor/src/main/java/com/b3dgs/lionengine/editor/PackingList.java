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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What the command {@code pack} puts in an atlas, {@code "format": "lionengine.packing"} (REQ-ATLAS-006, ADR-0568).
 *
 * @param atlas The key of the atlas file written.
 * @param pageSize The largest size of a page, in pixels.
 * @param images The images packed whole.
 * @param sheets The sheet files packed trimmed.
 * @param sheetFolders The folders of the resources whose sheet files are packed trimmed.
 */
record PackingList(ResourceKey atlas,
                   int pageSize,
                   List<ResourceKey> images,
                   List<ResourceKey> sheets,
                   List<String> sheetFolders)
{
    /** The format of the file. */
    static final String FORMAT = "lionengine.packing";
    /** The version of the format. */
    static final int VERSION = 1;
    /** The schema of the file. */
    static final Schema SCHEMA = new Schema();

    /** The header. */
    private static final FormatHeader HEADER = SCHEMA.header(FORMAT, VERSION);
    /** The atlas. */
    private static final Parameter<String> ATLAS_KEY = SCHEMA.resourceKey("atlas")
                                                             .description("Resource key of the atlas file written; its"
                                                                          + " pages are beside it, named after it.")
                                                             .required();
    /** The size of a page. */
    private static final Parameter<Integer> PAGE_SIZE = SCHEMA.integer("pageSize")
                                                              .unit(Unit.PIXELS)
                                                              .description("Largest size of a page on each side;"
                                                                           + " every device draws the default.")
                                                              .min(1)
                                                              .max(ImageAtlas.MAX_PAGE_SIZE)
                                                              .defaultValue(ImageAtlas.DEFAULT_PAGE_SIZE);
    /** The images. */
    private static final Parameter<List<String>> IMAGE_KEYS = SCHEMA.resourceKey("images")
                                                                    .list()
                                                                    .description("Resource keys of the images packed"
                                                                                 + " whole: tilesets, fonts, pictures,"
                                                                                 + " and the image of a sheet to keep"
                                                                                 + " untrimmed.")
                                                                    .defaultValue(List.of());
    /** The sheets. */
    private static final Parameter<List<String>> SHEET_KEYS = SCHEMA.resourceKey("sheets")
                                                                    .list()
                                                                    .description("Resource keys of the sprite sheet files"
                                                                                 + " whose cells are cut to their visible"
                                                                                 + " part.")
                                                                    .defaultValue(List.of());
    /** The folders of sheets. */
    private static final Parameter<List<String>> SHEET_FOLDERS = SCHEMA.resourceKey("sheetFolders")
                                                                       .list()
                                                                       .description("Folders of the resources whose"
                                                                                    + " sprite sheet files, at any"
                                                                                    + " depth, are packed as sheets.")
                                                                       .defaultValue(List.of());

    static
    {
        SCHEMA.close();
    }

    /**
     * Reads a file.
     *
     * @param root The root of the file.
     * @return The list.
     * @throws DefinitionException If the content is not valid.
     */
    static PackingList read(JsonValue root)
    {
        final Configuration configuration = new Configuration(root.asObject());
        HEADER.read(configuration);
        final PackingList list = new PackingList(ResourceKey.read(configuration, ATLAS_KEY),
                                                 PAGE_SIZE.readInt(configuration),
                                                 keys(configuration, IMAGE_KEYS),
                                                 keys(configuration, SHEET_KEYS),
                                                 folders(configuration));
        configuration.checkAllRead();
        return list;
    }

    /**
     * Reads resource keys.
     *
     * @param configuration The configuration.
     * @param parameter The list.
     * @return The keys.
     * @throws DefinitionException If one is not valid.
     */
    private static List<ResourceKey> keys(Configuration configuration, Parameter<List<String>> parameter)
    {
        final List<ResourceKey> keys = new ArrayList<>();
        for (final String path : parameter.read(configuration))
        {
            try
            {
                keys.add(new ResourceKey(path));
            }
            catch (final IllegalArgumentException exception)
            {
                final DefinitionException error = configuration.createError(parameter.getName(),
                                                                            exception.getMessage());
                error.initCause(exception);
                throw error;
            }
        }
        return keys;
    }

    /**
     * Reads the folders of sheets, paths of the same form as a resource key.
     *
     * @param configuration The configuration.
     * @return The folders.
     * @throws DefinitionException If one is not valid.
     */
    private static List<String> folders(Configuration configuration)
    {
        final List<String> folders = new ArrayList<>();
        for (final ResourceKey folder : keys(configuration, SHEET_FOLDERS))
        {
            folders.add(folder.path());
        }
        return folders;
    }

    /**
     * Tells whether nothing is listed.
     *
     * @return {@code true} without an image, a sheet nor a folder.
     */
    boolean isEmpty()
    {
        return images.isEmpty() && sheets.isEmpty() && sheetFolders.isEmpty();
    }
}
