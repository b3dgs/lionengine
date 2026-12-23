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
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * The list of the layers of the level tab (level-format.md "The level tab", decision 22, ADR-0389), at the left above
 * the inspector: the layers from the top one drawn down to the bottom one, each with its kind; add a tile layer with
 * its tileset file or an object layer above the selected one, remove, rename, move up (drawn above the next one) and
 * down, each one group of the level document; hide in the view, the editor's own state
 * ({@link LevelPreview#setLayerVisible(String, boolean)}). The selected layer is kept by its index across the reloads.
 * Thread: the Swing event thread.
 */
final class LayerList
{
    /** The name of the list. */
    static final String NAME_LIST = "layers";
    /** The name of the button adding a tile layer. */
    static final String NAME_ADD_TILES = "addTiles";
    /** The name of the button adding an object layer. */
    static final String NAME_ADD_OBJECTS = "addObjects";
    /** The name of the button removing the selected layer. */
    static final String NAME_REMOVE = "removeLayer";
    /** The name of the button renaming the selected layer. */
    static final String NAME_RENAME = "renameLayer";
    /** The name of the button moving the selected layer up. */
    static final String NAME_UP = "layerUp";
    /** The name of the button moving the selected layer down. */
    static final String NAME_DOWN = "layerDown";
    /** The name of the toggle hiding the selected layer. */
    static final String NAME_HIDDEN = "hideLayer";
    /** The question of the tileset of a new tile layer. */
    static final String TILESET = "Tileset of the layer";
    /** The question of the name of a layer. */
    static final String NAME = "Name of the layer";
    /** The text after the name of a tile layer. */
    static final String TILES = " (tiles)";
    /** The text after the name of an object layer. */
    static final String OBJECTS = " (objects)";
    /** The text after the kind of a hidden layer. */
    static final String HIDDEN = ", hidden";
    /** The name a new layer is offered, before its number. */
    static final String DEFAULT_NAME = "layer ";
    /** No layer selected. */
    static final int NO_LAYER = -1;
    /** The rows of the list shown at least, its panel never smaller in the split of the tab. */
    private static final int VISIBLE_ROWS = 4;

    /** The view of the level. */
    private final LevelPreview preview;
    /** The questions. */
    private final InspectorDialogs dialogs;
    /** The keys of the tileset files a tile layer may name. */
    private final Supplier<List<String>> tilesets;
    /** Applies the group of a gesture, {@code true} if the document took it. */
    private final Predicate<LevelEdit> post;
    /** Told when the selected layer changes. */
    private final Runnable selection;
    /** The names shown, from the top layer down. */
    private final DefaultListModel<String> model = new DefaultListModel<>();
    /** The list. */
    private final JList<String> list = new JList<>(model);
    /** The button adding a tile layer. */
    private final JButton addTiles = ViewControls.button(NAME_ADD_TILES, "Add tiles");
    /** The button adding an object layer. */
    private final JButton addObjects = ViewControls.button(NAME_ADD_OBJECTS, "Add objects");
    /** The button removing the selected layer. */
    private final JButton remove = ViewControls.button(NAME_REMOVE, "Remove");
    /** The button renaming the selected layer. */
    private final JButton rename = ViewControls.button(NAME_RENAME, "Rename");
    /** The button moving the selected layer up. */
    private final JButton up = ViewControls.button(NAME_UP, "Up");
    /** The button moving the selected layer down. */
    private final JButton down = ViewControls.button(NAME_DOWN, "Down");
    /** The toggle hiding the selected layer. */
    private final JCheckBox hide = new JCheckBox("Hide in view");
    /** The list and its buttons. */
    private final JPanel panel = new JPanel(new BorderLayout());
    /** The index of the selected layer in the level, {@link #NO_LAYER} if none. */
    private int layer = NO_LAYER;
    /** {@code true} while the list is filled: its selection events are not the user's. */
    private boolean filling;

    /**
     * Creates the list; {@link #bind()} binds its actions and {@link #show()} fills it.
     *
     * @param preview The view of the level (never {@code null}).
     * @param dialogs The questions of the names and the tilesets (never {@code null}).
     * @param tilesets Gives the keys of the tileset files a tile layer may name (never {@code null}).
     * @param post Applies the group of a gesture through the workspace, {@code true} if the document took it (never
     *            {@code null}).
     * @param selection Told when the selected layer changes (never {@code null}).
     */
    LayerList(LevelPreview preview,
              InspectorDialogs dialogs,
              Supplier<List<String>> tilesets,
              Predicate<LevelEdit> post,
              Runnable selection)
    {
        super();

        this.preview = preview;
        this.dialogs = dialogs;
        this.tilesets = tilesets;
        this.post = post;
        this.selection = selection;
        list.setName(NAME_LIST);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        hide.setName(NAME_HIDDEN);
        addTiles.setToolTipText("Add a tile layer above the selected one");
        addObjects.setToolTipText("Add an object layer above the selected one");
        up.setToolTipText("Draw the layer above the next one");
        down.setToolTipText("Draw the layer below the previous one");
        final JPanel buttons = new JPanel(new GridLayout(0, 2));
        buttons.add(addTiles);
        buttons.add(addObjects);
        buttons.add(rename);
        buttons.add(remove);
        buttons.add(up);
        buttons.add(down);
        buttons.add(hide);
        list.setVisibleRowCount(VISIBLE_ROWS);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        panel.setMinimumSize(panel.getPreferredSize());
    }

    /**
     * Binds the actions of the list and of its buttons.
     *
     * @return The list.
     */
    LayerList bind()
    {
        list.addListSelectionListener(event ->
        {
            if (!filling && !event.getValueIsAdjusting())
            {
                select(toLayer(list.getSelectedIndex()));
            }
        });
        addTiles.addActionListener(event -> addTiles());
        addObjects.addActionListener(event -> addObjects());
        remove.addActionListener(event -> remove());
        rename.addActionListener(event -> rename());
        up.addActionListener(event -> move(1));
        down.addActionListener(event -> move(-1));
        hide.addActionListener(event -> setHidden(hide.isSelected()));
        return this;
    }

    /**
     * Shows the layers of the level shown, the selected index kept within the layers (the top one selected when none
     * was), and enables the buttons.
     */
    void show()
    {
        final List<LevelLayer> layers = getLayers();
        filling = true;
        model.clear();
        for (int row = 0; row < layers.size(); row++)
        {
            model.addElement(describe(layers.get(layers.size() - 1 - row)));
        }
        filling = false;
        final int kept = layer == NO_LAYER ? layers.size() - 1 : Math.min(layer, layers.size() - 1);
        select(kept);
    }

    /**
     * Selects a layer.
     *
     * @param index The index of the layer in the level, {@link #NO_LAYER} for none; outside the layers, none.
     */
    void select(int index)
    {
        final int count = getLayers().size();
        layer = index >= 0 && index < count ? index : NO_LAYER;
        filling = true;
        if (layer == NO_LAYER)
        {
            list.clearSelection();
        }
        else
        {
            list.setSelectedIndex(toRow(layer));
        }
        filling = false;
        final boolean any = layer != NO_LAYER;
        remove.setEnabled(any);
        rename.setEnabled(any);
        hide.setEnabled(any);
        up.setEnabled(any && layer < count - 1);
        down.setEnabled(any && layer > 0);
        hide.setSelected(any && !preview.isLayerVisible(getLayers().get(layer).name()));
        addTiles.setEnabled(!tilesets.get().isEmpty());
        selection.run();
    }

    /**
     * Returns the selected layer.
     *
     * @return Its index in the level, {@link #NO_LAYER} if none.
     */
    int getLayer()
    {
        return layer;
    }

    /**
     * Asks a tileset file and a name, then adds an empty tile layer of the size of the level above the selected layer,
     * selected; nothing if cancelled.
     *
     * @return {@code true} if the layer was added.
     */
    boolean addTiles()
    {
        final List<String> offered = tilesets.get();
        final String tileset = offered.isEmpty() ? null : dialogs.choose(TILESET, offered);
        final String name = tileset == null ? null : dialogs.askText(NAME, getNewName());
        final Level level = preview.getLevel();
        return name != null && level != null && add(LevelEdit.addTiles(layer + 1, name, tileset, level));
    }

    /**
     * Asks a name, then adds an empty object layer above the selected layer, selected; nothing if cancelled.
     *
     * @return {@code true} if the layer was added.
     */
    boolean addObjects()
    {
        final String name = dialogs.askText(NAME, getNewName());
        return name != null && add(LevelEdit.addObjects(layer + 1, name));
    }

    /**
     * Removes the selected layer; the layer below it selected, or the new bottom one.
     *
     * @return {@code true} if the layer was removed.
     */
    boolean remove()
    {
        final int removed = layer;
        final boolean done = removed != NO_LAYER && post.test(edits -> edits.removeLayer(removed));
        if (done)
        {
            select(Math.max(0, removed - 1));
        }
        return done;
    }

    /**
     * Asks the new name of the selected layer and renames it; a hidden layer stays hidden.
     *
     * @return {@code true} if the layer was renamed.
     */
    boolean rename()
    {
        final int renamed = layer;
        boolean done = false;
        if (renamed != NO_LAYER)
        {
            final String old = getLayers().get(renamed).name();
            final String name = dialogs.askText(NAME, old);
            final boolean visible = preview.isLayerVisible(old);
            done = name != null && post.test(edits -> edits.renameLayer(renamed, name));
            if (done && !visible)
            {
                preview.setLayerVisible(old, true);
                preview.setLayerVisible(name, false);
                select(renamed);
            }
        }
        return done;
    }

    /**
     * Moves the selected layer up or down in the drawing order, still selected.
     *
     * @param delta {@code 1} to draw it above the next layer, {@code -1} below the previous one.
     * @return {@code true} if the layer was moved.
     */
    boolean move(int delta)
    {
        final int from = layer;
        final int to = from + delta;
        final boolean done = from != NO_LAYER
                             && to >= 0
                             && to < getLayers().size()
                             && post.test(edits -> edits.moveLayer(from, to));
        if (done)
        {
            select(to);
        }
        return done;
    }

    /**
     * Hides or shows the selected layer in the view.
     *
     * @param hidden {@code true} to hide it.
     */
    void setHidden(boolean hidden)
    {
        if (layer != NO_LAYER)
        {
            preview.setLayerVisible(getLayers().get(layer).name(), !hidden);
            show();
        }
    }

    /**
     * Returns the list.
     *
     * @return The list of the names shown, from the top layer down.
     */
    JList<String> getList()
    {
        return list;
    }

    /**
     * Returns the list and its buttons.
     *
     * @return The component.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Adds a layer above the selected one and selects it.
     *
     * @param edit The edit adding the layer.
     * @return {@code true} if the layer was added.
     */
    private boolean add(LevelEdit edit)
    {
        final int added = layer + 1;
        final boolean done = post.test(edit);
        if (done)
        {
            select(added);
        }
        return done;
    }

    /**
     * Returns a name no layer has.
     *
     * @return The default name followed by the first number from the count of the layers plus one that no layer has.
     */
    private String getNewName()
    {
        final List<LevelLayer> layers = getLayers();
        int number = layers.size() + 1;
        while (hasName(layers, DEFAULT_NAME + number))
        {
            number++;
        }
        return DEFAULT_NAME + number;
    }

    /**
     * Returns the layers of the level shown.
     *
     * @return The layers, from the bottom; empty without level.
     */
    private List<LevelLayer> getLayers()
    {
        final Level level = preview.getLevel();
        return level == null ? List.of() : level.layers();
    }

    /**
     * Returns the text of a layer in the list.
     *
     * @param shown The layer.
     * @return Its name, its kind, and whether it is hidden.
     */
    private String describe(LevelLayer shown)
    {
        final String kind = shown instanceof TileLayer ? TILES : OBJECTS;
        return shown.name() + kind + (preview.isLayerVisible(shown.name()) ? "" : HIDDEN);
    }

    /**
     * Returns the row of a layer.
     *
     * @param index The index of the layer in the level.
     * @return The row in the list.
     */
    private int toRow(int index)
    {
        return getLayers().size() - 1 - index;
    }

    /**
     * Returns the layer of a row.
     *
     * @param row The row in the list, {@code -1} for none.
     * @return The index of the layer in the level, {@link #NO_LAYER} for none.
     */
    private int toLayer(int row)
    {
        return row < 0 ? NO_LAYER : getLayers().size() - 1 - row;
    }

    /**
     * Tells whether a layer has a name.
     *
     * @param layers The layers.
     * @param name The name.
     * @return {@code true} if one has it.
     */
    private static boolean hasName(List<LevelLayer> layers, String name)
    {
        boolean found = false;
        for (int i = 0; i < layers.size() && !found; i++)
        {
            found = layers.get(i).name().equals(name);
        }
        return found;
    }
}
