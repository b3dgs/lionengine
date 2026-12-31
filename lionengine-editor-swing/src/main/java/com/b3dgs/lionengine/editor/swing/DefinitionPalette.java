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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.formdev.flatlaf.util.UIScale;

/**
 * The palette of the definitions of the level tab (level-format.md, "Level tab", ADR-0391), at the right of the view
 * while an object layer is selected: the object files of the project under the resource folder of the level, each with
 * its picture and its name, then the registry ids of the object kinds of the launcher; the selected one is the
 * definition {@link LevelTool#PLACE} places. The selection is the editor's own state for the life of the tab, kept by
 * its label while the definitions are shown again. Thread: the Swing event thread.
 */
final class DefinitionPalette
{
    /** The name of the list of the definitions. */
    static final String NAME_DEFINITIONS = "definitions";
    /** The name of the search field. */
    static final String NAME_SEARCH = "searchDefinitions";
    /** The width of a cell, in pixels at scale 1. */
    private static final int CELL_WIDTH = 104;
    /** The height of a cell, in pixels at scale 1. */
    private static final int CELL_HEIGHT = 72;
    /** The text of the label above the definitions. */
    static final String LABEL_DEFINITIONS = "Definitions to place";
    /** The text of the label without definition. */
    static final String NO_DEFINITION = "No object file or object kind";

    /** The labels shown: the keys of the files, then the ids. */
    private final DefaultListModel<String> model = new DefaultListModel<>();
    /** The list. */
    private final JList<String> list = new JList<>(model);
    /** The definitions offered, in the order of the project. */
    private final List<LevelObject> offered = new ArrayList<>();
    /** The search field. */
    private final JTextField search = Widgets.search(NAME_SEARCH, "Search an object");
    /** The words searched. */
    private final SearchWords words = new SearchWords();
    /** The label above the list. */
    private final JLabel label = new JLabel(NO_DEFINITION);
    /** The palette: the search field, the list and its label. */
    private final JPanel panel = Panes.stack(search, Panes.scroll(list), label);
    /** The definitions shown, in the order of the labels. */
    private final List<LevelObject> definitions = new ArrayList<>();

    /**
     * Creates the palette, without definition.
     */
    DefinitionPalette()
    {
        super();

        list.setName(NAME_DEFINITIONS);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        list.setVisibleRowCount(-1);
        list.setFixedCellWidth(UIScale.scale(CELL_WIDTH));
        list.setFixedCellHeight(UIScale.scale(CELL_HEIGHT));
        setPictures(definition -> EditorIcon.OBJECT);
    }

    /**
     * Binds the search field.
     *
     * @return The palette.
     */
    DefinitionPalette bind()
    {
        Widgets.onText(search, () ->
        {
            if (words.setText(search.getText()))
            {
                show(list.getSelectedValue());
            }
        });
        return this;
    }

    /**
     * Sets the pictures of the definitions.
     *
     * @param pictures Gives the picture of a definition.
     */
    void setPictures(Function<LevelObject, Icon> pictures)
    {
        list.setCellRenderer(new DefinitionCells(index -> pictures.apply(definitions.get(index))));
    }

    /**
     * Shows the definitions offered: the selected one kept by its label, else the first one selected.
     *
     * @param files The keys of the object files, in the resources of the level file.
     * @param ids The registry ids of the object kinds.
     */
    void show(List<String> files, List<String> ids)
    {
        offered.clear();
        for (int i = 0; i < files.size(); i++)
        {
            offered.add(new LevelObject(new ResourceKey(files.get(i)), null, null, 0.0, 0.0, null));
        }
        for (int i = 0; i < ids.size(); i++)
        {
            offered.add(new LevelObject(null, ids.get(i), null, 0.0, 0.0, null));
        }
        show(list.getSelectedValue());
    }

    /**
     * Shows the definitions that hold the text searched.
     *
     * @param kept The label of the definition selected, {@code null} for none.
     */
    private void show(String kept)
    {
        model.clear();
        definitions.clear();
        for (final LevelObject definition : offered)
        {
            final String shown = definition.file() == null ? definition.id() : definition.file().path();
            if (words.matches(shown))
            {
                model.addElement(shown);
                definitions.add(definition);
            }
        }
        label.setText(model.isEmpty() ? NO_DEFINITION : LABEL_DEFINITIONS);
        final int index = kept == null ? -1 : model.indexOf(kept);
        list.setSelectedIndex(Math.max(0, index));
    }

    /**
     * Selects a definition by its label.
     *
     * @param shown The key of an object file or a registry id shown.
     * @return {@code true} if it is shown, and now selected.
     */
    boolean select(String shown)
    {
        final int index = model.indexOf(shown);
        if (index >= 0)
        {
            list.setSelectedIndex(index);
        }
        return index >= 0;
    }

    /**
     * Returns the selected definition.
     *
     * @return An object at the origin of its file or of its id, without name or values; {@code null} if none.
     */
    LevelObject getDefinition()
    {
        final int index = list.getSelectedIndex();
        return index < 0 ? null : definitions.get(index);
    }

    /**
     * Returns the list of the definitions.
     *
     * @return The list of their labels.
     */
    JList<String> getList()
    {
        return list;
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
}
