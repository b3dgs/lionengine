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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.imageio.ImageIoDecoder;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A sprite sheet whose frames the pen of the drawings of the game draws (ADR-0450): its cells, its pivot and its
 * animations as the engine reads them ({@link SheetLoader}), and a copy of its image as an AWT image. The image of the
 * engine is decoded by an image cache of its own over textures that hold nothing, with the decoders of the engine for
 * {@code png} and {@code gif} and the {@link ImageIoDecoder} for {@code jpg}, {@code jpeg} and {@code bmp}, as the
 * views of the editor read it, and released once copied. Thread: the Swing event thread.
 */
final class PenSheet
{
    /** The image extensions read by the ImageIO decoder, which the decoders of the engine do not read. */
    private static final String[] IMAGE_IO =
    {
        "jpg", "jpeg", "bmp"
    };

    /**
     * Reads a sheet.
     *
     * @param resources The resources of the level shown, which serve the sheet file and its image.
     * @param key The key of the sheet file.
     * @return The sheet.
     * @throws com.b3dgs.lionengine.DefinitionException If the sheet file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the sheet file or its image is missing or cannot be
     *             read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image cannot be decoded.
     */
    static PenSheet read(Resources resources, ResourceKey key)
    {
        final ImageCache cache = new ImageCache(resources, new NoTextures());
        final ImageIoDecoder decoder = new ImageIoDecoder();
        for (final String extension : IMAGE_IO)
        {
            cache.setDecoder(extension, decoder);
        }
        final SheetGroup group = new SheetGroup(cache);
        try
        {
            final SpriteSheet sheet = new SheetLoader(resources).load(group, key);
            final Image picture = sheet.getImage();
            final PixelBuffer pixels = picture.copyToBuffer();
            final int width = pixels.getWidth();
            final BufferedImage copy = new BufferedImage(width, pixels.getHeight(), BufferedImage.TYPE_INT_ARGB);
            copy.setRGB(0, 0, width, pixels.getHeight(), pixels.copyPixels(), 0, width);
            return new PenSheet(sheet, copy, picture.getTextureX(), picture.getTextureY());
        }
        finally
        {
            group.release();
        }
    }

    /** The sheet: its cells, its pivot and its animations; its image released. */
    private final SpriteSheet sheet;
    /** The copy of the image of the sheet. */
    private final BufferedImage image;
    /** The left of the image in its texture, subtracted from the left of a cell. */
    private final int originX;
    /** The top of the image in its texture, subtracted from the top of a cell. */
    private final int originY;

    /**
     * Creates a sheet.
     *
     * @param sheet The sheet.
     * @param image The copy of its image.
     * @param originX The left of the image in its texture.
     * @param originY The top of the image in its texture.
     */
    private PenSheet(SpriteSheet sheet, BufferedImage image, int originX, int originY)
    {
        super();

        this.sheet = sheet;
        this.image = image;
        this.originX = originX;
        this.originY = originY;
    }

    /**
     * Returns the sheet.
     *
     * @return The sheet, for its animations and its cells; its image released.
     */
    SpriteSheet getSheet()
    {
        return sheet;
    }

    /**
     * Draws a cell, its pivot at a point of the logical frame.
     *
     * @param g The graphics.
     * @param view The view, which converts the logical frame into the component.
     * @param cell The cell, a cell of the sheet.
     * @param frameX The horizontal position of the pivot, in pixels of the logical frame.
     * @param frameY The vertical position of the pivot, in pixels of the logical frame, Y down.
     * @param zoom The pixels of the logical frame per pixel of the sheet.
     * @param mirror {@code true} to mirror the cell horizontally about the pivot.
     */
    void draw(Graphics2D g, ViewPanel view, int cell, double frameX, double frameY, int zoom, boolean mirror)
    {
        final int width = sheet.getCellWidth(cell);
        final int height = sheet.getCellHeight(cell);
        final double offsetX = (sheet.getCellOffsetX(cell) - sheet.getPivotX()) * zoom;
        final double start = mirror ? frameX - offsetX : frameX + offsetX;
        final double end = mirror ? start - width * zoom : start + width * zoom;
        final double top = frameY + (sheet.getCellOffsetY(cell) - sheet.getPivotY()) * zoom;
        final int left = sheet.getCellX(cell) - originX;
        final int up = sheet.getCellY(cell) - originY;
        g.drawImage(image,
                    view.toComponentX(start),
                    view.toComponentY(top),
                    view.toComponentX(end),
                    view.toComponentY(top + height * zoom),
                    left,
                    up,
                    left + width,
                    up + height,
                    null);
    }

    /**
     * The textures of the image cache of a sheet: the image is copied, never drawn by a render backend, so a texture is
     * a number and holds nothing.
     */
    private static final class NoTextures implements TextureStore
    {
        /** The last texture created. */
        private int last;

        /**
         * Creates the textures.
         */
        NoTextures()
        {
            super();
        }

        @Override
        public int create(int width, int height, int[] argb)
        {
            last++;
            return last;
        }

        @Override
        public void prepare(int texture)
        {
            // Nothing to prepare: a texture holds nothing.
        }

        @Override
        public void release(int texture)
        {
            // Nothing to release: a texture holds nothing.
        }
    }
}
