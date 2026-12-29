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
import java.awt.CardLayout;
import java.io.File;

import javax.swing.JComponent;
import javax.swing.JPanel;

import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;

/**
 * The left side of a page tab: the inspector of the file, or the one of the widget selected.
 */
final class WidgetInspector
{
    /** The card of the file. */
    private static final String CARD_FILE = "file";
    /** The card of the widget. */
    private static final String CARD_WIDGET = "widget";

    /** The inspector of the file. */
    private final JComponent whole;
    /** The workspace the document is opened in. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** The cards. */
    private final CardLayout cards = new CardLayout();
    /** The component. */
    private final JPanel component = new JPanel(cards);
    /** The holder of the inspector of the widget. */
    private final JPanel holder = new JPanel(new BorderLayout());
    /** The inspector of the widget, {@code null} for none. */
    private InspectorPanel panel;
    /** The pointer of the widget. */
    private JsonPointer shown;
    /** The title of the inspector. */
    private String title;

    /**
     * Creates the inspector.
     *
     * @param whole The inspector of the file.
     * @param workspace The workspace the document is opened in.
     * @param file The file of the document.
     */
    WidgetInspector(JComponent whole, Workspace workspace, File file)
    {
        super();

        this.whole = whole;
        this.workspace = workspace;
        this.file = file;
        component.add(whole, CARD_FILE);
        component.add(holder, CARD_WIDGET);
    }

    /**
     * Shows a widget, or the file.
     *
     * @param pointer The pointer of the widget, {@code null} for the file.
     * @param id The id of the widget, {@code null} for the file.
     */
    void show(JsonPointer pointer, String id)
    {
        if (pointer == null)
        {
            panel = null;
            holder.removeAll();
        }
        else if (panel != null && pointer.equals(shown) && id.equals(title))
        {
            panel.refresh();
        }
        else
        {
            panel = InspectorPanel.of(whole).open(InspectorModel.ofElement(workspace, file, pointer), id);
            holder.removeAll();
            holder.add(panel.getComponent());
            holder.revalidate();
        }
        shown = pointer;
        title = id;
        cards.show(component, pointer == null ? CARD_FILE : CARD_WIDGET);
    }

    /**
     * Returns the inspector of the widget.
     *
     * @return The inspector, {@code null} for none.
     */
    InspectorPanel getPanel()
    {
        return panel;
    }

    /**
     * Returns the component.
     *
     * @return The inspector shown.
     */
    JComponent getComponent()
    {
        return component;
    }
}
