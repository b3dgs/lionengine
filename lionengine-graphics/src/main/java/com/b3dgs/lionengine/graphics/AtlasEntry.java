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

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * An image of an atlas file: its key, its page and its place in it (REQ-ATLAS-005, ADR-0568).
 *
 * @param image The key of the image.
 * @param page The index of its page.
 * @param x The horizontal place in the page, in pixels.
 * @param y The vertical place in the page, in pixels.
 * @param width The width in the page, in pixels.
 * @param height The height in the page, in pixels.
 * @param trim The trimmed cells, {@code null} for an image packed whole.
 */
record AtlasEntry(ResourceKey image, int page, int x, int y, int width, int height, SheetTrim trim)
{
    /**
     * Tells whether the image is trimmed.
     *
     * @return {@code true} if trimmed, {@code false} if whole.
     */
    boolean isTrimmed()
    {
        return trim != null;
    }

    /**
     * Returns the discriminator of the image in the cache.
     *
     * @return The discriminator.
     */
    String getDiscriminator()
    {
        return isTrimmed() ? ImageCache.TRIMMED : ImageCache.DECODED;
    }

    /**
     * Tells whether the image and its border of one pixel are inside a page.
     *
     * @param pageWidth The width of the page.
     * @param pageHeight The height of the page.
     * @return {@code true} if inside.
     */
    boolean fits(int pageWidth, int pageHeight)
    {
        final boolean wide = (long) x + width < pageWidth;
        final boolean high = (long) y + height < pageHeight;
        return wide && high;
    }
}
