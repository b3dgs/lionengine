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
package com.b3dgs.lionengine.render.awt;

import java.util.Arrays;

import com.b3dgs.lionengine.render.LightShadows;
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Shadows of one light of a lighting stage in the AWT renderer: the part of the light hidden from each pixel it may
 * change, in {@code 1 / 255} (ADR-0603, REQ-SPRITE-023).
 *
 * <p>
 * Each shadow of {@link LightShadows} adds its part, rounded half up, to the pixels whose center is inside its polygon,
 * line by line, each sum clamped to {@value #MAX}. The array grows to the largest light with a shadow, so a frame
 * allocates nothing afterwards. Runtime thread only.
 * </p>
 */
final class AwtShadows
{
    /** Whole light hidden. */
    static final int MAX = 255;
    /** Half a pixel, and half a unit to round half up. */
    private static final double HALF = 0.5;

    /** Reader of the shadows. */
    private final LightShadows shadows = new LightShadows();
    /** Parts hidden, line by line. */
    private int[] hidden = new int[0];
    /** Left edge of the pixels lit. */
    private int left;
    /** Top edge of the pixels lit. */
    private int top;
    /** Number of columns lit. */
    private int columns;
    /** Number of lines lit. */
    private int lines;
    /** Whether the light has a shadow. */
    private boolean shadowed;

    /**
     * Creates the shadows of no light.
     */
    AwtShadows()
    {
        super();
    }

    /**
     * Computes the shadows of a light.
     *
     * @param stage The lighting stage.
     * @param light The light.
     * @param startX The first column it may change.
     * @param startY The first line it may change.
     * @param endX The column after the last one.
     * @param endY The line after the last one.
     */
    void run(RenderStage stage, int light, int startX, int startY, int endX, int endY)
    {
        shadowed = false;
        if (stage.getOccluderCount() > 0 && startX < endX && startY < endY)
        {
            left = startX;
            top = startY;
            columns = endX - startX;
            lines = endY - startY;
            shadows.begin(stage, light, startX, startY, endX, endY);
            while (shadows.next())
            {
                if (!shadowed)
                {
                    clear();
                }
                add(startX - stage.getPlacedLightX(light) + HALF, startY - stage.getPlacedLightY(light) + HALF);
            }
        }
    }

    /**
     * Returns the part of the light a pixel gets.
     *
     * @param x The column, among those given to the last run.
     * @param y The line, among those given to the last run.
     * @return The part, in {@code [0, 1]}, exactly {@code 1} without shadow.
     */
    double getLit(int x, int y)
    {
        final int part = shadowed ? hidden[(y - top) * columns + x - left] : 0;
        return part == 0 ? 1.0 : (double) (MAX - part) / MAX;
    }

    /**
     * Starts with no part hidden.
     */
    private void clear()
    {
        final int area = columns * lines;
        if (hidden.length < area)
        {
            hidden = new int[area];
        }
        Arrays.fill(hidden, 0, area, 0);
        shadowed = true;
    }

    /**
     * Adds the shadow read.
     *
     * @param firstX The horizontal place of the center of the first pixel, relative to the light.
     * @param firstY The vertical place of the center of the first pixel, relative to the light.
     */
    private void add(double firstX, double firstY)
    {
        for (int line = 0; line < lines; line++)
        {
            final double y = firstY + line;
            double from = Double.POSITIVE_INFINITY;
            double to = Double.NEGATIVE_INFINITY;
            for (int point = 0; point < shadows.getPointCount(); point++)
            {
                final int next = (point + 1) % shadows.getPointCount();
                final double startY = shadows.getPointY(point);
                final double endY = shadows.getPointY(next);
                if (Math.min(startY, endY) <= y && y <= Math.max(startY, endY))
                {
                    final double startX = shadows.getPointX(point);
                    final double height = endY - startY;
                    // A level side has both its ends on the line: the other sides give the second one.
                    final double part = Double.compare(height, 0.0) == 0 ? 0.0 : (y - startY) / height;
                    final double x = startX + (shadows.getPointX(next) - startX) * part;
                    from = Math.min(from, x);
                    to = Math.max(to, x);
                }
            }
            final int first = (int) Math.max(0.0, Math.ceil(from - firstX));
            final int last = (int) Math.min(columns - 1.0, Math.floor(to - firstX));
            add(line, first, last, firstX, y);
        }
    }

    /**
     * Adds the shadow read to a line.
     *
     * @param line The line.
     * @param from The first column.
     * @param to The last column.
     * @param firstX The horizontal place of the center of the first pixel, relative to the light.
     * @param y The vertical place of the center of the pixels, relative to the light.
     */
    private void add(int line, int from, int to, double firstX, double y)
    {
        final int start = line * columns;
        for (int column = from; column <= to; column++)
        {
            final int part = (int) (shadows.getHidden(firstX + column, y) * MAX + HALF);
            hidden[start + column] = Math.min(hidden[start + column] + part, MAX);
        }
    }
}
