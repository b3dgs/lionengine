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
package com.b3dgs.lionengine.showcase.ridge.app;

import java.util.List;

import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.StandardOptions;
import com.b3dgs.lionengine.showcase.ridge.app.save.Mode;

/**
 * The two pages of the menu and their options, in their order on screen.
 */
final class MenuPages
{
    /** Main page: what changes the play, then play, the options and quit. */
    static final int MAIN = 0;
    /** Options page. */
    static final int OPTIONS = MAIN + 1;
    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    static final int PLAY_ROW = 3;

    /**
     * Lists the options of each page.
     *
     * @return The options, by page.
     */
    static List<List<MenuOption<Game>>> create()
    {
        return List.of(createMain(), createOptions());
    }

    /**
     * Lists the options of the main page.
     *
     * @return The options.
     */
    private static List<MenuOption<Game>> createMain()
    {
        final MenuOption<Game> skill = MenuOption.value("option.skill",
                                                        g -> g.getStrings().getChoice(g.getSettings().getSkill()),
                                                        (g, step) -> g.getSettings().cycleSkill(step));
        final MenuOption<Game> play = MenuOption.action("option.play", Game::showMatch);
        return List.of(MenuOption.value("option.mode",
                                        g -> g.getStrings().getChoice(g.getSettings().getMode()),
                                        (g, step) -> g.getSettings().cycleMode(step)),
                       skill.appliesWhen(g -> g.getSettings().getMode() != Mode.TWO_PLAYERS),
                       MenuOption.value("option.land",
                                        g -> g.getStrings().getChoice(g.getSettings().getLand()),
                                        (g, step) ->
                                        {
                                            g.getSettings().cycleLand(step);
                                            g.getAttract().start();
                                        }),
                       play.withGap(),
                       MenuOption.page("option.options", OPTIONS),
                       MenuOption.action("option.quit", Game::quit));
    }

    /**
     * Lists the options of the options page.
     *
     * @return The options.
     */
    private static List<MenuOption<Game>> createOptions()
    {
        return List.of(StandardOptions.display(),
                       StandardOptions.resolution(),
                       StandardOptions.crtToggle(),
                       MenuOption.value("option.music",
                                        g -> Integer.toString(g.getSettings().getMusic()),
                                        (g, step) ->
                                        {
                                            g.getSettings().changeMusic(step);
                                            g.applyVolumes();
                                        }),
                       MenuOption.value("option.effects",
                                        g -> Integer.toString(g.getSettings().getEffects()),
                                        (g, step) ->
                                        {
                                            g.getSettings().changeEffects(step);
                                            g.applyVolumes();
                                        }),
                       MenuOption.value("option.rumble",
                                        g -> g.getStrings()
                                              .get(g.getSettings().isRumble() ? "value.on" : "value.off"),
                                        (g, step) ->
                                        {
                                            g.getSettings().toggleRumble();
                                            g.applyRumble();
                                        }),
                       StandardOptions.language(),
                       StandardOptions.back());
    }

    /**
     * Private constructor.
     */
    private MenuPages()
    {
        throw new UnsupportedOperationException();
    }
}
