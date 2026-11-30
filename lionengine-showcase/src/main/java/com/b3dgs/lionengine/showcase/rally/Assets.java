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
package com.b3dgs.lionengine.showcase.rally;

import java.io.IOException;
import java.io.InputStream;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The images of the game, loaded once and shared by its scenes, and the resources they come from.
 *
 * <p>
 * The files are packaged with the classes, next to this one; a {@link StreamProvider} serves each of them under its
 * resource key, so that the image cache and the sound cache read them as any other resource. The font is a sheet of
 * 8 by 8 cells, characters 32 to 95 ({@link Text}).
 * </p>
 */
final class Assets
{
    /** Background of every scene, the size of the logical frame. */
    static final ResourceKey BACKGROUND = new ResourceKey("images/background.png");
    /** Court of the horizontal view. */
    static final ResourceKey COURT = new ResourceKey("images/court.png");
    /** Paddle of the horizontal view, white, tinted with the color of its player. */
    static final ResourceKey PADDLE = new ResourceKey("images/paddle.png");
    /** Ball. */
    static final ResourceKey BALL = new ResourceKey("images/ball.png");
    /** Font image. */
    static final ResourceKey FONT_IMAGE = new ResourceKey("images/font.png");
    /** Font sheet. */
    static final ResourceKey FONT = new ResourceKey("sheets/font");
    /** Sound of a paddle return. */
    static final ResourceKey HIT = new ResourceKey("sounds/hit.wav");
    /** Sound of a wall bounce. */
    static final ResourceKey WALL = new ResourceKey("sounds/wall.wav");
    /** Sound of a point. */
    static final ResourceKey GOAL = new ResourceKey("sounds/goal.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");

    /** Side of a font cell, in pixels. */
    private static final int FONT_CELL = 8;
    /** Error message of a missing packaged file. */
    private static final String ERROR_MISSING = "Packaged file not found: ";

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        final StreamProvider files = new StreamProvider();
        final ResourceKey[] keys =
        {
            BACKGROUND, COURT, PADDLE, BALL, FONT_IMAGE, HIT, WALL, GOAL, MENU
        };
        for (final ResourceKey key : keys)
        {
            files.register(key, () -> open(key));
        }
        return new Resources(files);
    }

    /**
     * Opens a file packaged next to this class.
     *
     * @param key The key of the file, its path relative to this package.
     * @return The stream, owned by the caller.
     * @throws IOException If the file is not packaged.
     */
    private static InputStream open(ResourceKey key) throws IOException
    {
        final InputStream stream = Assets.class.getResourceAsStream(key.path());
        if (stream == null)
        {
            throw new IOException(ERROR_MISSING + key.path());
        }
        return stream;
    }

    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background. */
    private final Image backgroundImage;
    /** Court. */
    private final Image courtImage;
    /** Paddle. */
    private final Image paddleImage;
    /** Ball. */
    private final Image ballImage;
    /** Font. */
    private final SpriteSheet fontSheet;

    /**
     * Loads the images.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        fontSheet = sheets.add(FONT, FONT_IMAGE, new SheetGrid(FONT_CELL, FONT_CELL));
        backgroundImage = cache.load(BACKGROUND);
        courtImage = cache.load(COURT);
        paddleImage = cache.load(PADDLE);
        ballImage = cache.load(BALL);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        sheets.release();
        backgroundImage.release();
        courtImage.release();
        paddleImage.release();
        ballImage.release();
    }

    /**
     * Returns the background.
     *
     * @return The image.
     */
    Image getBackground()
    {
        return backgroundImage;
    }

    /**
     * Returns the court of the horizontal view.
     *
     * @return The image.
     */
    Image getCourt()
    {
        return courtImage;
    }

    /**
     * Returns the paddle of the horizontal view.
     *
     * @return The image.
     */
    Image getPaddle()
    {
        return paddleImage;
    }

    /**
     * Returns the ball.
     *
     * @return The image.
     */
    Image getBall()
    {
        return ballImage;
    }

    /**
     * Returns the font.
     *
     * @return The sheet.
     */
    SpriteSheet getFont()
    {
        return fontSheet;
    }
}
