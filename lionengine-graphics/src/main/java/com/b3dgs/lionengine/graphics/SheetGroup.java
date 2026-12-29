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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Sprite sheets grouped under unique ids, acquired and released together, for example by a scene and the tile map it
 * loads (ADR-0007, ADR-0019, ADR-0021, ADR-0026, ADR-0028, ADR-0055, REQ-SHEET-002, REQ-RT-005).
 *
 * <p>
 * A group is created empty with an {@link ImageCache}, and its creator holds its first handle. Each sheet is added
 * under an id in the resource-key form (ADR-0007), usually the key of its definition file or of its image, unique in
 * the group: an id already in the group is refused when the sheet is added, an id not in the group when it is looked
 * up, both with an {@link IllegalStateException} naming the id. Adding a sheet loads its image through the cache, so
 * sheets of several groups over the same image share its pixels and texture.
 * </p>
 *
 * <p>
 * A group is reference-counted, as the images of the cache are: {@link #acquire()} returns a new handle on the same
 * group, for example for a tile map that keeps its tileset (ADR-0028), and each handle is released by the code that
 * acquired it, normally the scene on exit. Releasing a handle is idempotent. The last release releases the images of
 * every sheet of the group together (scope release, ADR-0019); a released handle refuses every other call.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018); every call but {@link #isReleased()} and {@link #release()} of a released
 * handle throws an {@link IllegalStateException} on another thread than the owner of the cache (ADR-0055).
 * </p>
 *
 * @since 11.0.0
 */
public final class SheetGroup
{
    /** Name of the grid argument, for the messages. */
    private static final String NAME_GRID = "Grid";
    /** Name of the frames argument, for the messages. */
    private static final String NAME_FRAMES = "Frames";
    /** Error message of a released handle. */
    private static final String ERROR_RELEASED = "Sheet group released";

    /** The shared group. */
    private final SheetGroupEntry entry;
    /** {@code true} once released. */
    private boolean released;

    /**
     * Creates an empty group, whose first handle is this one.
     *
     * @param cache The cache that loads the images of the sheets (never {@code null}).
     * @throws IllegalArgumentException If the cache is {@code null}.
     */
    public SheetGroup(ImageCache cache)
    {
        super();

        Checks.notNull(cache, "Cache");
        entry = new SheetGroupEntry(cache);
    }

    /**
     * Creates another handle on a group.
     *
     * @param entry The shared group, whose count includes this handle.
     */
    private SheetGroup(SheetGroupEntry entry)
    {
        super();

        this.entry = entry;
    }

    /**
     * Adds a sheet: loads its image through the cache and cuts it into the grid.
     *
     * @param id The id of the sheet, unique in the group (never {@code null}).
     * @param image The resource key of the image (never {@code null}).
     * @param grid The grid of the sheet (never {@code null}).
     * @return The sheet, also returned by {@link #get(ResourceKey)}.
     * @throws IllegalArgumentException If an argument is {@code null}, or the grid does not fit in the image: no cell
     *             fits, or the given columns or rows do not; nothing is added and the image is released.
     * @throws IllegalStateException If the id is already in the group, if the handle is released, if the image would
     *             exceed the limit of the cache, or if called on another thread than the owner of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws ImageDecodingException If the image cannot be decoded.
     */
    public SpriteSheet add(ResourceKey id, ResourceKey image, SheetGrid grid)
    {
        checkUsable();
        Checks.notNull(grid, NAME_GRID);
        return add(id, image, grid, grid.cellWidth() / 2.0, grid.cellHeight() / 2.0, SheetCode.INSTANCE);
    }

    /**
     * Adds a sheet with the pivot of its cells: loads its image through the cache and cuts it into the grid.
     *
     * @param id The id of the sheet, unique in the group (never {@code null}).
     * @param image The resource key of the image (never {@code null}).
     * @param grid The grid of the sheet (never {@code null}).
     * @param pivotX The horizontal pivot of the cells, in pixels from their left edge (finite; may be outside the
     *            cell).
     * @param pivotY The vertical pivot of the cells, in pixels from their top edge (finite; may be outside the cell).
     * @return The sheet, also returned by {@link #get(ResourceKey)}.
     * @throws IllegalArgumentException If an argument is {@code null}, a pivot is not finite, or the grid does not
     *             fit in the image: no cell fits, or the given columns or rows do not; nothing is added and the image
     *             is released.
     * @throws IllegalStateException If the id is already in the group, if the handle is released, if the image would
     *             exceed the limit of the cache, or if called on another thread than the owner of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws ImageDecodingException If the image cannot be decoded.
     */
    public SpriteSheet add(ResourceKey id, ResourceKey image, SheetGrid grid, double pivotX, double pivotY)
    {
        return add(id, image, grid, pivotX, pivotY, SheetCode.INSTANCE);
    }

    /**
     * Adds a frame sheet: loads its image through the cache and keeps the rectangles of its frames (ADR-0237,
     * REQ-ATLAS-003). The pivot of the frames is the center of the frame size.
     *
     * @param id The id of the sheet, unique in the group (never {@code null}).
     * @param image The resource key of the image (never {@code null}).
     * @param frames The frames of the sheet (never {@code null}).
     * @return The sheet, also returned by {@link #get(ResourceKey)}.
     * @throws IllegalArgumentException If an argument is {@code null}, or a frame is outside the image; nothing is
     *             added and the image is released.
     * @throws IllegalStateException If the id is already in the group, if the handle is released, if the image would
     *             exceed the limit of the cache, or if called on another thread than the owner of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws ImageDecodingException If the image cannot be decoded.
     */
    public SpriteSheet add(ResourceKey id, ResourceKey image, SheetFrames frames)
    {
        checkUsable();
        Checks.notNull(frames, NAME_FRAMES);
        return add(id, image, frames, frames.frameWidth() / 2.0, frames.frameHeight() / 2.0, SheetCode.INSTANCE);
    }

    /**
     * Adds a frame sheet with the pivot of its frames: loads its image through the cache and keeps the rectangles of
     * its frames (ADR-0237, REQ-ATLAS-003).
     *
     * @param id The id of the sheet, unique in the group (never {@code null}).
     * @param image The resource key of the image (never {@code null}).
     * @param frames The frames of the sheet (never {@code null}).
     * @param pivotX The horizontal pivot of the frames, in pixels from the left edge of the frame size (finite; may be
     *            outside the frame).
     * @param pivotY The vertical pivot of the frames, in pixels from the top edge of the frame size (finite; may be
     *            outside the frame).
     * @return The sheet, also returned by {@link #get(ResourceKey)}.
     * @throws IllegalArgumentException If an argument is {@code null}, a pivot is not finite, or a frame is outside
     *             the image; nothing is added and the image is released.
     * @throws IllegalStateException If the id is already in the group, if the handle is released, if the image would
     *             exceed the limit of the cache, or if called on another thread than the owner of the cache.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the image is missing or cannot be read.
     * @throws ImageDecodingException If the image cannot be decoded.
     */
    public SpriteSheet add(ResourceKey id, ResourceKey image, SheetFrames frames, double pivotX, double pivotY)
    {
        return add(id, image, frames, pivotX, pivotY, SheetCode.INSTANCE);
    }

    /**
     * Adds a sheet whose image is made of pixels of the caller instead of an image file, for example a font drawn while
     * the game runs (REQ-TEXT-004, ADR-0606). The pivot of the cells is their center.
     *
     * <p>
     * The pixels are copied into the cache under the id of the sheet and a discriminator, as
     * {@link ImageCache#add(ResourceKey, String, PixelBuffer)} does. When an image is already cached there, by another
     * group, the sheet shares it and the pixels given are not used: the discriminator tells everything the pixels
     * depend on, besides the id.
     * </p>
     *
     * @param id The id of the sheet, unique in the group (never {@code null}).
     * @param discriminator The discriminator of the image (not empty).
     * @param pixels The pixels, copied (never {@code null}).
     * @param grid The grid of the sheet (never {@code null}).
     * @return The sheet, also returned by {@link #get(ResourceKey)}.
     * @throws IllegalArgumentException If an argument is {@code null}, the discriminator is empty, or the grid does not
     *             fit in the image; nothing is added.
     * @throws IllegalStateException If the id is already in the group, if the handle is released, if the image would
     *             exceed the limit of the cache, or if called on another thread than the owner of the cache.
     */
    public SpriteSheet add(ResourceKey id, String discriminator, PixelBuffer pixels, SheetGrid grid)
    {
        checkUsable();
        Checks.notNull(discriminator, "Discriminator");
        Checks.notNull(pixels, "Pixels");
        Checks.notNull(grid, NAME_GRID);
        return entry.add(id, discriminator, pixels, grid);
    }

    /**
     * Adds a sheet read from a file, after a check of the image size, with the animations and templates of the file,
     * for {@link SheetLoader} and {@link FontLoader}.
     *
     * @param id The id of the sheet.
     * @param image The resource key of the image.
     * @param grid The grid of the sheet.
     * @param pivotX The horizontal pivot of the cells, in pixels.
     * @param pivotY The vertical pivot of the cells, in pixels.
     * @param definition The content of the file, whose check of the image may throw before the sheet is created.
     * @return The sheet.
     */
    SpriteSheet add(ResourceKey id,
                    ResourceKey image,
                    SheetGrid grid,
                    double pivotX,
                    double pivotY,
                    SheetContent definition)
    {
        checkUsable();
        Checks.notNull(grid, NAME_GRID);
        return entry.add(id, image, grid, pivotX, pivotY, definition);
    }

    /**
     * Adds a frame sheet read from a file, after a check of the image size, with the animations and templates of the
     * file, for {@link AsepriteLoader}.
     *
     * @param id The id of the sheet.
     * @param image The resource key of the image.
     * @param frames The frames of the sheet.
     * @param pivotX The horizontal pivot of the frames, in pixels.
     * @param pivotY The vertical pivot of the frames, in pixels.
     * @param definition The content of the file, whose check of the image may throw before the sheet is created.
     * @return The sheet.
     */
    SpriteSheet add(ResourceKey id,
                    ResourceKey image,
                    SheetFrames frames,
                    double pivotX,
                    double pivotY,
                    SheetContent definition)
    {
        checkUsable();
        Checks.notNull(frames, NAME_FRAMES);
        return entry.add(id, image, (key, handle) -> SheetCells.of(key, handle, frames), pivotX, pivotY, definition);
    }

    /**
     * Returns a sheet of the group.
     *
     * @param id The id of the sheet (never {@code null}).
     * @return The sheet.
     * @throws IllegalArgumentException If the id is {@code null}.
     * @throws IllegalStateException If the id is not in the group (see {@link #has(ResourceKey)}), if the handle is
     *             released, or if called on another thread than the owner of the cache.
     */
    public SpriteSheet get(ResourceKey id)
    {
        checkUsable();
        return entry.get(id);
    }

    /**
     * Tells whether a sheet is in the group.
     *
     * @param id The id of the sheet (never {@code null}).
     * @return {@code true} if the group holds a sheet under this id.
     * @throws IllegalArgumentException If the id is {@code null}.
     * @throws IllegalStateException If the handle is released, or if called on another thread than the owner of the
     *             cache.
     */
    public boolean has(ResourceKey id)
    {
        checkUsable();
        return entry.has(id);
    }

    /**
     * Returns the number of sheets of the group.
     *
     * @return The number of sheets.
     * @throws IllegalStateException If the handle is released, or if called on another thread than the owner of the
     *             cache.
     */
    public int size()
    {
        checkUsable();
        return entry.size();
    }

    /**
     * Acquires another handle on the group, for another user that releases it on its own.
     *
     * @return A new handle on the same group.
     * @throws IllegalStateException If this handle is released, or if called on another thread than the owner of the
     *             cache.
     */
    public SheetGroup acquire()
    {
        checkUsable();
        entry.acquire();
        return new SheetGroup(entry);
    }

    /**
     * Creates another group, empty, over the image cache of this one, for a loader that adds several sheets in one call
     * and must leave this group unchanged when one of them fails (REQ-MAP-011, REQ-MAP-015).
     *
     * <p>
     * The loader adds its sheets to the new group first: an image that is missing, cannot be read or decoded, does not
     * hold its grid or exceeds the limit of the cache fails there. When all are in, it adds them to this group, which
     * shares the images already in the cache, so nothing is read again and none of these failures can happen. It
     * releases the new group in both cases. The two groups are independent: neither sees the ids of the other, and the
     * release of one releases nothing of the other.
     * </p>
     *
     * @return The first handle of the new group, released by the caller.
     * @throws IllegalStateException If this handle is released, or if called on another thread than the owner of the
     *             cache.
     */
    public SheetGroup createEmpty()
    {
        checkUsable();
        return new SheetGroup(entry.createEmpty());
    }

    /**
     * Tells whether the handle is released.
     *
     * @return {@code true} once {@link #release()} was called.
     */
    public boolean isReleased()
    {
        return released;
    }

    /**
     * Releases this handle. Idempotent: a second call has no effect. The last release of the group releases the image
     * of every sheet.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache; the handle stays
     *             acquired then.
     */
    public void release()
    {
        if (!released)
        {
            entry.checkThread();
            entry.release();
            released = true;
        }
    }

    /**
     * Checks the thread, then that the handle is not released.
     *
     * @throws IllegalStateException If called on another thread than the owner of the cache, or if the handle is
     *             released.
     */
    void checkUsable()
    {
        entry.checkThread();
        if (released)
        {
            throw new IllegalStateException(ERROR_RELEASED);
        }
    }
}
