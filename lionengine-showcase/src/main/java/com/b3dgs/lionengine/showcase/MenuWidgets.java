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
package com.b3dgs.lionengine.showcase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.ChoiceValues;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages of a menu as {@code ui} widgets: one widget per {@link MenuRow} of each page, placed in rows, shown from
 * the settings at each update (REQ-UI-001 to REQ-UI-005, ADR-0225).
 *
 * <p>
 * An action or a key row is a button, a value row a choice whose value the game keeps and steps itself
 * ({@link ChoiceValues#UNCOUNTED}), its text read from the game at each frame; a row the platform does not offer is a
 * hidden widget, one that does not apply a disabled widget, and the rows are placed again when one appears or goes.
 * Every widget is made once, at the creation. The pages are told apart by their rank, which a game that names its pages
 * in an enumeration takes from the ordinal. Shared by the games of the showcase; runtime thread only.
 * </p>
 *
 * @param <G> The type of the game.
 * @param <O> The type of the rows.
 * @since 11.0.0
 */
public final class MenuWidgets<G, O extends MenuRow<G>>
{
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";

    /** The game. */
    private final G game;
    /** The rows of each page. */
    private final List<List<O>> rows;
    /** The top of the first row, in pixels. */
    private final int top;
    /** The pages of the screen, in the order of the pages of the menu. */
    private final Page[] screens;
    /** The widgets of each page, in the order of its rows. */
    private final Widget[][] widgets;
    /** The row of each widget. */
    private final Map<Widget, O> byWidget = new HashMap<>();

    /**
     * Returns the rows of each page as lists.
     *
     * @param <O> The type of the rows.
     * @param rows The rows of each page.
     * @return The same rows, in the same order.
     */
    private static <O> List<List<O>> asLists(O[][] rows)
    {
        final List<List<O>> lists = new ArrayList<>(rows.length);
        for (final O[] page : rows)
        {
            lists.add(Arrays.asList(page));
        }
        return lists;
    }

    /**
     * Creates the pages on a screen, every row shown.
     *
     * @param game The game.
     * @param screen The screen of the menu.
     * @param layout Where the rows are put.
     * @param top The top of the first row, from {@link MenuLayout#getTop}.
     * @param rows The rows of each page, in their order on screen.
     * @param waiting Tells whether a key row waits for the next key pressed, to show {@code ...}.
     */
    public MenuWidgets(G game, UiScreen screen, MenuLayout layout, int top, O[][] rows, Predicate<O> waiting)
    {
        this(game, screen, layout, top, asLists(rows), waiting);
    }

    /**
     * Creates the pages on a screen, every row shown.
     *
     * @param game The game.
     * @param screen The screen of the menu.
     * @param layout Where the rows are put.
     * @param top The top of the first row, from {@link MenuLayout#getTop}.
     * @param rows The rows of each page, in their order on screen; the lists are kept, not copied.
     * @param waiting Tells whether a key row waits for the next key pressed, to show {@code ...}.
     */
    public MenuWidgets(G game,
                       UiScreen screen,
                       MenuLayout layout,
                       int top,
                       List<List<O>> rows,
                       Predicate<O> waiting)
    {
        super();

        this.game = game;
        this.top = top;
        this.rows = rows;
        screens = new Page[rows.size()];
        widgets = new Widget[rows.size()][];
        for (int page = 0; page < rows.size(); page++)
        {
            final List<O> list = rows.get(page);
            screens[page] = new Page(screen);
            widgets[page] = new Widget[list.size()];
            for (int i = 0; i < list.size(); i++)
            {
                final Widget widget = create(page + "." + i, list.get(i), waiting);
                if (list.get(i).isGapBefore())
                {
                    widget.setGapBefore(layout.row());
                }
                widgets[page][i] = widget;
                byWidget.put(widget, list.get(i));
                screens[page].add(widget);
            }
        }
        refresh();
        for (final Page page : screens)
        {
            page.column(layout.labelX(), top, layout.valueX() - layout.labelX(), layout.row(), 0);
        }
    }

    /**
     * Creates the widget of a row.
     *
     * @param id The id of the widget.
     * @param row The row.
     * @param waiting Tells whether a key row waits for the next key pressed.
     * @return The widget, with its label and its value read from the game at each frame.
     */
    private Widget create(String id, O row, Predicate<O> waiting)
    {
        final MenuText label = new MenuText(() -> row.getLabel(game));
        final Widget widget;
        if (row.hasValue())
        {
            widget = new Choice(id, label, new RowValue<>(game, row));
        }
        else
        {
            widget = new Button(id, label);
            if (row.isKey())
            {
                widget.setValueText(new MenuText(() -> waiting.test(row) ? WAITING : row.getValue(game)));
            }
        }
        return widget;
    }

    /**
     * Shows the game in the widgets: the rows the platform offers and those that apply.
     */
    public void refresh()
    {
        boolean moved = false;
        for (int page = 0; page < rows.size(); page++)
        {
            for (int i = 0; i < rows.get(page).size(); i++)
            {
                final Widget widget = widgets[page][i];
                final boolean offered = rows.get(page).get(i).isAvailable(game);
                moved |= widget.isVisible() != offered;
                widget.setVisible(offered);
                widget.setEnabled(rows.get(page).get(i).isActive(game));
            }
        }
        if (moved)
        {
            for (final Page page : screens)
            {
                page.layout();
            }
        }
    }

    /**
     * Returns the height of the rows shown on a page, the gaps above its rows included.
     *
     * @param page The page.
     * @return The height, in pixels: the rows shown and the gaps, each as high as a row.
     */
    public int getHeight(int page)
    {
        return getBottom(page) - top;
    }

    /**
     * Returns the bottom of the rows shown on a page, the gaps included.
     *
     * @param page The page.
     * @return The bottom of the last widget shown, in pixels; the top of the rows for none.
     */
    public int getBottom(int page)
    {
        int bottom = top;
        for (final Widget widget : widgets[page])
        {
            if (widget.isVisible())
            {
                bottom = Math.max(bottom, widget.getY() + widget.getHeight());
            }
        }
        return bottom;
    }

    /**
     * Opens a page with the choice on a row, or on the next one that applies.
     *
     * @param screen The screen of the menu.
     * @param page The rank of the page.
     * @param first The row to choose, a row of the page.
     */
    public void open(UiScreen screen, int page, O first)
    {
        screen.open(screens[page]);
        screens[page].setFocus(widgets[page][rows.get(page).indexOf(first)]);
    }

    /**
     * Returns the page of the screen of a page of the menu.
     *
     * @param page The rank of the page.
     * @return The page of the screen.
     */
    public Page get(int page)
    {
        return screens[page];
    }

    /**
     * Returns the rank of the page of the menu shown by the screen.
     *
     * @param shown The page of the screen on top.
     * @return The rank of the page, {@code -1} for none.
     */
    public int getIndex(Page shown)
    {
        int found = -1;
        for (int page = 0; page < screens.length; page++)
        {
            if (screens[page] == shown)
            {
                found = page;
            }
        }
        return found;
    }

    /**
     * Returns the row of a widget.
     *
     * @param widget The widget, {@code null} for none.
     * @return The row, {@code null} for none.
     */
    public O getOption(Widget widget)
    {
        return byWidget.get(widget);
    }

    /**
     * Returns the number of rows shown on a page.
     *
     * @param page The rank of the page.
     * @return The number of visible widgets.
     */
    public int size(int page)
    {
        int count = 0;
        for (final Widget widget : widgets[page])
        {
            if (widget.isVisible())
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns a row shown on a page.
     *
     * @param page The rank of the page.
     * @param index The rank of the row among those shown.
     * @return The widget, {@code null} past the last one.
     */
    public Widget get(int page, int index)
    {
        int rank = index;
        Widget found = null;
        for (final Widget widget : widgets[page])
        {
            if (widget.isVisible())
            {
                if (rank == 0)
                {
                    found = widget;
                }
                rank--;
            }
        }
        return found;
    }

    /**
     * The value of a row, kept and stepped by the game.
     *
     * @param <G> The type of the game.
     * @param game The game.
     * @param row The row.
     */
    private record RowValue<G>(G game, MenuRow<G> row) implements ChoiceValues
    {
        @Override
        public int size()
        {
            return UNCOUNTED;
        }

        @Override
        public void get(int index, StringBuilder builder)
        {
            builder.append(row.getValue(game));
        }
    }
}
