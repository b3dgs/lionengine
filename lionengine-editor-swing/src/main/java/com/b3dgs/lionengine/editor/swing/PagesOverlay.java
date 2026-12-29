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

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.plaf.LayerUI;

import com.b3dgs.lionengine.editor.view.PagesPreview;
import com.b3dgs.lionengine.editor.view.page.PageArea;

/**
 * What the page tab draws over the view: the outline of each widget, hidden ones included, and the handles of the one
 * selected.
 */
@SuppressWarnings("serial")
final class PagesOverlay extends LayerUI<ViewPanel>
{
    /** Color of the outline of a widget. */
    static final Color OUTLINE = new Color(0xFF, 0xFF, 0xFF, 0x60);
    /** Color of the widget selected. */
    static final Color SELECTED = new Color(0xFF, 0xA0, 0x20);
    /** Side of a handle, in pixels. */
    private static final int HANDLE = 6;

    /** The view. */
    private final transient PagesPreview preview;
    /** The selection. */
    private final transient PageCanvas canvas;
    /** {@code true} to draw the outlines of the widgets not selected. */
    private boolean outlined = true;

    /**
     * Creates the overlay.
     *
     * @param preview The view.
     * @param canvas The selection.
     */
    PagesOverlay(PagesPreview preview, PageCanvas canvas)
    {
        super();

        this.preview = preview;
        this.canvas = canvas;
    }

    /**
     * Returns the component that draws this over a view.
     *
     * @param view The view.
     * @return The component.
     */
    JComponent over(ViewPanel view)
    {
        return new JLayer<>(view, this);
    }

    /**
     * Shows or hides the outlines of the widgets not selected.
     *
     * @param shown {@code true} to show them.
     */
    void setOutlined(boolean shown)
    {
        outlined = shown;
    }

    /**
     * Returns the rectangle of a widget over a view.
     *
     * @param view The view.
     * @param widget The index of the widget.
     * @return The rectangle, in pixels of the view.
     */
    Rectangle getBounds(ViewPanel view, int widget)
    {
        final PageArea area = canvas.getArea(widget);
        final int x = view.toComponentX(area.x());
        final int y = view.toComponentY(area.y());
        return new Rectangle(x,
                             y,
                             view.toComponentX((double) area.x() + area.width()) - x,
                             view.toComponentY((double) area.y() + area.height()) - y);
    }

    @Override
    public void paint(Graphics graphics, JComponent component)
    {
        super.paint(graphics, component);

        final ViewPanel view = (ViewPanel) ((JLayer<?>) component).getView();
        final Graphics2D g = (Graphics2D) graphics.create();
        try
        {
            final int selection = canvas.getSelection();
            final int count = outlined ? preview.getWidgets().size() : 0;
            g.setColor(OUTLINE);
            for (int i = 0; i < count; i++)
            {
                final Rectangle bounds = getBounds(view, i);
                g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
            }
            if (selection >= 0 && selection < preview.getWidgets().size())
            {
                paintSelected(g, getBounds(view, selection));
            }
        }
        finally
        {
            g.dispose();
        }
    }

    /**
     * Draws the outline and the handles of the widget selected.
     *
     * @param g Where to draw.
     * @param bounds Its rectangle.
     */
    private static void paintSelected(Graphics2D g, Rectangle bounds)
    {
        g.setColor(SELECTED);
        g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
        for (int row = 0; row <= 2; row++)
        {
            for (int column = 0; column <= 2; column++)
            {
                if (row != 1 || column != 1)
                {
                    g.fillRect(bounds.x + bounds.width * column / 2 - HANDLE / 2,
                               bounds.y + bounds.height * row / 2 - HANDLE / 2,
                               HANDLE,
                               HANDLE);
                }
            }
        }
    }
}
