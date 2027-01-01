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
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.view.level.BlockChoices;
import com.b3dgs.lionengine.tilemap.TileBlock;
import com.b3dgs.lionengine.tilemap.Tileset;

/**
 * The palette of the blocks of the level tab (REQ-EDIT-015, ADR-0437): the blocks of the blocks files of the project
 * over the tileset of the selected tile layer, each by its picture, its file and its name; the button cutting the
 * rectangle selected with the select tool into a blocks file, and the refusal of the last cut. Thread: the Swing event
 * thread.
 */
final class BlockPalette implements BlockChoices
{
    /** The name of the list of the blocks. */
    static final String NAME_BLOCKS = "blocks";
    /** The name of the button cutting a block. */
    static final String NAME_CUT = "cutBlock";
    /** The name of the label of the refusal of a cut. */
    static final String NAME_REFUSAL = "blockRefusal";
    /** The separator of the file and the name of a block. */
    static final String SEPARATOR = ": ";

    /** The labels of the list. */
    private final DefaultListModel<String> labels = new DefaultListModel<>();
    /** The list of the blocks. */
    private final JList<String> list = new JList<>(labels);
    /** The renderer of the list, with the pictures of the blocks. */
    private final BrushPalette.IconRenderer renderer = new BrushPalette.IconRenderer();
    /** The button cutting a block. */
    private final JButton cut = Widgets.action(NAME_CUT,
                                               EditorIcon.BLOCK,
                                               "Cut block",
                                               "Make a block of the cells selected");
    /** The refusal of the last cut. */
    private final JLabel refusal = new JLabel();
    /** The panel. */
    private final JPanel panel = new JPanel(new BorderLayout());
    /** The blocks shown, by row. */
    private final List<TileBlock> blocks = new ArrayList<>();

    /**
     * Creates the palette, empty.
     */
    BlockPalette()
    {
        super();

        list.setName(NAME_BLOCKS);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer);
        cut.setToolTipText("Cut the cells selected with the select tool into a blocks file");
        refusal.setName(NAME_REFUSAL);
        panel.add(cut, BorderLayout.NORTH);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(refusal, BorderLayout.SOUTH);
    }

    /**
     * Binds the button cutting a block.
     *
     * @param cutter Cuts the selected rectangle into a block.
     * @return The palette.
     */
    BlockPalette bind(Runnable cutter)
    {
        cut.addActionListener(event -> cutter.run());
        return this;
    }

    /**
     * Shows blocks, the selection kept by its label when it is still shown, else the first block selected.
     *
     * @param keys The key of the blocks file of each block.
     * @param shown The blocks.
     * @param tileset The tileset of the blocks, whose image gives their pictures; {@code null} for no picture.
     */
    @Override
    public void show(List<String> keys, List<TileBlock> shown, Tileset tileset)
    {
        final String selected = list.getSelectedValue();
        final BufferedImage image = tileset == null ? null : TileIcons.image(tileset);
        labels.clear();
        blocks.clear();
        final List<Icon> icons = new ArrayList<>();
        for (int i = 0; i < shown.size(); i++)
        {
            labels.addElement(keys.get(i) + SEPARATOR + shown.get(i).getName());
            blocks.add(shown.get(i));
            icons.add(image == null ? null : TileIcons.block(image, tileset, shown.get(i)));
        }
        renderer.setIcons(icons);
        final int kept = labels.indexOf(selected);
        list.setSelectedIndex(kept >= 0 ? kept : 0);
    }

    /**
     * Returns the selected block.
     *
     * @return The block, {@code null} for none.
     */
    @Override
    public TileBlock getSelected()
    {
        final int index = list.getSelectedIndex();
        return index >= 0 && index < blocks.size() ? blocks.get(index) : null;
    }

    /**
     * Selects a block by its label.
     *
     * @param label The key of its file, {@value #SEPARATOR} and its name.
     * @return {@code true} if it is shown.
     */
    boolean select(String label)
    {
        final int index = labels.indexOf(label);
        if (index >= 0)
        {
            list.setSelectedIndex(index);
        }
        return index >= 0;
    }

    /**
     * Enables the button cutting a block.
     *
     * @param enabled {@code true} while a rectangle is selected.
     */
    @Override
    public void setCutEnabled(boolean enabled)
    {
        cut.setEnabled(enabled);
    }

    /**
     * Shows the refusal of a cut.
     *
     * @param text The refusal, empty for none.
     */
    @Override
    public void setRefusal(String text)
    {
        refusal.setText(text);
    }

    /**
     * Returns the labels of the list.
     *
     * @return The labels.
     */
    DefaultListModel<String> getLabels()
    {
        return labels;
    }

    /**
     * Returns the button cutting a block.
     *
     * @return The button.
     */
    JButton getCut()
    {
        return cut;
    }

    /**
     * Returns the label of the refusal of a cut.
     *
     * @return The label.
     */
    JLabel getRefusal()
    {
        return refusal;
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
}
