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
package com.b3dgs.lionengine.showcase.reef.app;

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
import com.b3dgs.lionengine.showcase.reef.Maze;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The images of the game, loaded once and shared by its scenes, and the resources they come from.
 *
 * <p>
 * The files are packaged with the classes, next to this one ({@link PackagedResources}). The sheets have cells of 16 by
 * 16 pixels: the walls (the tileset of the maze), the puffers, the jellies and the items; the bubbles have cells of 8
 * by 8 pixels, the font is the proportional file
 * {@code fonts/proportional.fnt} (ADR-0195).
 * </p>
 *
 * <p>
 * The image cache belongs to the thread that loads the assets (ADR-0018): on the desktop the loop runs on its own
 * thread, so everything the cache checks is done here, at the load and at the release, never while the game runs. The
 * tile maps of the walls are created here once, and filled again for each maze.
 * </p>
 */
final class Assets
{
    /** Background of every scene, the size of the logical frame. */
    private static final ResourceKey BACKGROUND = new ResourceKey("images/background.png");
    /** Floor of the maze. */
    private static final ResourceKey FLOOR = new ResourceKey("images/floor.png");
    /** Light beam. */
    private static final ResourceKey RAY = new ResourceKey("images/ray.png");
    /** White, tinted for the flash and the bands. */
    private static final ResourceKey WHITE = new ResourceKey("images/white.png");
    /** Walls image. */
    private static final ResourceKey WALLS_IMAGE = new ResourceKey("images/walls.png");
    /** Walls sheet: the tileset of the maze. */
    private static final ResourceKey WALLS = new ResourceKey("sheets/walls");
    /** Floor of the maze seen from a corner. */
    private static final ResourceKey ISOMETRIC_FLOOR = new ResourceKey("images/isometric-floor.png");
    /** Walls image, seen from a corner. */
    private static final ResourceKey ISOMETRIC_IMAGE = new ResourceKey("images/isometric-walls.png");
    /** Walls sheet, seen from a corner: the tileset of the maze. */
    private static final ResourceKey ISOMETRIC_WALLS = new ResourceKey("sheets/isometric-walls");
    /** Puffers image. */
    private static final ResourceKey PUFFS_IMAGE = new ResourceKey("images/puffs.png");
    /** Puffers sheet. */
    private static final ResourceKey PUFFS = new ResourceKey("sheets/puffs");
    /** Jellies image. */
    private static final ResourceKey JELLIES_IMAGE = new ResourceKey("images/jellies.png");
    /** Jellies sheet. */
    private static final ResourceKey JELLIES = new ResourceKey("sheets/jellies");
    /** Items image: pearls and sea stars. */
    private static final ResourceKey ITEMS_IMAGE = new ResourceKey("images/items.png");
    /** Items sheet. */
    private static final ResourceKey ITEMS = new ResourceKey("sheets/items");
    /** Bubbles image. */
    private static final ResourceKey BUBBLES_IMAGE = new ResourceKey("images/bubbles.png");
    /** Bubbles sheet. */
    private static final ResourceKey BUBBLES = new ResourceKey("sheets/bubbles");
    /** Font file, a proportional BMFont (ADR-0195). */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** Side of a cell of the sheets, in pixels. */
    private static final int CELL = 16;
    /** Side of a bubble cell, in pixels. */
    private static final int BUBBLE = 8;

    /**
     * Creates the resources of the game: every packaged file, served under its key.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /** Image cache of the game, owned by the thread that loaded it. */
    private final ImageCache cache;
    /** Sheets of the game. */
    private final SheetGroup sheets;
    /** Background. */
    private final Image backgroundImage;
    /** Floor of the maze. */
    private final Image floorImage;
    /** Floor of the maze seen from a corner. */
    private final Image isometricFloorImage;
    /** Light beam. */
    private final Image rayImage;
    /** Flash of the screen. */
    private final ScreenFlash flash;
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
    /** Walls of the maze seen from a corner, over their own sheet. */
    private final TileMap isometricMap;

    /**
     * Loads the images.
     *
     * @param resources The resources of the game.
     * @param textures The textures of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        final SheetGrid grid = new SheetGrid(CELL, CELL);
        sheets.add(WALLS, WALLS_IMAGE, grid);
        sheets.add(ISOMETRIC_WALLS,
                   ISOMETRIC_IMAGE,
                   new SheetGrid(IsometricMazeView.CELL_WIDTH, IsometricMazeView.WALL_HEIGHT));
        puffSheet = sheets.add(PUFFS, PUFFS_IMAGE, grid);
        jellySheet = sheets.add(JELLIES, JELLIES_IMAGE, grid);
        itemSheet = sheets.add(ITEMS, ITEMS_IMAGE, grid);
        bubbleSheet = sheets.add(BUBBLES, BUBBLES_IMAGE, new SheetGrid(BUBBLE, BUBBLE));
        wallMap = new TileMap(sheets, WALLS, Maze.WIDTH, Maze.HEIGHT);
        isometricMap = new TileMap(sheets, ISOMETRIC_WALLS, Maze.WIDTH, Maze.HEIGHT);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        backgroundImage = cache.load(BACKGROUND);
        floorImage = cache.load(FLOOR);
        isometricFloorImage = cache.load(ISOMETRIC_FLOOR);
        rayImage = cache.load(RAY);
        whiteImage = cache.load(WHITE);
        flash = new ScreenFlash(textures);
    }

    /**
     * Releases the images; called once, when the game ends.
     */
    void release()
    {
        wallMap.close();
        isometricMap.close();
        sheets.release();
        backgroundImage.release();
        floorImage.release();
        isometricFloorImage.release();
        rayImage.release();
        whiteImage.release();
        flash.close();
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
     * Returns the walls of the maze seen from a corner.
     *
     * @return The tile map, filled for each maze.
     */
    TileMap getIsometricWalls()
    {
        return isometricMap;
    }

    /**
     * Returns the floor of the maze seen from a corner.
     *
     * @return The image, the size of the maze drawn.
     */
    Image getIsometricFloor()
    {
        return isometricFloorImage;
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
