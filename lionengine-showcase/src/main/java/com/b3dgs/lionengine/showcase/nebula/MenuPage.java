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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.MenuSteps;
import com.b3dgs.lionengine.showcase.MenuText;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The page of the menu: one widget per {@link MenuEntry}, the settings they show and change, and the rows they take
 * (REQ-UI-001 to REQ-UI-005, ADR-0225).
 *
 * <p>
 * The labels and the stepped values read their text from the game at each frame, so a change of language shows at once.
 * The volumes and the shields are choices that wrap, the CRT and the rumble toggles, the screen mode, the resolution
 * and the language options the game steps through itself ({@link MenuSteps}); the CRT is a hidden widget on a platform
 * without it, the resolution a disabled one in a full window.
 * </p>
 */
final class MenuPage
{
    /** Scale of the text of the options. */
    static final int SCALE = 2;
    /** Top of the text of the first option. */
    private static final int FIRST_Y = 110;
    /** Height of an option row. */
    private static final int ROW = 24;
    /** Left edge of the labels. */
    private static final int LABEL_X = 210;
    /** Right edge of the values. */
    private static final int VALUE_X = 520;
    /** The entries, by ordinal. */
    private static final MenuEntry[] ENTRIES = MenuEntry.values();

    /** The game. */
    private final Game game;
    /** The page of the widgets. */
    private final Page page;
    /** The widgets, by the ordinal of their entry. */
    private final Widget[] widgets = new Widget[ENTRIES.length];

    /**
     * Creates the page on a screen and places its widgets, the CRT hidden.
     *
     * @param game The game.
     * @param screen The screen of the menu.
     */
    MenuPage(Game game, UiScreen screen)
    {
        super();

        this.game = game;
        page = new Page(screen);
        for (final MenuEntry entry : ENTRIES)
        {
            final Widget widget = create(entry);
            widgets[entry.ordinal()] = widget;
            page.add(widget);
        }
        widgets[MenuEntry.CRT.ordinal()].setVisible(false);
        place();
    }

    /**
     * Creates the widget of an entry.
     *
     * @param entry The entry.
     * @return The widget, with the text of its label read from the game at each frame.
     */
    private Widget create(MenuEntry entry)
    {
        final GameStrings strings = game.getStrings();
        final DisplayOptions display = game.getDisplay();
        final MenuText label = new MenuText(() -> strings.get(entry.getKey()));
        final String id = entry.getKey();
        return switch (entry)
        {
            case SHIELDS -> new Choice(id, label, volumes(1, Tuning.MAX_SHIELDS));
            case DISPLAY -> MenuSteps.create(id, label, new MenuText(() -> display.getScreenLabel(strings)));
            case RESOLUTION -> MenuSteps.create(id, label, new MenuText(() -> display.getResolutionLabel(strings)));
            case CRT, RUMBLE -> new Toggle(id,
                                           label,
                                           new MenuText(() -> strings.get(DisplayOptions.KEY_OFF)),
                                           new MenuText(() -> strings.get(DisplayOptions.KEY_ON)));
            case MUSIC, EFFECTS -> new Choice(id, label, volumes(0, Settings.MAX_VOLUME));
            case LANGUAGE -> MenuSteps.create(id, label, new MenuText(() -> strings.getLanguage().getLabel()));
            default -> new Button(id, label);
        };
    }

    /**
     * Returns the texts of the numbers of a range, as the menu writes them.
     *
     * @param first The first number.
     * @param last The last number.
     * @return The texts, one per number.
     */
    private static CharSequence[] volumes(int first, int last)
    {
        final CharSequence[] values = new CharSequence[last - first + 1];
        for (int i = 0; i < values.length; i++)
        {
            values[i] = Settings.label(first + i);
        }
        return values;
    }

    /**
     * Places the visible widgets, one row each, from the first row.
     */
    private void place()
    {
        final int top = FIRST_Y - MenuUi.textOffset(game.getAssets().getFont(), SCALE, ROW);
        page.column(LABEL_X, top, VALUE_X - LABEL_X, ROW, 0);
    }

    /**
     * Shows the settings and the display in the widgets: the values, the CRT where the platform offers it, the
     * resolution where it applies.
     */
    void refresh()
    {
        final Settings settings = game.getSettings();
        final DisplayOptions display = game.getDisplay();
        ((Choice) widgets[MenuEntry.SHIELDS.ordinal()]).setIndex(settings.getShields() - 1);
        ((Choice) widgets[MenuEntry.MUSIC.ordinal()]).setIndex(settings.getMusic());
        ((Choice) widgets[MenuEntry.EFFECTS.ordinal()]).setIndex(settings.getEffects());
        ((Toggle) widgets[MenuEntry.RUMBLE.ordinal()]).setOn(settings.isRumble());
        final Toggle crt = (Toggle) widgets[MenuEntry.CRT.ordinal()];
        crt.setOn(display.isCrtOn());
        widgets[MenuEntry.RESOLUTION.ordinal()].setEnabled(display.hasResolution());
        if (crt.isVisible() != display.hasCrt())
        {
            crt.setVisible(display.hasCrt());
            place();
        }
    }

    /**
     * Applies the new value of a widget the player changed to the settings and the display.
     *
     * @param widget The widget.
     * @return The entry changed.
     */
    MenuEntry change(Widget widget)
    {
        final MenuEntry entry = getEntry(widget);
        final Settings settings = game.getSettings();
        final DisplayOptions display = game.getDisplay();
        switch (entry)
        {
            case SHIELDS -> settings.setShields(((Choice) widget).getIndex() + 1);
            case DISPLAY -> display.cycleScreen(MenuSteps.take((Choice) widget));
            case RESOLUTION -> display.cycleResolution(MenuSteps.take((Choice) widget));
            case CRT -> display.toggleCrt();
            case MUSIC -> settings.setMusic(((Choice) widget).getIndex());
            case EFFECTS -> settings.setEffects(((Choice) widget).getIndex());
            case RUMBLE -> settings.toggleRumble();
            case LANGUAGE -> game.getStrings().cycle(MenuSteps.take((Choice) widget));
            default ->
            {
                // Play and quit have no value
            }
        }
        game.applyVolumes();
        game.applyRumble();
        refresh();
        return entry;
    }

    /**
     * Returns the entry of a widget of the page.
     *
     * @param widget The widget, {@code null} for none.
     * @return The entry, {@code null} for none.
     */
    MenuEntry getEntry(Widget widget)
    {
        MenuEntry found = null;
        for (int i = 0; i < widgets.length; i++)
        {
            if (widgets[i] == widget)
            {
                found = ENTRIES[i];
            }
        }
        return found;
    }

    /**
     * Returns the page.
     *
     * @return The page.
     */
    Page getPage()
    {
        return page;
    }

    /**
     * Returns the entry the focus is on.
     *
     * @return The entry, {@code null} if no option can be chosen.
     */
    MenuEntry getChosen()
    {
        return getEntry(page.getFocus());
    }

    /**
     * Returns the number of options shown.
     *
     * @return The number of visible widgets.
     */
    int size()
    {
        int count = 0;
        for (final Widget widget : widgets)
        {
            if (widget.isVisible())
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns an option shown.
     *
     * @param index The rank of the option among those shown.
     * @return The widget.
     */
    Widget get(int index)
    {
        int rank = index;
        Widget found = null;
        for (final Widget widget : widgets)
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
