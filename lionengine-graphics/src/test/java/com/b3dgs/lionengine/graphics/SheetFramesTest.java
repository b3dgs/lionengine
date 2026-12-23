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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Test {@link SheetFrame} and {@link SheetFrames} (ADR-0237, REQ-ATLAS-003).
 */
final class SheetFramesTest
{
    /**
     * A frame keeps its values; the short constructor has no offset.
     */
    @Test
    void testFrame()
    {
        final SheetFrame frame = new SheetFrame(1, 2, 3, 4, 5, 6);

        assertEquals(1, frame.x());
        assertEquals(2, frame.y());
        assertEquals(3, frame.width());
        assertEquals(4, frame.height());
        assertEquals(5, frame.offsetX());
        assertEquals(6, frame.offsetY());
        assertEquals(new SheetFrame(1, 2, 3, 4, 0, 0), new SheetFrame(1, 2, 3, 4));
        assertEquals(new SheetFrame(0, 0, 0, 0), new SheetFrame(0, 0, 0, 0, 0, 0));
    }

    /**
     * A negative value of a frame is refused, with a message naming it.
     *
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @param offsetX The horizontal offset.
     * @param offsetY The vertical offset.
     * @param name The name expected in the message.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1, 0, 1, 1, 0, 0, x", "0, -1, 1, 1, 0, 0, y", "0, 0, -1, 1, 0, 0, width", "0, 0, 1, -1, 0, 0, height",
        "0, 0, 1, 1, -1, 0, offset x", "0, 0, 1, 1, 0, -1, offset y"
    })
    void testFrameInvalid(int x, int y, int width, int height, int offsetX, int offsetY, String name)
    {
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new SheetFrame(x,
                                                                                     y,
                                                                                     width,
                                                                                     height,
                                                                                     offsetX,
                                                                                     offsetY));

        assertEquals("Frame " + name + " must not be negative: -1", exception.getMessage());
    }

    /**
     * The frames keep their size and an unmodifiable copy of the list.
     */
    @Test
    void testFrames()
    {
        final List<SheetFrame> list = new ArrayList<>();
        list.add(new SheetFrame(0, 0, 8, 6));
        list.add(new SheetFrame(8, 0, 2, 3, 6, 3));
        list.add(new SheetFrame(0, 0, 0, 0));
        final SheetFrames frames = new SheetFrames(8, 6, list);
        list.clear();

        assertEquals(8, frames.frameWidth());
        assertEquals(6, frames.frameHeight());
        assertEquals(3, frames.size());
        assertEquals(new SheetFrame(8, 0, 2, 3, 6, 3), frames.frames().get(1));
        final List<SheetFrame> copy = frames.frames();
        final SheetFrame added = new SheetFrame(0, 0, 1, 1);
        assertThrows(UnsupportedOperationException.class, () -> copy.add(added));
    }

    /**
     * A frame size that is not positive is refused.
     */
    @Test
    void testFrameSizeInvalid()
    {
        final List<SheetFrame> list = List.of(new SheetFrame(0, 0, 1, 1));

        assertThrows(IllegalArgumentException.class, () -> new SheetFrames(0, 6, list));
        assertThrows(IllegalArgumentException.class, () -> new SheetFrames(8, -1, list));
    }

    /**
     * A list {@code null}, empty or with a {@code null} frame is refused.
     */
    @Test
    void testListInvalid()
    {
        final List<SheetFrame> empty = List.of();
        final List<SheetFrame> withNull = Arrays.asList(new SheetFrame(0, 0, 1, 1), null);

        assertThrows(IllegalArgumentException.class, () -> new SheetFrames(8, 6, null));
        assertThrows(IllegalArgumentException.class, () -> new SheetFrames(8, 6, empty));
        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new SheetFrames(8, 6, withNull));
        assertEquals("Frame null: 1", exception.getMessage());
    }

    /**
     * A frame whose offset and size exceed the frame size is refused, with its index; one that fits exactly is kept.
     */
    @Test
    void testOutsideFrameSize()
    {
        final List<SheetFrame> wide = List.of(new SheetFrame(0, 0, 1, 1), new SheetFrame(0, 0, 3, 2, 6, 0));
        final List<SheetFrame> high = List.of(new SheetFrame(0, 0, 3, 2, 0, 5));
        final List<SheetFrame> huge = List.of(new SheetFrame(0, 0, Integer.MAX_VALUE, 1, Integer.MAX_VALUE, 0));

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> new SheetFrames(8, 6, wide));
        assertTrue(exception.getMessage().startsWith("Frame outside the frame size 8x6: 1, "), exception::getMessage);
        assertThrows(IllegalArgumentException.class, () -> new SheetFrames(8, 6, high));
        assertThrows(IllegalArgumentException.class, () -> new SheetFrames(8, 6, huge));
        assertEquals(1, new SheetFrames(8, 6, List.of(new SheetFrame(0, 0, 3, 2, 5, 4))).size());
    }
}
