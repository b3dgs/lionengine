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

import java.util.List;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Atlas made by an {@link AtlasBuilder}: the file {@link AtlasLoader#FORMAT}, its pages, and what is needed to report
 * the result (REQ-ATLAS-005, ADR-0568).
 *
 * @since 11.0.0
 */
public final class BuiltAtlas
{
    /** The atlas file. */
    private final byte[] file;
    /** The keys of the pages. */
    private final List<ResourceKey> pageKeys;
    /** The pages. */
    private final List<PixelBuffer> pages;
    /** The images too large. */
    private final List<ResourceKey> leftAlone;

    /**
     * Creates an atlas.
     *
     * @param file The atlas file, owned by the atlas from now on.
     * @param pageKeys The keys of the pages.
     * @param pages The pages, in the same order.
     * @param leftAlone The keys of the images too large for a page.
     */
    BuiltAtlas(byte[] file, List<ResourceKey> pageKeys, List<PixelBuffer> pages, List<ResourceKey> leftAlone)
    {
        super();

        this.file = file;
        this.pageKeys = List.copyOf(pageKeys);
        this.pages = List.copyOf(pages);
        this.leftAlone = List.copyOf(leftAlone);
    }

    /**
     * Returns the content of the atlas file.
     *
     * @return A copy of the bytes, JSON in UTF-8.
     */
    public byte[] toBytes()
    {
        return file.clone();
    }

    /**
     * Returns the keys of the pages, those the atlas file names.
     *
     * @return The keys, unmodifiable.
     */
    public List<ResourceKey> getPageKeys()
    {
        return pageKeys;
    }

    /**
     * Returns the pages, to write as PNG images under their keys.
     *
     * @return The pages, in the order of their keys, unmodifiable.
     */
    public List<PixelBuffer> getPages()
    {
        return pages;
    }

    /**
     * Returns the images left out of the atlas: too large for a page, a game loads them as without an atlas.
     *
     * @return The keys, unmodifiable.
     */
    public List<ResourceKey> getLeftAlone()
    {
        return leftAlone;
    }
}
