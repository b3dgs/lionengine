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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.CustomWidget;
import com.b3dgs.lionengine.ui.Gauge;
import com.b3dgs.lionengine.ui.Icon;
import com.b3dgs.lionengine.ui.ImageButton;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.Page;

/**
 * Reads the kind of a widget of a file of pages, with what this kind only has.
 */
final class WidgetKinds
{
    /**
     * Reads the kind of a widget.
     *
     * @param widget The object of the widget.
     * @param reader The reader of the file.
     * @return What creates the widget.
     */
    static WidgetMaker read(Configuration widget, PagesReader reader)
    {
        final int index = WidgetSchema.KIND.read(widget);
        final WidgetMaker maker;
        if (index < 0)
        {
            maker = (id, label, pages) -> new Label(id, label);
        }
        else
        {
            final Parameter<?> member = WidgetSchema.KIND.getMembers(index).get(0);
            final Configuration kind = (Configuration) member.read(widget);
            maker = read(member, kind, reader);
        }
        return maker;
    }

    /**
     * Reads a kind.
     *
     * @param member The member of the widget that has it.
     * @param kind Its object.
     * @param reader The reader of the file.
     * @return What creates the widget.
     */
    private static WidgetMaker read(Parameter<?> member, Configuration kind, PagesReader reader)
    {
        final WidgetMaker maker;
        if (member == WidgetSchema.BUTTON)
        {
            maker = readButton(kind, reader);
        }
        else if (member == WidgetSchema.IMAGE_BUTTON)
        {
            maker = readImageButton(kind, reader);
        }
        else if (member == WidgetSchema.GAUGE)
        {
            maker = readGauge(kind);
        }
        else if (member == WidgetSchema.LIST)
        {
            maker = readList(kind);
        }
        else if (member == WidgetSchema.CUSTOM)
        {
            maker = WidgetKinds::createCustom;
        }
        else
        {
            maker = ValueKinds.read(member, kind);
        }
        return maker;
    }

    /**
     * Reads the page a button opens.
     *
     * @param kind The object of the button.
     * @param parameter The member that names it.
     * @param reader The reader of the file.
     * @return The id of the page, {@code null} for none.
     */
    private static String readPage(Configuration kind, Parameter<String> parameter, PagesReader reader)
    {
        final String page = parameter.read(kind);
        reader.checkPage(kind, parameter.getName(), page);
        return page;
    }

    /**
     * Reads a button.
     *
     * @param kind Its object.
     * @param reader The reader of the file.
     * @return What creates it.
     */
    private static WidgetMaker readButton(Configuration kind, PagesReader reader)
    {
        final String target = readPage(kind, WidgetKindSchema.BUTTON_PAGE, reader);
        return (id, label, pages) ->
        {
            final Page page = pages.getPage(target);
            return page == null ? new Button(id, label) : new Button(id, label, page);
        };
    }

    /**
     * Reads an image button.
     *
     * @param kind Its object.
     * @param reader The reader of the file.
     * @return What creates it.
     */
    private static WidgetMaker readImageButton(Configuration kind, PagesReader reader)
    {
        final String target = readPage(kind, WidgetKindSchema.IMAGE_PAGE, reader);
        final String hint = WidgetKindSchema.IMAGE_HINT.read(kind);
        final Icon icon = readIcon(WidgetKindSchema.IMAGE_ICON.read(kind));
        return (id, label, pages) ->
        {
            final Page page = pages.getPage(target);
            final ImageButton button = page == null ? new ImageButton(id, label) : new ImageButton(id, label, page);
            button.setHint(pages.getContent().toText(hint));
            if (icon != null)
            {
                button.setIcon(icon);
            }
            return button;
        };
    }

    /**
     * Reads an icon.
     *
     * @param entry Its object, {@code null} for none.
     * @return The icon, {@code null} for none.
     */
    private static Icon readIcon(Configuration entry)
    {
        Icon icon = null;
        if (entry != null)
        {
            icon = new Icon(ResourceKey.read(entry, WidgetKindSchema.ICON_IMAGE),
                            WidgetKindSchema.ICON_X.readInt(entry),
                            WidgetKindSchema.ICON_Y.readInt(entry),
                            WidgetKindSchema.ICON_WIDTH.readInt(entry),
                            WidgetKindSchema.ICON_HEIGHT.readInt(entry));
        }
        return icon;
    }

    /**
     * Reads a gauge.
     *
     * @param kind Its object.
     * @return What creates it.
     */
    private static WidgetMaker readGauge(Configuration kind)
    {
        final Integer color = WidgetKindSchema.GAUGE_COLOR.read(kind);
        return (id, label, pages) ->
        {
            final Gauge gauge = new Gauge(id, label);
            gauge.setColor(color == null ? Gauge.THEME_COLOR : color.intValue());
            return gauge;
        };
    }

    /**
     * Reads a list.
     *
     * @param kind Its object.
     * @return What creates it.
     */
    private static WidgetMaker readList(Configuration kind)
    {
        final int height = WidgetKindSchema.LIST_ROW.readInt(kind);
        final boolean bar = WidgetKindSchema.LIST_BAR.readBoolean(kind);
        return (id, label, pages) ->
        {
            final ListBox list = new ListBox(id, pages.getContent().getRows(id), height);
            list.setScrollBar(bar);
            return list;
        };
    }

    /**
     * Gives the widget of the game.
     *
     * @param id The id of the widget.
     * @param label The label.
     * @param pages The pages being created.
     * @return The widget of the game.
     * @throws IllegalArgumentException If the game gives none.
     */
    private static CustomWidget createCustom(String id, String label, PagesBuilder pages)
    {
        final CustomWidget widget = pages.getContent().getWidget(id);
        widget.setLabel(label);
        return widget;
    }

    /**
     * Private constructor.
     */
    private WidgetKinds()
    {
        throw new UnsupportedOperationException();
    }
}
