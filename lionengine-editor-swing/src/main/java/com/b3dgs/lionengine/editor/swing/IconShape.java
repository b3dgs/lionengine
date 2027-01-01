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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Scanner;
import java.util.regex.Pattern;

/**
 * The shapes of an {@link EditorIcon}, read from its text on a grid of {@value #GRID} by {@value #GRID}: commands of
 * one letter and their numbers, separated by spaces. {@code M x y} moves, {@code L x y} draws a line, {@code C x1 y1
 * x2 y2 x y} a curve, {@code Z} closes, {@code R x y w h} is a rectangle and {@code O x y r} a circle. The shapes
 * after {@code F} are filled, those before are lines.
 */
final class IconShape
{
    /** The side of the grid of an icon. */
    static final int GRID = 16;
    /** What stands between two commands: a space before a letter. */
    private static final Pattern COMMANDS = Pattern.compile(" (?=\\p{Lu})");
    /** The last number of a curve. */
    private static final int LAST = 5;

    /**
     * Reads the shapes of an icon.
     *
     * @param text The commands.
     * @return The shapes.
     * @throws IllegalArgumentException If a command is unknown.
     */
    static IconShape read(String text)
    {
        final IconShape shape = new IconShape();
        Path2D path = shape.lines;
        for (final String command : COMMANDS.split(text))
        {
            if (command.startsWith("F"))
            {
                path = shape.fills;
            }
            else
            {
                add(path, command);
            }
        }
        return shape;
    }

    /**
     * Adds a command to a path.
     *
     * @param path The path.
     * @param command The command and its numbers.
     */
    private static void add(Path2D path, String command)
    {
        final double[] n = getNumbers(command.substring(1));
        switch (command.charAt(0))
        {
            case 'M' -> path.moveTo(n[0], n[1]);
            case 'L' -> path.lineTo(n[0], n[1]);
            case 'C' -> path.curveTo(n[0], n[1], n[2], n[LAST - 2], n[LAST - 1], n[LAST]);
            case 'Z' -> path.closePath();
            case 'R' -> path.append(new Rectangle2D.Double(n[0], n[1], n[2], n[LAST - 2]), false);
            case 'O' -> path.append(new Ellipse2D.Double(n[0] - n[2], n[1] - n[2], n[2] * 2.0, n[2] * 2.0), false);
            default -> throw new IllegalArgumentException("Unknown command of an icon: " + command);
        }
    }

    /**
     * Reads numbers.
     *
     * @param text The numbers, separated by spaces.
     * @return The numbers.
     */
    private static double[] getNumbers(String text)
    {
        try (Scanner scanner = new Scanner(text))
        {
            return scanner.tokens().mapToDouble(Double::parseDouble).toArray();
        }
    }

    /** The lines. */
    private final Path2D lines = new Path2D.Double();
    /** The shapes filled. */
    private final Path2D fills = new Path2D.Double(Path2D.WIND_EVEN_ODD);

    /**
     * Creates an empty icon.
     */
    private IconShape()
    {
        super();
    }

    /**
     * Returns the lines.
     *
     * @return The lines.
     */
    Shape getLines()
    {
        return lines;
    }

    /**
     * Returns the shapes filled.
     *
     * @return The shapes filled.
     */
    Shape getFills()
    {
        return fills;
    }
}
