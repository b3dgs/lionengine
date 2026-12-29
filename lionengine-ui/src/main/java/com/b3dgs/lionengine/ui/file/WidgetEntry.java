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

import java.util.Map;

import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Widget;

/**
 * A widget of a file of pages.
 *
 * @param id The id, unique in the file.
 * @param label The label, a key when it starts with {@value PagesContent#KEY_PREFIX}.
 * @param bounds The place, {@code null} in a page that places its widgets.
 * @param tooltip The tooltip, empty for none.
 * @param shortcut The input code that activates it, {@link Widget#NO_SHORTCUT} for none.
 * @param enabled {@code true} if it may be used at first.
 * @param visible {@code true} if it is shown at first.
 * @param gapBefore The space before it in a column or a row, in pixels.
 * @param links The ids of the widgets that take the focus, by direction.
 * @param maker Creates the widget.
 */
record WidgetEntry(String id,
                   String label,
                   PageBox bounds,
                   String tooltip,
                   int shortcut,
                   boolean enabled,
                   boolean visible,
                   int gapBefore,
                   Map<Direction, String> links,
                   WidgetMaker maker)
{
    /**
     * Creates the widget.
     *
     * @param pages The pages being created.
     * @return A new widget, in no page, its links not made.
     * @throws IllegalArgumentException If the game does not give what the widget needs.
     */
    Widget create(PagesBuilder pages)
    {
        final PagesContent content = pages.getContent();
        final Widget widget = maker.create(id, content.toText(label), pages);
        widget.setTooltip(content.toText(tooltip));
        widget.setShortcut(shortcut);
        widget.setEnabled(enabled);
        widget.setVisible(visible);
        widget.setGapBefore(gapBefore);
        if (bounds != null)
        {
            widget.setBounds(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        }
        return widget;
    }
}
