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

import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The sunny background of every scene: the sky, far mountains, green hills and a line of far trees in parallax, and
 * two planes in perspective that scroll with the view (REQ-FLOOR-001, ADR-0301), a ceiling of drifting clouds over the
 * sky and, from the horizon down, a plain of mown meadow that ends in a river; in the menu, the fox running from a
 * hedgehog along the bank.
 *
 * <p>
 * The mountains, the hills and the far trees are {@link ParallaxLayer}s of images the width of the frame, repeated
 * side by side (ADR-0136): the plain cuts the first two at the horizon, and the trees stand on its far edge and follow
 * the scroll as it does. The clouds and the plain are {@link PerspectiveLayer}s of images drawn
 * in perspective, one image row per screen row: each row scrolls at its own speed, from {@value #PLAIN_FAR} times the
 * scroll of the view at the horizon to {@value #PLAIN_NEAR} times at the bottom of the frame for the plain, so that it
 * moves as a ground seen from above its far edge, slower than the level in front of it.
 * </p>
 *
 * <p>
 * Presentation only: its time advances with the frames ({@link #advance(double)}), not with the update steps, so the
 * clouds keep drifting while a game is paused, and it changes nothing of the game.
 * </p>
 */
final class Backdrop
{
    /** Screen row of the horizon: the far edge of the plain. */
    static final int HORIZON = 216;
    /** Part of the scroll of the view followed by the near edge of the plain, at the bottom of the frame. */
    static final double PLAIN_NEAR = 0.8;
    /** Part of the scroll of the view followed by the far edge of the plain, at the horizon. */
    static final double PLAIN_FAR = 0.2;
    /** Part of the scroll of the view followed by the near edge of the clouds, at the top of the frame. */
    static final double CLOUDS_NEAR = 0.3;
    /** Frame pixels per texel of the far edge of a plane. */
    private static final double SCALE_FAR = 0.5;
    /** Frame pixels per texel of the near edge of a plane: the depth of the view is this scale over the far one. */
    private static final double SCALE_NEAR = SCALE_FAR * PLAIN_NEAR / PLAIN_FAR;
    /** Render layer of the sky. */
    private static final int SKY_LAYER = 0;
    /** Render layer of the mountains, the hills, the far trees and the clouds. */
    private static final int FAR_LAYER = 1;
    /** Render layer of the plain. */
    private static final int NEAR_LAYER = 2;
    /** Index of the sky in the images of the background. */
    private static final int SKY_IMAGE = 0;
    /** Index of the mountains. */
    private static final int MOUNTAINS_IMAGE = 1;
    /** Index of the hills. */
    private static final int HILLS_IMAGE = 2;
    /** Index of the far trees. */
    private static final int GROVE_IMAGE = 3;
    /** Index of the clouds. */
    private static final int CLOUDS_IMAGE = 4;
    /** Index of the plain. */
    private static final int PLAIN_IMAGE = 5;
    /** Top of the mountains, in pixels: their foot under the horizon. */
    private static final double MOUNTAINS_TOP = HORIZON - 150.0;
    /** Part of the scroll of the view followed by the mountains. */
    private static final double MOUNTAINS_FACTOR = 0.06;
    /** Top of the hills, in pixels: their foot under the horizon. */
    private static final double HILLS_TOP = HORIZON - 100.0;
    /** Part of the scroll of the view followed by the hills. */
    private static final double HILLS_FACTOR = 0.12;
    /** Drift of the near edge of the clouds, in pixels per second, to the left. */
    private static final double CLOUD_DRIFT = -7.0;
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
    /** The sky. */
    private final ParallaxLayer sky;
    /** The mountains. */
    private final ParallaxLayer mountains;
    /** The hills. */
    private final ParallaxLayer hills;
    /** The far trees. */
    private final ParallaxLayer grove;
    /** The clouds, a ceiling in perspective. */
    private final PerspectiveLayer clouds;
    /** The plain, a floor in perspective. */
    private final PerspectiveLayer plain;
    /** Time, in seconds. */
    private double time;

    /**
     * Creates the background.
     *
     * @param assets The images.
     * @param commands The render commands of the frame.
     */
    Backdrop(Assets assets, CommandBuffer commands)
    {
        this.assets = assets;
        this.commands = commands;
        sky = layer(SKY_IMAGE, 0.0, 0.0, SKY_LAYER);
        sky.setRepeat(false, false);
        mountains = layer(MOUNTAINS_IMAGE, MOUNTAINS_FACTOR, MOUNTAINS_TOP, FAR_LAYER);
        hills = layer(HILLS_IMAGE, HILLS_FACTOR, HILLS_TOP, FAR_LAYER);
        grove = layer(GROVE_IMAGE, PLAIN_FAR, (double) HORIZON - assets.getLayer(GROVE_IMAGE).getHeight(), FAR_LAYER);
        clouds = new PerspectiveLayer(assets.getLayer(CLOUDS_IMAGE));
        clouds.setOrientation(PerspectiveLayer.Orientation.CEILING);
        clouds.setScale(SCALE_FAR, SCALE_NEAR);
        clouds.setFactor(CLOUDS_NEAR, 0.0);
        clouds.setDrift(CLOUD_DRIFT);
        clouds.setLayer(FAR_LAYER);
        plain = new PerspectiveLayer(assets.getLayer(PLAIN_IMAGE));
        plain.setScale(SCALE_FAR, SCALE_NEAR);
        plain.setFactor(PLAIN_NEAR, 0.0);
        plain.setOffset(0.0, HORIZON);
        plain.setLayer(NEAR_LAYER);
    }

    /**
     * Creates a layer in parallax.
     *
     * @param index The index of its image.
     * @param factor The part of the scroll of the view it follows.
     * @param top Its top, in pixels.
     * @param layer Its render layer.
     * @return The layer.
     */
    private ParallaxLayer layer(int index, double factor, double top, int layer)
    {
        final ParallaxLayer parallax = new ParallaxLayer(assets.getLayer(index));
        parallax.setFactor(factor, 0.0);
        parallax.setOffset(0.0, top);
        parallax.setLayer(layer);
        return parallax;
    }

    /**
     * Advances the animation.
     *
     * @param seconds The time since the last frame, in seconds.
     */
    void advance(double seconds)
    {
        time += seconds;
        clouds.advance(seconds);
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
        sky.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
        mountains.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
        hills.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
        grove.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
        clouds.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
        plain.render(commands, scroll, 0.0, Game.WIDTH, Game.HEIGHT);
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
        return plain;
    }

    /**
     * Returns the clouds.
     *
     * @return The plane in perspective over the sky.
     */
    PerspectiveLayer getClouds()
    {
        return clouds;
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
