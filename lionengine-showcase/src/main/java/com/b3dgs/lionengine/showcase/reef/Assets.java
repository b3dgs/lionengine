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
package com.b3dgs.lionengine.showcase.reef;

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
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The images of the game, loaded once and shared by its scenes, and the resources they come from.
 *
 * <p>
 * The files are packaged with the classes, next to this one ({@link PackagedResources}). The sheets have cells of 16 by
 * 16 pixels: the walls (the tileset of the maze), the puffers, the jellies and the items; the bubbles have cells of 8
 * by 8 pixels, the font of 8 by 10, characters 32 to 95.
 * </p>
 *
 * <p>
 * The image cache belongs to the thread that loads the assets (ADR-0018): on the desktop the loop runs on its own
 * thread, so everything the cache checks is done here, at the load and at the release, never while the game runs. The
 * tile map of the walls is created here once, and filled again for each maze.
 * </p>
 */
final class Assets
{
    /** Background of every scene, the size of the logical frame. */
    static final ResourceKey BACKGROUND = new ResourceKey("images/background.png");
    /** Floor of the maze. */
    static final ResourceKey FLOOR = new ResourceKey("images/floor.png");
    /** Light beam. */
    static final ResourceKey RAY = new ResourceKey("images/ray.png");
    /** White, tinted for the flash and the bands. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Walls image. */
    static final ResourceKey WALLS_IMAGE = new ResourceKey("images/walls.png");
    /** Walls sheet: the tileset of the maze. */
    static final ResourceKey WALLS = new ResourceKey("sheets/walls");
    /** Puffers image. */
    static final ResourceKey PUFFS_IMAGE = new ResourceKey("images/puffs.png");
    /** Puffers sheet. */
    static final ResourceKey PUFFS = new ResourceKey("sheets/puffs");
    /** Jellies image. */
    static final ResourceKey JELLIES_IMAGE = new ResourceKey("images/jellies.png");
    /** Jellies sheet. */
    static final ResourceKey JELLIES = new ResourceKey("sheets/jellies");
    /** Items image: pearls and sea stars. */
    static final ResourceKey ITEMS_IMAGE = new ResourceKey("images/items.png");
    /** Items sheet. */
    static final ResourceKey ITEMS = new ResourceKey("sheets/items");
    /** Bubbles image. */
    static final ResourceKey BUBBLES_IMAGE = new ResourceKey("images/bubbles.png");
    /** Bubbles sheet. */
    static final ResourceKey BUBBLES = new ResourceKey("sheets/bubbles");
    /** Font image. */
    static final ResourceKey FONT_IMAGE = new ResourceKey("images/font.png");
    /** Font sheet. */
    static final ResourceKey FONT = new ResourceKey("sheets/font");
    /** Sound of a pearl eaten. */
    static final ResourceKey PEARL = new ResourceKey("sounds/pearl.wav");
    /** Sound of the next pearl eaten, a lower pitch. */
    static final ResourceKey PEARL2 = new ResourceKey("sounds/pearl2.wav");
    /** Sound of a sea star eaten. */
    static final ResourceKey STAR = new ResourceKey("sounds/star.wav");
    /** Sound of a jelly eaten. */
    static final ResourceKey GULP = new ResourceKey("sounds/gulp.wav");
    /** Sound of a puffer caught. */
    static final ResourceKey CAUGHT = new ResourceKey("sounds/caught.wav");
    /** Jingle of the start of a level. */
    static final ResourceKey START = new ResourceKey("sounds/start.wav");
    /** Jingle of the end of a level. */
    static final ResourceKey CLEAR = new ResourceKey("sounds/clear.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music, OGG Vorbis. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Side of a cell of the sheets, in pixels. */
    static final int CELL = 16;
    /** Layer of the text, above everything else. */
    static final int TEXT_LAYER = 10;

    /** Side of a bubble cell, in pixels. */
    private static final int BUBBLE = 8;
    /** Width of a font cell, in pixels. */
    private static final int FONT_WIDTH = 8;
    /** Height of a font cell, in pixels. */
    private static final int FONT_HEIGHT = 10;
    /** Characters of the font cells, 32 to 95. */
    private static final String FONT_CHARACTERS = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_";
    /** Horizontal advance of a character, in pixels: the shadow of a bold glyph touches the next one. */
    private static final int FONT_ADVANCE = 7;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class,
                                        BACKGROUND,
                                        FLOOR,
                                        RAY,
                                        WHITE,
                                        WALLS_IMAGE,
                                        PUFFS_IMAGE,
                                        JELLIES_IMAGE,
                                        ITEMS_IMAGE,
                                        BUBBLES_IMAGE,
                                        FONT_IMAGE,
                                        PEARL,
                                        PEARL2,
                                        STAR,
                                        GULP,
                                        CAUGHT,
                                        START,
                                        CLEAR,
                                        MENU,
                                        MUSIC);
    }

    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background. */
    private final Image backgroundImage;
    /** Floor of the maze. */
    private final Image floorImage;
    /** Light beam. */
    private final Image rayImage;
    /** White. */
    private final Image whiteImage;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** Puffers. */
    private final SpriteSheet puffSheet;
    /** Jellies. */
    private final SpriteSheet jellySheet;
    /** Pearls and sea stars. */
    private final SpriteSheet itemSheet;
    /** Bubbles. */
    private final SpriteSheet bubbleSheet;
    /** Walls of the maze, over the walls sheet. */
    private final TileMap wallMap;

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
        final SheetGrid grid = new SheetGrid(CELL, CELL);
        sheets.add(WALLS, WALLS_IMAGE, grid);
        puffSheet = sheets.add(PUFFS, PUFFS_IMAGE, grid);
        jellySheet = sheets.add(JELLIES, JELLIES_IMAGE, grid);
        itemSheet = sheets.add(ITEMS, ITEMS_IMAGE, grid);
        bubbleSheet = sheets.add(BUBBLES, BUBBLES_IMAGE, new SheetGrid(BUBBLE, BUBBLE));
        wallMap = new TileMap(sheets, WALLS, Maze.WIDTH, Maze.HEIGHT);
        bitmapFont = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(FONT_WIDTH, FONT_HEIGHT)),
                              FONT_CHARACTERS,
                              FONT_ADVANCE);
        bitmapFont.setLayer(TEXT_LAYER);
        backgroundImage = cache.load(BACKGROUND);
        floorImage = cache.load(FLOOR);
        rayImage = cache.load(RAY);
        whiteImage = cache.load(WHITE);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        wallMap.close();
        sheets.release();
        backgroundImage.release();
        floorImage.release();
        rayImage.release();
        whiteImage.release();
    }

    /**
     * Returns the walls of the maze.
     *
     * @return The tile map, filled for each maze.
     */
    TileMap getWalls()
    {
        return wallMap;
    }

    /**
     * Returns the puffers: per colors, a row swimming, a row puffed up and a row caught, four frames each.
     *
     * @return The sheet.
     */
    SpriteSheet getPuffs()
    {
        return puffSheet;
    }

    /**
     * Returns the jellies: a row of the jelly, a row of the scared jelly, a row of the eyes, four frames each.
     *
     * @return The sheet.
     */
    SpriteSheet getJellies()
    {
        return jellySheet;
    }

    /**
     * Returns the items: a row of the pearl, a row of the sea star, four frames each.
     *
     * @return The sheet.
     */
    SpriteSheet getItems()
    {
        return itemSheet;
    }

    /**
     * Returns the bubbles: small, then large.
     *
     * @return The sheet.
     */
    SpriteSheet getBubbles()
    {
        return bubbleSheet;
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
     * Returns the floor of the maze.
     *
     * @return The image.
     */
    Image getFloor()
    {
        return floorImage;
    }

    /**
     * Returns the light beam.
     *
     * @return The image.
     */
    Image getRay()
    {
        return rayImage;
    }

    /**
     * Returns the white image.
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
}
