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
package com.b3dgs.lionengine.graphics;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Content of an atlas file, read and checked but for the size of its pages (REQ-ATLAS-005, ADR-0568).
 */
final class AtlasDefinition
{
    /** The pages. */
    private final List<ResourceKey> pages = new ArrayList<>();
    /** The images. */
    private final List<AtlasEntry> entries = new ArrayList<>();
    /** The configuration of each image, for the errors. */
    private final List<Configuration> sources = new ArrayList<>();

    /**
     * Reads an atlas file.
     *
     * @param root The root object of the file.
     * @throws DefinitionException If the content is not valid.
     */
    AtlasDefinition(JsonObject root)
    {
        super();

        final Configuration configuration = new Configuration(root);
        AtlasSchema.HEADER.read(configuration);
        for (final String page : AtlasSchema.PAGES.read(configuration))
        {
            pages.add(key(configuration, AtlasSchema.PAGES.getName(), page));
        }
        final Set<ResourceKey> keys = new HashSet<>();
        for (final Configuration source : AtlasSchema.IMAGES.read(configuration))
        {
            final AtlasEntry entry = readEntry(source);
            if (!keys.add(entry.image()))
            {
                throw source.createError(AtlasSchema.IMAGE.getName(), "Image listed twice: " + entry.image());
            }
            source.checkAllRead();
            entries.add(entry);
            sources.add(source);
        }
        configuration.checkAllRead();
    }

    /**
     * Returns the pages.
     *
     * @return The keys of the pages.
     */
    List<ResourceKey> getPages()
    {
        return pages;
    }

    /**
     * Returns the images.
     *
     * @return The images, in the order of the file.
     */
    List<AtlasEntry> getEntries()
    {
        return entries;
    }

    /**
     * Checks that an image and its border are inside its page.
     *
     * @param index The index of the image.
     * @param width The width of its page.
     * @param height The height of its page.
     * @throws DefinitionException If outside.
     */
    void checkInside(int index, int width, int height)
    {
        if (!entries.get(index).fits(width, height))
        {
            throw sources.get(index).createError(AtlasSchema.IMAGE.getName(),
                                                 "Image outside its page of " + width + " x " + height + " pixels");
        }
    }

    /**
     * Reads an image.
     *
     * @param source The configuration of the image.
     * @return The image.
     * @throws DefinitionException If the content is not valid.
     */
    private AtlasEntry readEntry(Configuration source)
    {
        final int page = AtlasSchema.PAGE.readInt(source);
        if (page >= pages.size())
        {
            throw source.createError(AtlasSchema.PAGE.getName(), "No such page: " + page);
        }
        final int width = AtlasSchema.WIDTH.readInt(source);
        final int height = AtlasSchema.HEIGHT.readInt(source);
        SheetTrim trim = null;
        if (AtlasSchema.TRIMMED.isPresent(source))
        {
            trim = readTrim(AtlasSchema.TRIMMED.read(source), width, height);
        }
        final int x = AtlasSchema.X.readInt(source);
        final int y = AtlasSchema.Y.readInt(source);
        final ResourceKey image = ResourceKey.read(source, AtlasSchema.IMAGE);
        return new AtlasEntry(image, page, x, y, width, height, trim);
    }

    /**
     * Reads the trimmed cells of an image.
     *
     * @param source The configuration of the trim.
     * @param width The width of the trimmed image.
     * @param height The height of the trimmed image.
     * @return The trim.
     * @throws DefinitionException If the content is not valid.
     */
    private static SheetTrim readTrim(Configuration source, int width, int height)
    {
        final int imageWidth = AtlasSchema.TRIM_WIDTH.readInt(source);
        final int imageHeight = AtlasSchema.TRIM_HEIGHT.readInt(source);
        final SheetGrid grid = new SheetGrid(AtlasSchema.CELL_WIDTH.readInt(source),
                                             AtlasSchema.CELL_HEIGHT.readInt(source),
                                             AtlasSchema.COLUMNS.readInt(source),
                                             AtlasSchema.ROWS.readInt(source),
                                             AtlasSchema.MARGIN.readInt(source),
                                             AtlasSchema.SPACING.readInt(source));
        final List<Integer> values = AtlasSchema.FRAMES.read(source);
        final int cells = SheetCells.countColumns(grid, imageWidth) * SheetCells.countRows(grid, imageHeight);
        if (values.size() != cells * AtlasSchema.FRAME)
        {
            throw source.createError(AtlasSchema.FRAMES.getName(),
                                     "Not " + AtlasSchema.FRAME + " integers for each of the " + cells + " cells: "
                                                                   + values.size());
        }
        source.checkAllRead();
        return new SheetTrim(imageWidth, imageHeight, grid, readFrames(source, grid, values, width, height));
    }

    /**
     * Reads the frames of a trim.
     *
     * @param source The configuration of the trim.
     * @param grid The grid of the sheet.
     * @param values The integers of the frames.
     * @param width The width of the trimmed image.
     * @param height The height of the trimmed image.
     * @return The frames.
     * @throws DefinitionException If a frame is outside the trimmed image or its cell.
     */
    private static SheetFrames readFrames(Configuration source,
                                          SheetGrid grid,
                                          List<Integer> values,
                                          int width,
                                          int height)
    {
        final List<SheetFrame> frames = new ArrayList<>(values.size() / AtlasSchema.FRAME);
        for (int i = 0; i < values.size(); i += AtlasSchema.FRAME)
        {
            final SheetFrame frame = new SheetFrame(values.get(i + SheetCells.LEFT).intValue(),
                                                    values.get(i + SheetCells.TOP).intValue(),
                                                    values.get(i + SheetCells.WIDTH).intValue(),
                                                    values.get(i + SheetCells.HEIGHT).intValue(),
                                                    values.get(i + SheetCells.OFFSET_X).intValue(),
                                                    values.get(i + SheetCells.OFFSET_Y).intValue());
            final boolean wide = (long) frame.x() + frame.width() > width;
            final boolean high = (long) frame.y() + frame.height() > height;
            if (wide || high)
            {
                throw source.createError(AtlasSchema.FRAMES.getName(), "Frame outside the trimmed image: " + frame);
            }
            frames.add(frame);
        }
        try
        {
            return new SheetFrames(grid.cellWidth(), grid.cellHeight(), frames);
        }
        catch (final IllegalArgumentException exception)
        {
            throw error(source, AtlasSchema.FRAMES.getName(), exception);
        }
    }

    /**
     * Creates a resource key.
     *
     * @param source The configuration that gives it.
     * @param name The name of the member.
     * @param path The path.
     * @return The key.
     * @throws DefinitionException If the path is not valid.
     */
    private static ResourceKey key(Configuration source, String name, String path)
    {
        try
        {
            return new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            throw error(source, name, exception);
        }
    }

    /**
     * Creates the error of a member refused by a value type.
     *
     * @param source The configuration.
     * @param name The name of the member.
     * @param cause The refusal.
     * @return The error.
     */
    private static DefinitionException error(Configuration source, String name, IllegalArgumentException cause)
    {
        final DefinitionException error = source.createError(name, cause.getMessage());
        error.initCause(cause);
        return error;
    }
}
