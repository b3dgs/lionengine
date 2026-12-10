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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Places the sprites of the hollow in the frame: it turns the meters of the world into whole pixels of the frame,
 * from the pixel rectangle of the camera, so that nothing slides against the tiles.
 */
final class Brush
{
    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Returns the cell an animation shows after a time.
     *
     * @param animation The animation.
     * @param time The time since its start, in seconds.
     * @return The cell: an animation that does not loop keeps its last one.
     */
    static int frame(Animation animation, double time)
    {
        final int frames = animation.getFrameCount();
        final int index = (int) (Math.max(0.0, time) / animation.getFrameDuration(0));
        final boolean loop = animation.getLoop() == AnimationLoop.LOOP;
        return animation.getFrame(loop ? index % frames : Math.min(index, frames - 1));
    }

    /** The command buffer. */
    private final CommandBuffer commands;
    /** Pixels per meter of the frame. */
    private double scale = 1.0;
    /** Left edge of the frame in map pixels. */
    private int pixelX;
    /** Bottom edge of the frame in map pixels, Y up. */
    private int pixelY;
    /** Presentation factor of the frame. */
    private double alpha = 1.0;

    /**
     * Creates the brush.
     *
     * @param commands The command buffer.
     */
    Brush(CommandBuffer commands)
    {
        this.commands = commands;
    }

    /**
     * Takes the place of the camera for the frame.
     *
     * @param camera The camera.
     * @param factor The presentation factor of the frame.
     */
    void aim(Camera camera, double factor)
    {
        alpha = factor;
        scale = camera.getPixelsPerMeter();
        pixelX = camera.getPixelX(factor);
        pixelY = camera.getPixelY(factor);
    }

    /**
     * Draws a cell of a sheet with the pivot of the sheet at a place of the world.
     *
     * <p>
     * The image drawn may be another one than the image of the sheet, packed elsewhere or with a texture of its own (a
     * thing worn, a baked monster): the cell is read at the same place in the image, so from the place of the image in
     * its texture rather than from the place of the image of the sheet (ADR-0228).
     * </p>
     *
     * @param sheet The sheet.
     * @param image The image drawn, laid out as the sheet.
     * @param cell The cell.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The command buffer, to set the layer and the other properties of the sprite.
     */
    CommandBuffer draw(SpriteSheet sheet, Image image, int cell, double x, double y)
    {
        final Image laid = sheet.getImage();
        return commands.add(image.getTexture(),
                            sheet.getCellX(cell) - laid.getTextureX() + image.getTextureX(),
                            sheet.getCellY(cell) - laid.getTextureY() + image.getTextureY(),
                            sheet.getCellWidth(),
                            sheet.getCellHeight())
                       .position(screenX(x), screenY(y))
                       .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY());
    }

    /**
     * Draws a cell of a sheet with its middle at a place of the world.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The command buffer, to set the layer and the other properties of the sprite.
     */
    CommandBuffer drawCentered(SpriteSheet sheet, int cell, double x, double y)
    {
        return commands.add(sheet.getImage().getTexture(),
                            sheet.getCellX(cell),
                            sheet.getCellY(cell),
                            sheet.getCellWidth(),
                            sheet.getCellHeight())
                       .position(screenX(x), screenY(y))
                       .pivot((float) (sheet.getCellWidth() * HALF), (float) (sheet.getCellHeight() * HALF));
    }

    /**
     * Draws a cell of a sheet with its top-left corner at a place of the world, as a tile map draws its tiles.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The horizontal coordinate of its left edge, in meters.
     * @param y The vertical coordinate of its top edge, in meters.
     * @return The command buffer, to set the layer and the other properties of the sprite.
     */
    CommandBuffer drawCorner(SpriteSheet sheet, int cell, double x, double y)
    {
        return commands.add(sheet.getImage().getTexture(),
                            sheet.getCellX(cell),
                            sheet.getCellY(cell),
                            sheet.getCellWidth(),
                            sheet.getCellHeight())
                       .position(screenX(x), screenY(y));
    }

    /**
     * Tells whether a place is in the frame or close to it.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @param margin How far out of the frame still counts, in meters.
     * @return {@code true} if something drawn there may show.
     */
    boolean isNear(double x, double y, double margin)
    {
        final double left = pixelX / scale - margin;
        final double bottom = pixelY / scale - margin;
        final boolean across = x >= left && x <= left + Game.WIDTH / scale + 2.0 * margin;
        return across && y >= bottom && y <= bottom + Game.HEIGHT / scale + 2.0 * margin;
    }

    /**
     * Returns a coordinate between two steps.
     *
     * @param previous The coordinate at the previous step.
     * @param current The coordinate at the current step.
     * @return The coordinate shown.
     */
    double interpolate(double previous, double current)
    {
        return previous + (current - previous) * alpha;
    }

    /**
     * Returns the horizontal pixel of a coordinate.
     *
     * @param x The coordinate, in meters.
     * @return The pixel in the frame.
     */
    float screenX(double x)
    {
        return (float) (Math.floor(x * scale) - pixelX);
    }

    /**
     * Returns the vertical pixel of a coordinate.
     *
     * @param y The coordinate, in meters.
     * @return The pixel in the frame.
     */
    float screenY(double y)
    {
        return (float) (Game.HEIGHT - (Math.floor(y * scale) - pixelY));
    }

    /**
     * Returns the left edge of the frame.
     *
     * @return The edge, in map pixels.
     */
    int getPixelX()
    {
        return pixelX;
    }

    /**
     * Returns the bottom edge of the frame.
     *
     * @return The edge, in map pixels, Y up.
     */
    int getPixelY()
    {
        return pixelY;
    }

    /**
     * Returns the scale of the frame.
     *
     * @return The pixels per meter.
     */
    double getScale()
    {
        return scale;
    }
}
