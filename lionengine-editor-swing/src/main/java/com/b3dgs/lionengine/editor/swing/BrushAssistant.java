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

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JComponent;

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.BrushTools;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The assistant of the brush (ADR-0447, issue #1387), below the brush palette: the tiles seen next to the neighbours of
 * the cell last under the pointer while the brush is the tool, best first ({@link LevelBrush#suggest(Level, int, int,
 * int)}), each by its picture, its tile, its orientation and how often its pairs were seen; {@code Put} puts the
 * selected tile on that cell as one group; {@code Accept} teaches the pairs the tile of that cell makes with its
 * neighbours ({@link LevelBrush#accept(Level, int, int, int, int)}); while the toggle {@code Unseen pairs} is on, the
 * overlay draws in red the edge between two cells whose pair was never seen ({@link LevelBrush#getUnseen(Level, int)}).
 * Thread: the Swing event thread.
 */
final class BrushAssistant
{
    /** The text without cell. */
    static final String NO_CELL = "Point at a cell of the layer";
    /** The text before the cell followed. */
    static final String TILES_FOR = "Tiles seen here: ";
    /** The value of no selected tile. */
    private static final int NONE = TileClasses.EMPTY_VALUE - 1;
    /** The text of a cell whose tile makes a pair never seen. */
    static final String UNSEEN = " (unseen pair)";

    /**
     * Returns the label of a choice.
     *
     * @param choice The choice.
     * @return Its tile, its orientation and its counts.
     */
    static String label(LevelBrush.TileChoice choice)
    {
        return "tile " + choice.tile() + ", orientation " + choice.orientation() + ": seen " + choice.count()
               + ", total " + choice.total();
    }

    /**
     * Creates the assistant of a brush.
     *
     * @param preview The view of the level (never {@code null}).
     * @param brush The brush, its pairs learnt (never {@code null}).
     * @param post Applies the group of a gesture through the workspace (never {@code null}).
     * @return The assistant.
     */
    static BrushAssistant of(LevelPreview preview, BrushTools brush, Predicate<LevelEdit> post)
    {
        return new BrushAssistant(preview, brush::getLearnt, post);
    }

    /** The view of the level. */
    private final LevelPreview preview;
    /** Gives the brush, its pairs learnt. */
    private final Supplier<LevelBrush> brush;
    /** Applies the group of a gesture, {@code true} if the document took it. */
    private final Predicate<LevelEdit> post;
    /** The components. */
    private final AssistantView view = new AssistantView(NO_CELL);
    /** The tiles offered. */
    private List<LevelBrush.TileChoice> choices = List.of();
    /** The tile layer followed, {@code -1} for none. */
    private int layer = -1;
    /** The cell followed, {@code null} for none. */
    private TileCell target;
    /** Repaints the view. */
    private Runnable repaint = () ->
    {
        // Nothing until bound
    };

    /**
     * Creates the assistant.
     *
     * @param preview The view of the level (never {@code null}).
     * @param brush Gives the brush, its pairs learnt (never {@code null}).
     * @param post Applies the group of a gesture through the workspace (never {@code null}).
     */
    private BrushAssistant(LevelPreview preview, Supplier<LevelBrush> brush, Predicate<LevelEdit> post)
    {
        super();

        this.preview = preview;
        this.brush = brush;
        this.post = post;
    }

    /**
     * Binds the buttons and the toggle.
     *
     * @param repainter Repaints the view (never {@code null}).
     */
    void bind(Runnable repainter)
    {
        repaint = repainter;
        view.bind(this::put, this::accept, () -> repaint.run());
    }

    /**
     * Returns the brush palette with the assistant below it.
     *
     * @param palette The component of the brush palette.
     * @return The panel.
     */
    JComponent wrap(JComponent palette)
    {
        return view.wrap(palette);
    }

    /**
     * Follows a cell of a tile layer: the tiles seen next to its neighbours listed, the selection kept on the same
     * tile.
     *
     * @param tileLayer The index of the selected layer.
     * @param cell The cell, {@code null} for none.
     */
    void follow(int tileLayer, TileCell cell)
    {
        layer = tileLayer;
        target = cell;
        refresh();
    }

    /**
     * Lists again the tiles of the cell followed, from the level shown.
     */
    void refresh()
    {
        final int selected = getSelected();
        final Level level = preview.getLevel();
        final TileLayer tiles = BrushTools.getTiles(level, layer);
        final TileMap map = preview.getMap(layer);
        choices = List.of();
        if (tiles == null || map == null || target == null || !target.isIn(tiles))
        {
            view.show(NO_CELL, List.of(), List.of());
        }
        else
        {
            final LevelBrush learnt = brush.get();
            choices = learnt.suggest(level, layer, target.tx(), target.ty());
            final BufferedImage image = TileIcons.image(map.getTileset());
            final List<String> texts = new ArrayList<>(choices.size());
            final List<Icon> icons = new ArrayList<>(choices.size());
            for (final LevelBrush.TileChoice choice : choices)
            {
                texts.add(label(choice));
                icons.add(TileIcons.value(image, map.getTileset(), choice.value()));
            }
            final int value = TileClasses.valueOf(tiles.getTile(target.tx(), target.ty()),
                                                  tiles.getOrientation(target.tx(), target.ty()));
            final boolean seen = learnt.isSeen(level, layer, target.tx(), target.ty(), value);
            final String where = TILES_FOR + target.tx() + ", " + target.ty();
            view.show(seen ? where : where + UNSEEN, texts, icons);
            select(selected);
        }
    }

    /**
     * Puts the selected tile on the cell followed, as one group.
     *
     * @return {@code true} if the document took the group.
     */
    boolean put()
    {
        final int index = view.getSelected();
        boolean done = false;
        if (index >= 0 && index < choices.size() && target != null)
        {
            final LevelBrush.TileChoice choice = choices.get(index);
            final LevelEdits.Cell changed = new LevelEdits.Cell(target.tx(),
                                                                target.ty(),
                                                                choice.tile(),
                                                                choice.orientation());
            final int painted = layer;
            done = post.test(edits -> edits.setCells(painted, List.of(changed)));
            refresh();
        }
        return done;
    }

    /**
     * Teaches the pairs the tile of the cell followed makes with its neighbours, then lists its tiles again.
     *
     * @return {@code true} if a cell is followed.
     */
    boolean accept()
    {
        final Level level = preview.getLevel();
        final TileLayer tiles = BrushTools.getTiles(level, layer);
        final boolean done = tiles != null && target != null && target.isIn(tiles);
        if (done)
        {
            final int value = TileClasses.valueOf(tiles.getTile(target.tx(), target.ty()),
                                                  tiles.getOrientation(target.tx(), target.ty()));
            brush.get().accept(level, layer, target.tx(), target.ty(), value);
            refresh();
            repaint.run();
        }
        return done;
    }

    /**
     * Returns the pairs of a tile layer never seen, while the toggle {@code Unseen pairs} is on.
     *
     * @param level The level shown.
     * @param tileLayer The index of the selected layer.
     * @return The pairs; empty when the toggle is off or the layer is not a tile layer.
     */
    List<LevelBrush.UnseenPair> getUnseen(Level level, int tileLayer)
    {
        final boolean tiles = BrushTools.getTiles(level, tileLayer) != null;
        return view.isUnseen() && tiles ? brush.get().getUnseen(level, tileLayer) : List.of();
    }

    /**
     * Shows or hides the unseen pairs.
     *
     * @param shown {@code true} to show them.
     */
    void setUnseen(boolean shown)
    {
        view.setUnseen(shown);
    }

    /**
     * Returns the tiles offered.
     *
     * @return The choices, best first.
     */
    List<LevelBrush.TileChoice> getChoices()
    {
        return choices;
    }

    /**
     * Returns the labels of the tiles offered.
     *
     * @return The labels, best first.
     */
    DefaultListModel<String> getLabels()
    {
        return view.getLabels();
    }

    /**
     * Returns the text of the cell followed.
     *
     * @return The text.
     */
    String getCellText()
    {
        return view.getCellText();
    }

    /**
     * Selects a tile offered.
     *
     * @param index The index in the list, {@code -1} for none.
     */
    void setSelected(int index)
    {
        view.setSelected(index);
    }

    /**
     * Returns the value of the selected tile.
     *
     * @return The value, {@link #NONE} if none.
     */
    private int getSelected()
    {
        final int index = view.getSelected();
        return index >= 0 && index < choices.size() ? choices.get(index).value() : NONE;
    }

    /**
     * Selects the tile of a value when it is offered, else the best one.
     *
     * @param value The value.
     */
    private void select(int value)
    {
        int index = choices.isEmpty() ? -1 : 0;
        for (int i = 0; i < choices.size(); i++)
        {
            if (choices.get(i).value() == value)
            {
                index = i;
            }
        }
        setSelected(index);
    }
}
