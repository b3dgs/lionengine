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
package com.b3dgs.lionengine.debug.drawing;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A debug drawing over the world, seen through the view of a camera: the one shape of {@link CollisionBoxes},
 * {@link BodyOutlines}, {@link TileCollisionDrawing} and {@link LevelMarkersDrawing} (REQ-DEBUG-004, REQ-DEBUG-005,
 * ADR-0477).
 *
 * <p>
 * A drawing is created over what it shows, with the {@link com.b3dgs.lionengine.render.Shapes} that draw it, whose
 * width, layer and blend mode it keeps and whose color it changes, and the font of its names when it has some; it owns
 * nothing and is never closed. What it draws is divided into families, each a bit declared by the drawing, switched on
 * or off together ({@link #setFamilies(int)}) and given a color apart ({@link #setColor(int, int)}). A game calls the
 * same {@link #draw(CommandBuffer, CameraView, int, int, double)} for each of its drawings at the end of its render
 * callback, in the order it wants them. Runtime thread only; drawing allocates nothing in steady state.
 * </p>
 *
 * @since 11.0.0
 */
public interface WorldDrawing
{
    /**
     * Sets the families drawn.
     *
     * @param mask The bits of the families, {@code 0} for none; all of them by default.
     * @throws IllegalArgumentException If the mask has a bit that is no family of the drawing.
     */
    void setFamilies(int mask);

    /**
     * Returns the families drawn.
     *
     * @return The bits of the families.
     */
    int getFamilies();

    /**
     * Sets the color of a family.
     *
     * @param family The bit of the family.
     * @param argb The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If it is not the bit of one family that has a color.
     */
    void setColor(int family, int argb);

    /**
     * Returns the color of a family.
     *
     * @param family The bit of the family.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws IllegalArgumentException If it is not the bit of one family that has a color.
     */
    int getColor(int family);

    /**
     * Draws the families switched on.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param view The reader of the camera of the frame, sampled by the game ({@link CameraView#sample}), from meters
     *            to pixels of the logical frame (never {@code null}).
     * @param frameWidth The width of the frame of the view, in pixels, positive: the logical frame, or the viewport of
     *            a split screen. A drawing may leave out what is outside it.
     * @param frameHeight The height of the frame of the view, in pixels, positive.
     * @param alpha The interpolation factor of the render callback, in {@code [0, 1]}, read by a drawing of what moves.
     * @return The number of commands added to the buffer; {@code 0} for every family off, with nothing read.
     * @throws IllegalArgumentException If an argument is {@code null} or out of its range; nothing is drawn then.
     * @throws IllegalStateException If the shapes are closed, the image of the font is released, what is drawn is
     *             closed, or the view sampled no camera yet.
     */
    int draw(CommandBuffer commands, CameraView view, int frameWidth, int frameHeight, double alpha);
}
