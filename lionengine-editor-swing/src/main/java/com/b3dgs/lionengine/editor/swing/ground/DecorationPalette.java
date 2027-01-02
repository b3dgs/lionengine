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
package com.b3dgs.lionengine.editor.swing.ground;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The decorations of the tileset, each with its picture.
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
final class DecorationPalette
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** Space around the parts. */
    private static final int GAP = 6;
    /** The highest picture, and the widest one, pixels: a larger one is reduced. */
    private static final int LARGEST = 192;
    /** Step of the scroll bar. */
    private static final int SCROLL = 24;

    /** The panel. */
    private final JPanel component = new JPanel(new BorderLayout(0, GAP));
    /** The decorations. */
    private final JList<GroundThing> things = new JList<>();
    /** What to do now. */
    private final JLabel hint = new JLabel();
    /** The pictures of the decorations. */
    private final Map<GroundThing, ImageIcon> pictures = new HashMap<>();
    /** The grounds shown, {@code null} for none. */
    private GroundSet shown;

    /**
     * Create the palette.
     */
    DecorationPalette()
    {
        super();
        things.setName("decorations");
        things.getAccessibleContext().setAccessibleName("Decorations");
        things.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        things.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        things.setVisibleRowCount(0);
        things.setCellRenderer(new Cells());
        final JScrollPane scroll = new JScrollPane(things,
                                                   ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
                                                   ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(SCROLL);
        component.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        component.add(scroll, BorderLayout.CENTER);
        component.add(hint, BorderLayout.SOUTH);
    }

    /**
     * Get the component of the palette.
     * 
     * @return The component.
     */
    JComponent getComponent()
    {
        return component;
    }

    /**
     * Get the decoration chosen.
     * 
     * @return The decoration, {@code null} for none.
     */
    GroundThing getChosen()
    {
        return things.getSelectedValue();
    }

    /**
     * Choose a decoration.
     * 
     * @param index Its index.
     */
    void choose(int index)
    {
        things.setSelectedIndex(index);
    }

    /**
     * Show the decorations of a tileset.
     * 
     * @param set The grounds, {@code null} until they are learnt.
     * @param tileset The tileset, {@code null} for a level without ground.
     */
    void show(GroundSet set, ResourceKey tileset)
    {
        if (set == null || !set.equals(shown))
        {
            shown = set;
            pictures.clear();
            final DefaultListModel<GroundThing> model = new DefaultListModel<>();
            model.addAll(set == null ? List.of() : set.things());
            things.setModel(model);
            things.setFixedCellWidth(-1);
            if (!model.isEmpty())
            {
                things.setSelectedIndex(0);
            }
        }
        final String text;
        if (tileset == null)
        {
            text = "This level has no layer of tiles.";
        }
        else if (set == null)
        {
            text = "Learning the decorations from the maps of " + tileset.path() + "...";
        }
        else if (set.things().isEmpty())
        {
            text = "Nothing stands alone on the grounds of the maps of this tileset: use the tiles.";
        }
        else
        {
            text = "Click a ground to put the decoration on it. With the control key: take one away.";
        }
        tell(text);
    }

    /**
     * Show that the decorations cannot be learnt.
     * 
     * @param reason The reason.
     */
    void fail(String reason)
    {
        tell("The decorations cannot be learnt: " + reason);
    }

    /**
     * Show a text, wrapped to the width of the palette.
     * 
     * @param text The text.
     */
    private void tell(String text)
    {
        hint.setText("<html>" + text + "</html>");
    }

    /**
     * Draw the picture of a decoration.
     * 
     * @param thing The decoration.
     * @return Its picture, no larger than the palette allows.
     */
    private ImageIcon draw(GroundThing thing)
    {
        return GroundPicture.getIcon(GroundPicture.draw(shown.pairs(), thing), LARGEST);
    }

    /**
     * The cells of the list: the picture of a decoration.
     */
    @SuppressWarnings("serial")
    private final class Cells extends DefaultListCellRenderer
    {
        /**
         * Create the renderer.
         */
        Cells()
        {
            super();
        }

        @Override
        public Component getListCellRendererComponent(JList<?> list,
                                                      Object value,
                                                      int index,
                                                      boolean selected,
                                                      boolean focus)
        {
            super.getListCellRendererComponent(list, "", index, selected, focus);
            final GroundThing thing = (GroundThing) value;
            final String name = "Decoration " + (index + 1);
            setIcon(pictures.computeIfAbsent(thing, DecorationPalette.this::draw));
            setHorizontalAlignment(SwingConstants.CENTER);
            setVerticalAlignment(SwingConstants.BOTTOM);
            setBorder(BorderFactory.createCompoundBorder(getBorder(),
                                                         BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP)));
            getAccessibleContext().setAccessibleName(name);
            setToolTipText(name + ": " + thing.width() + " x " + (thing.high() - thing.low() + 1)
                           + " tiles, on " + thing.describeGround());
            return this;
        }
    }
}
