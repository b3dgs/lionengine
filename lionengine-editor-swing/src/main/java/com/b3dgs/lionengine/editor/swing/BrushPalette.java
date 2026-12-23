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
import java.awt.Component;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.view.level.ClassChoices;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The palette of the brush of the level tab (REQ-EDIT-015, ADR-0437): "any", then the classes of the tileset of the
 * selected tile layer ({@link TileClasses}: empty, full, one-way, each sided set, each slope), each by the picture of
 * its first value and its collision; below, the cells the last fill reported. Thread: the Swing event thread.
 */
final class BrushPalette implements ClassChoices
{
    /** The name of the list of the classes. */
    static final String NAME_CLASSES = "brushClasses";
    /** The name of the label of the cells reported. */
    static final String NAME_REPORT = "brushReport";
    /** The label of the class that leaves the cell to the fill. */
    static final String ANY = "Any";

    /**
     * Returns the label of a class.
     *
     * @param classes The classes.
     * @param index The class.
     * @return Its number, its collision, the heights of a slope, its sides and its marks.
     */
    static String label(TileClasses classes, int index)
    {
        final TileCollision collision = classes.getCollision(index);
        final StringBuilder label = new StringBuilder();
        label.append(index).append(' ').append(collision.name().toLowerCase(Locale.ROOT).replace('_', '-'));
        if (collision == TileCollision.SLOPE)
        {
            label.append(' ').append(classes.getSlopeLeft(index)).append(" to ").append(classes.getSlopeRight(index));
        }
        final int sides = classes.getSides(index);
        if (sides != TileSides.NONE)
        {
            label.append(", sides ").append(Integer.toBinaryString(sides));
        }
        if (classes.getMarks(index) != 0)
        {
            label.append(", marks ").append(Integer.toHexString(classes.getMarks(index)));
        }
        return label.toString();
    }

    /** The labels of the list, "any" first. */
    private final DefaultListModel<String> labels = new DefaultListModel<>();
    /** The list of the classes. */
    private final JList<String> list = new JList<>(labels);
    /** The cells reported. */
    private final JLabel report = new JLabel();
    /** The panel. */
    private final JPanel panel = new JPanel(new BorderLayout());
    /** The renderer of the list, with the pictures of the classes. */
    private final IconRenderer renderer = new IconRenderer();
    /** The classes shown, {@code null} for none. */
    private TileClasses shown;

    /**
     * Creates the palette, empty.
     */
    BrushPalette()
    {
        super();

        list.setName(NAME_CLASSES);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer);
        report.setName(NAME_REPORT);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(report, BorderLayout.SOUTH);
    }

    /**
     * Shows the classes of a tileset, the selection kept when the classes are the same, else "any" selected.
     *
     * @param classes The classes.
     * @param tileset The tileset, whose image gives the pictures.
     */
    @Override
    public void show(TileClasses classes, Tileset tileset)
    {
        if (classes != shown)
        {
            shown = classes;
            final BufferedImage image = TileIcons.image(tileset);
            labels.clear();
            final List<Icon> icons = new ArrayList<>();
            labels.addElement(ANY);
            icons.add(null);
            for (int i = 0; i < classes.getCount(); i++)
            {
                labels.addElement(label(classes, i));
                icons.add(TileIcons.value(image, tileset, firstValue(classes, i)));
            }
            renderer.setIcons(icons);
            list.setSelectedIndex(0);
        }
    }

    /**
     * Returns the class painted.
     *
     * @return The selected class, {@link LevelBrush#ANY} for "any".
     */
    @Override
    public int getSelected()
    {
        final int index = list.getSelectedIndex();
        return index <= 0 ? LevelBrush.ANY : index - 1;
    }

    /**
     * Selects the class painted.
     *
     * @param index The class, {@link LevelBrush#ANY} for "any".
     */
    void setSelected(int index)
    {
        list.setSelectedIndex(index == LevelBrush.ANY ? 0 : index + 1);
    }

    /**
     * Shows the cells reported by the last fill.
     *
     * @param text The text, empty for none.
     */
    @Override
    public void setReport(String text)
    {
        report.setText(text);
        report.setToolTipText(text.isEmpty() ? null : text);
    }

    /**
     * Returns the labels of the list.
     *
     * @return The labels, "any" first.
     */
    DefaultListModel<String> getLabels()
    {
        return labels;
    }

    /**
     * Returns the label of the cells reported.
     *
     * @return The label.
     */
    JLabel getReport()
    {
        return report;
    }

    /**
     * Returns the component of the palette.
     *
     * @return The panel.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Returns the classes shown.
     *
     * @return The classes, {@code null} before the first {@link #show(TileClasses, Tileset)}.
     */
    TileClasses getClasses()
    {
        return shown;
    }

    /**
     * Returns the first value of a class.
     *
     * @param classes The classes.
     * @param index The class.
     * @return Its first value, by tile then orientation; {@link TileClasses#EMPTY_VALUE} for the empty class.
     */
    private static int firstValue(TileClasses classes, int index)
    {
        int found = TileClasses.EMPTY_VALUE;
        for (int value = 0; found == TileClasses.EMPTY_VALUE && value < classes.getValueCount(); value++)
        {
            if (index != TileClasses.EMPTY && classes.classOf(value) == index)
            {
                found = value;
            }
        }
        return found;
    }

    /**
     * The renderer of a list whose rows have a picture. Not meant to be serialized: no {@code serialVersionUID} is
     * declared (Sonar S4926).
     */
    @SuppressWarnings("serial")
    static final class IconRenderer extends DefaultListCellRenderer
    {
        /** The pictures, by row. */
        private transient List<Icon> icons = List.of();

        /**
         * Creates the renderer, without picture.
         */
        IconRenderer()
        {
            super();
        }

        /**
         * Sets the pictures of the rows.
         *
         * @param rows The pictures, by row; a row without picture beyond.
         */
        void setIcons(List<Icon> rows)
        {
            icons = new ArrayList<>(rows);
        }

        @Override
        public Component getListCellRendererComponent(JList<?> owner,
                                                      Object value,
                                                      int index,
                                                      boolean selected,
                                                      boolean focus)
        {
            super.getListCellRendererComponent(owner, value, index, selected, focus);
            setIcon(index >= 0 && index < icons.size() ? icons.get(index) : null);
            return this;
        }
    }
}
