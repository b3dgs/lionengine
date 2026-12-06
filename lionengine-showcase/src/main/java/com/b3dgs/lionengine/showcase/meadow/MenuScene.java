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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuList;

/**
 * The menu: the title over the meadow, a page of options, a help line, and the fox running from a hedgehog along the
 * bottom.
 *
 * <p>
 * Pages: the main page (play, options, quit), the options (lives, health, display, resolution, music and effects
 * volumes, the rumble, the CRT where the platform offers it, keys), the CRT (on or off and its four parameters) and
 * the keys (run left, run right, jump). The arrows choose an option and change its value,
 * {@code ENTER} activates it, {@code ESCAPE} goes back to the previous page or quits from the main page; the mouse
 * chooses the option under the pointer and a click activates it. A key option waits for the next key pressed
 * ({@code ESCAPE} cancels). The resolution is dimmed and skipped in a full window ({@link MenuList}). Display and
 * volume changes apply at once.
 * </p>
 */
final class MenuScene implements Scene, MenuList.Entries
{
    /** Orange of the fox, first part of the title. */
    static final int ORANGE = 0xFFFF9A2E;
    /** Green of the meadow, second part of the title and the markers. */
    static final int GREEN = 0xFF7CE04A;
    /** Color of the chosen option and of the main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options and the help. */
    static final int CREAM = 0xFFFFF4D6;

    /** Main page. */
    private static final int MAIN = 0;
    /** Options page. */
    private static final int OPTIONS = 1;
    /** Keys page. */
    private static final int KEYS = 2;
    /** CRT page, offered with the CRT. */
    private static final int CRT = 3;
    /** Number of parameters of the CRT. */
    private static final int CRT_PARAMETERS = 4;
    /** Key of the label of the options. */
    private static final String OPTIONS_LABEL = "option.options";
    /** Key of the label of the keys. */
    private static final String KEYS_LABEL = "option.keys";
    /** Key of the label of the CRT. */
    private static final String CRT_LABEL = "option.crt";
    /** Keys of the headings of the pages. */
    private static final String[] HEADINGS =
    {
        "page.main", "page.options", "page.keys", "page.crt"
    };
    /** Title, first part. */
    private static final String TITLE_START = "FOX ";
    /** Title, second part. */
    private static final String TITLE_END = "HOP";
    /** Key of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** Key of the help line while a key is captured. */
    private static final String CAPTURE = "menu.capture";
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";
    /** Scale of the title. */
    private static final int TITLE_SCALE = 6;
    /** Top of the title. */
    private static final int TITLE_Y = 14;
    /** Top of the heading. */
    private static final int HEADING_Y = 82;
    /** Top of the first option. */
    private static final int FIRST_Y = 104;
    /** Height of an option row. */
    private static final int ROW = 22;
    /** Left edge of the labels. */
    private static final int LABEL_X = 170;
    /** Right edge of the values. */
    private static final int VALUE_X = 470;
    /** Top of the help line. */
    private static final int HELP_Y = 340;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF8AA0B0;
    /** Scroll of the background in the menu, in pixels per second. */
    private static final double SCROLL = 30.0;

    /** The game. */
    private final Game game;
    /** Options on screen. */
    private final MenuList list;
    /** The resolution option, not active in a full window. */
    private final Option resolution;
    /** The parameters of the CRT, not active while it is off. */
    private final Option[] parameters = new Option[CRT_PARAMETERS];
    /** Options of each page. */
    private Option[][] pages;
    /** Whether the pages were built with the CRT, which the launcher offers after the creation of the game. */
    private boolean withCrt;
    /** Page shown. */
    private int page = MAIN;

    /**
     * Creates the menu.
     *
     * @param game The game.
     */
    MenuScene(Game game)
    {
        this.game = game;
        list = new MenuList(game.getText(), FIRST_Y, ROW, LABEL_X, VALUE_X);
        list.setColors(CREAM, DIM, GREEN);
        resolution = Option.value("option.resolution", g -> g.getDisplay().getResolutionLabel(g.getStrings()),
                                  (g, step) -> g.getDisplay().cycleResolution(step));
        buildPages();
    }

    /**
     * Builds the options of every page: the options page lists the CRT, and the CRT page exists, only when the
     * platform offers the CRT.
     */
    private void buildPages()
    {
        withCrt = game.getDisplay().hasCrt();
        final Option back = Option.action("option.back", MenuScene::back);
        final List<Option> options = new ArrayList<>(List.of(
            Option.value("option.lives", g -> Settings.number(g.getSettings().getLives()),
                         (g, step) -> g.getSettings().cycleLives(step)),
            Option.value("option.health", g -> Settings.number(g.getSettings().getHealth()),
                         (g, step) -> g.getSettings().cycleHealth(step)),
            Option.value("option.display", g -> g.getDisplay().getScreenLabel(g.getStrings()),
                         (g, step) -> g.getDisplay().cycleScreen(step)),
            resolution,
            Option.value("option.music", g -> Settings.number(g.getSettings().getMusic()), (g, step) ->
            {
                g.getSettings().cycleMusic(step);
                g.applyVolumes();
            }),
            Option.value("option.effects", g -> Settings.number(g.getSettings().getEffects()), (g, step) ->
            {
                g.getSettings().cycleEffects(step);
                g.applyVolumes();
            }),
            Option.value("option.rumble", g -> g.getStrings().get(g.getSettings().getRumbleKey()), (g, step) ->
            {
                g.getSettings().toggleRumble();
                g.applyRumble();
            })));
        if (withCrt)
        {
            options.add(Option.action(CRT_LABEL, menu -> menu.open(CRT)));
        }
        options.add(Option.value("option.language",
                                 g -> g.getStrings().getLanguage().getLabel(),
                                 (g, step) -> g.getStrings().cycle(step)));
        options.add(Option.action(KEYS_LABEL, menu -> menu.open(KEYS)));
        options.add(back);
        pages = new Option[][]
        {
            {
                Option.action("option.play", menu -> game.showMatch()),
                Option.action(OPTIONS_LABEL, menu -> menu.open(OPTIONS)),
                Option.action("option.quit", menu -> game.quit())
            },
            options.toArray(new Option[0]),
            {
                Option.key("option.run_left", Settings.LEFT),
                Option.key("option.run_right", Settings.RIGHT),
                Option.key("option.jump", Settings.JUMP),
                back
            },
            crtPage(back)
        };
    }

    /**
     * Builds the options of the CRT page: the CRT on or off, and its four parameters.
     *
     * @param back The option going back.
     * @return The options.
     */
    private Option[] crtPage(Option back)
    {
        parameters[DisplayOptions.CRT_SCANLINE] = parameter("option.scanlines", DisplayOptions.CRT_SCANLINE);
        parameters[DisplayOptions.CRT_MASK] = parameter("option.mask", DisplayOptions.CRT_MASK);
        parameters[DisplayOptions.CRT_CURVATURE] = parameter("option.curvature", DisplayOptions.CRT_CURVATURE);
        parameters[DisplayOptions.CRT_VIGNETTE] = parameter("option.vignette", DisplayOptions.CRT_VIGNETTE);
        return new Option[]
        {
            Option.value("option.enabled",
                         g -> g.getDisplay().getCrtLabel(g.getStrings()),
                         (g, step) -> g.getDisplay().toggleCrt()),
            parameters[DisplayOptions.CRT_SCANLINE],
            parameters[DisplayOptions.CRT_MASK],
            parameters[DisplayOptions.CRT_CURVATURE],
            parameters[DisplayOptions.CRT_VIGNETTE],
            back
        };
    }

    /**
     * Creates the option of a parameter of the CRT.
     *
     * @param label The key of the text of the label.
     * @param parameter The parameter, as {@link DisplayOptions#CRT_SCANLINE}.
     * @return The option.
     */
    private static Option parameter(String label, int parameter)
    {
        return Option.value(label, g -> g.getDisplay().getCrtParameterLabel(parameter),
                            (g, step) -> g.getDisplay().cycleCrtParameter(parameter, step));
    }

    /**
     * Shows a page, its first option chosen.
     *
     * @param next The page.
     */
    private void open(int next)
    {
        game.saveSettings();
        page = next;
        list.setSelected(0);
    }

    /**
     * Goes back to the previous page, its option that opened this page chosen, or quits from the main page.
     */
    private void back()
    {
        game.saveSettings();
        if (page == MAIN)
        {
            game.quit();
        }
        else
        {
            final int opener = getOpener();
            page = page == KEYS || page == CRT ? OPTIONS : MAIN;
            list.setSelected(opener);
        }
    }

    /**
     * Returns the index, on the parent page, of the option that opened the page shown.
     *
     * @return The index.
     */
    private int getOpener()
    {
        final int opener;
        final int last = pages[OPTIONS].length - 1;
        if (page == KEYS)
        {
            opener = last - 1;
        }
        else
        {
            opener = page == CRT ? last - 2 : 1;
        }
        return opener;
    }

    /**
     * Returns the option chosen.
     *
     * @return The option.
     */
    private Option getChosen()
    {
        return pages[page][list.getSelected()];
    }

    @Override
    public void enter()
    {
        if (game.getDisplay().hasCrt() != withCrt)
        {
            buildPages();
        }
    }

    @Override
    public void update(double stepSeconds)
    {
        final MenuInput input = game.getControls().getInput();
        if (input.isCapturing())
        {
            if (input.capture(game.getSettings().getKeys(), getChosen().slot()))
            {
                game.getControls().apply(game.getSettings());
                game.getSounds().playMenu();
            }
        }
        else
        {
            if (list.hover(input, this))
            {
                game.getSounds().playMenu();
            }
            if (navigate(input))
            {
                game.getSounds().playMenu();
            }
        }
    }

    /**
     * Applies the menu actions of this step.
     *
     * @param input The input.
     * @return {@code true} if an action was taken.
     */
    private boolean navigate(MenuInput input)
    {
        boolean acted = true;
        if (input.wasPressed(Controls.UP) || input.wasPressed(Controls.DOWN))
        {
            list.move(this, input.wasPressed(Controls.UP) ? -1 : 1);
        }
        else if (input.wasPressed(Controls.LEFT) || input.wasPressed(Controls.RIGHT))
        {
            change(input.wasPressed(Controls.LEFT) ? -1 : 1);
        }
        else if (input.wasPressed(Controls.CONFIRM) || list.isClicked(input, this, Controls.CLICK))
        {
            activate();
        }
        else if (input.wasPressed(Controls.BACK))
        {
            back();
        }
        else
        {
            acted = false;
        }
        return acted;
    }

    /**
     * Changes the value of the option chosen; an action or a key does nothing.
     *
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    private void change(int step)
    {
        final Option option = getChosen();
        if (option.change() != null)
        {
            option.change().accept(game, step);
        }
    }

    /**
     * Activates the option chosen: an action acts, a key waits for the next key pressed, a value goes to the next one.
     */
    private void activate()
    {
        final Option option = getChosen();
        if (option.action() != null)
        {
            option.action().accept(this);
        }
        else if (option.isKey())
        {
            game.getControls().getInput().startCapture();
        }
        else
        {
            change(1);
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        backdrop.render(backdrop.getTime() * SCROLL);
        backdrop.renderParade();
        final GameText text = game.getText();
        text.drawTitle(TITLE_START, TITLE_END, Game.WIDTH / 2.0, TITLE_Y, TITLE_SCALE, ORANGE, GREEN);
        text.drawCentered(game.getStrings().get(HEADINGS[page]), Game.WIDTH / 2.0, HEADING_Y, 1, WHITE);
        list.render(this);
        final boolean capturing = game.getControls().getInput().isCapturing();
        final String help = page == MAIN ? HELP_MAIN : HELP;
        final String shown = game.getStrings().get(capturing ? CAPTURE : help);
        text.drawCentered(shown, Game.WIDTH / 2.0, HELP_Y, 1, capturing ? ORANGE : CREAM);
    }

    @Override
    public int size()
    {
        return pages[page].length;
    }

    @Override
    public String getLabel(int index)
    {
        return game.getStrings().get(pages[page][index].label());
    }

    @Override
    public String getValue(int index)
    {
        final Option option = pages[page][index];
        final String shown;
        if (option.isKey())
        {
            final boolean waiting = index == list.getSelected() && game.getControls().getInput().isCapturing();
            shown = waiting ? WAITING : game.getSettings().getKeys().getLabel(option.slot());
        }
        else
        {
            shown = option.value() == null ? "" : option.value().apply(game);
        }
        return shown;
    }

    @Override
    public boolean isActive(int index)
    {
        final Option option = pages[page][index];
        final boolean parameter = Arrays.asList(parameters).contains(option);
        final boolean shown = option != resolution || game.getDisplay().hasResolution();
        return shown && (!parameter || game.getDisplay().isCrtOn());
    }

    @Override
    public void exit()
    {
        game.saveSettings();
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }

    /**
     * Returns the page shown, for the tests.
     *
     * @return {@code 0} main, {@code 1} options, {@code 2} keys, {@code 3} CRT.
     */
    int getPage()
    {
        return page;
    }
}
