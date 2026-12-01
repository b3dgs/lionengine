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
package com.b3dgs.lionengine.showcase.meadow;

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
 * The images and the level of the game, loaded once and shared by its scenes, and the resources they come from.
 *
 * <p>
 * The files are packaged with the classes, next to this one ({@link PackagedResources}). The sheets have cells of 32 by
 * 32 pixels, one meter: the tiles, the fox, the monsters and the items; the den is one cell of 64 by 96 pixels per
 * look, the clouds 96 by 48, the display icons 16 by 16 and the font 8 by 10, characters 32 to 95. The sky, the
 * mountains, the hills and the trees are the layers of the background.
 * </p>
 *
 * <p>
 * The image cache belongs to the thread that loads the assets (ADR-0018): on the desktop the loop runs on its own
 * thread, so everything the cache checks is done here, at the load and at the release, never while the game runs. The
 * tile map of the level is created here once, and filled again for each life.
 * </p>
 */
final class Assets
{
    /** Sky. */
    static final ResourceKey SKY = new ResourceKey("images/sky.png");
    /** Far mountains. */
    static final ResourceKey MOUNTAINS = new ResourceKey("images/mountains.png");
    /** Green hills. */
    static final ResourceKey HILLS = new ResourceKey("images/hills.png");
    /** Edge of the forest. */
    static final ResourceKey TREES = new ResourceKey("images/trees.png");
    /** White, tinted for the flash and the band of the display. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Tiles image. */
    static final ResourceKey TILES_IMAGE = new ResourceKey("images/tiles.png");
    /** Tiles sheet: the tileset of the level. */
    static final ResourceKey TILES = new ResourceKey("sheets/tiles");
    /** Fox image. */
    static final ResourceKey FOX_IMAGE = new ResourceKey("images/fox.png");
    /** Fox sheet. */
    static final ResourceKey FOX = new ResourceKey("sheets/fox");
    /** Monsters image. */
    static final ResourceKey MONSTERS_IMAGE = new ResourceKey("images/monsters.png");
    /** Monsters sheet. */
    static final ResourceKey MONSTERS = new ResourceKey("sheets/monsters");
    /** Items image. */
    static final ResourceKey ITEMS_IMAGE = new ResourceKey("images/items.png");
    /** Items sheet. */
    static final ResourceKey ITEMS = new ResourceKey("sheets/items");
    /** Den image. */
    static final ResourceKey DEN_IMAGE = new ResourceKey("images/den.png");
    /** Den sheet. */
    static final ResourceKey DEN = new ResourceKey("sheets/den");
    /** Clouds image. */
    static final ResourceKey CLOUDS_IMAGE = new ResourceKey("images/clouds.png");
    /** Clouds sheet. */
    static final ResourceKey CLOUDS = new ResourceKey("sheets/clouds");
    /** Display icons image. */
    static final ResourceKey ICONS_IMAGE = new ResourceKey("images/icons.png");
    /** Display icons sheet. */
    static final ResourceKey ICONS = new ResourceKey("sheets/icons");
    /** Font image. */
    static final ResourceKey FONT_IMAGE = new ResourceKey("images/font.png");
    /** Font sheet. */
    static final ResourceKey FONT = new ResourceKey("sheets/font");
    /** Sound of a jump. */
    static final ResourceKey JUMP = new ResourceKey("sounds/jump.wav");
    /** Sound of a coin. */
    static final ResourceKey COIN = new ResourceKey("sounds/coin.wav");
    /** Sound of a stomp. */
    static final ResourceKey STOMP = new ResourceKey("sounds/stomp.wav");
    /** Sound of a hit taken. */
    static final ResourceKey HURT = new ResourceKey("sounds/hurt.wav");
    /** Sound of a block hit from below. */
    static final ResourceKey BUMP = new ResourceKey("sounds/bump.wav");
    /** Sound of a heart. */
    static final ResourceKey HEART = new ResourceKey("sounds/heart.wav");
    /** Jingle of an extra life. */
    static final ResourceKey LIFE = new ResourceKey("sounds/life.wav");
    /** Sound of a life lost. */
    static final ResourceKey DIE = new ResourceKey("sounds/die.wav");
    /** Jingle of the den reached. */
    static final ResourceKey CLEAR = new ResourceKey("sounds/clear.wav");
    /** Jingle of the game over. */
    static final ResourceKey OVER = new ResourceKey("sounds/over.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music, OGG Vorbis. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Side of a cell of the sheets, in pixels: one meter. */
    static final int CELL = 32;
    /** Layer of the text, above everything else. */
    static final int TEXT_LAYER = 12;

    /** Width of the den, in pixels. */
    private static final int DEN_WIDTH = 64;
    /** Height of the den, in pixels. */
    private static final int DEN_HEIGHT = 96;
    /** Width of a cloud, in pixels. */
    private static final int CLOUD_WIDTH = 96;
    /** Height of a cloud, in pixels. */
    private static final int CLOUD_HEIGHT = 48;
    /** Side of an icon, in pixels. */
    private static final int ICON = 16;
    /** Width of a font cell, in pixels. */
    private static final int FONT_WIDTH = 8;
    /** Height of a font cell, in pixels. */
    private static final int FONT_HEIGHT = 10;
    /** Characters of the font cells, 32 to 95. */
    private static final String FONT_CHARACTERS = " !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_";
    /** Horizontal advance of a character, in pixels. */
    private static final int FONT_ADVANCE = 7;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class,
                                        Level.MEADOW,
                                        SKY,
                                        MOUNTAINS,
                                        HILLS,
                                        TREES,
                                        WHITE,
                                        TILES_IMAGE,
                                        FOX_IMAGE,
                                        MONSTERS_IMAGE,
                                        ITEMS_IMAGE,
                                        DEN_IMAGE,
                                        CLOUDS_IMAGE,
                                        ICONS_IMAGE,
                                        FONT_IMAGE,
                                        JUMP,
                                        COIN,
                                        STOMP,
                                        HURT,
                                        BUMP,
                                        HEART,
                                        LIFE,
                                        DIE,
                                        CLEAR,
                                        OVER,
                                        MENU,
                                        MUSIC);
    }

    /** The level. */
    private final Level level;
    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background layers, from the farthest: sky, mountains, hills, trees. */
    private final Image[] layers;
    /** White. */
    private final Image whiteImage;
    /** Font. */
    private final BitmapFont bitmapFont;
    /** Tiles. */
    private final SpriteSheet tileSheet;
    /** Fox. */
    private final SpriteSheet foxSheet;
    /** Monsters. */
    private final SpriteSheet monsterSheet;
    /** Coins, hearts and marks. */
    private final SpriteSheet itemSheet;
    /** Den. */
    private final SpriteSheet denSheet;
    /** Clouds. */
    private final SpriteSheet cloudSheet;
    /** Display icons. */
    private final SpriteSheet iconSheet;
    /** Map of the level, over the tiles sheet. */
    private final TileMap tileMap;

    /**
     * Loads the level and the images.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        level = Level.load(resources, Level.MEADOW);
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        final SheetGrid grid = new SheetGrid(CELL, CELL);
        tileSheet = sheets.add(TILES, TILES_IMAGE, grid);
        foxSheet = sheets.add(FOX, FOX_IMAGE, grid);
        monsterSheet = sheets.add(MONSTERS, MONSTERS_IMAGE, grid);
        itemSheet = sheets.add(ITEMS, ITEMS_IMAGE, grid);
        denSheet = sheets.add(DEN, DEN_IMAGE, new SheetGrid(DEN_WIDTH, DEN_HEIGHT));
        cloudSheet = sheets.add(CLOUDS, CLOUDS_IMAGE, new SheetGrid(CLOUD_WIDTH, CLOUD_HEIGHT));
        iconSheet = sheets.add(ICONS, ICONS_IMAGE, new SheetGrid(ICON, ICON));
        tileMap = new TileMap(sheets, TILES, level.getWidth(), level.getHeight());
        Tiles.setCollisions(tileMap.getTileset());
        bitmapFont = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(FONT_WIDTH, FONT_HEIGHT)),
                                    FONT_CHARACTERS,
                                    FONT_ADVANCE);
        bitmapFont.setLayer(TEXT_LAYER);
        layers = new Image[]
        {
            cache.load(SKY), cache.load(MOUNTAINS), cache.load(HILLS), cache.load(TREES)
        };
        whiteImage = cache.load(WHITE);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        tileMap.close();
        sheets.release();
        for (final Image layer : layers)
        {
            layer.release();
        }
        whiteImage.release();
    }

    /**
     * Returns the level.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Returns the map of the level.
     *
     * @return The tile map, filled for each life.
     */
    TileMap getMap()
    {
        return tileMap;
    }

    /**
     * Returns the tiles: 8 per row, see {@link Tiles}.
     *
     * @return The sheet.
     */
    SpriteSheet getTiles()
    {
        return tileSheet;
    }

    /**
     * Returns the fox: a row standing, a row running, then jumping, falling, hurt and thrown, four cells per row.
     *
     * @return The sheet.
     */
    SpriteSheet getFox()
    {
        return foxSheet;
    }

    /**
     * Returns the monsters: a row of four frames per kind, in the order of {@link Kind}, then a row of the defeated
     * monsters.
     *
     * @return The sheet.
     */
    SpriteSheet getMonsters()
    {
        return monsterSheet;
    }

    /**
     * Returns the items: a row of the coin turning, a row of the heart beating, a row of the hit mark, four frames
     * each.
     *
     * @return The sheet.
     */
    SpriteSheet getItems()
    {
        return itemSheet;
    }

    /**
     * Returns the den: empty, then with the fox inside.
     *
     * @return The sheet.
     */
    SpriteSheet getDen()
    {
        return denSheet;
    }

    /**
     * Returns the clouds: three shapes.
     *
     * @return The sheet.
     */
    SpriteSheet getClouds()
    {
        return cloudSheet;
    }

    /**
     * Returns the display icons: full heart, empty heart, fox head, coin, clock.
     *
     * @return The sheet.
     */
    SpriteSheet getIcons()
    {
        return iconSheet;
    }

    /**
     * Returns a layer of the background.
     *
     * @param index {@code 0} the sky, {@code 1} the mountains, {@code 2} the hills, {@code 3} the trees.
     * @return The image.
     */
    Image getLayer(int index)
    {
        return layers[index];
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
