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
package com.b3dgs.lionengine.ui.file;

import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Widget;

/**
 * A page of a file of pages.
 *
 * @param id The id, unique in the file.
 * @param axis The axis of the focus.
 * @param wrap {@code true} if the focus wraps.
 * @param overlay {@code true} if the page under this one stays drawn.
 * @param frame The panel under the widgets, {@code null} for none.
 * @param layout How the widgets are placed, {@code null} for each by its bounds.
 * @param widgets The widgets, in order.
 */
record PageEntry(String id,
                 Page.Axis axis,
                 boolean wrap,
                 boolean overlay,
                 PageBox frame,
                 PageLayout layout,
                 List<WidgetEntry> widgets)
{
    /**
     * Gives a page what this entry holds.
     *
     * @param page The page, empty.
     * @param pages The pages being created, receiving the widgets.
     * @throws IllegalArgumentException If the game does not give what a widget needs, a widget has an id already on
     *             the screen, or one is too narrow for the theme.
     */
    void fill(Page page, PagesBuilder pages)
    {
        page.setAxis(axis);
        page.setWrap(wrap);
        page.setOverlay(overlay);
        frame(page);
        for (final WidgetEntry entry : widgets)
        {
            final Widget widget = entry.create(pages);
            page.add(widget);
            pages.add(widget);
        }
        if (layout != null)
        {
            layout.apply(page);
        }
        for (final WidgetEntry entry : widgets)
        {
            for (final Map.Entry<Direction, String> link : entry.links().entrySet())
            {
                page.link(pages.getWidget(entry.id()), link.getKey(), pages.getWidget(link.getValue()));
            }
        }
    }

    /**
     * Gives a page the panel under its widgets, or removes it.
     *
     * @param page The page.
     */
    void frame(Page page)
    {
        if (frame == null)
        {
            page.removeFrame();
        }
        else
        {
            page.setFrame(frame.x(), frame.y(), frame.width(), frame.height());
        }
    }
}
