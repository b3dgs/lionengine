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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The sunny background of every scene: the sky, far mountains, green hills and a line of far trees in parallax, and
 * two planes in perspective that scroll with the view (REQ-FLOOR-001, ADR-0301), a ceiling of drifting clouds over the
 * sky and, from the horizon down, a plain of mown meadow that ends in a river; in the menu, the fox running from a
 * hedgehog along the bank.
 *
 * <p>
 * Every number of the picture is data: the layers, their images, speeds, scales, offsets and render layers are read
 * from {@code background.json} ({@code lionengine.background}, ADR-0355) into a {@link Background}, which the in-game
 * editor of a development build changes while the game runs (background-file.md). The mountains, the hills and the far
 * trees are {@link ParallaxLayer}s of images the width of the frame, repeated side by side (ADR-0136): the plain cuts
 * the first two at the horizon, and the trees stand on its far edge and follow the scroll as it does. The clouds and
 * the plain are {@link PerspectiveLayer}s of images drawn in perspective, one image row per screen row: each row
 * scrolls at its own speed, from 0.2 times the scroll of the view at the horizon to 0.8 times at the bottom of the
 * frame for the plain, so that it moves as a ground seen from above its far edge, slower than the level in front of
 * it.
 * </p>
 *
 * <p>
 * Presentation only: its time advances with the frames ({@link #advance(double)}), not with the update steps, so the
 * clouds keep drifting while a game is paused, and it changes nothing of the game.
 * </p>
 */
final class Backdrop implements AutoCloseable
{
    /** Screen row of the horizon: the far edge of the plain, the {@code horizon} of {@code background.json}. */
    static final int HORIZON = 216;
    /** The background file of the game, in the folder of the resources of the game. */
    static final ResourceKey FILE = new ResourceKey("background.json");
    /** Name of the clouds in the background file. */
    private static final String CLOUDS = "clouds";
    /** Name of the plain in the background file. */
    private static final String PLAIN = "plain";

    /** Frames per second of the animations. */
    private static final double FRAMES = 10.0;
    /** Frames of an animation. */
    private static final int FRAME_COUNT = 4;
    /** Bottom of the parade of the menu, in pixels: the top of its ground. */
    private static final int PARADE_Y = 318;
    /** Speed of the parade, in pixels per second. */
    private static final double PARADE_SPEED = 90.0;
    /** Distance covered by the parade before it starts again, in pixels. */
    private static final int PARADE_LOOP = 1000;
    /** Distance of the hedgehog behind the fox, in pixels. */
    private static final int PARADE_GAP = 70;
    /** Layer of the parade. */
    private static final int PARADE_LAYER = 8;
    /** Tile of the earth under the ground of the parade. */
    private static final int DIRT = Tiles.GROUND + 4;

    /** The images. */
    private final Assets assets;
    /** The render commands of the frame. */
    private final CommandBuffer commands;
    /** The background built from {@link #FILE}. */
    private final Background background;
    /** Time, in seconds. */
    private double time;

    /**
     * Creates the background: reads {@link #FILE} and loads its images through the cache of the assets, which stay
     * shared with the other users of the same images.
     *
     * @param assets The images and the resources of the game.
     * @param commands The render commands of the frame.
     * @throws DefinitionException If the background file is invalid.
     * @throws ResourceException If the file or an image of the background is missing.
     */
    Backdrop(Assets assets, CommandBuffer commands)
    {
        this.assets = assets;
        this.commands = commands;
        background = new Background(BackgroundLoader.load(assets.getResources(), FILE), assets.getCache());
    }

    /**
     * Advances the animation.
     *
     * @param seconds The time since the last frame, in seconds.
     */
    void advance(double seconds)
    {
        time += seconds;
        background.advance(seconds);
    }

    /**
     * Returns the time of the animation.
     *
     * @return The time, in seconds.
     */
    double getTime()
    {
        return time;
    }

    /**
     * Returns the frame of a looping animation of four frames.
     *
     * @param offset An offset, so that animations of several objects differ.
     * @return The frame, in {@code [0, 4)}.
     */
    int getFrame(int offset)
    {
        return (int) (time * FRAMES + offset) % FRAME_COUNT;
    }

    /**
     * Draws the background.
     *
     * @param scroll The left edge of the view, in pixels from the start of the level.
     */
    void render(double scroll)
    {
        background.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
    }

    /**
     * Draws the parade of the menu over the background: a strip of the ground of the level along the bottom, moving
     * with the view, then the fox running right on it, a hedgehog after it.
     *
     * @param scroll The left edge of the view, in pixels.
     */
    void renderParade(double scroll)
    {
        final SpriteSheet tiles = assets.getTiles();
        final int size = tiles.getCellWidth();
        final long cell = size;
        final int shift = (int) Math.floorMod((long) Math.floor(scroll), cell);
        for (int x = -shift; x < Game.WIDTH; x += size)
        {
            drawTile(tiles, Tiles.GROUND, x, PARADE_Y);
            drawTile(tiles, DIRT, x, PARADE_Y + size);
        }
        final double head = time * PARADE_SPEED % PARADE_LOOP - Assets.CELL;
        drawCell(assets.getFox(), FRAME_COUNT + getFrame(0), head, 1.0F);
        drawCell(assets.getMonsters(), getFrame(1), head - PARADE_GAP, -1.0F);
    }

    /**
     * Returns the plain.
     *
     * @return The plane in perspective under the horizon.
     */
    PerspectiveLayer getPlain()
    {
        return background.getPerspective(PLAIN);
    }

    /**
     * Returns the clouds.
     *
     * @return The plane in perspective over the sky.
     */
    PerspectiveLayer getClouds()
    {
        return background.getPerspective(CLOUDS);
    }

    /**
     * Returns the background, which the in-game editor of a development build gives to its reloader.
     *
     * @return The background built from {@link #FILE}, closed with this object.
     */
    Background getBackground()
    {
        return background;
    }

    /**
     * Releases the images of the background; the game releases the assets after it.
     */
    @Override
    public void close()
    {
        background.close();
    }

    /**
     * Draws a tile of the ground of the parade.
     *
     * @param sheet The tiles.
     * @param tile The tile.
     * @param x The left edge, in pixels.
     * @param y The top, in pixels.
     */
    private void drawTile(SpriteSheet sheet, int tile, int x, int y)
    {
        final int size = sheet.getCellWidth();
        commands.add(sheet.getImage().getTexture(), sheet.getCellX(tile), sheet.getCellY(tile), size, size)
                .position((float) x, (float) y)
                .layer(PARADE_LAYER);
    }

    /**
     * Draws a cell of a sheet on the parade line.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The left edge, in pixels.
     * @param mirror {@code -1} to mirror horizontally, {@code 1} otherwise.
     */
    private void drawCell(SpriteSheet sheet, int cell, double x, float mirror)
    {
        final int size = sheet.getCellWidth();
        final double half = size / 2.0;
        commands.add(sheet.getImage().getTexture(), sheet.getCellX(cell), sheet.getCellY(cell), size, size)
                .position((float) (x + half), (float) (PARADE_Y - half))
                .pivot((float) half, (float) half)
                .scale(mirror, 1.0F)
                .layer(PARADE_LAYER);
    }
}
