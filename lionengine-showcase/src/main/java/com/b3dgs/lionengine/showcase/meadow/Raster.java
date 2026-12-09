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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.LineScroll;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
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
 * <li>the water: {@value #WATER_BANDS} bands of {@value #WATER_BAND} lines from its surface, bluer and darker with
 * the depth, the last one kept down to the bottom of the frame.</li>
 * </ul>
 *
 * <p>
 * The surface of the water is a world line near the bottom of the level, {@value #WATER_LINE} at rest, that a slow
 * tide moves by {@value #TIDE} lines up and down. Under it the tiles take the colors of the water exactly at the line,
 * a light translucent blue covers everything drawn so far (the plain, the tiles and the actors), a pale line marks the
 * surface, and a {@link LineScroll} run after the layer of the effects shifts the lines as a wave that travels up, two
 * lines sharing each shift. The display, drawn at the layers above, is neither tinted nor shifted. The cells of the
 * tileset the view draws by itself (a bumping block, the planks, the lifts, the crates and the beams) take the same
 * colors ({@link #color(CommandBuffer)}).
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
    /** World line of the surface of the water at rest. */
    static final int WATER_LINE = 440;
    /** Height of a band of the water, in lines. */
    static final int WATER_BAND = 7;
    /** Number of bands of the water: the rows {@code 23} to {@code 28} of the palette. */
    static final int WATER_BANDS = 6;
    /** Largest move of the surface of the water above and under its rest line, in lines. */
    static final int TIDE = 2;
    /** Seconds of one tide. */
    static final double TIDE_SECONDS = 6.0;
    /** Largest shift of a line of the water, in pixels. */
    static final double RIPPLE = 2.0;
    /** Lines of the water that share a shift. */
    static final int RIPPLE_STRIP = 2;
    /** Lines of one wave of the water. */
    static final double RIPPLE_LENGTH = 14.0;
    /** Moves of the wave of the water per second, one line each. */
    static final double RIPPLE_SPEED = 20.0;
    /** Layer of the water: the tint is its last entry, and the lines are shifted after it. */
    static final int LAYER = View.EFFECT_LAYER;
    /** Color of the water over what it covers. */
    static final int TINT = 0xFF3896E6;
    /** Opacity of the water over what it covers: light, the actors and the tiles having their own colors. */
    static final float TINT_ALPHA = 0.15F;
    /** Palette image of the fox: its colors, then one row per band of the water. */
    static final ResourceKey FOX_PALETTE_IMAGE = new ResourceKey("images/fox-palette.png");
    /** Palette image of the monsters: their colors, then one row per band of the water. */
    static final ResourceKey MONSTERS_PALETTE_IMAGE = new ResourceKey("images/monsters-palette.png");
    /** Color of the line of the surface. */
    static final int SURFACE = 0xFFECFAFF;
    /** Opacity of the line of the surface. */
    static final float SURFACE_ALPHA = 0.75F;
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
    /** The shift of each line of the frame. */
    private final LineScroll scroll = new LineScroll(Game.HEIGHT);
    /** Frame line of the surface of the water of the last frame resolved. */
    private int waterLine = Game.HEIGHT;
    /** Phase of the wave of the last frame resolved, in lines. */
    private double phase;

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
        final RasterPalette colors = RasterPaletteLoader.load(resources, PALETTE_IMAGE);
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
        final int surface = WATER_LINE + (int) Math.round(TIDE * Math.sin(2.0 * Math.PI * time / TIDE_SECONDS));
        waterLine = Math.clamp((long) surface - cameraLine, 0, Game.HEIGHT);
        phase = Math.floor(time * RIPPLE_SPEED);
        program.clear();
        program.setCameraY(cameraLine);
        // The air: its first band from the top of the frame or of the level, then one row per band down to the grass.
        program.fill(Math.min(0, cameraLine), AIR_LINE, 1);
        program.bands(AIR_LINE, AIR_BAND, 1, AIR_BANDS);
        // The earth, under the grass, which keeps its own colors.
        program.bands(EARTH_LINE, EARTH_BAND, EARTH_ROW, EARTH_BANDS);
        // The water: its deepest row from the surface down, then its bands over it from the surface.
        program.split(surface, WATER_ROW + WATER_BANDS - 1);
        program.bands(surface, WATER_BAND, WATER_ROW, WATER_BANDS);
        palette.resolve(program);
        fox.resolve(cameraLine, surface);
        monsters.resolve(cameraLine, surface);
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
     * @param white The white image.
     */
    void renderWater(CommandBuffer commands, Image white)
    {
        scroll.clear();
        if (waterLine < Game.HEIGHT)
        {
            final float width = (float) ((double) Game.WIDTH / white.getWidth());
            final int depth = Game.HEIGHT - waterLine;
            commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                    .position(0.0F, (float) waterLine)
                    .scale(width, (float) ((double) depth / white.getHeight()))
                    .tint(TINT)
                    .alpha(TINT_ALPHA)
                    .layer(LAYER);
            commands.add(white.getTexture(), 0, 0, white.getWidth(), white.getHeight())
                    .position(0.0F, (float) waterLine)
                    .scale(width, (float) (1.0 / white.getHeight()))
                    .tint(SURFACE)
                    .alpha(SURFACE_ALPHA)
                    .layer(LAYER);
            scroll.wave(waterLine, Game.HEIGHT, RIPPLE, RIPPLE_LENGTH, phase, RIPPLE_STRIP);
            scroll.render(commands, LAYER);
        }
    }

    /**
     * Returns the frame line of the surface of the water of the last frame resolved.
     *
     * @return The first line of the frame under water, the height of the frame when the water is under it.
     */
    int getWaterLine()
    {
        return waterLine;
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
        return scroll.getOffset(line);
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
    }
}
