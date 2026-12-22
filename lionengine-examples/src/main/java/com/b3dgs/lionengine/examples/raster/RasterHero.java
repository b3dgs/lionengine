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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.LineProgram;
import com.b3dgs.lionengine.graphics.RasterPalette;
import com.b3dgs.lionengine.graphics.RasterPaletteLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The hero of the raster effects example: a sprite with a palette of its own, whose colors change under the water
 * line (REQ-RASTER-004, REQ-DOC-001, ADR-0245, ADR-0249).
 *
 * <p>
 * The palette image of the hero has one replacement row, his colors under water. His line program is one split at the
 * water line: the lines above keep the colors of the art, the lines below take the row. The sprite is drawn once, with
 * one image: where the water line crosses him, the pixels above it keep their colors and the pixels under it take the
 * others, exactly at the line, whatever his position and his direction. His palette is not the one of the tiles: each
 * drawer has its index map and its line palette, and a frame may show as many as it needs.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterHero
{
    /** Width of the hero in pixels. */
    public static final int WIDTH = 16;
    /** Height of the hero in pixels. */
    public static final int HEIGHT = 24;
    /** Layer of the hero, above the tiles. */
    public static final int LAYER = 1;
    /** Row of the palette under water. */
    public static final int UNDER_WATER = 1;
    /** Horizontal scale of the hero facing right, as his image. */
    public static final double RIGHT = 1.0;
    /** Horizontal scale of the hero facing left: his image mirrored. */
    public static final double LEFT = -1.0;

    /** The image of the hero. */
    private final Image image;
    /** The index map of the image. */
    private final IndexMap indexMap;
    /** The colors of the hero on each line of the frame. */
    private final LinePalette palette;
    /** The row of the palette each line of the frame takes. */
    private final LineProgram program;
    /** The sprite. */
    private final Sprite sprite;

    /**
     * Creates the hero: his image, his palette and his sprite drawn with them.
     *
     * @param resources The resources holding the files of {@link RasterArt}.
     * @param cache The image cache of the scene.
     * @param textures The texture store of the render backend.
     */
    public RasterHero(Resources resources, ImageCache cache, TextureStore textures)
    {
        super();

        image = cache.load(RasterArt.HERO_IMAGE);
        final RasterPalette colors = new RasterPaletteLoader(resources).load(RasterArt.HERO_PALETTE);
        indexMap = cache.bakeIndexMap(image, colors);
        palette = new LinePalette(textures, colors, RasterEffectsExample.HEIGHT);
        program = new LineProgram(RasterEffectsExample.HEIGHT);
        sprite = new Sprite(image);
        sprite.setLayer(LAYER);
        sprite.setRaster(indexMap, palette);
    }

    /**
     * Writes the colors of the lines of a frame: the art above the water line, the row of the water from it down. Call
     * it once per frame, before the present.
     *
     * @param waterLine The frame line of the surface of the water.
     * @return {@code true} if the colors of at least one line changed since the last frame.
     */
    public boolean resolve(int waterLine)
    {
        program.clear();
        program.split(waterLine, UNDER_WATER);
        return palette.resolve(program);
    }

    /**
     * Turns the hero. Call it in the update phase.
     *
     * @param facing The horizontal scale of his image: {@link #RIGHT}, or {@link #LEFT} to mirror it.
     */
    public void setFacing(double facing)
    {
        sprite.setScale(facing, 1.0);
    }

    /**
     * Adds the render command of the hero.
     *
     * @param commands The command buffer of the frame.
     * @param x The frame column of the middle of the hero.
     * @param feet The frame line under his feet.
     */
    public void render(CommandBuffer commands, int x, int feet)
    {
        sprite.render(commands, x, feet - HEIGHT / 2.0);
    }

    /**
     * Returns the line palette of the hero.
     *
     * @return The colors of the hero on each line of the frame.
     */
    public LinePalette getPalette()
    {
        return palette;
    }

    /**
     * Closes the hero: his line palette, his index map and his image.
     */
    public void close()
    {
        palette.close();
        indexMap.release();
        image.release();
    }
}
