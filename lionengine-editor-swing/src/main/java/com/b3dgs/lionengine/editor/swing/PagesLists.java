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
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import com.b3dgs.lionengine.editor.view.PagesPreview;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The lists of a page tab: the pages of the file, and the widgets of the one shown, which selects one that is hidden or
 * under another.
 */
final class PagesLists
{
    /** Name of the list of the pages. */
    static final String NAME_PAGES = "pages";
    /** Name of the list of the widgets. */
    static final String NAME_WIDGETS = "widgets";
    /** Name of the button that adds a page. */
    static final String NAME_ADD = "addPage";
    /** Name of the button that removes a page. */
    static final String NAME_REMOVE = "removePage";
    /** The width of the lists. */
    private static final int WIDTH = 140;

    /**
     * Creates a list.
     *
     * @param name The name of the component.
     * @return The list.
     */
    private static JList<String> createList(String name)
    {
        final JList<String> list = new JList<>(new DefaultListModel<>());
        list.setName(name);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        return list;
    }

    /**
     * Fills a list, kept when it holds the same names.
     *
     * @param list The list.
     * @param names The names.
     * @param selected The index of the name selected, negative for none.
     */
    private static void fill(JList<String> list, List<String> names, int selected)
    {
        final DefaultListModel<String> model = (DefaultListModel<String>) list.getModel();
        final List<String> shown = new ArrayList<>();
        for (int i = 0; i < model.size(); i++)
        {
            shown.add(model.get(i));
        }
        if (!shown.equals(names))
        {
            model.clear();
            model.addAll(names);
        }
        if (selected < 0)
        {
            list.clearSelection();
        }
        else
        {
            list.setSelectedIndex(selected);
            list.ensureIndexIsVisible(selected);
        }
    }

    /** The view. */
    private final PagesPreview preview;
    /** The selection. */
    private final PageCanvas canvas;
    /** The pages. */
    private final JList<String> pages = createList(NAME_PAGES);
    /** The widgets. */
    private final JList<String> widgets = createList(NAME_WIDGETS);
    /** The lists and their buttons. */
    private final JPanel component = new JPanel(new GridLayout(0, 1));
    /** {@code true} while the lists are filled. */
    private boolean filling;

    /**
     * Creates the lists.
     *
     * @param preview The view.
     * @param canvas The selection.
     */
    PagesLists(PagesPreview preview, PageCanvas canvas)
    {
        super();

        this.preview = preview;
        this.canvas = canvas;
    }

    /**
     * Fills the lists and binds them.
     *
     * @return These lists.
     */
    PagesLists bind()
    {
        final JButton add = ViewControls.button(NAME_ADD, "Add page");
        final JButton remove = ViewControls.button(NAME_REMOVE, "Remove");
        add.addActionListener(event -> canvas.addPage());
        remove.addActionListener(event -> canvas.removePage());
        final JPanel buttons = new JPanel(new WrapLayout());
        buttons.add(add);
        buttons.add(remove);
        final JPanel top = new JPanel(new BorderLayout());
        top.add(new JScrollPane(pages), BorderLayout.CENTER);
        top.add(buttons, BorderLayout.SOUTH);
        component.add(top);
        component.add(new JScrollPane(widgets));
        TabContents.fixWidth(component, WIDTH);
        bind(pages, canvas::selectPage);
        bind(widgets, canvas::select);
        show();
        return this;
    }

    /**
     * Shows the pages, the widgets and the selection as they are.
     */
    void show()
    {
        filling = true;
        final List<String> names = new ArrayList<>();
        for (final Widget widget : preview.getWidgets())
        {
            names.add(widget.getId());
        }
        fill(pages, preview.getPageIds(), preview.getPageIndex());
        fill(widgets, names, canvas.getSelection());
        filling = false;
    }

    /**
     * Returns the component.
     *
     * @return The lists and their buttons.
     */
    JComponent getComponent()
    {
        return component;
    }

    /**
     * Binds the selection of a list made by the user.
     *
     * @param list The list.
     * @param select Told the index selected.
     */
    private void bind(JList<String> list, IntConsumer select)
    {
        list.addListSelectionListener(event ->
        {
            final int index = list.getSelectedIndex();
            if (!filling && !event.getValueIsAdjusting() && index >= 0)
            {
                select.accept(index);
            }
        });
    }
}
