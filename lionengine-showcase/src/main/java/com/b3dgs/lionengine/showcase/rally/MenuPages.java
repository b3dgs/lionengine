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
package com.b3dgs.lionengine.showcase.rally;

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.showcase.MenuSteps;
import com.b3dgs.lionengine.showcase.MenuText;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The pages of the menu as {@code ui} widgets: one widget per option of each {@link Page}, placed in rows, shown from
 * the settings at each update (REQ-UI-001 to REQ-UI-005, ADR-0225).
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
    private static final int FIRST_Y = 80;
    /** Height of an option row. */
    private static final int ROW = 23;
    /** Left edge of the labels. */
    private static final int LABEL_X = 136;
    /** Right edge of the values. */
    private static final int VALUE_X = 504;
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";
    /** The pages, by ordinal. */
    private static final Page[] PAGES = Page.values();

    /** The game. */
    private final Game game;
    /** The pages of the screen, by the ordinal of their {@link Page}. */
    private final com.b3dgs.lionengine.ui.Page[] screens = new com.b3dgs.lionengine.ui.Page[PAGES.length];
    /** The widgets of each page, in the order of its options. */
    private final Widget[][] widgets = new Widget[PAGES.length][];
    /** The option of each widget. */
    private final Map<Widget, MenuOption> options = new HashMap<>();

    /**
     * Creates the pages on a screen, every option shown.
     *
     * @param game The game.
     * @param screen The screen of the menu.
     * @param menu The menu, which reads the key being captured.
     */
    MenuPages(Game game, UiScreen screen, MenuScene menu)
    {
        super();

        this.game = game;
        for (final Page page : PAGES)
        {
            final MenuOption[] all = page.getAll();
            final int index = page.ordinal();
            screens[index] = new com.b3dgs.lionengine.ui.Page(screen);
            widgets[index] = new Widget[all.length];
            for (int i = 0; i < all.length; i++)
            {
                final Widget widget = create(page, all[i], menu);
                widgets[index][i] = widget;
                options.put(widget, all[i]);
                screens[index].add(widget);
            }
        }
        refresh();
        place();
    }

    /**
     * Creates the widget of an option.
     *
     * @param page The page.
     * @param option The option.
     * @param menu The menu.
     * @return The widget, with its label and its value read from the game at each frame.
     */
    private Widget create(Page page, MenuOption option, MenuScene menu)
    {
        final String id = page.name() + '.' + option.name();
        final MenuText label = new MenuText(() -> option.getLabel(game));
        final Widget widget;
        if (option.hasValue())
        {
            widget = MenuSteps.create(id, label, new MenuText(() -> option.getValue(game)));
        }
        else
        {
            widget = new Button(id, label);
            if (option.isKey())
            {
                widget.setValueText(new MenuText(() -> menu.isWaiting(option) ? WAITING : option.getValue(game)));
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
        for (final Page page : PAGES)
        {
            final MenuOption[] all = page.getAll();
            final Widget[] row = widgets[page.ordinal()];
            for (int i = 0; i < all.length; i++)
            {
                final boolean offered = all[i].isAvailable(game);
                moved |= row[i].isVisible() != offered;
                row[i].setVisible(offered);
                row[i].setEnabled(all[i].isActive(game));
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
     * Opens the main page with the choice on its first option that is not before {@code first}: the widgets before it
     * are disabled while the page takes its focus.
     *
     * @param screen The screen of the menu.
     * @param first The option to choose.
     */
    void openMain(UiScreen screen, MenuOption first)
    {
        final MenuOption[] all = Page.MAIN.getAll();
        final Widget[] row = widgets[Page.MAIN.ordinal()];
        for (int i = 0; i < all.length && all[i] != first; i++)
        {
            row[i].setEnabled(false);
        }
        screen.open(screens[Page.MAIN.ordinal()]);
        refresh();
    }

    /**
     * Returns the page of the screen of a page of the menu.
     *
     * @param page The page.
     * @return The page of the screen.
     */
    com.b3dgs.lionengine.ui.Page get(Page page)
    {
        return screens[page.ordinal()];
    }

    /**
     * Returns the page of the menu shown by the screen.
     *
     * @param shown The page of the screen on top.
     * @return The page, {@code null} for none.
     */
    Page getPage(com.b3dgs.lionengine.ui.Page shown)
    {
        Page found = null;
        for (final Page page : PAGES)
        {
            if (screens[page.ordinal()] == shown)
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
    MenuOption getOption(Widget widget)
    {
        return options.get(widget);
    }

    /**
     * Returns the number of options shown on a page.
     *
     * @param page The page.
     * @return The number of visible widgets.
     */
    int size(Page page)
    {
        int count = 0;
        for (final Widget widget : widgets[page.ordinal()])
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
     * @param page The page.
     * @param index The rank of the option among those shown.
     * @return The widget.
     */
    Widget get(Page page, int index)
    {
        int rank = index;
        Widget found = null;
        for (final Widget widget : widgets[page.ordinal()])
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
