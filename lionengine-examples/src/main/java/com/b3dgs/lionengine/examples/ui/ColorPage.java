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
package com.b3dgs.lionengine.examples.ui;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.ChoiceValues;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The page of {@link CustomWidgetExample}: the palettes the game owns, which are the values of a {@link Choice}, the
 * color squares under it, and the listener that gives the colors of the palette chosen to the squares (REQ-UI-005,
 * ADR-0467).
 */
final class ColorPage implements ChoiceValues, UiListener
{
    /** The palettes. */
    private static final List<Palette> PALETTES = List.of(new Palette("FIRE", 0xFFC02020, 0xFFE08020, 0xFFF0D040),
                                                          new Palette("SEA", 0xFF104060, 0xFF2080A0, 0xFF80D0C0));

    /** The squares. */
    private final ColorSwatches swatches = new ColorSwatches(CustomWidgetExample.COLOR, "COLOR");
    /** What was heard. */
    private final List<String> events = new ArrayList<>();

    /**
     * Creates the values, the squares in the first palette.
     */
    ColorPage()
    {
        super();

        swatches.setColors(PALETTES.get(0).colors);
        swatches.setGapBefore(CustomWidgetExample.GAP);
    }

    /**
     * Creates the page.
     *
     * @param screen The screen.
     * @return The page, to open.
     */
    Page createPage(UiScreen screen)
    {
        final Page page = new Page(screen);
        page.add(new Choice(CustomWidgetExample.PALETTE, "PALETTE", this));
        page.add(swatches);
        page.column(CustomWidgetExample.LEFT,
                    CustomWidgetExample.TOP,
                    CustomWidgetExample.WIDTH,
                    CustomWidgetExample.HEIGHT,
                    0);
        return page;
    }

    /**
     * Returns the squares.
     *
     * @return The widget.
     */
    ColorSwatches getSwatches()
    {
        return swatches;
    }

    /**
     * Returns what the listener heard.
     *
     * @return The events, in order.
     */
    List<String> getEvents()
    {
        return List.copyOf(events);
    }

    /**
     * Records an event.
     *
     * @param widget The widget.
     * @param value The value heard.
     */
    private void add(Widget widget, Object value)
    {
        events.add(widget.getId() + " " + value);
    }

    @Override
    public int size()
    {
        return PALETTES.size();
    }

    @Override
    public void get(int index, StringBuilder builder)
    {
        builder.append(PALETTES.get(index).name);
    }

    @Override
    public void onStepped(Widget widget, int direction)
    {
        final Palette palette = PALETTES.get(((Choice) widget).getIndex());
        swatches.setColors(palette.colors);
        add(widget, palette.name);
        add(widget, Integer.valueOf(direction));
    }

    @Override
    public void onChanged(Widget widget)
    {
        add(widget, Integer.valueOf(swatches.getChosen()));
    }

    /**
     * A palette.
     */
    private static final class Palette
    {
        /** The name shown. */
        private final String name;
        /** The colors, packed {@code 0xAARRGGBB}. */
        private final int[] colors;

        /**
         * Creates a palette.
         *
         * @param name The name shown.
         * @param colors The colors, packed {@code 0xAARRGGBB}.
         */
        Palette(String name, int... colors)
        {
            this.name = name;
            this.colors = colors;
        }
    }
}
