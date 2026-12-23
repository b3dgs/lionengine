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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * The level and the images of the game: the Tiled level with its tile map and its objects, the sprite sheets of the
 * fox, the coins, the hedgehogs and the den, the font, and the two images of the background.
 *
 * <p>
 * Everything is loaded when the game is created and released by {@link #release()} once the loop has stopped. The
 * images go through one {@link ImageCache}, which uploads each one once to the textures of the renderer, and the
 * sheets through one {@link SheetGroup}, so that a single call releases them. The level is made in Tiled: a map file
 * ({@link #LEVEL}) with a tile layer and an object layer, and its tileset, which gives the image of the tiles and the
 * collision of each tile (solid, one-way, or none).
 * </p>
 *
 * @since 11.0.0
 */
public final class PlatformerAssets
{
    /** Key of the Tiled level, its tileset beside it. */
    public static final ResourceKey LEVEL = new ResourceKey("levels/level.tmj");
    /** Name of the tile layer of the level. */
    public static final String TILES = "tiles";
    /** Key of the fox: 4 by 3 cells of 32 pixels, still, running, then jumping and falling. */
    public static final ResourceKey FOX_IMAGE = new ResourceKey("images/fox.png");
    /** Key of the items: the first row of cells of 32 pixels is the spinning coin. */
    public static final ResourceKey ITEMS_IMAGE = new ResourceKey("images/items.png");
    /** Key of the monsters: the first row of cells of 32 pixels is the walking hedgehog. */
    public static final ResourceKey MONSTERS_IMAGE = new ResourceKey("images/monsters.png");
    /** Key of the den: two cells of 64 by 96 pixels, empty, then with the fox inside. */
    public static final ResourceKey DEN_IMAGE = new ResourceKey("images/den.png");
    /** Key of the sky, as large as the frame. */
    public static final ResourceKey SKY_IMAGE = new ResourceKey("images/sky.png");
    /** Key of the hills, repeated horizontally. */
    public static final ResourceKey HILLS_IMAGE = new ResourceKey("images/hills.png");
    /** Key of the font, a BMFont text file and its page image. */
    public static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Side of a cell of the fox, the items and the monsters, in pixels. */
    public static final int CELL = 32;
    /** Width of a cell of the den, in pixels. */
    public static final int DEN_WIDTH = 64;
    /** Height of a cell of the den, in pixels. */
    public static final int DEN_HEIGHT = 96;

    /** Id of the fox sheet. */
    private static final ResourceKey FOX = new ResourceKey("sheets/fox");
    /** Id of the items sheet. */
    private static final ResourceKey ITEMS = new ResourceKey("sheets/items");
    /** Id of the monsters sheet. */
    private static final ResourceKey MONSTERS = new ResourceKey("sheets/monsters");
    /** Id of the den sheet. */
    private static final ResourceKey DEN = new ResourceKey("sheets/den");
    /** Top of the hills at no scroll, in pixels from the top of the frame. */
    private static final double HILLS_TOP = 168.0;
    /** Part of the scroll of the camera the hills follow: far away, they move slowly. */
    private static final double HILLS_FACTOR = 0.25;

    /** The sheets, the tiles and the font included. */
    private final SheetGroup sheets;
    /** The level: its tile map and its objects. */
    private final TiledLayers levelMap;
    /** The fox, its pivot at its feet. */
    private final SpriteSheet foxSheet;
    /** The items, their pivot at their center. */
    private final SpriteSheet itemSheet;
    /** The monsters, their pivot at their feet. */
    private final SpriteSheet monsterSheet;
    /** The den, its pivot at its bottom center. */
    private final SpriteSheet denSheet;
    /** The font. */
    private final BitmapFont fontAtlas;
    /** The sky. */
    private final Image sky;
    /** The hills. */
    private final Image hills;

    /**
     * Loads the level, the sheets, the font and the background images.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    public PlatformerAssets(Resources resources, TextureStore textures)
    {
        super();

        final ImageCache images = new ImageCache(resources, textures);
        sheets = new SheetGroup(images);
        // #region assets-level
        levelMap = new TiledMapLoader(resources).loadLayers(sheets, LEVEL);
        levelMap.layers().getMap(TILES).setPlacement(0.0, 0.0, 1.0);
        // #endregion assets-level
        // #region assets-sheets
        final SheetGrid grid = new SheetGrid(CELL, CELL);
        foxSheet = sheets.add(FOX, FOX_IMAGE, grid, CELL / 2.0, CELL);
        itemSheet = sheets.add(ITEMS, ITEMS_IMAGE, grid);
        monsterSheet = sheets.add(MONSTERS, MONSTERS_IMAGE, grid, CELL / 2.0, CELL);
        denSheet = sheets.add(DEN, DEN_IMAGE, new SheetGrid(DEN_WIDTH, DEN_HEIGHT), DEN_WIDTH / 2.0, DEN_HEIGHT);
        fontAtlas = new FontLoader(resources).load(sheets, FONT);
        // #endregion assets-sheets
        sky = images.load(SKY_IMAGE);
        hills = images.load(HILLS_IMAGE);
    }

    // #region background
    /**
     * Creates the sky layer: still, drawn once over the whole frame.
     *
     * @return The layer.
     */
    public ParallaxLayer createSky()
    {
        final ParallaxLayer layer = new ParallaxLayer(sky);
        layer.setFactor(0.0, 0.0);
        layer.setRepeat(false, false);
        return layer;
    }

    /**
     * Creates the hills layer: a quarter of the scroll of the camera, repeated horizontally; the ground of the level
     * hides its bottom.
     *
     * @return The layer.
     */
    public ParallaxLayer createHills()
    {
        final ParallaxLayer layer = new ParallaxLayer(hills);
        layer.setFactor(HILLS_FACTOR, HILLS_FACTOR);
        layer.setOffset(0.0, HILLS_TOP);
        return layer;
    }
    // #endregion background

    /**
     * Returns the level.
     *
     * @return The level: its tile map and its objects.
     */
    public TiledLayers getLevel()
    {
        return levelMap;
    }

    /**
     * Returns the tile map of the level.
     *
     * @return The map of its tile layer.
     */
    public TileMap getTiles()
    {
        return levelMap.layers().getMap(TILES);
    }

    /**
     * Returns the sheet of the fox.
     *
     * @return The sheet, its pivot at the feet.
     */
    public SpriteSheet getFox()
    {
        return foxSheet;
    }

    /**
     * Returns the sheet of the items.
     *
     * @return The sheet, its pivot at the center.
     */
    public SpriteSheet getItems()
    {
        return itemSheet;
    }

    /**
     * Returns the sheet of the monsters.
     *
     * @return The sheet, its pivot at the feet.
     */
    public SpriteSheet getMonsters()
    {
        return monsterSheet;
    }

    /**
     * Returns the sheet of the den.
     *
     * @return The sheet, its pivot at the bottom center.
     */
    public SpriteSheet getDen()
    {
        return denSheet;
    }

    /**
     * Returns the font.
     *
     * @return The font, white glyphs to tint.
     */
    public BitmapFont getFont()
    {
        return fontAtlas;
    }

    /**
     * Releases the map, the sheets and the images, once the loop has stopped.
     */
    public void release()
    {
        levelMap.layers().close();
        sheets.release();
        hills.release();
        sky.release();
    }
}
