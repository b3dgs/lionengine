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
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ScreenFlash;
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
 * 32 pixels, one meter: the tiles (the tileset of the Tiled level, loaded with it), the fox, the monsters and the
 * items; the den is one cell of 64 by 96 pixels per look, a loop two cells of 128 by 120 pixels (its back and its
 * front, ADR-0312), the display icons 16 by 16, and the font is the proportional
 * file {@code fonts/proportional.fnt} (ADR-0195). The sky, the mountains, the hills, a line of far trees, the clouds
 * and the plain are the images of the background, the last two drawn in perspective (ADR-0301).
 * </p>
 *
 * <p>
 * The image cache belongs to the thread that loads the assets (ADR-0018): on the desktop the loop runs on its own
 * thread, so everything the cache checks is done here, at the load and at the release, never while the game runs. The
 * Tiled level is loaded here once, and its map restored for each life.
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
    /** Line of far trees along the horizon. */
    static final ResourceKey GROVE = new ResourceKey("images/grove.png");
    /** Plain under the horizon, drawn in perspective: a meadow, then a river. */
    static final ResourceKey PLAIN = new ResourceKey("images/plain.png");
    /** White, tinted for the flash and the band of the display. */
    static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Tiles image, the image of the tileset of the level. */
    static final ResourceKey TILES_IMAGE = new ResourceKey("images/tiles.png");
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
    /** Image of the frames of a sparkle. */
    static final ResourceKey SPARKLES_IMAGE = new ResourceKey("images/sparkles.png");
    /** Sheet of the frames of a sparkle. */
    static final ResourceKey SPARKLES = new ResourceKey("sheets/sparkles");
    /** Den image. */
    static final ResourceKey DEN_IMAGE = new ResourceKey("images/den.png");
    /** Den sheet. */
    static final ResourceKey DEN = new ResourceKey("sheets/den");
    /** Loop image: its back, then its front. */
    static final ResourceKey LOOP_IMAGE = new ResourceKey("images/loop.png");
    /** Loop sheet. */
    static final ResourceKey LOOP = new ResourceKey("sheets/loop");
    /** Clouds, drawn in perspective: the far ones on the first rows. */
    static final ResourceKey CLOUDS = new ResourceKey("images/clouds.png");
    /** Display icons image. */
    static final ResourceKey ICONS_IMAGE = new ResourceKey("images/icons.png");
    /** Display icons sheet. */
    static final ResourceKey ICONS = new ResourceKey("sheets/icons");
    /** Font file, a proportional BMFont (ADR-0195). */
    static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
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
    /** Sound of something entering the water. */
    static final ResourceKey SPLASH = new ResourceKey("sounds/splash.wav");
    /** Sound of a menu choice. */
    static final ResourceKey MENU = new ResourceKey("sounds/menu.wav");
    /** Music, OGG Vorbis. */
    static final ResourceKey MUSIC = new ResourceKey("sounds/music.ogg");
    /** Side of a cell of the sheets, in pixels: one meter. */
    static final int CELL = 32;
    /** Layer of the text, above everything else. */
    static final int TEXT_LAYER = 12;
    /** Width of a loop, in pixels: its ring centered. */
    static final int LOOP_WIDTH = 128;
    /** Height of a loop, in pixels: its ring standing on the bottom. */
    static final int LOOP_HEIGHT = 120;
    /** Radius of the track of the loop drawn, the inner edge of its ring, in meters (56 pixels). */
    static final double LOOP_RADIUS = 1.75;

    /** Width of the den, in pixels. */
    private static final int DEN_WIDTH = 64;
    /** Height of the den, in pixels. */
    private static final int DEN_HEIGHT = 96;
    /** Side of an icon, in pixels. */
    private static final int ICON = 16;
    /** Side of a frame of a sparkle, in pixels. */
    private static final int SPARKLE = 8;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /** The resources of the game. */
    private final Resources resources;
    /** The level. */
    private final Level level;
    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background images: sky, mountains, hills, far trees, clouds, plain. */
    private final Image[] layers;
    /** Flash of the screen. */
    private final ScreenFlash flash;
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
    /** Loop. */
    private final SpriteSheet loopSheet;
    /** Display icons. */
    private final SpriteSheet iconSheet;
    /** Frames of a sparkle. */
    private final SpriteSheet sparkleSheet;
    /** Image cache of the game, owned by the thread that loaded it. */
    private final ImageCache cache;

    /**
     * Loads the level and the images.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        this.resources = resources;
        cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        level = Level.load(resources, sheets);
        tileSheet = level.getMap().getTileset().getSheet();
        final SheetGrid grid = new SheetGrid(CELL, CELL);
        foxSheet = sheets.add(FOX, FOX_IMAGE, grid);
        monsterSheet = sheets.add(MONSTERS, MONSTERS_IMAGE, grid);
        itemSheet = sheets.add(ITEMS, ITEMS_IMAGE, grid);
        denSheet = sheets.add(DEN, DEN_IMAGE, new SheetGrid(DEN_WIDTH, DEN_HEIGHT));
        loopSheet = sheets.add(LOOP, LOOP_IMAGE, new SheetGrid(LOOP_WIDTH, LOOP_HEIGHT));
        iconSheet = sheets.add(ICONS, ICONS_IMAGE, new SheetGrid(ICON, ICON));
        sparkleSheet = sheets.add(SPARKLES, SPARKLES_IMAGE, new SheetGrid(SPARKLE, SPARKLE));
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        bitmapFont.setLayer(TEXT_LAYER);
        layers = new Image[]
        {
            cache.load(SKY),
            cache.load(MOUNTAINS),
            cache.load(HILLS),
            cache.load(GROVE),
            cache.load(CLOUDS),
            cache.load(PLAIN)
        };
        whiteImage = cache.load(WHITE);
        flash = new ScreenFlash(textures);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        level.getMap().close();
        sheets.release();
        for (final Image layer : layers)
        {
            layer.release();
        }
        whiteImage.release();
        flash.close();
    }

    /**
     * Returns the resources of the game, the files of the background and of the particles are read from.
     *
     * @return The resources.
     */
    Resources getResources()
    {
        return resources;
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
     * @return The tile map, restored for each life.
     */
    TileMap getMap()
    {
        return level.getMap();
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
     * Returns the items: a row of the coin turning, a row of the heart beating, a row of the hit mark, a row of the
     * splash, four frames each.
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
     * Returns the loop: its back, drawn behind the fox, then its front, drawn over it.
     *
     * @return The sheet.
     */
    SpriteSheet getLoop()
    {
        return loopSheet;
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
     * Returns the frames of a sparkle of a coin taken: a star of four points twinkling out, four frames of 8 pixels.
     *
     * @return The sheet.
     */
    SpriteSheet getSparkles()
    {
        return sparkleSheet;
    }

    /**
     * Returns an image of the background.
     *
     * @param index {@code 0} the sky, {@code 1} the mountains, {@code 2} the hills, {@code 3} the far trees,
     *            {@code 4} the clouds, {@code 5} the plain.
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
     * Returns the flash of the screen.
     *
     * @return The flash, closed with the assets.
     */
    ScreenFlash getFlash()
    {
        return flash;
    }

    /**
     * Returns the image cache, for the screens of the menus created with the assets.
     *
     * @return The image cache.
     */
    ImageCache getCache()
    {
        return cache;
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
