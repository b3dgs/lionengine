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
package com.b3dgs.lionengine.examples.raster;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeFade;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A level fading from one theme to another as the camera moves (REQ-RASTER-006, REQ-DOC-001, ADR-0439,
 * features/themes.md).
 *
 * <p>
 * Two theme files of format {@code lionengine.theme}, version 1, give the level its look: {@code raster/theme/day.json}
 * (a blue sky down to the horizon, the grass and the rock darker with the depth, the hills of
 * {@code raster/theme/day-hills.json} cut into bands that follow less of the scroll than their foot, the pond) and
 * {@code raster/theme/dusk.json} (in 4 bits per component: a purple sky turning orange, the land darker, the sand
 * warmer, the enemies tinted, the clouds and the mountains of {@code raster/theme/dusk-clouds.json}, the raised pond).
 * Both change the source colors of the tileset of the raster effects example, so the tile map is drawn with the line
 * palette of the fade (ADR-0249).
 * </p>
 *
 * <p>
 * A step is {@link #update()}: the camera travels across the level and back, one pixel per step, and the fade follows
 * it from the column {@value #FADE_FROM} (the day) to the column {@value #FADE_TO} (the dusk): walking back fades back.
 * A frame is {@link #render(CommandBuffer)}: the sky and the backgrounds of the fade, then its gradation written into
 * the line program of the tiles from the camera line and resolved, then the tiles. Its {@value #STEPS} steps were
 * computed when the fade was made: the frames allocate nothing and create no texture. Headless: the caller owns the
 * resources, the image cache and the texture store, and gives the command buffer; {@link #close()} releases the rest.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeFadeExample implements AutoCloseable
{
    /** Key of the theme of the day. */
    public static final ResourceKey DAY = new ResourceKey("raster/theme/day.json");
    /** Key of the theme of the dusk. */
    public static final ResourceKey DUSK = new ResourceKey("raster/theme/dusk.json");
    /** Width of the logical frame, in pixels. */
    public static final int WIDTH = RasterEffectsExample.WIDTH;
    /** Height of the logical frame, in pixels: the lines of the themes and of the line program. */
    public static final int HEIGHT = RasterEffectsExample.HEIGHT;
    /** Camera column where the fade starts: the day up to it. */
    public static final int FADE_FROM = 64;
    /** Camera column where the fade ends: the dusk from it. */
    public static final int FADE_TO = 256;
    /** Steps of the fade: those of the day. */
    public static final int STEPS = 16;
    /** Level line shown by the top of the frame. */
    public static final int CAMERA_LINE = RasterTiles.HEIGHT - HEIGHT;
    /** Render layer of the tiles, above the backgrounds. */
    public static final int TILES_LAYER = 2;
    /** Seconds of a step. */
    public static final double STEP = 1.0 / 60.0;
    /** Travel of the camera, in pixels: from the left edge of the level to its right edge. */
    public static final int TRAVEL = RasterTiles.WIDTH - WIDTH;

    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("raster/theme/tiles");
    /** Tile of the rock. */
    private static final int ROCK = 1;
    /** Tile of the grass over rock. */
    private static final int GRASS = 2;
    /** Lowest ground of a column, in tiles. */
    private static final int GROUND = 3;
    /** Columns of the period of the ground. */
    private static final int PERIOD = 7;
    /** Step of the ground between two columns. */
    private static final int RISE = 3;

    /** The theme of the day. */
    private final Theme dayTheme;
    /** The theme of the dusk. */
    private final Theme duskTheme;
    /** The fade from the day to the dusk. */
    private final ThemeFade fade;
    /** The sheets of the level. */
    private final SheetGroup sheets;
    /** The level. */
    private final TileMap map;
    /** The index map of the tileset image. */
    private final IndexMap indexMap;
    /** The row of the line palette each line of the frame takes. */
    private final LineProgram program;
    /** Number of steps played. */
    private int stepsPlayed;

    /**
     * Creates the example: reads both themes and the files they name, makes the fade, and builds the level over the
     * line palette of the fade.
     *
     * @param resources The resources of the files and the images, the folder of the examples (never {@code null}).
     * @param cache The image cache of the game over the same resources, on the thread that owns it (never
     *            {@code null}).
     * @param textures The texture store of the render backend, which holds raster resources (never {@code null}).
     * @throws com.b3dgs.lionengine.DefinitionException If a file is invalid.
     */
    public ThemeFadeExample(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        // #region theme-fade
        dayTheme = new Theme(ThemeLoader.load(resources, DAY), cache, textures, HEIGHT);
        duskTheme = new Theme(ThemeLoader.load(resources, DUSK), cache, textures, HEIGHT);
        fade = new ThemeFade(dayTheme, duskTheme);
        // #endregion theme-fade

        sheets = new SheetGroup(cache);
        sheets.add(TILES, RasterArt.TILES_IMAGE, new SheetGrid(RasterTiles.TILE, RasterTiles.TILE));
        map = new TileMap(sheets, TILES, RasterTiles.COLUMNS, RasterTiles.ROWS);
        for (int tx = 0; tx < RasterTiles.COLUMNS; tx++)
        {
            fill(tx);
        }
        map.setLayer(TILES_LAYER);
        final LinePalette colors = fade.getLinePalette();
        indexMap = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), colors.getPalette());
        map.setRaster(indexMap, colors);
        program = new LineProgram(HEIGHT);
    }

    /**
     * Plays a step: the camera moves and the fade follows it.
     */
    public void update()
    {
        stepsPlayed = (stepsPlayed + 1) % (2 * TRAVEL);
        // #region theme-follow
        fade.follow(FADE_FROM, FADE_TO, getCameraX());
        fade.advance(STEP);
        // #endregion theme-follow
    }

    /**
     * Draws a frame: the sky and the backgrounds of the fade, then the tiles in the colors of its step.
     *
     * @param commands The render commands of the frame (never {@code null}).
     */
    public void render(CommandBuffer commands)
    {
        final int cameraX = getCameraX();
        fade.render(commands, cameraX, 0.0, WIDTH, HEIGHT);
        fade.apply(program, CAMERA_LINE);
        fade.getLinePalette().resolve(program);
        map.render(commands, cameraX, RasterTiles.HEIGHT - CAMERA_LINE - HEIGHT, WIDTH, HEIGHT);
    }

    /**
     * Returns the horizontal position of the camera.
     *
     * @return The left column of the frame in the level, in {@code [0, TRAVEL]}.
     */
    public int getCameraX()
    {
        return stepsPlayed <= TRAVEL ? stepsPlayed : 2 * TRAVEL - stepsPlayed;
    }

    /**
     * Returns the fade.
     *
     * @return The fade, for its weight, its tints and its water.
     */
    public ThemeFade getFade()
    {
        return fade;
    }

    /**
     * Returns the line program of the tiles.
     *
     * @return The program of the last frame.
     */
    public LineProgram getProgram()
    {
        return program;
    }

    /**
     * Returns the level.
     *
     * @return The tile map.
     */
    public TileMap getMap()
    {
        return map;
    }

    /**
     * Releases the fade, the level and both themes. Idempotent.
     */
    @Override
    public void close()
    {
        if (!fade.isClosed())
        {
            fade.close();
            map.close();
            indexMap.release();
            sheets.release();
            duskTheme.close();
            dayTheme.close();
        }
    }

    /**
     * Fills a column of the level: rock, grass on top, nothing above.
     *
     * @param tx The column.
     */
    private void fill(int tx)
    {
        final int top = GROUND + (tx * RISE) % PERIOD;
        for (int ty = 0; ty < top; ty++)
        {
            map.set(tx, ty, ROCK);
        }
        map.set(tx, top, GRASS);
    }
}
