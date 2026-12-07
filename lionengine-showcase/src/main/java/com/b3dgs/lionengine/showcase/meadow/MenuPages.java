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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.showcase.MenuSteps;
import com.b3dgs.lionengine.showcase.MenuText;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages of the menu as {@code ui} widgets: one widget per option of each page, placed in rows, shown from the
 * settings at each update (REQ-UI-001 to REQ-UI-005, ADR-0225).
 *
 * <p>
 * An action or a key option is a button, a value option a stepped choice ({@link MenuSteps}) whose value is read from
 * the game at each frame; an option the platform does not offer is a hidden widget, one that does not apply a disabled
 * widget. Every widget is made once, at the creation of the pages.
 * </p>
 */
final class MenuPages
{
    /** Scale of the text of the options. */
    static final int SCALE = 2;
    /** Top of the text of the first option. */
    private static final int FIRST_Y = 104;
    /** Height of an option row. */
    private static final int ROW = 22;
    /** Left edge of the labels. */
    private static final int LABEL_X = 170;
    /** Right edge of the values. */
    private static final int VALUE_X = 470;
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";

    /** The game. */
    private final Game game;
    /** The options of each page. */
    private final Option[][] options;
    /** The pages of the screen, in the order of the pages of the menu. */
    private final com.b3dgs.lionengine.ui.Page[] screens;
    /** The widgets of each page, in the order of its options. */
    private final Widget[][] widgets;
    /** The option of each widget. */
    private final Map<Widget, Option> byWidget = new HashMap<>();

    /**
     * Creates the pages on a screen, every option shown.
     *
     * @param game The game.
     * @param screen The screen of the menu.
     * @param menu The menu, which tells the key being captured.
     * @param options The options of each page.
     */
    MenuPages(Game game, UiScreen screen, MenuScene menu, Option[][] options)
    {
        super();

        this.game = game;
        this.options = options;
        screens = new com.b3dgs.lionengine.ui.Page[options.length];
        widgets = new Widget[options.length][];
        for (int page = 0; page < options.length; page++)
        {
            screens[page] = new com.b3dgs.lionengine.ui.Page(screen);
            widgets[page] = new Widget[options[page].length];
            for (int i = 0; i < options[page].length; i++)
            {
                final Widget widget = create(page + "." + i, options[page][i], menu);
                widgets[page][i] = widget;
                byWidget.put(widget, options[page][i]);
                screens[page].add(widget);
            }
        }
        refresh();
        place();
    }

    /**
     * Creates the widget of an option.
     *
     * @param id The id of the widget.
     * @param option The option.
     * @param menu The menu.
     * @return The widget, with its label and its value read from the game at each frame.
     */
    private Widget create(String id, Option option, MenuScene menu)
    {
        final MenuText label = new MenuText(() -> game.getStrings().get(option.label()));
        final Widget widget;
        if (option.hasValue())
        {
            widget = MenuSteps.create(id, label, new MenuText(() -> option.value().apply(game)));
        }
        else
        {
            widget = new Button(id, label);
            if (option.isKey())
            {
                widget.setValueText(new MenuText(() -> menu.isWaiting(option)
                                                                             ? WAITING
                                                                             : game.getSettings()
                                                                                   .getKeys()
                                                                                   .getLabel(option.slot())));
            }
        }
        return widget;
    }

    /**
     * Shows the game in the widgets: the options the platform offers, those that apply, in rows.
     */
    void refresh()
    {
        boolean moved = false;
        for (int page = 0; page < options.length; page++)
        {
            for (int i = 0; i < options[page].length; i++)
            {
                final Widget widget = widgets[page][i];
                final boolean offered = options[page][i].offered().test(game);
                moved |= widget.isVisible() != offered;
                widget.setVisible(offered);
                widget.setEnabled(options[page][i].applies().test(game));
            }
        }
        if (moved)
        {
            place();
        }
    }

    /**
     * Places the visible widgets of each page, one row each, from the first row.
     */
    private void place()
    {
        final int top = FIRST_Y - MenuUi.textOffset(game.getAssets().getFont(), SCALE, ROW);
        for (final com.b3dgs.lionengine.ui.Page page : screens)
        {
            page.column(LABEL_X, top, VALUE_X - LABEL_X, ROW, 0);
        }
    }

    /**
     * Returns the page of the screen of a page of the menu.
     *
     * @param page The index of the page.
     * @return The page of the screen.
     */
    com.b3dgs.lionengine.ui.Page get(int page)
    {
        return screens[page];
    }

    /**
     * Returns the index of the page of the menu shown by the screen.
     *
     * @param shown The page of the screen on top.
     * @return The index of the page, {@code -1} for none.
     */
    int getIndex(com.b3dgs.lionengine.ui.Page shown)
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
     * Returns the option of a widget.
     *
     * @param widget The widget, {@code null} for none.
     * @return The option, {@code null} for none.
     */
    Option getOption(Widget widget)
    {
        return byWidget.get(widget);
    }

    /**
     * Returns the number of options shown on a page.
     *
     * @param page The index of the page.
     * @return The number of visible widgets.
     */
    int size(int page)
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
     * Returns an option shown on a page.
     *
     * @param page The index of the page.
     * @param index The rank of the option among those shown.
     * @return The widget.
     */
    Widget get(int page, int index)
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
}
