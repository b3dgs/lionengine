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
import com.b3dgs.lionengine.render.Viewport;

/**
 * Places the sprites of the hollow in the frame: it turns the meters of the world into whole pixels of the map, from
 * the pixel rectangle of the camera, so that nothing slides against the tiles.
 *
 * <p>
 * The world is drawn under a zoomed viewport ({@link #getViewport()}, ADR-0351, ADR-0352): the tiles and the sprites
 * are placed in pixels of the map, {@value Tuning#VIEW_WIDTH} meters across the frame at zoom 1, and the renderer
 * scales them by the zoom of the camera from the top-left corner of the frame. The rectangle of the map shown is the
 * frame divided by the zoom ({@link #getWidth()}, {@link #getHeight()}), its top-left corner the pixel rectangle of
 * the camera divided by the zoom, so the scroll moves by whole pixels of the map. At zoom 1 it is the pixel rectangle
 * of the camera, one pixel of the map per pixel of the frame.
 * </p>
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
    /** Pixels of the map per meter, the pixels of the frame per meter at zoom 1. */
    private double scale = 1.0;
    /** Zoom of the frame: pixels of the frame per pixel of the map. */
    private double zoom = 1.0;
    /** Viewport of the world, created again when the zoom changes. */
    private Viewport viewport = new Viewport(0, 0, Game.WIDTH, Game.HEIGHT);
    /** Left edge of the frame in map pixels. */
    private int pixelX;
    /** Top edge of the frame in map pixels, Y up. */
    private int top;
    /** Width of the frame in map pixels. */
    private int width = Game.WIDTH;
    /** Height of the frame in map pixels. */
    private int height = Game.HEIGHT;
    /** Left edge of the frame in its own pixels, from the world origin. */
    private int frameX;
    /** Bottom edge of the frame in its own pixels, from the world origin, Y up. */
    private int frameY;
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
     * Takes the place and the zoom of the camera for the frame.
     *
     * @param camera The camera.
     * @param factor The presentation factor of the frame.
     */
    void aim(Camera camera, double factor)
    {
        alpha = factor;
        scale = camera.getFrameWidth() / camera.getViewWidth();
        zoom = camera.getView().getScale(factor) / scale;
        frameX = camera.getPixelX(factor);
        frameY = camera.getPixelY(factor);
        pixelX = (int) Math.floor(frameX / zoom);
        top = (int) Math.floor((frameY + (double) Game.HEIGHT) / zoom);
        width = (int) Math.ceil(Game.WIDTH / zoom);
        height = (int) Math.ceil(Game.HEIGHT / zoom);
        if (Float.compare((float) zoom, viewport.zoom()) != 0)
        {
            viewport = new Viewport(0, 0, Game.WIDTH, Game.HEIGHT, (float) zoom);
        }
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
        final double bottom = getPixelY() / scale - margin;
        final boolean across = x >= left && x <= left + width / scale + 2.0 * margin;
        return across && y >= bottom && y <= bottom + height / scale + 2.0 * margin;
    }

    /**
     * Returns the world coordinate of a horizontal pixel of the last frame drawn.
     *
     * @param x The pixel, in the frame.
     * @return The coordinate, in meters.
     */
    double toWorldX(double x)
    {
        return (x / zoom + pixelX) / scale;
    }

    /**
     * Returns the world coordinate of a vertical pixel of the last frame drawn.
     *
     * @param y The pixel, in the frame, Y down.
     * @return The coordinate, in meters, Y up.
     */
    double toWorldY(double y)
    {
        return (top - y / zoom) / scale;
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
     * @return The pixel of the map from the left edge of the frame, the pixel in the frame before the zoom.
     */
    float screenX(double x)
    {
        return (float) (Math.floor(x * scale) - pixelX);
    }

    /**
     * Returns the vertical pixel of a coordinate.
     *
     * @param y The coordinate, in meters.
     * @return The pixel of the map from the top edge of the frame, Y down, the pixel in the frame before the zoom.
     */
    float screenY(double y)
    {
        return (float) (top - Math.floor(y * scale));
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
     * Returns the bottom edge of the frame: its top edge less its height.
     *
     * @return The edge, in map pixels, Y up.
     */
    int getPixelY()
    {
        return top - height;
    }

    /**
     * Returns the top edge of the frame.
     *
     * @return The edge, in map pixels, Y up.
     */
    int getTop()
    {
        return top;
    }

    /**
     * Returns the width of the frame.
     *
     * @return The width, in map pixels: the width of the frame divided by the zoom, rounded up.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the frame.
     *
     * @return The height, in map pixels: the height of the frame divided by the zoom, rounded up.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the left edge of the frame in its own pixels: the pixel rectangle of the camera, which the weather drawn
     * over the frame follows.
     *
     * @return The edge, in pixels of the frame from the world origin.
     */
    int getFrameX()
    {
        return frameX;
    }

    /**
     * Returns the bottom edge of the frame in its own pixels.
     *
     * @return The edge, in pixels of the frame from the world origin, Y up.
     */
    int getFrameY()
    {
        return frameY;
    }

    /**
     * Returns the scale of the map.
     *
     * @return The pixels of the map per meter.
     */
    double getScale()
    {
        return scale;
    }

    /**
     * Returns the zoom of the frame.
     *
     * @return The pixels of the frame per pixel of the map, {@code 1} at the zoom of the start.
     */
    double getZoom()
    {
        return zoom;
    }

    /**
     * Returns the viewport the world is drawn under.
     *
     * @return The whole frame, with the zoom of the frame.
     */
    Viewport getViewport()
    {
        return viewport;
    }
}
