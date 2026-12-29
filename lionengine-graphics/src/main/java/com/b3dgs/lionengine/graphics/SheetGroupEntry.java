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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Sheets of a group and the number of its handles, shared by every {@link SheetGroup} handle acquired on it (ADR-0019,
 * ADR-0026, REQ-SHEET-002).
 *
 * <p>
 * Each sheet holds one handle on its image, acquired from the image cache when the sheet is added; the last release
 * of the group releases them, in the order the sheets were added. Runtime thread only, checked through the cache.
 * </p>
 */
final class SheetGroupEntry
{
    /** Error message of a sheet already in the group. */
    private static final String ERROR_DUPLICATE = "Sheet id already in the group: ";
    /** Error message of a sheet not in the group. */
    private static final String ERROR_UNKNOWN = "Sheet id not in the group: ";
    /** Name of the id argument, for the messages. */
    private static final String NAME_ID = "Id";

    /** The cache of the images. */
    private final ImageCache cache;
    /** The sheets by id. */
    private final Map<ResourceKey, SpriteSheet> sheets = new HashMap<>();
    /** The sheets in the order they were added. */
    private final List<SpriteSheet> order = new ArrayList<>();
    /** Number of handles not released. */
    private int references = 1;

    /**
     * Creates an empty group with one handle.
     *
     * @param cache The cache of the images.
     */
    SheetGroupEntry(ImageCache cache)
    {
        super();

        this.cache = cache;
    }

    /**
     * Checks that the calling thread owns the cache.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache.
     */
    void checkThread()
    {
        cache.checkThread();
    }

    /**
     * Loads the image of a sheet, cuts it into cells and adds the sheet; the image is released if the sheet cannot be
     * created.
     *
     * @param id The id of the sheet.
     * @param image The resource key of its image.
     * @param cut The cutting of the image into cells.
     * @param pivotX The horizontal pivot in pixels, finite.
     * @param pivotY The vertical pivot in pixels, finite.
     * @param content The content of the file of the sheet, which checks the image size before the sheet is created and
     *            gives its animations and templates; {@link SheetCode#INSTANCE} for a sheet added in code.
     * @return The sheet.
     * @throws IllegalArgumentException If an argument is {@code null}, a pivot is not finite, or the cells do not fit
     *             in the image.
     * @throws IllegalStateException If the id is already in the group.
     */
    SpriteSheet add(ResourceKey id,
                    ResourceKey image,
                    BiFunction<ResourceKey, Image, SheetCells> cut,
                    double pivotX,
                    double pivotY,
                    SheetContent content)
    {
        checkNew(id, image, pivotX, pivotY);
        final Image handle = cache.load(image);
        final SheetCells cells;
        try
        {
            content.check(handle.getWidth(), handle.getHeight());
            cells = cut.apply(id, handle);
        }
        catch (final IllegalArgumentException | DefinitionException exception)
        {
            handle.release();
            throw exception;
        }
        return store(id, handle, cells, pivotX, pivotY, content);
    }

    /**
     * Adds a sheet cut into a grid: on the trimmed image an atlas file gave for this image and this grid, else on the
     * image itself (ADR-0568).
     *
     * @param id The id of the sheet.
     * @param image The resource key of its image.
     * @param grid The grid.
     * @param pivotX The horizontal pivot in pixels, finite.
     * @param pivotY The vertical pivot in pixels, finite.
     * @param content The content of the file of the sheet.
     * @return The sheet.
     * @throws IllegalArgumentException If an argument is {@code null}, a pivot is not finite, or the cells do not fit
     *             in the image.
     * @throws IllegalStateException If the id is already in the group.
     */
    SpriteSheet add(ResourceKey id,
                    ResourceKey image,
                    SheetGrid grid,
                    double pivotX,
                    double pivotY,
                    SheetContent content)
    {
        checkNew(id, image, pivotX, pivotY);
        final ImageEntry trimmed = cache.getTrimmed(image, grid);
        final SpriteSheet sheet;
        if (trimmed == null)
        {
            sheet = add(id, image, (key, handle) -> SheetCells.of(key, handle, grid), pivotX, pivotY, content);
        }
        else
        {
            final SheetTrim trim = trimmed.getTrim();
            content.check(trim.imageWidth(), trim.imageHeight());
            final Image handle = trimmed.acquire();
            sheet = store(id, handle, SheetCells.of(id, handle, trim.frames()), pivotX, pivotY, content);
        }
        return sheet;
    }

    /**
     * Adds a sheet cut into a grid on pixels, cached or shared; the image is released if the sheet cannot be created.
     *
     * @param id The id of the sheet, and the key of its image.
     * @param discriminator The discriminator of the image.
     * @param pixels The pixels, not used if the image is cached.
     * @param grid The grid.
     * @return The sheet.
     * @throws IllegalArgumentException If the id is {@code null}, the discriminator is empty, or the grid does not fit
     *             in the image.
     * @throws IllegalStateException If the id is already in the group.
     */
    SpriteSheet add(ResourceKey id, String discriminator, PixelBuffer pixels, SheetGrid grid)
    {
        final double pivotX = grid.cellWidth() / 2.0;
        final double pivotY = grid.cellHeight() / 2.0;
        checkNew(id, id, pivotX, pivotY);
        final boolean cached = !discriminator.isEmpty() && cache.has(id, discriminator);
        final Image handle = cached ? cache.acquire(id, discriminator) : cache.add(id, discriminator, pixels);
        try
        {
            return store(id, handle, SheetCells.of(id, handle, grid), pivotX, pivotY, SheetCode.INSTANCE);
        }
        catch (final IllegalArgumentException exception)
        {
            handle.release();
            throw exception;
        }
    }

    /**
     * Checks the arguments of a new sheet.
     *
     * @param id The id of the sheet.
     * @param image The resource key of its image.
     * @param pivotX The horizontal pivot in pixels.
     * @param pivotY The vertical pivot in pixels.
     * @throws IllegalArgumentException If an argument is {@code null}, or a pivot is not finite.
     * @throws IllegalStateException If the id is already in the group.
     */
    private void checkNew(ResourceKey id, ResourceKey image, double pivotX, double pivotY)
    {
        Checks.notNull(id, NAME_ID);
        Checks.notNull(image, "Image");
        Checks.finite(pivotX, pivotY, "Pivot");
        if (sheets.containsKey(id))
        {
            throw new IllegalStateException(ERROR_DUPLICATE + id);
        }
    }

    /**
     * Creates a sheet and adds it.
     *
     * @param id The id of the sheet.
     * @param handle The handle on its image, owned by the group from now on.
     * @param cells The cells.
     * @param pivotX The horizontal pivot in pixels.
     * @param pivotY The vertical pivot in pixels.
     * @param content The content of the file of the sheet.
     * @return The sheet.
     */
    private SpriteSheet store(ResourceKey id,
                              Image handle,
                              SheetCells cells,
                              double pivotX,
                              double pivotY,
                              SheetContent content)
    {
        final SpriteSheet sheet = new SpriteSheet(id,
                                                  handle,
                                                  cells,
                                                  pivotX,
                                                  pivotY,
                                                  content.getAnimations(),
                                                  content.getTemplates());
        sheets.put(id, sheet);
        order.add(sheet);
        return sheet;
    }

    /**
     * Returns a sheet.
     *
     * @param id The id of the sheet.
     * @return The sheet.
     * @throws IllegalArgumentException If the id is {@code null}.
     * @throws IllegalStateException If the id is not in the group.
     */
    SpriteSheet get(ResourceKey id)
    {
        Checks.notNull(id, NAME_ID);
        final SpriteSheet sheet = sheets.get(id);
        if (sheet == null)
        {
            throw new IllegalStateException(ERROR_UNKNOWN + id);
        }
        return sheet;
    }

    /**
     * Tells whether a sheet is in the group.
     *
     * @param id The id of the sheet.
     * @return {@code true} if the group holds a sheet under this id.
     * @throws IllegalArgumentException If the id is {@code null}.
     */
    boolean has(ResourceKey id)
    {
        Checks.notNull(id, NAME_ID);
        return sheets.containsKey(id);
    }

    /**
     * Returns the number of sheets.
     *
     * @return The number of sheets in the group.
     */
    int size()
    {
        return order.size();
    }

    /**
     * Creates an empty group with one handle over the same cache.
     *
     * @return The new group.
     */
    SheetGroupEntry createEmpty()
    {
        return new SheetGroupEntry(cache);
    }

    /**
     * Adds a handle.
     */
    void acquire()
    {
        references++;
    }

    /**
     * Releases a handle; the last one releases the image of every sheet.
     */
    void release()
    {
        references--;
        if (references == 0)
        {
            final int count = order.size();
            for (int i = 0; i < count; i++)
            {
                order.get(i).getImage().release();
            }
            order.clear();
            sheets.clear();
        }
    }
}
