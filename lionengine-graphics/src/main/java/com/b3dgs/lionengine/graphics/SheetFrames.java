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
package com.b3dgs.lionengine.graphics;

import java.util.List;

/**
 * Frames of a frame sheet: a frame size common to the sheet and the list of its frames, each a rectangle anywhere in
 * the image, possibly trimmed (ADR-0228 decision 4, ADR-0237, REQ-ATLAS-003).
 *
 * <p>
 * A frame sheet is the other form of a sprite sheet beside a {@link SheetGrid}: the frames of an image packed by a
 * tool, or exported trimmed by an editor such as Aseprite, which no uniform grid describes. It is given to
 * {@link SheetGroup#add(com.b3dgs.lionengine.resources.ResourceKey, com.b3dgs.lionengine.resources.ResourceKey,
 * SheetFrames)}. The cell index of a frame is its index in the list, so animations number the frames in the order of
 * the list. Every frame fits in the frame size: its offset plus its size is at most the frame size on each axis; that
 * it fits in the image is checked when the sheet is added.
 * </p>
 *
 * <p>
 * The frame size is the size of every frame as drawn: the size of a sprite of the sheet, the space of its pivot and the
 * size a particle scales. Immutable and thread-safe: the list is copied.
 * </p>
 *
 * @param frameWidth The width of a full frame, in pixels (positive).
 * @param frameHeight The height of a full frame, in pixels (positive).
 * @param frames The frames, in cell order (never {@code null}, not empty, no {@code null} element); copied,
 *            unmodifiable.
 * @since 11.0.0
 */
public record SheetFrames(int frameWidth, int frameHeight, List<SheetFrame> frames)
{
    /** Separator of the messages. */
    private static final String COLON = ": ";

    /**
     * Checks that a value is positive.
     *
     * @param value The value.
     * @param name The name of the value, for the message.
     * @throws IllegalArgumentException If the value is not positive.
     */
    private static void checkPositive(int value, String name)
    {
        if (value <= 0)
        {
            throw new IllegalArgumentException(name + " not positive" + COLON + value);
        }
    }

    /**
     * Checks that every frame is set and fits in the frame size.
     *
     * @param frameWidth The width of a full frame.
     * @param frameHeight The height of a full frame.
     * @param frames The frames.
     * @throws IllegalArgumentException If the list is {@code null} or empty, a frame is {@code null}, or a frame does
     *             not fit in the frame size.
     */
    private static void checkFrames(int frameWidth, int frameHeight, List<SheetFrame> frames)
    {
        if (frames == null || frames.isEmpty())
        {
            throw new IllegalArgumentException("Frames null or empty");
        }
        final int count = frames.size();
        for (int i = 0; i < count; i++)
        {
            final SheetFrame frame = frames.get(i);
            if (frame == null)
            {
                throw new IllegalArgumentException("Frame null" + COLON + i);
            }
            final boolean wide = (long) frame.offsetX() + frame.width() > frameWidth;
            final boolean high = (long) frame.offsetY() + frame.height() > frameHeight;
            if (wide || high)
            {
                throw new IllegalArgumentException("Frame outside the frame size "
                                                   + frameWidth
                                                   + "x"
                                                   + frameHeight
                                                   + COLON
                                                   + i
                                                   + ", "
                                                   + frame);
            }
        }
    }

    /**
     * Creates the frames of a sheet.
     *
     * @param frameWidth The width of a full frame, in pixels (positive).
     * @param frameHeight The height of a full frame, in pixels (positive).
     * @param frames The frames, in cell order (never {@code null}, not empty, no {@code null} element, each fitting
     *            in the frame size); copied.
     * @throws IllegalArgumentException If a frame size is not positive, the list is {@code null} or empty, a frame is
     *             {@code null}, or a frame does not fit in the frame size.
     */
    public SheetFrames
    {
        checkPositive(frameWidth, "Frame width");
        checkPositive(frameHeight, "Frame height");
        checkFrames(frameWidth, frameHeight, frames);
        frames = List.copyOf(frames);
    }

    /**
     * Returns the number of frames.
     *
     * @return The number of frames, the number of cells of the sheet.
     */
    public int size()
    {
        return frames.size();
    }
}
