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

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The palette of the definitions of the level tab (level-format.md "The level tab", decision 22, ADR-0391), at the
 * right of the view while an object layer is selected: the object files of the project under the resource folder of
 * the level, by their keys, then the registry ids of the object kinds of the launcher; the selected one is the
 * definition {@link LevelTool#PLACE} places. The selection is the editor's own state for the life of the tab, kept by
 * its label while the definitions are shown again. Thread: the Swing event thread.
 */
final class DefinitionPalette
{
    /** The name of the list of the definitions. */
    static final String NAME_DEFINITIONS = "definitions";
    /** The text of the label above the definitions. */
    static final String LABEL_DEFINITIONS = "Definitions to place";
    /** The text of the label without definition. */
    static final String NO_DEFINITION = "No object file or object kind";

    /** The labels shown: the keys of the files, then the ids. */
    private final DefaultListModel<String> model = new DefaultListModel<>();
    /** The list. */
    private final JList<String> list = new JList<>(model);
    /** The label above the list. */
    private final JLabel label = new JLabel(NO_DEFINITION);
    /** The palette: the list under its label. */
    private final JScrollPane scroll = new JScrollPane(list);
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
        list.setToolTipText("The definition the tool Place places");
        scroll.setColumnHeaderView(label);
    }

    /**
     * Shows the definitions offered: the selected one kept by its label, else the first one selected.
     *
     * @param files The keys of the object files, in the resources of the level file.
     * @param ids The registry ids of the object kinds.
     */
    void show(List<String> files, List<String> ids)
    {
        final String kept = list.getSelectedValue();
        model.clear();
        definitions.clear();
        for (int i = 0; i < files.size(); i++)
        {
            model.addElement(files.get(i));
            definitions.add(new LevelObject(new ResourceKey(files.get(i)), null, null, 0.0, 0.0, null));
        }
        for (int i = 0; i < ids.size(); i++)
        {
            model.addElement(ids.get(i));
            definitions.add(new LevelObject(null, ids.get(i), null, 0.0, 0.0, null));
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
        return scroll;
    }
}
