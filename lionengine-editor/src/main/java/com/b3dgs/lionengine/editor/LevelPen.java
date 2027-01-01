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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The pen a {@link LevelDrawing} draws with over the view of a level (ADR-0445): lines, rectangles, circles, texts and
 * frames of sprite sheets (ADR-0450) in meters of the level, from the bottom-left corner of its cell {@code (0, 0)}, Y
 * up, converted by the editor through the view (its scroll and its zoom) into the pixels of the screen. The width of a
 * line is one pixel of the screen whatever the zoom, and a text is drawn at the size of the font of the window;
 * nothing drawn reaches a file or the frame of the engine.
 *
 * <p>
 * The color is {@link #DEFAULT_COLOR} at the start of each drawing. Valid during the call of
 * {@link LevelDrawing#draw(LevelShown, LevelPen)} only.
 * </p>
 *
 * @since 11.0.0
 */
public interface LevelPen
{
    /** The color at the start of each drawing: opaque white, {@code 0xAARRGGBB}. */
    int DEFAULT_COLOR = 0xFFFFFFFF;

    /**
     * Sets the color of what is drawn next.
     *
     * @param argb The color, {@code 0xAARRGGBB}: an alpha of {@code 0} draws nothing.
     * @since 11.0.0
     */
    void setColor(int argb);

    /**
     * Draws a line.
     *
     * @param x1 The horizontal position of the start, in meters.
     * @param y1 The vertical position of the start, in meters, Y up.
     * @param x2 The horizontal position of the end, in meters.
     * @param y2 The vertical position of the end, in meters, Y up.
     * @since 11.0.0
     */
    void line(double x1, double y1, double x2, double y2);

    /**
     * Draws the outline of a rectangle.
     *
     * @param x The left edge, in meters.
     * @param y The bottom edge, in meters, Y up.
     * @param width The width, in meters; a negative width draws nothing.
     * @param height The height, in meters; a negative height draws nothing.
     * @since 11.0.0
     */
    void rectangle(double x, double y, double width, double height);

    /**
     * Fills a rectangle.
     *
     * @param x The left edge, in meters.
     * @param y The bottom edge, in meters, Y up.
     * @param width The width, in meters; a negative width draws nothing.
     * @param height The height, in meters; a negative height draws nothing.
     * @since 11.0.0
     */
    void fillRectangle(double x, double y, double width, double height);

    /**
     * Draws the outline of a circle.
     *
     * @param x The horizontal position of the center, in meters.
     * @param y The vertical position of the center, in meters, Y up.
     * @param radius The radius, in meters; a negative radius draws nothing.
     * @since 11.0.0
     */
    void circle(double x, double y, double radius);

    /**
     * Draws a text, on one line.
     *
     * @param text The text (never {@code null}).
     * @param x The horizontal position of the left of the text, in meters.
     * @param y The vertical position of the base line of the text, in meters, Y up.
     * @throws IllegalArgumentException If the text is {@code null}.
     * @since 11.0.0
     */
    void text(String text, double x, double y);

    /**
     * Draws a frame of an animation of a sprite sheet (ADR-0450): the frame at the given index of the animation of the
     * sprite, its pivot at the position, one pixel of the sheet as one logical pixel of the game at the scale and the
     * zoom of the view; drawn where the call is made among the other calls of the drawing, whatever the color. The
     * sheet is read with the resources of the level shown ({@link LevelShown#resources()}) and kept by the view while
     * they are the same. A sheet that is missing or not valid, an animation the sheet lacks or a frame outside the
     * animation draws nothing, logged once per message; the drawing goes on.
     *
     * @param sprite The sheet and the name of its animation (never {@code null}).
     * @param frame The index of the frame in the animation, from {@code 0}.
     * @param x The horizontal position of the pivot, in meters.
     * @param y The vertical position of the pivot, in meters, Y up.
     * @param mirror {@code true} to mirror the frame horizontally about its pivot.
     * @throws IllegalArgumentException If the sprite is {@code null}.
     * @since 11.0.0
     */
    void sprite(ObjectSprite sprite, int frame, double x, double y, boolean mirror);

    /**
     * Draws the picture of a tile of a tileset (ADR-0631): its lower left corner at the position, one pixel of the
     * picture as one logical pixel of the game at the scale and the zoom of the view; drawn where the call is made
     * among the other calls of the drawing, whatever the color. The tileset is read with the resources of the level
     * shown ({@link LevelShown#resources()}) and kept by the view while they are the same. A tileset that is missing
     * or not valid, or a tile it lacks draws nothing, logged once per message; the drawing goes on.
     *
     * @param tileset The key of the tileset file (never {@code null}).
     * @param tile The tile, from {@code 0}.
     * @param x The horizontal position of the left of the picture, in meters.
     * @param y The vertical position of the bottom of the picture, in meters, Y up.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @since 11.0.0
     */
    void tile(ResourceKey tileset, int tile, double x, double y);
}
