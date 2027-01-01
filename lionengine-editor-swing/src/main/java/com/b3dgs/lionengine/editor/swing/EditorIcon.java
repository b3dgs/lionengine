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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Icon;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.util.UIScale;

/**
 * The icons of the desktop editor (desktop-editor.md, "Icons", ADR-0630): shapes of lines drawn at the scale of the
 * screen, in the colors of the theme shown, paler on a component that is disabled. A game uses them in the inspectors
 * it gives ({@link CustomInspector}), so that its buttons look like those of the editor.
 *
 * <p>
 * An icon says nothing to a screen reader: a component that shows an icon alone has a tool tip and an accessible name.
 * </p>
 *
 * @since 11.0.0
 */
public enum EditorIcon implements Icon
{
    /** A folder opened. */
    OPEN(Tone.AMBER,
         "M 1.5 13 L 1.5 3 L 6 3 L 7.5 5 L 13 5 L 13 7 M 1.5 13 L 4 7 L 15 7 L 12.5 13 Z"),
    /** A diskette. */
    SAVE(Tone.BLUE,
         "M 2 2 L 11.5 2 L 14 4.5 L 14 14 L 2 14 Z M 4.5 2 L 4.5 6 L 10.5 6 L 10.5 2 M 4.5 14 L "
         + "4.5 9.5 L 11.5 9.5 L 11.5 14"),
    /** Two diskettes. */
    SAVE_ALL(Tone.BLUE,
             "M 4.5 4.5 L 12.5 4.5 L 14.5 6.5 L 14.5 14.5 L 4.5 14.5 Z M 7 14.5 L 7 11 L 12 11 L 12 "
             + "14.5 M 2 11.5 L 1.5 11.5 L 1.5 1.5 L 11.5 1.5 L 11.5 2"),
    /** An arrow back. */
    UNDO(Tone.NEUTRAL,
         "M 5.5 2.5 L 2 6 L 5.5 9.5 M 2 6 L 10 6 C 15.5 6 15.5 13 10 13 L 6 13"),
    /** An arrow forth. */
    REDO(Tone.NEUTRAL,
         "M 10.5 2.5 L 14 6 L 10.5 9.5 M 14 6 L 6 6 C 0.5 6 0.5 13 6 13 L 10 13"),
    /** A cross. */
    CLOSE(Tone.NEUTRAL,
          "M 4 4 L 12 12 M 12 4 L 4 12"),
    /** A plus. */
    ADD(Tone.GREEN,
        "M 8 3 L 8 13 M 3 8 L 13 8"),
    /** A dustbin. */
    REMOVE(Tone.RED,
           "M 2.5 4.5 L 13.5 4.5 M 6 4.5 L 6 2.5 L 10 2.5 L 10 4.5 M 4 4.5 L 4.8 14 L 11.2 14 L 12 "
           + "4.5 M 6.8 7 L 6.8 11.5 M 9.2 7 L 9.2 11.5"),
    /** A pencil. */
    RENAME(Tone.NEUTRAL,
           "M 2.5 13.5 L 3.2 10.2 L 10.8 2.6 L 13.4 5.2 L 5.8 12.8 Z M 9 4.4 L 11.6 7"),
    /** An arrow around. */
    RESET(Tone.NEUTRAL,
          "M 3 2.5 L 3 6.5 L 7 6.5 M 3.2 6.3 C 5 2.8 10 2 12.4 5 C 15 8.5 12.5 13.5 8 13.5 C 5.8 "
          + "13.5 4 12.3 3.2 10.5"),
    /** An arrow up. */
    UP(Tone.NEUTRAL,
       "M 8 13 L 8 3 M 4 7 L 8 3 L 12 7"),
    /** An arrow down. */
    DOWN(Tone.NEUTRAL,
         "M 8 3 L 8 13 M 4 9 L 8 13 L 12 9"),
    /** A mark of a group unfolded. */
    FOLD(Tone.NEUTRAL,
         "M 4 6 L 8 10 L 12 6"),
    /** A mark of a group folded. */
    UNFOLD(Tone.NEUTRAL,
           "M 6 4 L 10 8 L 6 12"),
    /** Two arrows apart. */
    EXPAND(Tone.NEUTRAL,
           "M 4.5 5.5 L 8 2 L 11.5 5.5 M 4.5 10.5 L 8 14 L 11.5 10.5"),
    /** Two arrows together. */
    COLLAPSE(Tone.NEUTRAL,
             "M 4.5 2 L 8 5.5 L 11.5 2 M 4.5 14 L 8 10.5 L 11.5 14"),
    /** Three dots. */
    BROWSE(Tone.NEUTRAL,
           "F O 3.5 8 1.2 O 8 8 1.2 O 12.5 8 1.2"),
    /** A magnifying glass. */
    SEARCH(Tone.NEUTRAL,
           "O 7 7 4.5 M 10.4 10.4 L 14 14"),
    /** A funnel. */
    FILTER(Tone.NEUTRAL,
           "M 2 3 L 14 3 L 9.5 8.5 L 9.5 13.5 L 6.5 12 L 6.5 8.5 Z"),
    /** Rows under titles. */
    GROUP(Tone.NEUTRAL,
          "M 2 3 L 9 3 M 5 6.5 L 14 6.5 M 2 10 L 9 10 M 5 13.5 L 14 13.5"),
    /** A sun and a moon. */
    THEME(Tone.NEUTRAL,
          "O 8 8 6 F M 8 2 C 16 2 16 14 8 14 Z"),
    /** A question mark. */
    HELP(Tone.BLUE,
         "O 8 8 6.2 M 6 6.3 C 6 3.7 10 3.7 10 6.2 C 10 8 8 7.8 8 9.4 F O 8 11.7 0.8"),
    /** A window with its left panel. */
    PANEL_LEFT(Tone.NEUTRAL,
               "R 1.5 2.5 13 11 M 6 2.5 L 6 13.5 F R 2 3 3.6 10"),
    /** A window with its bottom panel. */
    PANEL_BOTTOM(Tone.NEUTRAL,
                 "R 1.5 2.5 13 11 M 1.5 9.5 L 14.5 9.5 F R 2 10 12 3"),
    /** A triangle. */
    PLAY(Tone.GREEN,
         "F M 4 2.5 L 13 8 L 4 13.5 Z"),
    /** Two bars. */
    PAUSE(Tone.NEUTRAL,
          "F R 4 3 3 10 R 9 3 3 10"),
    /** A triangle against a bar. */
    STEP(Tone.NEUTRAL,
         "F M 3 3 L 10 8 L 3 13 Z R 11 3 2 10"),
    /** An arrow around a triangle. */
    RESTART(Tone.NEUTRAL,
            "M 12.5 2 L 12.5 5.5 L 9 5.5 M 12.5 5.5 C 10.5 2 4.5 2 3 6 C 1.5 10.5 5 14 8.5 13.5 C 11 "
            + "13.2 12.8 11.7 13.5 9.5"),
    /** A triangle over a place. */
    PLAY_HERE(Tone.GREEN,
              "M 2 14 L 14 14 F M 5 2 L 12.5 6.3 L 5 10.6 Z"),
    /** A plug. */
    LINK(Tone.PURPLE,
         "M 5.5 1.5 L 5.5 5 M 10.5 1.5 L 10.5 5 M 3.5 5 L 12.5 5 L 12.5 7.5 C 12.5 12 3.5 12 3.5 "
         + "7.5 Z M 8 11 L 8 15"),
    /** A drop of paint. */
    BACKGROUND(Tone.PURPLE,
               "M 8 1.5 C 10 5 12.5 7.3 12.5 10 C 12.5 15.8 3.5 15.8 3.5 10 C 3.5 7.3 6 5 8 1.5 Z F M 8 "
               + "13 C 10 13 11 11.5 11 10 L 8 10 Z"),
    /** A magnifying glass with a plus. */
    ZOOM_IN(Tone.NEUTRAL,
            "O 7 7 4.8 M 10.6 10.6 L 14 14 M 7 5 L 7 9 M 5 7 L 9 7"),
    /** A magnifying glass with a minus. */
    ZOOM_OUT(Tone.NEUTRAL,
             "O 7 7 4.8 M 10.6 10.6 L 14 14 M 5 7 L 9 7"),
    /** Rays from a point. */
    BURST(Tone.AMBER,
          "M 8 1.5 L 8 5 M 8 11 L 8 14.5 M 1.5 8 L 5 8 M 11 8 L 14.5 8 M 3.4 3.4 L 5.8 5.8 M 10.2 "
          + "10.2 L 12.6 12.6 M 12.6 3.4 L 10.2 5.8 M 5.8 10.2 L 3.4 12.6"),
    /** A grid. */
    GRID(Tone.NEUTRAL,
         "R 2 2 12 12 M 6 2 L 6 14 M 10 2 L 10 14 M 2 6 L 14 6 M 2 10 L 14 10"),
    /** A cell with thick sides. */
    SIDES(Tone.RED,
          "M 3 3 L 13 3 L 13 13 L 3 13 Z F R 2 2 12 2 R 2 2 2 12"),
    /** A slope and a floor. */
    FLOORS(Tone.GREEN,
           "M 1.5 12.5 L 6 12.5 L 11 6 L 14.5 6"),
    /** A flag of a cell. */
    MARKS(Tone.PURPLE,
          "M 3 14 L 3 2 L 12.5 2 L 10 5.5 L 12.5 9 L 3 9"),
    /** A place on a map. */
    MARKERS(Tone.RED,
            "M 8 14.5 C 5 10.5 3.5 8.5 3.5 6.2 C 3.5 0.2 12.5 0.2 12.5 6.2 C 12.5 8.5 11 10.5 8 14.5 "
            + "Z O 8 6 1.6"),
    /** A name tag. */
    NAMES(Tone.NEUTRAL,
          "M 1.5 4 L 10.5 4 L 14.5 8 L 10.5 12 L 1.5 12 Z M 4 7 L 9 7 M 4 9.5 L 8 9.5"),
    /** A gamepad. */
    GAME(Tone.BLUE,
         "M 4.5 4.5 L 11.5 4.5 C 14.5 4.5 15.5 12 13.3 12.5 C 11.5 13 11.2 10.5 10 10.5 L 6 10.5 C "
         + "4.8 10.5 4.5 13 2.7 12.5 C 0.5 12 1.5 4.5 4.5 4.5 Z M 5 6 L 5 9 M 3.5 7.5 L 6.5 7.5 F O "
         + "11 7.5 0.9"),
    /** A frame with its arrows. */
    RESIZE(Tone.NEUTRAL,
           "M 2 6 L 2 2 L 6 2 M 10 14 L 14 14 L 14 10 M 2.5 2.5 L 13.5 13.5"),
    /** Sheets over one another. */
    LAYERS(Tone.NEUTRAL,
           "M 8 1.5 L 14.5 5 L 8 8.5 L 1.5 5 Z M 1.5 8 L 8 11.5 L 14.5 8 M 1.5 11 L 8 14.5 L 14.5 11"),
    /** An eye. */
    SHOWN(Tone.NEUTRAL,
          "M 1 8 C 4.5 2.5 11.5 2.5 15 8 C 11.5 13.5 4.5 13.5 1 8 Z O 8 8 2.2"),
    /** An eye crossed. */
    HIDDEN(Tone.MUTED,
           "M 1 8 C 4.5 2.5 11.5 2.5 15 8 C 11.5 13.5 4.5 13.5 1 8 Z M 2.5 14 L 13.5 2"),
    /** A pencil over a cell. */
    PAINT(Tone.BLUE,
          "M 2.5 13.5 L 3.2 10.2 L 10.8 2.6 L 13.4 5.2 L 5.8 12.8 Z M 9 4.4 L 11.6 7 M 9 14 L 14 14"),
    /** An eraser. */
    ERASE(Tone.RED,
          "M 5.5 13.5 L 1.8 9.8 L 9 2.6 L 13.4 7 L 7 13.5 Z M 5.4 6.2 L 9.8 10.6 M 5.5 13.5 L 14 "
          + "13.5"),
    /** A pot of paint. */
    FILL(Tone.BLUE,
         "M 7 1.5 L 13 7.5 L 7.5 13 L 2 7.5 L 7.5 2 M 2 7.5 L 13 7.5 F M 14 9.5 C 15 11.5 15.5 12 "
         + "15.3 13 C 15 14.6 13 14.6 12.7 13 C 12.5 12 13 11.5 14 9.5 Z"),
    /** A pipette. */
    PICK(Tone.PURPLE,
         "M 2 14 L 2.6 11.2 L 8.5 5.3 L 10.7 7.5 L 4.8 13.4 Z M 7.3 4.1 L 11.9 8.7 F M 9.6 4.8 L "
         + "11.6 2.4 C 13 1 15 3 13.6 4.4 L 11.2 6.4 Z"),
    /** An arrow of the mouse. */
    SELECT(Tone.NEUTRAL,
           "M 3.5 1.5 L 3.5 12.5 L 6.4 9.8 L 8.4 14.2 L 10.3 13.4 L 8.4 9.1 L 12.4 9 Z"),
    /** Arrows to the four sides. */
    MOVE(Tone.NEUTRAL,
         "M 8 1.5 L 8 14.5 M 1.5 8 L 14.5 8 M 6 3.5 L 8 1.5 L 10 3.5 M 6 12.5 L 8 14.5 L 10 12.5 M 3.5 6 L 1.5 8 L "
         + "3.5 10 M 12.5 6 L 14.5 8 L 12.5 10"),
    /** A tree. */
    DECORATION(Tone.GREEN,
               "M 8 1.5 L 12.5 7 L 10.5 7 L 13.5 11.5 L 2.5 11.5 L 5.5 7 L 3.5 7 Z M 8 11.5 L 8 14.5"),
    /** A brush. */
    BRUSH(Tone.GREEN,
          "M 14 2 L 7.5 8.3 L 6 6.8 Z F M 6.2 8 C 3.5 8 4 11 1.5 12.8 C 5 14.5 8.5 13.5 8 9.8 Z"),
    /** Joined cells. */
    BLOCK(Tone.AMBER,
          "R 2 2 5.5 5.5 R 8.5 2 5.5 5.5 R 2 8.5 5.5 5.5 F R 8.5 8.5 6 6"),
    /** An object put down. */
    PLACE(Tone.GREEN,
          "M 8 1.5 L 8 7.5 M 5.5 5 L 8 7.5 L 10.5 5 R 3.5 9.5 9 5"),
    /** A point. */
    POINT(Tone.PURPLE,
          "M 8 1.5 L 8 5 M 8 11 L 8 14.5 M 1.5 8 L 5 8 M 11 8 L 14.5 8 F O 8 8 1.8"),
    /** A rectangle. */
    RECTANGLE(Tone.PURPLE,
              "R 2 4 12 8"),
    /** A polygon. */
    POLYGON(Tone.PURPLE,
            "M 8 2 L 14 6.5 L 11.8 13.5 L 4.2 13.5 L 2 6.5 Z"),
    /** A broken line. */
    POLYLINE(Tone.PURPLE,
             "M 2 12 L 6 4.5 L 10 10.5 L 14 3.5"),
    /** Steps. */
    HEIGHTS(Tone.AMBER,
            "M 1.5 13.5 L 1.5 10.5 L 5.5 10.5 L 5.5 7 L 9.5 7 L 9.5 3.5 L 14.5 3.5 L 14.5 13.5 Z"),
    /** An arrow into a door. */
    ENTRY(Tone.GREEN,
          "M 8 2 L 13.5 2 L 13.5 14 L 8 14 M 1.5 8 L 9.5 8 M 6.5 5 L 9.5 8 L 6.5 11"),
    /** A flag. */
    CHECKPOINT(Tone.AMBER,
               "M 3.5 14.5 L 3.5 1.5 F M 4 2 L 13.5 5 L 4 8.5 Z"),
    /** An arrow out of a door. */
    EXIT(Tone.RED,
         "M 8 2 L 2.5 2 L 2.5 14 L 8 14 M 6 8 L 14.5 8 M 11.5 5 L 14.5 8 L 11.5 11"),
    /** A folder. */
    FOLDER(Tone.AMBER,
           "M 1.5 13 L 1.5 3 L 6 3 L 7.5 5 L 14.5 5 L 14.5 13 Z"),
    /** A landscape on a map. */
    LEVEL(Tone.GREEN,
          "R 1.5 2.5 13 11 M 1.5 11 L 5.5 7 L 8.5 10 L 11 7.8 L 14.5 11 F O 11 5.3 1"),
    /** A wall of tiles. */
    TILES(Tone.AMBER,
          "R 2 2 12 12 M 8 2 L 8 8 M 2 8 L 14 8 M 5 8 L 5 14 M 11 8 L 11 14"),
    /** A picture. */
    SPRITE(Tone.PURPLE,
           "R 2 2 12 12 M 2 11.5 L 6 7.5 L 9 10.5 L 11 8.8 L 14 11.5 F O 10.5 5.3 1.2"),
    /** A box. */
    OBJECT(Tone.BLUE,
           "M 8 1.5 L 14 4.8 L 14 11.2 L 8 14.5 L 2 11.2 L 2 4.8 Z M 2 4.8 L 8 8 L 14 4.8 M 8 8 L 8 "
           + "14.5"),
    /** Sparks. */
    EFFECT(Tone.AMBER,
           "M 6 2 L 7.3 6 L 11.3 7.3 L 7.3 8.6 L 6 12.6 L 4.7 8.6 L 0.7 7.3 L 4.7 6 Z M 12.5 1.5 L "
           + "12.5 4.5 M 11 3 L 14 3 M 12.5 10.5 L 12.5 14.5 M 10.5 12.5 L 14.5 12.5"),
    /** Clouds and hills. */
    SCENERY(Tone.BLUE,
            "M 1 14 L 5.5 8 L 8.5 12 L 11 9.5 L 15 14 Z M 5 5.5 C 3 5.5 3 2.8 5.2 3 C 5.8 1 9 1 9.4 3 "
            + "C 11.6 2.8 11.6 5.5 9.6 5.5 Z"),
    /** A window with a button. */
    INTERFACE(Tone.BLUE,
              "R 1.5 2.5 13 11 M 1.5 5.5 L 14.5 5.5 F R 8.5 9 4 2.5"),
    /** A letter. */
    TEXT(Tone.NEUTRAL,
         "M 3 4.5 L 3 2.5 L 13 2.5 L 13 4.5 M 8 2.5 L 8 13.5 M 6 13.5 L 10 13.5"),
    /** A note. */
    SOUND(Tone.PURPLE,
          "M 6 12 L 6 3 L 13 1.5 L 13 10.5 F O 4.3 12 2 O 11.3 10.5 2"),
    /** A key of a keyboard. */
    CONTROL(Tone.NEUTRAL,
            "R 1.5 4 13 8.5 M 4 7 L 5 7 M 7.5 7 L 8.5 7 M 11 7 L 12 7 M 5 10 L 11 10"),
    /** A flask. */
    TEST(Tone.GREEN,
         "M 6 1.5 L 10 1.5 M 6.8 1.5 L 6.8 6 L 2.5 13 C 2 14 2.5 14.5 3.5 14.5 L 12.5 14.5 C 13.5 "
         + "14.5 14 14 13.5 13 L 9.2 6 L 9.2 1.5 M 4.5 10.5 L 11.5 10.5"),
    /** Settings. */
    DATA(Tone.BLUE,
         "M 2 4 L 14 4 M 2 8 L 14 8 M 2 12 L 14 12 F O 5 4 1.7 O 10.5 8 1.7 O 6.5 12 1.7"),
    /** A plain file. */
    TECHNICAL(Tone.MUTED,
              "M 3 1.5 L 9.5 1.5 L 13 5 L 13 14.5 L 3 14.5 Z M 9.5 1.5 L 9.5 5 L 13 5"),
    /** A folded map. */
    MAP(Tone.GREEN,
        "M 1.5 3.5 L 6 2 L 10 3.5 L 14.5 2 L 14.5 12.5 L 10 14 L 6 12.5 L 1.5 14 Z M 6 2 L 6 12.5 "
        + "M 10 3.5 L 10 14"),
    /** A cross in a circle. */
    ERROR(Tone.RED,
          "O 8 8 6.2 M 5.7 5.7 L 10.3 10.3 M 10.3 5.7 L 5.7 10.3"),
    /** A mark in a triangle. */
    WARNING(Tone.AMBER,
            "M 8 1.8 L 15 14 L 1 14 Z M 8 6 L 8 10 F O 8 12 0.8"),
    /** A check mark in a circle. */
    VALID(Tone.GREEN,
          "O 8 8 6.2 M 5 8.2 L 7.2 10.4 L 11 6");

    /** The size of an icon, in pixels at scale 1. */
    private static final int SIZE = 16;
    /** The width of the lines, on the grid of the icon. */
    private static final float WIDTH = 1.3F;
    /** The color of the text of a disabled component. */
    private static final String DISABLED = "Label.disabledForeground";

    /** The tone. */
    private final Tone tone;
    /** The shapes. */
    private final IconShape shape;

    /**
     * Creates an icon.
     *
     * @param tone The tone.
     * @param shape The text of its shapes ({@link IconShape}).
     */
    EditorIcon(Tone tone, String shape)
    {
        this.tone = tone;
        this.shape = IconShape.read(shape);
    }

    /**
     * Returns the color of the icon in the theme installed.
     *
     * @param enabled {@code false} for that of a disabled component.
     * @return The color.
     */
    Color getColor(boolean enabled)
    {
        final Color shown = FlatLaf.isLafDark() ? tone.dark : tone.light;
        final Color disabled = enabled ? null : UIManager.getColor(DISABLED);
        return disabled == null ? shown : disabled;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y)
    {
        final Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.translate(x, y);
            final double scale = getIconWidth() / (double) IconShape.GRID;
            g.scale(scale, scale);
            g.setColor(getColor(component == null || component.isEnabled()));
            g.setStroke(new BasicStroke(WIDTH, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(shape.getLines());
            g.fill(shape.getFills());
        }
        finally
        {
            g.dispose();
        }
    }

    @Override
    public int getIconWidth()
    {
        return UIScale.scale(SIZE);
    }

    @Override
    public int getIconHeight()
    {
        return UIScale.scale(SIZE);
    }

    /**
     * The tones of the icons: a color on the light theme and one on the dark theme, each of a contrast of at least 3
     * to 1 with its background.
     */
    private enum Tone
    {
        /** The color of a text of the theme. */
        NEUTRAL(0x1F1F1F, 0xDFDFDF),
        /** The color of what matters less. */
        MUTED(0x6E6E6E, 0x9A9A9A),
        /** Blue. */
        BLUE(0x1F6FB5, 0x6CB2F0),
        /** Green: to add, to play. */
        GREEN(0x2E7D32, 0x6BC46D),
        /** Amber: a warning. */
        AMBER(0xA86400, 0xF0B040),
        /** Red: to remove, an error. */
        RED(0xC62828, 0xF07A7A),
        /** Purple. */
        PURPLE(0x7B4FC9, 0xB79CF7);

        /** The color on the light theme. */
        private final Color light;
        /** The color on the dark theme. */
        private final Color dark;

        /**
         * Creates a tone.
         *
         * @param light The color on the light theme, {@code 0xRRGGBB}.
         * @param dark The color on the dark theme, {@code 0xRRGGBB}.
         */
        Tone(int light, int dark)
        {
            this.light = new Color(light);
            this.dark = new Color(dark);
        }
    }
}
