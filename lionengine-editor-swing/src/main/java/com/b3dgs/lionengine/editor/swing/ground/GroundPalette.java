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
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;

import com.b3dgs.lionengine.editor.swing.EditorIcon;
import com.b3dgs.lionengine.editor.swing.ground.GroundSet.Example;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The styles of ground of the tileset, each with a picture of a line drawn with it, and how the brush draws.
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
final class GroundPalette
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** Space around the parts. */
    private static final int GAP = 6;
    /** The most rows of the picture of a ground. */
    private static final int ROWS = 7;
    /** The most pixels of a side of a picture. */
    private static final int LARGEST = 320;
    /** Step of the scroll bar. */
    private static final int SCROLL = 24;

    /** The panel. */
    private final JPanel component = new JPanel(new BorderLayout(0, GAP));
    /** The styles. */
    private final JList<Example> styles = new JList<>();
    /** Erases. */
    private final JToggleButton erasing = new JToggleButton("Erase", EditorIcon.ERASE);
    /** Draws the last stroke again. */
    private final JButton again = new JButton("Another look", EditorIcon.RESTART);
    /** Fills down. */
    private final JCheckBox filling = new JCheckBox("Fill down to the next ground");
    /** What to do now. */
    private final JLabel hint = new JLabel();
    /** The pictures of the styles. */
    private final Map<Example, ImageIcon> pictures = new HashMap<>();
    /** The grounds shown, {@code null} for none. */
    private GroundSet shown;
    /** What is told without grounds. */
    private String waiting = "";

    /**
     * Create the palette.
     * 
     * @param tool The tool.
     */
    GroundPalette(GroundTool tool)
    {
        super();
        styles.setName("grounds");
        styles.getAccessibleContext().setAccessibleName("Styles of ground");
        styles.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        styles.setCellRenderer(new Cells());
        styles.addListSelectionListener(event -> choose());
        erasing.setToolTipText("Drag along a ground to take it away. Also: the control key while dragging");
        erasing.addActionListener(event -> tell());
        again.setToolTipText("Draw the last ground again with other tiles");
        again.setEnabled(false);
        again.addActionListener(event -> tool.redraw());
        filling.setToolTipText("The inside of the ground goes down to the next one, or to the bottom of the map");
        final JPanel buttons = new JPanel(new GridLayout(1, 2, GAP, GAP));
        buttons.add(erasing);
        buttons.add(again);
        final JPanel options = new JPanel(new GridLayout(0, 1));
        options.add(filling);
        final JPanel bottom = new JPanel(new BorderLayout(0, GAP));
        bottom.add(options, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.CENTER);
        bottom.add(hint, BorderLayout.SOUTH);
        final JScrollPane scroll = new JScrollPane(styles);
        scroll.getVerticalScrollBar().setUnitIncrement(SCROLL);
        component.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        component.add(scroll, BorderLayout.CENTER);
        component.add(bottom, BorderLayout.SOUTH);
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
     * Get the style chosen.
     * 
     * @return The style, {@code null} for none.
     */
    Example getStyle()
    {
        return styles.getSelectedValue();
    }

    /**
     * Choose a ground.
     * 
     * @param index Its index.
     */
    void choose(int index)
    {
        styles.setSelectedIndex(index);
    }

    /**
     * Get how the brush draws.
     * 
     * @param seed The seed of the stroke.
     * @return The options.
     */
    GroundOptions getOptions(long seed)
    {
        return new GroundOptions(filling.isSelected(), seed);
    }

    /**
     * Tell whether the brush erases.
     * 
     * @return {@code true} if it does.
     */
    boolean isErasing()
    {
        return erasing.isSelected();
    }

    /**
     * Set whether the brush erases.
     * 
     * @param erase {@code true} to erase.
     */
    void setErasing(boolean erase)
    {
        erasing.setSelected(erase);
        tell();
    }

    /**
     * Take the style chosen: a style filled in the maps is filled by default.
     */
    private void choose()
    {
        final boolean ground = getStyle() != null && !getStyle().styles().isEmpty();
        if (ground)
        {
            filling.setSelected(getStyle().styles().getFirst().isFilled());
        }
        filling.setEnabled(ground && shown.pairs().getInside() >= 0);
        tell();
    }

    /**
     * Show the grounds of a tileset.
     * 
     * @param set The grounds, {@code null} until they are learnt.
     * @param tileset The tileset, {@code null} for a level without ground.
     * @param redrawing {@code true} if the last stroke can be drawn again.
     */
    void show(GroundSet set, ResourceKey tileset, boolean redrawing)
    {
        again.setEnabled(redrawing);
        if (set == null || !set.equals(shown))
        {
            shown = set;
            final DefaultListModel<Example> model = new DefaultListModel<>();
            model.addAll(set == null ? List.of() : set.examples());
            styles.setModel(model);
            if (!model.isEmpty())
            {
                styles.setSelectedIndex(0);
            }
        }
        if (set == null)
        {
            waiting = tileset == null ? "This level has no layer of tiles."
                                      : "Learning the grounds from the maps of " + tileset.path() + "...";
        }
        tell();
    }

    /**
     * Show that the grounds cannot be learnt.
     * 
     * @param reason The reason.
     */
    void fail(String reason)
    {
        waiting = "The grounds cannot be learnt: " + reason;
        tell();
    }

    /**
     * Tell what to do now.
     */
    private void tell()
    {
        final String text;
        if (shown == null)
        {
            text = waiting;
        }
        else if (shown.examples().isEmpty())
        {
            text = "The maps of this tileset have no ground to learn: use the tiles.";
        }
        else if (erasing.isSelected())
        {
            text = "Drag along a ground to take it away. Escape to draw again.";
        }
        else if (shown.skyline() != null)
        {
            text = "Drag along the top wanted: the skyline follows it with its pieces, and joins what is beside.";
        }
        else
        {
            text = "Drag to draw " + (getStyle() == null ? "a ground" : getStyle().describe())
                   + ". Start at the end of a ground to continue it.";
        }
        hint.setText(wrap(text));
    }

    /**
     * Wrap a text to the width of the palette.
     * 
     * @param text The text.
     * @return The text of the label.
     */
    private static String wrap(String text)
    {
        return "<html>" + text + "</html>";
    }

    /**
     * The cells of the list: the picture of a style.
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
            final Example example = (Example) value;
            setIcon(getPicture(example));
            setHorizontalAlignment(SwingConstants.CENTER);
            setBorder(BorderFactory.createCompoundBorder(getBorder(),
                                                         BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP)));
            final String slopes = example.describe();
            final String name = "Ground " + (index + 1);
            getAccessibleContext().setAccessibleName(name + ", " + slopes);
            setToolTipText(name + ": " + slopes);
            return this;
        }

        /**
         * Get the picture of a style.
         * 
         * @param example The style.
         * @return Its picture.
         */
        private ImageIcon getPicture(Example example)
        {
            return pictures.computeIfAbsent(example, key ->
            {
                final int rows = key.styles().isEmpty() ? key.map().getHeight() : ROWS;
                return GroundPicture.getIcon(GroundPicture.draw(shown.pairs(), key.map(), rows), LARGEST);
            });
        }
    }
}
