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
import java.util.Objects;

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
 * The images of the launcher: the picture of each game at the size of the frame, its thumbnail and the mark of the
 * header reduced to the pixels they cover on the screen, and what the screen is drawn with.
 */
final class Assets
{
    /** Width of a thumbnail, in pixels. */
    static final int THUMB_WIDTH = 96;
    /** Height of a thumbnail, in pixels. */
    static final int THUMB_HEIGHT = 54;

    /** Side of the mark of the header, in pixels. */
    static final int MARK_SIZE = 32;

    /** The veil over the picture. */
    private static final ResourceKey VEIL = new ResourceKey("images/veil.png");
    /** The mark of the header. */
    private static final ResourceKey MARK = new ResourceKey("images/mark.png");
    /** The font. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Start of the name of the reduced images, followed by their scale. */
    private static final String REDUCED = "reduced-";
    /** Name of the white image. */
    private static final String WHITE = "white";
    /** Opaque white. */
    private static final int WHITE_COLOR = 0xFFFFFFFF;

    /** The files of the launcher. */
    private final Resources resources;
    /** The store of the textures. */
    private final TextureStore textures;
    /**
     * The cache of the reduced images, {@code null} before the first ones: a cache belongs to the thread that made it,
     * and the images of the files may be loaded on another one than the runtime thread.
     */
    private ImageCache reductions;
    /** Sheets of the font. */
    private final SheetGroup sheets;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** The pictures, by place. */
    private final List<Image> covers = new ArrayList<>();
    /** The thumbnails, by place. */
    private final List<Image> thumbs = new ArrayList<>();
    /** The pictures of the titles, by place, {@code null} for a title written with the font. */
    private final List<Image> titles = new ArrayList<>();
    /** The veil. */
    private final Image veilImage;
    /** The mark, large. */
    private final Image markSource;
    /** The mark, reduced. */
    private Image markImage;
    /** The scale of the reduced images, {@code 0} before the first ones. */
    private int scale;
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
        this.resources = resources;
        this.textures = textures;
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        for (final CatalogGame game : games)
        {
            covers.add(cache.load(game.getCover()));
            titles.add(game.getTitleWords().isEmpty() ? cache.load(game.getTitlePicture()) : null);
        }
        veilImage = cache.load(VEIL);
        markSource = cache.load(MARK);
        final PixelBuffer white = new PixelBuffer(1, 1);
        white.setPixel(0, 0, WHITE_COLOR);
        whiteImage = cache.add(VEIL, WHITE, white);
    }

    /**
     * Makes the thumbnails and the mark again when the scale of the frame changed. Runtime thread.
     *
     * @param wanted The pixels of the frame for each pixel of the layout.
     */
    void fit(int wanted)
    {
        if (wanted != scale)
        {
            releaseReduced();
            scale = wanted;
            if (reductions == null)
            {
                reductions = new ImageCache(resources, textures);
            }
            for (final Image cover : covers)
            {
                thumbs.add(reduce(cover, THUMB_WIDTH, THUMB_HEIGHT));
            }
            markImage = reduce(markSource, MARK_SIZE, MARK_SIZE);
        }
    }

    /**
     * Reduces an image to the pixels it covers on the screen.
     *
     * @param source The image.
     * @param width The width in the layout, in pixels.
     * @param height The height in the layout, in pixels.
     * @return The image, as many times larger as the scale.
     */
    private Image reduce(Image source, int width, int height)
    {
        return reductions.add(source.getKey(), REDUCED + scale, Reducer.reduce(source, width * scale, height * scale));
    }

    /**
     * Releases the thumbnails and the mark, if there are any.
     */
    private void releaseReduced()
    {
        thumbs.forEach(Image::release);
        thumbs.clear();
        if (markImage != null)
        {
            markImage.release();
        }
    }

    /**
     * Releases the images.
     */
    void release()
    {
        sheets.release();
        covers.forEach(Image::release);
        titles.stream().filter(Objects::nonNull).forEach(Image::release);
        releaseReduced();
        veilImage.release();
        markSource.release();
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
     * Returns the picture of the title of a game.
     *
     * @param place The place of the game.
     * @return The picture, {@code null} for a title written with the font.
     */
    Image getTitle(int place)
    {
        return titles.get(place);
    }

    /**
     * Returns the thumbnail of a game, once {@link #fit(int)} made it.
     *
     * @param place The place of the game.
     * @return The thumbnail, as many times larger than in the layout as the scale.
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
     * Returns the mark of the header, once {@link #fit(int)} made it.
     *
     * @return The mark, as many times larger than in the layout as the scale.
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
