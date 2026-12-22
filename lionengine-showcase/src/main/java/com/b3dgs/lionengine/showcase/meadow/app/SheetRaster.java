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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The colors of a sheet of actors under the water, line by line (REQ-RASTER-004, ADR-0303): the fox or the monsters.
 *
 * <p>
 * The palette image of a sheet, written with it by the script of the assets, holds the colors of the sheet in its
 * first row and, in each of the {@value Raster#WATER_BANDS} next rows, the colors that replace them in a band of
 * lines (the {@code band} of the water file) under the surface of the water: the same bands, and the same function
 * of the colors, as the tiles take, so that an actor and the tiles beside it change together. Its line program has one
 * split at the surface, in world lines like that of the tiles: the lines above keep the colors of the art, the lines
 * under take the bands, the last one kept down to the bottom of the frame. A cell drawn from the sheet is drawn once,
 * with one image: where the surface crosses it, the pixels above the line keep their colors and the pixels under it
 * take the others, exactly at the line, whatever its position.
 * </p>
 *
 * <p>
 * Created with the assets, on the thread that owns the image cache (ADR-0018), and closed before them. Nothing is
 * allocated per frame.
 * </p>
 */
final class SheetRaster
{
    /**
     * Reads a palette image of the game.
     *
     * @param resources The resources of the game.
     * @param key The palette image.
     * @return The palette.
     */
    static RasterPalette readPalette(Resources resources, ResourceKey key)
    {
        return new RasterPaletteLoader(resources).load(key);
    }

    /** The index map of the image of the sheet. */
    private final IndexMap indexMap;
    /** The colors of the sheet on each line of the frame. */
    private final LinePalette palette;
    /** The row of the palette each line of the frame takes. */
    private final LineProgram program = new LineProgram(Game.HEIGHT);

    /**
     * Creates the colors of a sheet.
     *
     * @param resources The resources of the game, for the palette image.
     * @param assets The images, loaded.
     * @param image The image of the sheet, from the cache of the assets.
     * @param key The palette image of the sheet.
     * @param textures The textures of the render backend.
     */
    SheetRaster(Resources resources, Assets assets, Image image, ResourceKey key, TextureStore textures)
    {
        super();

        final RasterPalette colors = readPalette(resources, key);
        indexMap = assets.getCache().bakeIndexMap(image, colors);
        palette = new LinePalette(textures, colors, Game.HEIGHT);
    }

    /**
     * Writes the colors of the lines of a frame: the art above the surface, its bands from it down. Call it once per
     * frame, before the sheet is drawn.
     *
     * @param cameraLine The world line shown by the top line of the frame, from the top of the level.
     * @param water The water, resolved for this frame.
     */
    void resolve(int cameraLine, Water water)
    {
        program.clear();
        program.setCameraY(cameraLine);
        water.apply(program, Raster.WATER_BANDS, 1, Raster.WATER_BANDS);
        palette.resolve(program);
    }

    /**
     * Gives the last command added the colors of the sheet: a cell of its image.
     *
     * @param commands The render commands of the frame, after the command was added.
     */
    void color(CommandBuffer commands)
    {
        commands.raster(indexMap.getHandle(), palette.getHandle());
    }

    /**
     * Returns the row of the palette a line of the frame takes, as the last {@link #resolve(int, Water)} wrote it.
     *
     * @param line The frame line.
     * @return The row: {@link LineProgram#NO_ROW} for the colors of the art, {@code 1} to
     *         {@value Raster#WATER_BANDS} under the surface.
     */
    int getRow(int line)
    {
        return program.getRow(line);
    }

    /**
     * Returns the line palette of the sheet.
     *
     * @return The colors of the sheet on each line of the frame.
     */
    LinePalette getPalette()
    {
        return palette;
    }

    /**
     * Returns the index map of the image of the sheet.
     *
     * @return The index map.
     */
    IndexMap getIndexMap()
    {
        return indexMap;
    }

    /**
     * Closes the colors: the line palette and the index map are released. Call it before the assets are released.
     */
    void close()
    {
        palette.close();
        indexMap.release();
    }
}
