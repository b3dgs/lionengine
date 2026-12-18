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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.MouseEvent;
import java.util.Locale;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ToolTipManager;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.view.LevelThemePreview;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.RasterPalette;

/**
 * The grid of the colors of a level theme (REQ-RASTER-007, ADR-0441): a row of swatches for the stops of its sky, then
 * one row for each source color of its gradation, the source color first, then its color in each band of the level, as
 * the line palette of the theme gives them. At 4 bits per component every color shown is quantized: the stops of the
 * sky are rounded as the loader rounds them, the bands are those of the line palette, already quantized. A swatch
 * shows its color as {@code #RRGGBB} in its tool tip. Thread: the Swing event thread.
 */
final class LevelThemeGrid extends JComponent
{
    /** The name of the grid. */
    static final String NAME_GRID = "colors";
    /** The serial version. */
    private static final long serialVersionUID = 1L;
    /** The height of the wrapped grid, in AWT units. */
    private static final int HEIGHT = 140;
    /** The side of a swatch, in AWT units. */
    private static final int SWATCH = 18;
    /** The gap between two swatches, in AWT units. */
    private static final int GAP = 3;
    /** The bits per component of a theme file by default. */
    private static final int FULL_DEPTH = 8;
    /** The bits per component of a theme file that quantizes its colors. */
    private static final int LOW_DEPTH = 4;
    /** The distance between two levels of a component at 4 bits. */
    private static final int LEVEL = 17;
    /** Half of a level, rounded down. */
    private static final int HALF_LEVEL = 8;
    /** The mask of a component. */
    private static final int COMPONENT = 0xFF;
    /** The size of a component in bits. */
    private static final int COMPONENT_BITS = 8;
    /** The number of components of a color. */
    private static final int COMPONENTS = 3;
    /** The length of the text of a color: {@code #} and six digits. */
    private static final int COLOR_LENGTH = 7;
    /** The radix of a color. */
    private static final int HEX = 16;
    /** The format of a color in a tool tip. */
    private static final String COLOR_FORMAT = "#%06X";

    /**
     * Quantizes a color to a color depth, as the loader does.
     *
     * @param rgb The color, {@code 0xRRGGBB}.
     * @param depth The bits per component of the theme, {@code 8} or {@code 4}.
     * @return The color: each component rounded to the nearest multiple of {@code 17} at {@code 4}, kept else.
     */
    static int quantize(int rgb, int depth)
    {
        int result = rgb;
        if (depth == LOW_DEPTH)
        {
            result = 0;
            for (int i = 0; i < COMPONENTS; i++)
            {
                final int shift = i * COMPONENT_BITS;
                result |= ((rgb >>> shift & COMPONENT) + HALF_LEVEL) / LEVEL * LEVEL << shift;
            }
        }
        return result;
    }

    /**
     * Reads the colors of the stops of the sky of a document, quantized to the color depth of the document.
     *
     * @param root The root of the document.
     * @return The colors of the stops, in their order, {@code 0xRRGGBB}; none without sky.
     */
    static int[] readSky(JsonObject root)
    {
        final JsonValue bits = root.get("colorDepth");
        final int depth = bits != null && bits.getKind() == JsonValue.Kind.LONG ? bits.asInt() : FULL_DEPTH;
        int[] colors = new int[0];
        final JsonValue sky = root.get("sky");
        final JsonValue stops = sky != null && sky.getKind() == JsonValue.Kind.OBJECT ? sky.asObject().get("stops")
                                                                                       : null;
        if (stops != null && stops.getKind() == JsonValue.Kind.ARRAY)
        {
            final JsonArray array = stops.asArray();
            colors = new int[array.size()];
            for (int i = 0; i < colors.length; i++)
            {
                colors[i] = quantize(readColor(array.get(i)), depth);
            }
        }
        return colors;
    }

    /**
     * Reads the color of a stop.
     *
     * @param stop The value of the stop.
     * @return The color, {@code 0} if the stop has none.
     */
    private static int readColor(JsonValue stop)
    {
        int color = 0;
        final JsonValue value = stop.getKind() == JsonValue.Kind.OBJECT ? stop.asObject().get("color") : null;
        if (value != null && value.getKind() == JsonValue.Kind.STRING)
        {
            final String text = value.asString();
            if (text.length() == COLOR_LENGTH && text.charAt(0) == '#')
            {
                color = Integer.parseInt(text.substring(1), HEX);
            }
        }
        return color;
    }

    /** The colors of the stops of the sky. */
    private int[] sky = new int[0];
    /** The source colors of the gradation. */
    private int[] sources = new int[0];
    /** The colors of each band, by source color. */
    private int[][] bands = new int[0][];

    /**
     * Creates an empty grid.
     */
    LevelThemeGrid()
    {
        super();

        setName(NAME_GRID);
        ToolTipManager.sharedInstance().registerComponent(this);
        setPreferredSize(new Dimension(SWATCH, SWATCH));
    }

    /**
     * Wraps the grid in a scroll pane above the label of the refusal.
     *
     * @param refusal The label of the refusal.
     * @return The panel, which holds the grid at its center and the label below.
     */
    JComponent wrap(JComponent refusal)
    {
        final JScrollPane scroll = new JScrollPane(this);
        scroll.setPreferredSize(new Dimension(scroll.getPreferredSize().width, HEIGHT));
        final JPanel panel = new JPanel(new BorderLayout());
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(refusal, BorderLayout.SOUTH);
        return panel;
    }

    /**
     * Shows the colors of a document and of the theme built from it.
     *
     * @param document The document of the theme.
     * @param preview The preview, whose theme gives the line palette of the gradation.
     */
    void show(EditDocument document, LevelThemePreview preview)
    {
        final JsonObject root = document.getRoot();
        sky = readSky(root);
        final LinePalette linePalette = preview.getTheme().getLinePalette();
        if (linePalette == null)
        {
            sources = new int[0];
            bands = new int[0][];
        }
        else
        {
            final RasterPalette palette = linePalette.getPalette();
            sources = new int[palette.getColorCount()];
            bands = new int[palette.getColorCount()][palette.getRowCount()];
            for (int column = 0; column < sources.length; column++)
            {
                sources[column] = palette.getSource(column);
                for (int row = 0; row < palette.getRowCount(); row++)
                {
                    bands[column][row] = palette.getColor(row + 1, column);
                }
            }
        }
        final int columns = Math.max(sky.length, bands.length == 0 ? 0 : bands[0].length + 1);
        final int rows = sky.length == 0 ? sources.length : sources.length + 1;
        setPreferredSize(new Dimension(Math.max(1, columns) * (SWATCH + GAP), Math.max(1, rows) * (SWATCH + GAP)));
        revalidate();
        repaint();
    }

    /**
     * Returns the colors of the stops of the sky.
     *
     * @return A copy, in the order of the stops, {@code 0xRRGGBB}.
     */
    int[] getSkyColors()
    {
        return sky.clone();
    }

    /**
     * Returns the source colors of the gradation.
     *
     * @return A copy, in the order of the palette, {@code 0xRRGGBB}.
     */
    int[] getSourceColors()
    {
        return sources.clone();
    }

    /**
     * Returns the colors of the bands of a source color.
     *
     * @param source The index of the source color.
     * @return A copy, from the top of the level to the last band, {@code 0xRRGGBB}.
     */
    int[] getBandColors(int source)
    {
        return bands[source].clone();
    }

    @Override
    public String getToolTipText(MouseEvent event)
    {
        final int column = event.getX() / (SWATCH + GAP);
        final int row = event.getY() / (SWATCH + GAP);
        final int[] colors = getRow(row);
        String text = null;
        if (colors != null && column < colors.length)
        {
            text = String.format(Locale.ROOT, COLOR_FORMAT, Integer.valueOf(colors[column]));
        }
        return text;
    }

    @Override
    protected void paintComponent(Graphics graphics)
    {
        super.paintComponent(graphics);
        for (int row = 0; row < getRowCount(); row++)
        {
            final int[] colors = getRow(row);
            for (int column = 0; column < colors.length; column++)
            {
                graphics.setColor(new Color(colors[column]));
                graphics.fillRect(column * (SWATCH + GAP), row * (SWATCH + GAP), SWATCH, SWATCH);
            }
        }
    }

    /**
     * Returns the number of rows of swatches.
     *
     * @return The row of the sky when it has stops, then one row for each source color.
     */
    private int getRowCount()
    {
        return (sky.length == 0 ? 0 : 1) + sources.length;
    }

    /**
     * Returns the colors of a row of swatches.
     *
     * @param row The row.
     * @return The colors, {@code null} for a row outside the grid.
     */
    private int[] getRow(int row)
    {
        final int offset = sky.length == 0 ? 0 : 1;
        int[] colors = null;
        if (row >= 0 && row < getRowCount())
        {
            if (row < offset)
            {
                colors = sky;
            }
            else
            {
                final int source = row - offset;
                colors = new int[bands[source].length + 1];
                colors[0] = sources[source];
                System.arraycopy(bands[source], 0, colors, 1, bands[source].length);
            }
        }
        return colors;
    }
}
