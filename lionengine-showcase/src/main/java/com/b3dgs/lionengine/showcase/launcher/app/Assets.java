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
package com.b3dgs.lionengine.showcase.launcher.app;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.launcher.CatalogGame;

/**
 * The images of the launcher: the picture of each game at the size of the frame, its thumbnail reduced from it when it
 * is loaded, and what the screen is drawn with.
 */
final class Assets
{
    /** Width of a thumbnail, in pixels. */
    static final int THUMB_WIDTH = 96;
    /** Height of a thumbnail, in pixels. */
    static final int THUMB_HEIGHT = 54;

    /** The veil over the picture. */
    private static final ResourceKey VEIL = new ResourceKey("images/veil.png");
    /** The mark of the header. */
    private static final ResourceKey MARK = new ResourceKey("images/mark.png");
    /** The font. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Name of the derived images: the thumbnails, and the white drawn from nothing. */
    private static final String THUMB = "thumb";
    /** Name of the white image. */
    private static final String WHITE = "white";
    /** Opaque white. */
    private static final int WHITE_COLOR = 0xFFFFFFFF;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Bits of a color channel. */
    private static final int CHANNEL_BITS = 8;
    /** Mask of a color channel. */
    private static final int CHANNEL_MASK = 0xFF;
    /** Number of color channels. */
    private static final int CHANNELS = 3;

    /**
     * Reduces a picture to a thumbnail, each pixel the mean of those it covers.
     *
     * @param cover The picture, opaque.
     * @return The thumbnail.
     */
    private static PixelBuffer reduce(Image cover)
    {
        final PixelBuffer thumb = new PixelBuffer(THUMB_WIDTH, THUMB_HEIGHT);
        for (int y = 0; y < THUMB_HEIGHT; y++)
        {
            final int top = y * cover.getHeight() / THUMB_HEIGHT;
            final int bottom = Math.max(top + 1, (y + 1) * cover.getHeight() / THUMB_HEIGHT);
            for (int x = 0; x < THUMB_WIDTH; x++)
            {
                final int left = x * cover.getWidth() / THUMB_WIDTH;
                final int right = Math.max(left + 1, (x + 1) * cover.getWidth() / THUMB_WIDTH);
                thumb.setPixel(x, y, mean(cover, left, top, right, bottom));
            }
        }
        return thumb;
    }

    /**
     * Returns the mean color of a part of a picture.
     *
     * @param cover The picture, opaque.
     * @param left The left edge.
     * @param top The top edge.
     * @param right The right edge, excluded.
     * @param bottom The bottom edge, excluded.
     * @return The color, opaque.
     */
    private static int mean(Image cover, int left, int top, int right, int bottom)
    {
        final int width = right - left;
        final int count = width * (bottom - top);
        int color = OPAQUE;
        for (int channel = 0; channel < CHANNELS; channel++)
        {
            final int shift = channel * CHANNEL_BITS;
            int sum = 0;
            for (int i = 0; i < count; i++)
            {
                sum += cover.getPixel(left + i % width, top + i / width) >> shift & CHANNEL_MASK;
            }
            color |= sum / count << shift;
        }
        return color;
    }

    /** Sheets of the font. */
    private final SheetGroup sheets;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** The pictures, by place. */
    private final List<Image> covers = new ArrayList<>();
    /** The thumbnails, by place. */
    private final List<Image> thumbs = new ArrayList<>();
    /** The veil. */
    private final Image veilImage;
    /** The mark. */
    private final Image markImage;
    /** White, tinted for the fills. */
    private final Image whiteImage;

    /**
     * Loads the images.
     *
     * @param resources The files of the launcher.
     * @param textures The texture store.
     * @param games The games shown.
     */
    Assets(Resources resources, TextureStore textures, List<CatalogGame> games)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        for (final CatalogGame game : games)
        {
            final Image cover = cache.load(game.getCover());
            covers.add(cover);
            thumbs.add(cache.add(game.getCover(), THUMB, reduce(cover)));
        }
        veilImage = cache.load(VEIL);
        markImage = cache.load(MARK);
        final PixelBuffer white = new PixelBuffer(1, 1);
        white.setPixel(0, 0, WHITE_COLOR);
        whiteImage = cache.add(VEIL, WHITE, white);
    }

    /**
     * Releases the images.
     */
    void release()
    {
        sheets.release();
        covers.forEach(Image::release);
        thumbs.forEach(Image::release);
        veilImage.release();
        markImage.release();
        whiteImage.release();
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    BitmapFont getFont()
    {
        return bitmapFont;
    }

    /**
     * Returns the picture of a game.
     *
     * @param place The place of the game.
     * @return The picture.
     */
    Image getCover(int place)
    {
        return covers.get(place);
    }

    /**
     * Returns the thumbnail of a game.
     *
     * @param place The place of the game.
     * @return The thumbnail.
     */
    Image getThumb(int place)
    {
        return thumbs.get(place);
    }

    /**
     * Returns the veil over the picture.
     *
     * @return The veil, the size of the frame.
     */
    Image getVeil()
    {
        return veilImage;
    }

    /**
     * Returns the mark of the header.
     *
     * @return The mark.
     */
    Image getMark()
    {
        return markImage;
    }

    /**
     * Returns the white of the fills.
     *
     * @return The image, one pixel.
     */
    Image getWhite()
    {
        return whiteImage;
    }
}
