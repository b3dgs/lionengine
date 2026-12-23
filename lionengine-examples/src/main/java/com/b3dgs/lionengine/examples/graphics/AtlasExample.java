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
package com.b3dgs.lionengine.examples.graphics;

import java.util.List;

import com.b3dgs.lionengine.examples.DrawnEntries;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Packs the images of four sprite sheets into one texture and counts the texture changes of a layer of their sprites,
 * before and after (REQ-ATLAS-001, REQ-ATLAS-002, ADR-0228).
 *
 * <p>
 * The OpenGL renderer draws the entries of a frame in batches that share a texture, so sprites of several sheets
 * interleaved in one layer cost one draw call per texture change. A game lists the images it draws together and gives
 * the list to {@link ImageCache#pack(List)} once, before it creates its sheets: the cache decodes them and packs them
 * into a shared page, and every later load of one of those images, here through a {@link SheetGroup}, shares the
 * packed image. Sheets and sprites do not change: each draws its cells at their place in the page. The game keeps the
 * {@link ImageAtlas} while it draws the images and releases it with its scene; an image leaves the cache with its
 * last handle and the page with its last image.
 * </p>
 *
 * @since 11.0.0
 */
public final class AtlasExample
{
    /** Keys of the sheet images, in the game data: each two cells of {@link #CELL} pixels in a row. */
    public static final List<ResourceKey> IMAGES = List.of(new ResourceKey("sprites/hero.png"),
                                                           new ResourceKey("sprites/coin.png"),
                                                           new ResourceKey("sprites/bat.png"),
                                                           new ResourceKey("sprites/gem.png"));
    /** Side of a cell, in pixels. */
    public static final int CELL = 16;
    /** Sprites drawn in the layer: two of each sheet, interleaved. */
    public static final int SPRITES = 8;
    /** Width of the frame, in pixels. */
    private static final int WIDTH = 320;
    /** Height of the frame, in pixels. */
    private static final int HEIGHT = 180;

    /**
     * Private constructor.
     */
    private AtlasExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Draws the layer from the images with their own textures, then packs them and draws the layer again.
     *
     * @param resources The resources holding the {@link #IMAGES}.
     * @param textures The texture store of the render backend.
     * @return The texture changes of the layer before and after packing, the pages and the memory of the cache.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup plain = createSheets(cache);
        final int before = draw(plain);
        final long bytesBefore = cache.getUsedBytes();
        plain.release();

        final ImageAtlas atlas = cache.pack(IMAGES);
        final SheetGroup packed = createSheets(cache);
        final int after = draw(packed);
        final long bytesAfter = cache.getUsedBytes();
        packed.release();
        final int pages = atlas.getPageCount();
        atlas.release();

        return new Result(before, after, pages, bytesBefore, bytesAfter, cache.size());
    }

    /**
     * Counts the texture changes of a frame in presentation order: the batches of the OpenGL renderer when every entry
     * shares a blend mode and a viewport.
     *
     * @param commands The commands of the frame.
     * @return The number of runs of entries with the same texture.
     */
    public static int countTextureChanges(CommandBuffer commands)
    {
        int changes = 0;
        int texture = 0;
        for (int rank = 0; rank < commands.size(); rank++)
        {
            final RenderCommand command = DrawnEntries.drawn(commands, rank);
            if (rank == 0 || command.getTexture() != texture)
            {
                texture = command.getTexture();
                changes++;
            }
        }
        return changes;
    }

    /**
     * Creates the sheet of each image, the image as its id.
     *
     * @param cache The image cache.
     * @return The sheets, to release.
     */
    private static SheetGroup createSheets(ImageCache cache)
    {
        final SheetGroup group = new SheetGroup(cache);
        for (final ResourceKey image : IMAGES)
        {
            group.add(image, image, new SheetGrid(CELL, CELL));
        }
        return group;
    }

    /**
     * Draws {@link #SPRITES} sprites of the sheets interleaved in one layer.
     *
     * @param sheets The sheets.
     * @return The texture changes of the layer.
     */
    private static int draw(SheetGroup sheets)
    {
        final Sprite[] sprites = new Sprite[IMAGES.size()];
        for (int i = 0; i < sprites.length; i++)
        {
            sprites[i] = new Sprite(sheets.get(IMAGES.get(i)));
        }
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, SPRITES);
        for (int i = 0; i < SPRITES; i++)
        {
            final Sprite sprite = sprites[i % sprites.length];
            sprite.setFrame(i / sprites.length);
            sprite.render(commands, i * (double) CELL, CELL);
        }
        return countTextureChanges(commands);
    }

    /**
     * Result of the example.
     *
     * @param changesBefore The texture changes of the layer with a texture per image: one per sprite.
     * @param changesAfter The texture changes of the layer with the images packed: one.
     * @param pages The pages the pack created.
     * @param bytesBefore The memory of the cache while the images had their own textures, in bytes: the images.
     * @param bytesAfter The memory of the cache while the images were packed, in bytes: the page, with its borders.
     * @param cachedAtEnd The number of cached images once the atlas was released.
     * @since 11.0.0
     */
    public record Result(int changesBefore,
                         int changesAfter,
                         int pages,
                         long bytesBefore,
                         long bytesAfter,
                         int cachedAtEnd)
    {
        // Value type of the example.
    }
}
