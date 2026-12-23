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
import java.awt.GridLayout;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.b3dgs.lionengine.editor.view.level.TileChoices;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * The tile palette of the level tab (level-format.md "The level tab", decisions 22 and 23, ADR-0389), at the right of
 * the view: the tiles of the tileset of the selected tile layer ({@link TileCells}), a click selecting one; the
 * orientation the tile is painted with, its flips and rotations in the letters of the level file; and the toggle of
 * the auto-tiling, off by default. The selection and the toggle are the editor's own state for the life of the tab.
 * Thread: the Swing event thread.
 */
final class TilePalette implements TileChoices
{
    /** The name of the orientation combo box. */
    static final String NAME_ORIENTATION = "orientation";
    /** The name of the toggle of the auto-tiling. */
    static final String NAME_AUTO_TILING = "autoTiling";
    /** The name of the label of the selected tile. */
    static final String NAME_SELECTED = "selectedTile";
    /** The text of the label without tile layer selected. */
    static final String NO_TILES = "No tile layer selected";
    /** The text of the label before the selected tile. */
    static final String TILE = "Tile ";
    /**
     * The labels of the orientations, by value of {@link TileOrientation}: the letters of the level file, {@code d},
     * {@code h} and {@code v}, and what they do.
     */
    private static final String[] ORIENTATIONS =
    {
        "None", "h (mirror)", "v (flip)", "hv (turn 180)", "d (diagonal)", "dh (turn 270)", "dv (turn 90)",
        "dhv (anti-diagonal)"
    };

    /** The tiles of the tileset. */
    private final TileCells cells = new TileCells();
    /** The orientation. */
    private final JComboBox<String> orientation = new JComboBox<>(ORIENTATIONS);
    /** The toggle of the auto-tiling. */
    private final JCheckBox autoTiling = new JCheckBox("Auto-tiling", false);
    /** The label of the selected tile. */
    private final JLabel selected = new JLabel(NO_TILES);
    /** The palette. */
    private final JPanel panel = new JPanel(new BorderLayout());
    /** The map whose tileset is shown, {@code null} if none. */
    private TileMap map;

    /**
     * Creates the palette, without tileset; {@link #bind()} binds the clicks.
     */
    TilePalette()
    {
        super();

        orientation.setName(NAME_ORIENTATION);
        orientation.setToolTipText("Flips and rotations of the tile painted");
        autoTiling.setName(NAME_AUTO_TILING);
        autoTiling.setToolTipText("Paint and erase with the rules of the tileset, as the game places its tiles");
        selected.setName(NAME_SELECTED);
        final JPanel options = new JPanel(new GridLayout(0, 1));
        options.add(selected);
        options.add(orientation);
        options.add(autoTiling);
        panel.add(options, BorderLayout.NORTH);
        panel.add(cells.createScroll(), BorderLayout.CENTER);
        setEnabled(false);
    }

    /**
     * Binds the clicks on the tiles.
     *
     * @return The palette.
     */
    TilePalette bind()
    {
        cells.bind(tile -> select(tile, getOrientation()));
        return this;
    }

    /**
     * Shows the tileset of the map of the selected tile layer: the same map keeps the selection, another one selects
     * its first tile.
     *
     * @param shown The map of the selected layer, {@code null} for an object layer or no layer selected.
     */
    void show(TileMap shown)
    {
        if (shown != map)
        {
            map = shown;
            cells.show(shown == null ? null : shown.getTileset());
            setEnabled(shown != null);
            if (shown == null)
            {
                selected.setText(NO_TILES);
            }
            else if (cells.getTileCount() > 0)
            {
                select(0, getOrientation());
            }
        }
    }

    /**
     * Selects a tile and its orientation.
     *
     * @param tile The tile, from {@code 0}, below the tiles shown.
     * @param value The orientation, a value of {@link TileOrientation}.
     * @throws IllegalArgumentException If the tile is not shown or the orientation is not valid.
     */
    @Override
    public void select(int tile, int value)
    {
        if (tile < 0 || tile >= cells.getTileCount() || !TileOrientation.isValid(value))
        {
            throw new IllegalArgumentException("Tile or orientation not offered: " + tile + ", " + value);
        }
        cells.setSelected(tile);
        orientation.setSelectedIndex(value);
        selected.setText(TILE + tile);
    }

    /**
     * Returns the selected tile.
     *
     * @return The tile, {@link TileMap#EMPTY} without tileset.
     */
    @Override
    public int getTile()
    {
        return cells.getSelected();
    }

    /**
     * Returns the selected orientation.
     *
     * @return The orientation, a value of {@link TileOrientation}.
     */
    @Override
    public int getOrientation()
    {
        return orientation.getSelectedIndex();
    }

    /**
     * Tells whether the tiles are painted with the rules of their tileset.
     *
     * @return {@code true} if the toggle of the auto-tiling is on.
     */
    @Override
    public boolean isAutoTiling()
    {
        return autoTiling.isSelected();
    }

    /**
     * Returns the tiles of the tileset.
     *
     * @return The component of the tiles.
     */
    TileCells getCells()
    {
        return cells;
    }

    /**
     * Returns the palette.
     *
     * @return The component.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Enables the controls of a tileset shown.
     *
     * @param enabled {@code true} with a tileset.
     */
    private void setEnabled(boolean enabled)
    {
        orientation.setEnabled(enabled);
        autoTiling.setEnabled(enabled);
    }
}
