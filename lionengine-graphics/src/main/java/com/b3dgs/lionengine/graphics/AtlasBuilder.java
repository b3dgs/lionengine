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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Packs images into an atlas file and its pages when a game is built, for {@link AtlasLoader} (REQ-ATLAS-005,
 * ADR-0568). The command {@code pack} of the editor runs it.
 *
 * <p>
 * An image is packed whole. A sheet is packed trimmed: each cell is cut to its visible part, unless that would not
 * make the image smaller. An image given both ways is packed whole, which is how a sheet is kept out of the trimming:
 * a tileset, a font, a sheet with a normal map, or one whose pixels the game reads by itself. An image whose bordered
 * size exceeds a page is left out ({@link BuiltAtlas#getLeftAlone()}).
 * </p>
 *
 * <p>
 * The same calls in the same order give the same bytes. Nothing is cached. Threads: those of the cache.
 * </p>
 *
 * @since 11.0.0
 */
public final class AtlasBuilder
{
    /** Border of an image on each side, in pixels. */
    private static final int BORDER = ImageAtlas.SPACING / 2;

    /** The reader of the sheets. */
    private final SheetLoader loader;
    /** The cache whose decoders read the images. */
    private final ImageCache cache;
    /** The size of a page. */
    private final int pageSize;
    /** The images packed whole. */
    private final Set<ResourceKey> images = new LinkedHashSet<>();
    /** The grid of the image of each sheet. */
    private final Map<ResourceKey, SheetGrid> sheets = new LinkedHashMap<>();
    /** The pixels of each image. */
    private final Map<ResourceKey, PixelBuffer> pixels = new LinkedHashMap<>();

    /**
     * Creates a builder without image.
     *
     * @param resources The resources holding the sheet files (never {@code null}).
     * @param cache The cache over the same resources, for its decoders (never {@code null}).
     * @param pageSize The largest size of a page on each side, in pixels, from 1 to {@link ImageAtlas#MAX_PAGE_SIZE};
     *            {@link ImageAtlas#DEFAULT_PAGE_SIZE} is drawn by every device.
     * @throws IllegalArgumentException If an argument is {@code null} or the size out of range.
     */
    public AtlasBuilder(Resources resources, ImageCache cache, int pageSize)
    {
        super();

        Checks.notNull(cache, "Cache");
        if (pageSize < 1 || pageSize > ImageAtlas.MAX_PAGE_SIZE)
        {
            throw new IllegalArgumentException("Page size outside [1, " + ImageAtlas.MAX_PAGE_SIZE + "]: " + pageSize);
        }
        loader = new SheetLoader(resources);
        this.cache = cache;
        this.pageSize = pageSize;
    }

    /**
     * Adds an image, packed whole. An image added twice is packed once.
     *
     * @param image The key of the image (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the image is missing or cannot be read.
     * @throws ImageDecodingException If it is not a valid image.
     */
    public void addImage(ResourceKey image)
    {
        Checks.notNull(image, "Image");
        decode(image);
        images.add(image);
    }

    /**
     * Adds a sheet, packed trimmed. Several sheets of one image with the same grid share it.
     *
     * @param sheet The key of the sheet file (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null}, or if another sheet cuts the same image in another
     *             grid: add this image whole instead, before its sheets.
     * @throws DefinitionException If the content of the file is not valid.
     * @throws ResourceException If the file or its image is missing or cannot be read.
     * @throws ImageDecodingException If the image is not valid.
     */
    public void addSheet(ResourceKey sheet)
    {
        final SheetDefinition definition = loader.read(sheet);
        final ResourceKey image = definition.getImage();
        final PixelBuffer content = decode(image);
        definition.check(content.getWidth(), content.getHeight());
        final SheetGrid other = sheets.putIfAbsent(image, definition.getGrid());
        if (other != null && !other.equals(definition.getGrid()) && !images.contains(image))
        {
            throw new IllegalArgumentException("Sheets of different grids on one image, pack it whole: "
                                               + image
                                               + ", "
                                               + sheet);
        }
    }

    /**
     * Returns the pixels of the images added, each once, before they are trimmed.
     *
     * @return The number of pixels.
     */
    public long countPixels()
    {
        long count = 0L;
        for (final PixelBuffer content : pixels.values())
        {
            count += (long) content.getWidth() * content.getHeight();
        }
        return count;
    }

    /**
     * Packs the images added.
     *
     * @param key The key the atlas file will have (never {@code null}); its pages are beside it, named after it with
     *            their number.
     * @return The atlas.
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    public BuiltAtlas build(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        final List<ResourceKey> keys = new ArrayList<>();
        final List<AtlasPiece> pieces = new ArrayList<>();
        final List<ResourceKey> leftAlone = new ArrayList<>();
        for (final Map.Entry<ResourceKey, PixelBuffer> image : pixels.entrySet())
        {
            final AtlasPiece piece = createPiece(image.getKey(), image.getValue());
            if (fits(piece.pixels()))
            {
                keys.add(image.getKey());
                pieces.add(piece);
            }
            else
            {
                leftAlone.add(image.getKey());
            }
        }
        final AtlasPacker packer = layOut(pieces);
        final List<ResourceKey> pageKeys = new ArrayList<>();
        final String path = key.path();
        final String extension = key.getExtension();
        final String name = extension.isEmpty() ? path : path.substring(0, path.length() - extension.length() - 1);
        for (int page = 0; page < packer.getPageCount(); page++)
        {
            pageKeys.add(new ResourceKey(name + "-" + page + ".png"));
        }
        return new BuiltAtlas(AtlasWriter.write(pageKeys, createEntries(keys, pieces, packer)),
                              pageKeys,
                              draw(pieces, packer),
                              leftAlone);
    }

    /**
     * Decodes an image, once.
     *
     * @param image The key.
     * @return The pixels.
     */
    private PixelBuffer decode(ResourceKey image)
    {
        return pixels.computeIfAbsent(image, cache::decode);
    }

    /**
     * Trims an image when it is that of a sheet to trim.
     *
     * @param image The key.
     * @param content The pixels.
     * @return What is placed in the atlas.
     */
    private AtlasPiece createPiece(ResourceKey image, PixelBuffer content)
    {
        AtlasPiece piece = null;
        if (!images.contains(image))
        {
            piece = AtlasTrimmer.trim(content, sheets.get(image));
        }
        return piece == null ? new AtlasPiece(content, null) : piece;
    }

    /**
     * Tells whether an image and its border fit in a page.
     *
     * @param content The pixels.
     * @return {@code true} if it fits.
     */
    private boolean fits(PixelBuffer content)
    {
        return content.getWidth() + 2 * BORDER <= pageSize && content.getHeight() + 2 * BORDER <= pageSize;
    }

    /**
     * Lays out the images with their border.
     *
     * @param pieces The images.
     * @return The layout.
     */
    private AtlasPacker layOut(List<AtlasPiece> pieces)
    {
        final int[] widths = new int[pieces.size()];
        final int[] heights = new int[pieces.size()];
        for (int i = 0; i < widths.length; i++)
        {
            widths[i] = pieces.get(i).pixels().getWidth() + 2 * BORDER;
            heights[i] = pieces.get(i).pixels().getHeight() + 2 * BORDER;
        }
        return new AtlasPacker(widths, heights, pageSize);
    }

    /**
     * Gives the entries of the file.
     *
     * @param keys The keys of the images.
     * @param pieces The images, in the same order.
     * @param packer The layout.
     * @return The entries.
     */
    private static List<AtlasEntry> createEntries(List<ResourceKey> keys, List<AtlasPiece> pieces, AtlasPacker packer)
    {
        final List<AtlasEntry> entries = new ArrayList<>(keys.size());
        for (int i = 0; i < keys.size(); i++)
        {
            final AtlasPiece piece = pieces.get(i);
            entries.add(new AtlasEntry(keys.get(i),
                                       packer.getPage(i),
                                       packer.getLeft(i) + BORDER,
                                       packer.getTop(i) + BORDER,
                                       piece.pixels().getWidth(),
                                       piece.pixels().getHeight(),
                                       piece.trim()));
        }
        return entries;
    }

    /**
     * Draws the pages.
     *
     * @param pieces The images.
     * @param packer The layout.
     * @return The pages.
     */
    private static List<PixelBuffer> draw(List<AtlasPiece> pieces, AtlasPacker packer)
    {
        final List<PixelBuffer> pages = new ArrayList<>();
        for (int page = 0; page < packer.getPageCount(); page++)
        {
            pages.add(new PixelBuffer(packer.getPageWidth(page), packer.getPageHeight(page)));
        }
        for (int i = 0; i < pieces.size(); i++)
        {
            final PixelBuffer page = pages.get(packer.getPage(i));
            final PixelBuffer content = pieces.get(i).pixels();
            ImagePage.draw(page.array(),
                           page.getWidth(),
                           packer.getLeft(i) + BORDER,
                           packer.getTop(i) + BORDER,
                           content.array(),
                           content.getWidth());
        }
        return pages;
    }
}
