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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;

/**
 * The images of the game, loaded once and shared by its scenes, and the resources they come from.
 *
 * <p>
 * The files are packaged with the classes, next to this one ({@link PackagedResources}), each served under its
 * resource key, so that the image cache and the sound cache read them as any other resource. The font is a sheet of
 * 8 by 8 cells, characters 32 to 95 (a {@link BitmapFont}).
 * </p>
 */
final class Assets
{
    /** Background of every scene, the size of the logical frame. */
    static final ResourceKey BACKGROUND = new ResourceKey("images/background.png");
    /** Court of the horizontal view. */
    static final ResourceKey COURT = new ResourceKey("images/court.png");
    /** Paddle of the horizontal view, white, tinted with the color of its player: frames of a breathing glow. */
    static final ResourceKey PADDLE_IMAGE = new ResourceKey("images/paddle.png");
    /** Paddle sheet. */
    static final ResourceKey PADDLE = new ResourceKey("sheets/paddle");
    /** Ball: frames of a breathing glow. */
    static final ResourceKey BALL_IMAGE = new ResourceKey("images/ball.png");
    /** Ball sheet. */
    static final ResourceKey BALL = new ResourceKey("sheets/ball");
    /** Grid below the horizon: frames of its scrolling. */
    static final ResourceKey GRID_IMAGE = new ResourceKey("images/grid.png");
    /** Grid sheet. */
    static final ResourceKey GRID = new ResourceKey("sheets/grid");
    /** White image, tinted for the flashes. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Music, an Ogg Vorbis loop. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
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

    /** Layer of the text, above everything else. */
    static final int TEXT_LAYER = 10;

    /** Side of a font cell, in pixels. */
    private static final int FONT_CELL = 8;
    /** Width of a paddle frame, in pixels. */
    private static final int PADDLE_WIDTH = 18;
    /** Height of a paddle frame, in pixels. */
    private static final int PADDLE_HEIGHT = 56;
    /** Side of a ball frame, in pixels. */
    private static final int BALL_SIDE = 16;
    /** Height of a grid frame, in pixels: the frame below the horizon. */
    private static final int GRID_HEIGHT = 150;
    /** Characters of the font cells, 32 to 95. */
    private static final String FONT_CHARACTERS = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_";
    /** Horizontal advance of a character, in pixels. */
    private static final int FONT_ADVANCE = 6;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class,
                                        BACKGROUND,
                                        COURT,
                                        PADDLE_IMAGE,
                                        BALL_IMAGE,
                                        GRID_IMAGE,
                                        WHITE,
                                        FONT_IMAGE,
                                        HIT,
                                        WALL,
                                        GOAL,
                                        MENU,
                                        MUSIC);
    }

    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background. */
    private final Image backgroundImage;
    /** Court. */
    private final Image courtImage;
    /** White image of the flashes. */
    private final Image whiteImage;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** Paddle frames. */
    private final SpriteSheet paddleSheet;
    /** Ball frames. */
    private final SpriteSheet ballSheet;
    /** Grid frames. */
    private final SpriteSheet gridSheet;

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
        bitmapFont = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(FONT_CELL, FONT_CELL)),
                                    FONT_CHARACTERS,
                                    FONT_ADVANCE);
        bitmapFont.setLayer(TEXT_LAYER);
        paddleSheet = sheets.add(PADDLE, PADDLE_IMAGE, new SheetGrid(PADDLE_WIDTH, PADDLE_HEIGHT));
        ballSheet = sheets.add(BALL, BALL_IMAGE, new SheetGrid(BALL_SIDE, BALL_SIDE));
        gridSheet = sheets.add(GRID, GRID_IMAGE, new SheetGrid(Game.WIDTH, GRID_HEIGHT));
        backgroundImage = cache.load(BACKGROUND);
        courtImage = cache.load(COURT);
        whiteImage = cache.load(WHITE);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        sheets.release();
        backgroundImage.release();
        courtImage.release();
        whiteImage.release();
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
     * Returns the white image of the flashes.
     *
     * @return The image.
     */
    Image getWhite()
    {
        return whiteImage;
    }

    /**
     * Returns the font.
     *
     * @return The font, on the text layer.
     */
    BitmapFont getFont()
    {
        return bitmapFont;
    }

    /**
     * Returns the paddle frames of the horizontal view.
     *
     * @return The sheet.
     */
    SpriteSheet getPaddle()
    {
        return paddleSheet;
    }

    /**
     * Returns the ball frames.
     *
     * @return The sheet.
     */
    SpriteSheet getBall()
    {
        return ballSheet;
    }

    /**
     * Returns the grid frames.
     *
     * @return The sheet.
     */
    SpriteSheet getGrid()
    {
        return gridSheet;
    }
}
