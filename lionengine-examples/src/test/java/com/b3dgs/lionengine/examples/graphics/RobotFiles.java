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
package com.b3dgs.lionengine.examples.graphics;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The files of the robot of {@link SkeletonExample}: its skeleton, the definition of its sprite sheet, and the image of
 * its parts, eight cells of 16 by 24 pixels drawn here.
 */
final class RobotFiles
{
    /** Width of a cell, in pixels. */
    private static final int CELL_WIDTH = 16;
    /** Height of a cell, in pixels. */
    private static final int CELL_HEIGHT = 24;
    /** Cells in a row. */
    private static final int COLUMNS = 4;
    /** Color of the outlines. */
    private static final int DARK = 0xFF26303C;
    /** Color of the steel. */
    private static final int STEEL = 0xFF8FA6BC;
    /** Color of the light parts of the steel. */
    private static final int LIGHT = 0xFFD5E2EC;
    /** Color of the lamps. */
    private static final int LAMP = 0xFFFFD04A;
    /** Color of the cap. */
    private static final int CAP = 0xFFC8452F;
    /** Key of the sheet. */
    private static final ResourceKey SHEET = new ResourceKey("sheets/robot-parts.json");
    /** Key of the image. */
    private static final ResourceKey IMAGE = new ResourceKey("images/robot-parts.png");
    /** The definition of the sheet. */
    private static final String PARTS = """
        {
          "format": "lionengine.sheet",
          "version": 1,
          "comment": "0 torso, 1 head, 2 arm, 3 forearm, 4 thigh, 5 shin, 6 cap, 7 wrench; the pivot is a joint",
          "image": "images/robot-parts.png",
          "cellWidth": 16,
          "cellHeight": 24,
          "pivotX": 8,
          "pivotY": 4
        }
        """;
    /** The definition of the skeleton. */
    private static final String ROBOT = """
        {
          "format": "lionengine.skeleton",
          "version": 1,
          "comment": "A robot that looks to the right, its origin on the ground between its feet",
          "sheet": "sheets/robot-parts.json",
          "bones": [
            {"name": "hips", "y": -24},
            {"name": "torso", "parent": "hips"},
            {"name": "head", "parent": "torso", "y": -16},
            {"name": "back-arm", "parent": "torso", "y": -14},
            {"name": "back-forearm", "parent": "back-arm", "y": 9},
            {"name": "back-thigh", "parent": "hips"},
            {"name": "back-shin", "parent": "back-thigh", "y": 11},
            {"name": "thigh", "parent": "hips"},
            {"name": "shin", "parent": "thigh", "y": 11},
            {"name": "arm", "parent": "torso", "y": -14},
            {"name": "forearm", "parent": "arm", "y": 9},
            {"name": "hand", "parent": "forearm", "y": 9, "comment": "a place to read"}
          ],
          "slots": [
            {"name": "back-forearm", "bone": "back-forearm", "attachments": {"steel": {"frame": 3}}},
            {"name": "back-arm", "bone": "back-arm", "attachments": {"steel": {"frame": 2}}},
            {"name": "back-shin", "bone": "back-shin", "attachments": {"steel": {"frame": 5}}},
            {"name": "back-thigh", "bone": "back-thigh", "attachments": {"steel": {"frame": 4}}},
            {"name": "shin", "bone": "shin", "attachments": {"steel": {"frame": 5}}},
            {"name": "thigh", "bone": "thigh", "attachments": {"steel": {"frame": 4}}},
            {"name": "torso", "bone": "torso", "attachments": {"steel": {"frame": 0, "pivotY": 20}}},
            {"name": "head", "bone": "head", "attachments": {"steel": {"frame": 1, "pivotY": 20}}},
            {"name": "hat", "bone": "head", "empty": true, "attachments": {"cap": {"frame": 6, "pivotY": 20}}},
            {"name": "tool", "bone": "hand", "empty": true, "attachments": {"wrench": {"frame": 7, "pivotY": 8}}},
            {"name": "forearm", "bone": "forearm", "attachments": {"steel": {"frame": 3}}},
            {"name": "arm", "bone": "arm", "attachments": {"steel": {"frame": 2}}}
          ],
          "animations": {
            "walk": {
              "duration": 0.8,
              "loop": "loop",
              "comment": "The last key of a bone is its first one again, so that the loop closes.",
              "bones": {
                "hips": [
                  {"time": 0, "y": 1}, {"time": 0.2, "y": -1}, {"time": 0.4, "y": 1}, {"time": 0.6, "y": -1},
                  {"time": 0.8, "y": 1}
                ],
                "torso": [{"time": 0, "rotation": -4}],
                "thigh": [
                  {"time": 0, "rotation": 28, "easing": "SINE_IN_OUT"},
                  {"time": 0.4, "rotation": -28, "easing": "SINE_IN_OUT"},
                  {"time": 0.8, "rotation": 28}
                ],
                "shin": [
                  {"time": 0, "rotation": -5}, {"time": 0.4, "rotation": -10}, {"time": 0.6, "rotation": -55},
                  {"time": 0.8, "rotation": -5}
                ],
                "back-thigh": [
                  {"time": 0, "rotation": -28, "easing": "SINE_IN_OUT"},
                  {"time": 0.4, "rotation": 28, "easing": "SINE_IN_OUT"},
                  {"time": 0.8, "rotation": -28}
                ],
                "back-shin": [
                  {"time": 0, "rotation": -10}, {"time": 0.2, "rotation": -55}, {"time": 0.4, "rotation": -5},
                  {"time": 0.8, "rotation": -10}
                ],
                "arm": [
                  {"time": 0, "rotation": -30, "easing": "SINE_IN_OUT"},
                  {"time": 0.4, "rotation": 30, "easing": "SINE_IN_OUT"},
                  {"time": 0.8, "rotation": -30}
                ],
                "forearm": [{"time": 0, "rotation": 20}],
                "back-arm": [
                  {"time": 0, "rotation": 30, "easing": "SINE_IN_OUT"},
                  {"time": 0.4, "rotation": -30, "easing": "SINE_IN_OUT"},
                  {"time": 0.8, "rotation": 30}
                ],
                "back-forearm": [{"time": 0, "rotation": 20}]
              }
            },
            "greet": {
              "duration": 0.6,
              "loop": "once",
              "comment": "Played over the walk: it moves the front arm only.",
              "bones": {
                "arm": [{"time": 0, "rotation": 20, "easing": "BACK_OUT"}, {"time": 0.2, "rotation": 150}],
                "forearm": [
                  {"time": 0.2}, {"time": 0.3, "rotation": 40}, {"time": 0.4, "rotation": -10},
                  {"time": 0.5, "rotation": 40},
                  {"time": 0.6, "rotation": 10}
                ]
              }
            }
          }
        }
        """;

    /**
     * Writes the skeleton, its sheet and its image into memory.
     *
     * @return The resources that hold them.
     * @throws IOException If a file cannot be written.
     */
    static Resources create() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        write(memory, SkeletonExample.ROBOT, ROBOT);
        write(memory, SHEET, PARTS);
        try (OutputStream output = memory.openWrite(IMAGE))
        {
            new PngEncoder().encode(draw(), output);
        }
        return new Resources(memory);
    }

    /**
     * Writes a text into memory.
     *
     * @param memory The memory.
     * @param key The key.
     * @param text The text.
     * @throws IOException If the text cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Draws the image, each cell a few rectangles.
     *
     * @return The image, 64 by 48 pixels.
     */
    private static PixelBuffer draw()
    {
        final PixelBuffer image = new PixelBuffer(COLUMNS * CELL_WIDTH, 2 * CELL_HEIGHT);
        // Torso, its hips at (8, 20).
        plate(image, 0, 3, 3, 10, 18, STEEL);
        fill(image, 0, 5, 6, 6, 5, LIGHT);
        fill(image, 0, 9, 13, 2, 2, LAMP);
        // Head, its neck at (8, 20), its eye to the right.
        plate(image, 1, 3, 8, 11, 11, STEEL);
        fill(image, 1, 7, 19, 3, 2, DARK);
        fill(image, 1, 9, 11, 4, 3, LAMP);
        // Arm, its shoulder at (8, 4).
        plate(image, 2, 6, 2, 5, 13, STEEL);
        // Forearm, its elbow at (8, 4), its claw 9 pixels lower.
        plate(image, 3, 6, 3, 4, 9, LIGHT);
        plate(image, 3, 5, 11, 6, 4, STEEL);
        // Thigh, its hip at (8, 4).
        plate(image, 4, 5, 2, 6, 14, STEEL);
        // Shin and foot, the knee at (8, 4), the sole 13 pixels lower.
        plate(image, 5, 6, 3, 4, 13, LIGHT);
        plate(image, 5, 5, 14, 9, 4, STEEL);
        // Cap, laid on the head.
        plate(image, 6, 2, 5, 12, 5, CAP);
        fill(image, 6, 13, 8, 3, 2, DARK);
        // Wrench, held at (8, 8).
        fill(image, 7, 7, 2, 2, 18, DARK);
        fill(image, 7, 5, 1, 2, 4, DARK);
        fill(image, 7, 9, 1, 2, 4, DARK);
        return image;
    }

    /**
     * Fills a rectangle with a dark outline.
     *
     * @param image The image.
     * @param cell The cell.
     * @param x The left edge in the cell.
     * @param y The top edge in the cell.
     * @param width The width.
     * @param height The height.
     * @param argb The color inside.
     */
    private static void plate(PixelBuffer image, int cell, int x, int y, int width, int height, int argb)
    {
        fill(image, cell, x, y, width, height, DARK);
        fill(image, cell, x + 1, y + 1, width - 2, height - 2, argb);
    }

    /**
     * Fills a rectangle.
     *
     * @param image The image.
     * @param cell The cell.
     * @param x The left edge in the cell.
     * @param y The top edge in the cell.
     * @param width The width.
     * @param height The height.
     * @param argb The color.
     */
    private static void fill(PixelBuffer image, int cell, int x, int y, int width, int height, int argb)
    {
        final int left = cell % COLUMNS * CELL_WIDTH + x;
        final int top = cell / COLUMNS * CELL_HEIGHT + y;
        for (int row = top; row < top + height; row++)
        {
            for (int column = left; column < left + width; column++)
            {
                image.setPixel(column, row, argb);
            }
        }
    }

    /**
     * Private constructor.
     */
    private RobotFiles()
    {
        throw new UnsupportedOperationException();
    }
}
