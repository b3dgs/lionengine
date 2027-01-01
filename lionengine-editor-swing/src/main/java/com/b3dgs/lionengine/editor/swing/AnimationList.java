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

import java.util.Collections;
import java.util.List;

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.view.SheetPreview;

/**
 * The list of the animations of the sheet tab (object-editors.md, "The sheet tab", ADR-0374): the names of the
 * animations of the sheet of the preview, in the order of the file; selecting one gives it to the preview, which plays
 * it and whose overlay marks its frames. Adding, removing and renaming an animation are those of the map rows of the
 * inspector. Thread: the Swing event thread.
 */
final class AnimationList
{
    /** The name of the list. */
    static final String NAME_ANIMATIONS = "animations";

    /** The scene of the preview. */
    private final SheetPreview preview;
    /** The names of the animations. */
    private final DefaultListModel<String> names = new DefaultListModel<>();
    /** The list. */
    private final JList<String> list = new JList<>(names);
    /** The list under its title. */
    private final JComponent panel = Panes.stack(Panes.line(new JLabel("Animations"), Panes.bar()),
                                                 Panes.scroll(list),
                                                 null);
    /** {@code true} while the list is filled, its selection not given to the preview. */
    private boolean filling;

    /**
     * Creates the list of the animations of a preview; {@link #bind()} binds its selection.
     *
     * @param preview The scene of the preview (never {@code null}).
     */
    AnimationList(SheetPreview preview)
    {
        super();
        this.preview = preview;
        list.setName(NAME_ANIMATIONS);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        show();
    }

    /**
     * Binds the selection of the list to the preview.
     *
     * @return The list.
     */
    AnimationList bind()
    {
        list.addListSelectionListener(event ->
        {
            final String name = list.getSelectedValue();
            if (!filling && !event.getValueIsAdjusting() && name != null)
            {
                select(name);
            }
        });
        return this;
    }

    /**
     * Selects an animation: the preview plays it from its first frame.
     *
     * @param name The name of an animation of the sheet.
     * @throws IllegalArgumentException If the sheet has no animation of this name.
     */
    void select(String name)
    {
        preview.selectAnimation(name);
        show();
    }

    /**
     * Shows the animations of the sheet of the preview, the selected one selected.
     */
    void show()
    {
        filling = true;
        final List<String> shown = preview.getAnimationNames();
        if (!shown.equals(Collections.list(names.elements())))
        {
            names.clear();
            names.addAll(shown);
        }
        list.setSelectedValue(preview.getSelectedAnimation(), true);
        filling = false;
    }

    /**
     * Returns the list.
     *
     * @return The list, its selection the animation of the preview.
     */
    JList<String> getList()
    {
        return list;
    }

    /**
     * Returns the component of the list.
     *
     * @return The list in its scroll pane.
     */
    JComponent getComponent()
    {
        return panel;
    }
}
