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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.graphics.WaterLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The raster effects of a game: the colors of the tiles line by line of the screen, and the water at the bottom of
 * the level (REQ-RASTER-001 to REQ-RASTER-004, ADR-0301).
 *
 * <p>
 * The tiles are drawn with a palette per line ({@link TileMap#setRaster(IndexMap, LinePalette)}). The palette image
 * {@code images/tiles-palette.png}, written with the tileset by the script of the assets, gives every color of the
 * tiles one row per band of lines. The bands are world lines, counted from the top of the level down, so the colors
 * stay on the level when the camera moves:
 * </p>
 *
 * <ul>
 * <li>the air: {@value #AIR_BANDS} bands of {@value #AIR_BAND} lines from the line {@value #AIR_LINE} down to the
 * grass of the ground, the higher the warmer in the light of the sun; the lines above keep the first band;</li>
 * <li>the earth: {@value #EARTH_BANDS} bands of {@value #EARTH_BAND} lines from the line {@value #EARTH_LINE}, under
 * the grass, the deeper the darker, down to the lowest line the tide leaves out of the water;</li>
 * <li>the water: {@value #WATER_BANDS} bands from its surface, bluer and darker with the depth, the last one kept
 * down to the bottom of the frame; their height is the {@code band} of {@code water.json}.</li>
 * </ul>
 *
 * <p>
 * The water is the engine {@link Water}, built from {@code water.json} ({@code lionengine.water}, ADR-0357): its
 * surface is a world line near the bottom of the level, {@code line} at rest, that a slow tide moves up and down. Under
 * it the tiles take the colors of the water exactly at the line, a light translucent blue covers everything drawn so
 * far (the plain, the tiles and the actors), a pale line marks the surface, and a line scroll run after the layer of
 * the effects shifts the lines as a wave that travels up, lines sharing each shift. Every number of the water is data
 * the in-game editor of a development build changes while the game runs (background-file.md). The display, drawn at
 * the layers above, is neither tinted nor shifted. The cells of the tileset the view draws by itself (a bumping block,
 * the planks, the lifts, the crates and the beams) take the same colors ({@link #color(CommandBuffer)}).
 * </p>
 *
 * <p>
 * The fox and the monsters have a palette of their own each ({@link SheetRaster}, ADR-0303): their colors under
 * the water are those of the tiles, exactly at the line, and the blue over them is lighter for it
 * ({@value #TINT_ALPHA}). A splash is drawn where one of them enters the water.
 * </p>
 *
 * <p>
 * Presentation only: the tide and the wave follow the time of the background, counted in frames, so the water keeps
 * moving while a game is paused, and nothing of the game depends on it. Created with the assets, on the thread that
 * owns the image cache (ADR-0018), and closed before them. Nothing is allocated per frame.
 * </p>
 */
final class Raster
{
    /** The water file of the game, in the folder of the resources of the game. */
    static final ResourceKey WATER_FILE = new ResourceKey("water.json");
    /** Palette image of the tiles: the colors of the tileset, then one row per band. */
    static final ResourceKey PALETTE_IMAGE = new ResourceKey("images/tiles-palette.png");
    /** World line of the first band of the air, from the top of the level. */
    static final int AIR_LINE = 272;
    /** Height of a band of the air, in lines. */
    static final int AIR_BAND = 8;
    /** Number of bands of the air: the rows {@code 1} to {@code 18} of the palette. */
    static final int AIR_BANDS = 18;
    /** World line of the first band of the earth: under the grass of the ground. */
    static final int EARTH_LINE = 426;
    /** Height of a band of the earth, in lines. */
    static final int EARTH_BAND = 4;
    /** Number of bands of the earth: the rows {@code 19} to {@code 22} of the palette. */
    static final int EARTH_BANDS = 4;
    /** Number of bands of the water: the rows {@code 23} to {@code 28} of the palette. */
    static final int WATER_BANDS = 6;
    /** Layer of the water, the {@code layer} of {@code water.json}: the tint is its last entry. */
    static final int LAYER = View.EFFECT_LAYER;
    /** Palette image of the fox: its colors, then one row per band of the water. */
    static final ResourceKey FOX_PALETTE_IMAGE = new ResourceKey("images/fox-palette.png");
    /** Palette image of the monsters: their colors, then one row per band of the water. */
    static final ResourceKey MONSTERS_PALETTE_IMAGE = new ResourceKey("images/monsters-palette.png");
    /** First row of the earth in the palette. */
    private static final int EARTH_ROW = AIR_BANDS + 1;
    /** First row of the water in the palette. */
    private static final int WATER_ROW = EARTH_ROW + EARTH_BANDS;

    /**
     * Creates the effects and gives the map of the level its raster.
     *
     * @param resources The resources of the game, for the palette image.
     * @param assets The level and the images, loaded.
     * @param textures The textures of the render backend.
     * @return The effects.
     */
    static Raster create(Resources resources, Assets assets, TextureStore textures)
    {
        return new Raster(resources, assets, textures);
    }

    /** The map of the level. */
    private final TileMap map;
    /** The index map of the tileset image. */
    private final IndexMap indexMap;
    /** The colors of the tiles on each line of the frame. */
    private final LinePalette palette;
    /** The colors of the fox under the water. */
    private final SheetRaster fox;
    /** The colors of the monsters under the water. */
    private final SheetRaster monsters;
    /** The row of the palette each line of the frame takes. */
    private final LineProgram program = new LineProgram(Game.HEIGHT);
    /** The shapes the water draws with. */
    private final Shapes shapes;
    /** The water built from {@link #WATER_FILE}. */
    private final Water water;
    /** Height of the level, in lines. */
    private final int levelLines;

    /**
     * Creates the effects.
     *
     * @param resources The resources of the game.
     * @param assets The level and the images.
     * @param textures The textures of the render backend.
     */
    private Raster(Resources resources, Assets assets, TextureStore textures)
    {
        map = assets.getMap();
        levelLines = assets.getLevel().getHeight() * Assets.CELL;
        shapes = new Shapes(textures);
        water = new Water(new WaterLoader(resources).load(WATER_FILE), Game.HEIGHT, shapes);
        final RasterPalette colors = SheetRaster.readPalette(resources, PALETTE_IMAGE);
        indexMap = assets.getCache().bakeIndexMap(assets.getTiles().getImage(), colors);
        palette = new LinePalette(textures, colors, Game.HEIGHT);
        map.setRaster(indexMap, palette);
        fox = new SheetRaster(resources, assets, assets.getFox().getImage(), FOX_PALETTE_IMAGE, textures);
        monsters = new SheetRaster(resources,
                                   assets,
                                   assets.getMonsters().getImage(),
                                   MONSTERS_PALETTE_IMAGE,
                                   textures);
    }

    /**
     * Writes the colors of the lines of a frame, and places the water: call it once per frame, before the tiles are
     * drawn.
     *
     * @param cameraLine The world line shown by the top line of the frame, from the top of the level.
     * @param time The time of the background, in seconds.
     */
    void resolve(int cameraLine, double time)
    {
        water.resolve(cameraLine, time);
        program.clear();
        program.setCameraY(cameraLine);
        // The air: its first band from the top of the frame or of the level, then one row per band down to the grass.
        program.fill(Math.min(0, cameraLine), AIR_LINE, 1);
        program.bands(AIR_LINE, AIR_BAND, 1, AIR_BANDS);
        // The earth, under the grass, which keeps its own colors.
        program.bands(EARTH_LINE, EARTH_BAND, EARTH_ROW, EARTH_BANDS);
        // The water: its deepest row from the surface down, then its bands over it from the surface.
        water.apply(program, WATER_ROW + WATER_BANDS - 1, WATER_ROW, WATER_BANDS);
        palette.resolve(program);
        fox.resolve(cameraLine, water);
        monsters.resolve(cameraLine, water);
    }

    /**
     * Gives the last command added the colors of the tiles: a cell of the tileset image drawn outside the map.
     *
     * @param commands The render commands of the frame, after the command was added.
     */
    void color(CommandBuffer commands)
    {
        commands.raster(indexMap.getHandle(), palette.getHandle());
    }

    /**
     * Gives the last command added the colors of the fox: a cell of its sheet.
     *
     * @param commands The render commands of the frame, after the command was added.
     */
    void colorFox(CommandBuffer commands)
    {
        fox.color(commands);
    }

    /**
     * Gives the last command added the colors of the monsters: a cell of their sheet.
     *
     * @param commands The render commands of the frame, after the command was added.
     */
    void colorMonster(CommandBuffer commands)
    {
        monsters.color(commands);
    }

    /**
     * Draws the water of the last frame resolved, after the stage: the blue over everything under its surface, the
     * line of the surface, then the wave of the lines. Nothing when the surface is under the frame.
     *
     * @param commands The render commands of the frame.
     */
    void renderWater(CommandBuffer commands)
    {
        water.render(commands, Game.WIDTH);
    }

    /**
     * Returns the frame line of the surface of the water of the last frame resolved.
     *
     * @return The first line of the frame under water, the height of the frame when the water is under it.
     */
    int getWaterLine()
    {
        return water.getWaterLine();
    }

    /**
     * Returns the row of the palette a line of the frame takes, as the last {@link #resolve(int, double)} wrote it.
     *
     * @param line The frame line.
     * @return The row: {@code 0} for the colors of the art, {@code 1} to {@value #AIR_BANDS} for the air, then the
     *         rows of the earth and of the water.
     */
    int getRow(int line)
    {
        return program.getRow(line);
    }

    /**
     * Returns the shift of a line of the frame by the wave of the last water drawn.
     *
     * @param line The frame line.
     * @return The shift in pixels, positive to the right, {@code 0} above the water.
     */
    int getShift(int line)
    {
        return water.getShift(line);
    }

    /**
     * Returns the water, which the in-game editor of a development build gives to its reloader.
     *
     * @return The water built from {@link #WATER_FILE}, closed with this object.
     */
    Water getWater()
    {
        return water;
    }

    /**
     * Returns the height of the surface of the water at rest, as the splash and the dust read it: derived from the
     * {@code line} of the water file, so that they follow a surface moved in the editor (no rule of the game reads the
     * water, ADR-0301).
     *
     * @return The height in meters from the bottom of the level.
     */
    double getWaterHeight()
    {
        return (double) (levelLines - water.getDefinition().getLine()) / Assets.CELL;
    }

    /**
     * Returns the height of the surface of the water of the last frame resolved, tide included, for the box of the
     * water in the in-game editor.
     *
     * @return The height in meters from the bottom of the level.
     */
    double getSurfaceHeight()
    {
        return (double) (levelLines - water.getSurface()) / Assets.CELL;
    }

    /**
     * Returns the line palette of the tiles.
     *
     * @return The colors of the tiles on each line of the frame.
     */
    LinePalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the colors of the fox under the water.
     *
     * @return The colors of the fox sheet.
     */
    SheetRaster getFox()
    {
        return fox;
    }

    /**
     * Returns the colors of the monsters under the water.
     *
     * @return The colors of the monsters sheet.
     */
    SheetRaster getMonsters()
    {
        return monsters;
    }

    /**
     * Returns the index map of the tileset image.
     *
     * @return The index map.
     */
    IndexMap getIndexMap()
    {
        return indexMap;
    }

    /**
     * Closes the effects: the map loses its raster, then the line palette and the index map are released. Call it
     * before the assets are released.
     */
    void close()
    {
        map.setRaster(null, null);
        monsters.close();
        fox.close();
        palette.close();
        indexMap.release();
        water.close();
        shapes.close();
    }
}
