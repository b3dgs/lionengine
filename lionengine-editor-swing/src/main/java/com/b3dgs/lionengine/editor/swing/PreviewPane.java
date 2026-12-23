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

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;

/**
 * The content of a tab with a preview, the same for each format (ADR-0480): the inspector of the document at the left;
 * beside it the view of the engine, under its controls, with a list at its left when the format has one, over the line
 * of the refusals. Thread: the Swing event thread.
 */
final class PreviewPane
{
    /** The name of the view. */
    static final String NAME_VIEW = "view";
    /** The width of the inspector when the tab opens, in pixels. */
    private static final int INSPECTOR_WIDTH = 420;
    /** The part of the width added to the window that goes to the inspector. */
    private static final double RESIZE_WEIGHT = 0.3;

    /** The inspector of the document. */
    private final JComponent inspector;
    /** The view. */
    private final ViewPanel view;
    /** The line of the refusals. */
    private final RefusalLine refusal = new RefusalLine(RefusalLine.NAME);
    /** The side of the view. */
    private final JPanel side = new JPanel(new BorderLayout());
    /** The content of the tab. */
    private final JSplitPane split;

    /**
     * Creates the content, the inspector alone at the left.
     *
     * @param name The name of the content.
     * @param inspector The inspector of the document (never {@code null}).
     * @param view The view (never {@code null}).
     */
    PreviewPane(String name, JComponent inspector, ViewPanel view)
    {
        this(name, inspector, inspector, view, view);
    }

    /**
     * Creates the content.
     *
     * @param name The name of the content.
     * @param left The left side, which holds the inspector (never {@code null}).
     * @param inspector The inspector of the document (never {@code null}).
     * @param view The view (never {@code null}).
     * @param center The component that shows the view: the view, or what holds it, such as its overlay (never
     *            {@code null}).
     */
    PreviewPane(String name, JComponent left, JComponent inspector, ViewPanel view, JComponent center)
    {
        super();

        this.inspector = inspector;
        this.view = view;
        view.setName(NAME_VIEW);
        side.add(center, BorderLayout.CENTER);
        side.add(refusal.getLabel(), BorderLayout.SOUTH);
        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, side);
        split.setName(name);
        split.setResizeWeight(RESIZE_WEIGHT);
        split.setDividerLocation(INSPECTOR_WIDTH);
    }

    /**
     * Shows the controls above the view.
     *
     * @param controls The controls.
     * @return This content.
     */
    PreviewPane withControls(JComponent controls)
    {
        side.add(controls, BorderLayout.NORTH);
        return this;
    }

    /**
     * Shows a list at the left of the view.
     *
     * @param list The list.
     * @return This content.
     */
    PreviewPane withList(JComponent list)
    {
        side.add(list, BorderLayout.WEST);
        return this;
    }

    /**
     * Shows a component that holds the line of the refusals in its place.
     *
     * @param foot The component.
     * @return This content.
     */
    PreviewPane withFoot(JComponent foot)
    {
        side.add(foot, BorderLayout.SOUTH);
        return this;
    }

    /**
     * Returns the inspector.
     *
     * @return The inspector of the document.
     */
    JComponent getInspector()
    {
        return inspector;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    ViewPanel getView()
    {
        return view;
    }

    /**
     * Returns the line of the refusals.
     *
     * @return The line.
     */
    RefusalLine getRefusal()
    {
        return refusal;
    }

    /**
     * Returns the content of the tab.
     *
     * @return The split of the inspector and the view.
     */
    JComponent getComponent()
    {
        return split;
    }
}
