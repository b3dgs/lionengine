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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuList;

/**
 * The menu, over the picture of the hollow: play, the options and quit, chosen with the arrows or the mouse.
 *
 * <p>
 * The options page holds every setting of the game (ADR-0188): the monsters to slay, the hollow hunted in (the one
 * drawn for the game or a random one), the share of the loot, the weather, the display and the volumes. It leads to
 * the page of the keys of the hunt, each chosen by pressing it, and to the page of the CRT filter where the platform
 * offers one. Played by touch, the page of the keys is not offered: there is no key to press.
 * </p>
 */
final class MenuScene implements Scene, MenuList.Entries
{
    /** Bone white, the color of the texts. */
    static final int BONE = 0xFFE4DCC4;
    /** Ember, the color of what is chosen and of the gold. */
    static final int EMBER = 0xFFE8A040;
    /** Blood red. */
    static final int BLOOD = 0xFFC83030;
    /** Ash, the color of what is dimmed. */
    static final int ASH = 0xFF8A8474;
    /** Main page. */
    static final int MAIN = 0;
    /** Options page. */
    static final int OPTIONS = 1;
    /** Keys page. */
    static final int KEYS = 2;
    /** CRT page, offered with the CRT. */
    static final int CRT = 3;
    /** Number of parameters of the CRT. */
    private static final int CRT_PARAMETERS = 4;
    /** Key of the text of the label of the options. */
    private static final String OPTIONS_LABEL = "option.options";
    /** Key of the text of the label of the keys. */
    private static final String KEYS_LABEL = "option.keys";
    /** Key of the text of the label of the CRT. */
    private static final String CRT_LABEL = "option.crt";
    /** Keys of the texts of the headings of the pages. */
    private static final String[] HEADINGS =
    {
        "page.main", "page.options", "page.keys", "page.crt"
    };
    /** Key of the text of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the text of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** Key of the text of the help line while a key is captured. */
    private static final String CAPTURE = "menu.capture";
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";
    /** Key of the text of the help line of the game: the keys of the slots are {@code {0}} to {@code {6}}. */
    private static final String HUNT_KEYS = "menu.hunt";
    /** Capacity of the help line of the game. */
    private static final int LINE = 96;
    /** Top of the title image, in pixels. */
    private static final int TITLE_Y = 26;
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 84;
    /** Height of the first option, in pixels. */
    private static final int FIRST_Y = 104;
    /** Height of a row, in pixels. */
    private static final int ROW = 19;
    /** Left edge of the labels, in pixels. */
    private static final int LABEL_X = 180;
    /** Right edge of the values, in pixels. */
    private static final int VALUE_X = 460;
    /** Height of the help line of the game, in pixels. */
    private static final int KEYS_Y = 322;
    /** Height of the help line of the menu, in pixels. */
    private static final int HELP_Y = 338;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF5C5648;
    /** Layer of the backdrop. */
    private static final int BACK_LAYER = 1;
    /** Layer of the title. */
    private static final int TITLE_LAYER = 2;

    /** The game. */
    private final Game game;
    /** Options on screen. */
    private final MenuList list;
    /** The resolution option, not active in a full window. */
    private final Option resolution;
    /** The parameters of the CRT, not active while it is off. */
    private final Option[] parameters = new Option[CRT_PARAMETERS];
    /** The option chosen in each page when another page was opened from it. */
    private final int[] openers = new int[HEADINGS.length];
    /** The help line of the game, with the keys of the hunt. */
    private final StringBuilder hunt = new StringBuilder(LINE);
    /** The keys of the hunt, by slot, as shown in the help line of the game. */
    private final String[] huntKeys = new String[Settings.KEY_COUNT];
    /** The revision of the texts of the help line of the game. */
    private int revision;
    /** Options of each page. */
    private Option[][] pages;
    /** Whether the pages were built with the CRT, which the launcher offers after the creation of the game. */
    private boolean withCrt;
    /** Whether the pages were built for a game played by touch, which the launcher tells after its creation. */
    private boolean byTouch;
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
        list.setColors(BONE, DIM, EMBER);
        resolution = Option.value("option.resolution", g -> g.getDisplay().getResolutionLabel(g.getStrings()),
                                  (g, step) -> g.getDisplay().cycleResolution(step));
        buildPages();
        describe();
    }

    /**
     * Builds the pages for what the platform offers: the CRT page with the CRT, the keys page with a keyboard.
     */
    private void buildPages()
    {
        withCrt = game.getDisplay().hasCrt();
        byTouch = game.getControls().isTouch();
        final Option back = Option.action("option.back", MenuScene::back);
        final List<Option> options = new ArrayList<>(gameOptions());
        options.add(Option.value("option.display", g -> g.getDisplay().getScreenLabel(g.getStrings()),
                                 (g, step) -> g.getDisplay().cycleScreen(step)));
        options.add(resolution);
        options.add(Option.value("option.music", g -> Settings.label(g.getSettings().getMusic()), (g, step) ->
        {
            g.getSettings().changeMusic(step);
            g.applyVolumes();
        }));
        options.add(Option.value("option.effects", g -> Settings.label(g.getSettings().getEffects()), (g, step) ->
        {
            g.getSettings().changeEffects(step);
            g.applyVolumes();
        }));
        if (withCrt)
        {
            options.add(Option.action(CRT_LABEL, menu -> menu.open(CRT)));
        }
        options.add(Option.value("option.language",
                                 g -> g.getStrings().getLanguage().getLabel(),
                                 (g, step) -> g.getStrings().cycle(step)));
        if (!byTouch)
        {
            options.add(Option.action(KEYS_LABEL, menu -> menu.open(KEYS)));
        }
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
                Option.key("option.walk_up", Settings.UP),
                Option.key("option.walk_down", Settings.DOWN),
                Option.key("option.walk_left", Settings.LEFT),
                Option.key("option.walk_right", Settings.RIGHT),
                Option.key("option.run", Settings.RUN),
                Option.key("option.swing", Settings.SWING),
                Option.key("option.bag", Settings.BAG),
                back
            },
            crtPage(back)
        };
    }

    /**
     * Lists the options of the hunt.
     *
     * @return The monsters to slay, the hollow, the share of the loot and the weather.
     */
    private static List<Option> gameOptions()
    {
        return List.of(Option.value("option.monsters", g -> Settings.label(g.getSettings().getFoes()),
                                    (g, step) -> g.getSettings().changeFoes(step)),
                       Option.value("option.map", g -> g.getStrings().get(g.getSettings().getMapKey()),
                                    (g, step) -> g.getSettings().toggleMap()),
                       Option.value("option.loot", g -> g.getStrings().get(g.getSettings().getLootKey()),
                                    (g, step) -> g.getSettings().changeLoot(step)),
                       Option.value("option.weather", g -> g.getStrings().get(g.getSettings().getWeatherKey()),
                                    (g, step) -> g.getSettings().toggleWeather()));
    }

    /**
     * Builds the CRT page.
     *
     * @param back The option that leaves the page.
     * @return The options of the page.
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
     * @param label The key of the text of the label shown.
     * @param parameter The parameter, a constant of {@link DisplayOptions}.
     * @return The option.
     */
    private static Option parameter(String label, int parameter)
    {
        return Option.value(label, g -> g.getDisplay().getCrtParameterLabel(parameter),
                            (g, step) -> g.getDisplay().cycleCrtParameter(parameter, step));
    }

    /**
     * Writes the help line of the game from the keys of the hunt, in the language of the player.
     */
    private void describe()
    {
        final KeySlots keys = game.getSettings().getKeys();
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            huntKeys[slot] = keys.getLabel(slot);
        }
        hunt.setLength(0);
        game.getStrings().append(hunt, HUNT_KEYS, huntKeys);
        revision = game.getStrings().getRevision();
    }

    /**
     * Opens a page, and remembers the option it was opened from.
     *
     * @param next The page.
     */
    private void open(int next)
    {
        game.saveSettings();
        openers[next] = list.getSelected();
        page = next;
        list.setSelected(0);
    }

    /**
     * Goes back to the page the current one was opened from, or quits from the main page.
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
            final int opener = openers[page];
            page = page == OPTIONS ? MAIN : OPTIONS;
            list.setSelected(opener);
        }
    }

    @Override
    public void enter()
    {
        if (game.getDisplay().hasCrt() != withCrt || game.getControls().isTouch() != byTouch)
        {
            buildPages();
        }
        page = MAIN;
        list.setSelected(0);
    }

    @Override
    public void update(double stepSeconds)
    {
        final MenuInput input = game.getControls().getInput();
        if (input.isCapturing())
        {
            if (input.capture(game.getSettings().getKeys(), pages[page][list.getSelected()].slot()))
            {
                game.getControls().apply(game.getSettings());
                describe();
                game.getSounds().playMenu();
            }
        }
        else
        {
            final boolean hovered = list.hover(input, this);
            if (navigate(input) || hovered)
            {
                game.getSounds().playMenu();
            }
        }
    }

    /**
     * Applies the keys and the clicks of the step.
     *
     * @param input The input.
     * @return {@code true} if something was done.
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
     * Changes the value of the chosen option, if it has one.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    private void change(int step)
    {
        final Option option = pages[page][list.getSelected()];
        if (option.change() != null)
        {
            option.change().accept(game, step);
        }
    }

    /**
     * Activates the chosen option: its action, the capture of its key, or the next value.
     */
    private void activate()
    {
        final Option option = pages[page][list.getSelected()];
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
        final CommandBuffer commands = game.getCommands();
        final Assets assets = game.getAssets();
        final Image backdrop = assets.getBackdrop();
        commands.add(backdrop.getTexture(), 0, 0, backdrop.getWidth(), backdrop.getHeight())
                .position(0.0F, 0.0F)
                .layer(BACK_LAYER);
        final Image title = assets.getTitle();
        final int left = (Game.WIDTH - title.getWidth()) / 2;
        commands.add(title.getTexture(), 0, 0, title.getWidth(), title.getHeight())
                .position((float) left, TITLE_Y)
                .layer(TITLE_LAYER);
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        final GameStrings strings = game.getStrings();
        text.drawCentered(strings.get(HEADINGS[page]), center, HEADING_Y, 1, ASH);
        list.render(this);
        final boolean capturing = game.getControls().getInput().isCapturing();
        if (page == MAIN && !byTouch)
        {
            if (revision != strings.getRevision())
            {
                describe();
            }
            text.drawCentered(hunt, center, KEYS_Y, 1, BONE);
        }
        final String help = page == MAIN ? HELP_MAIN : HELP;
        text.drawCentered(strings.get(capturing ? CAPTURE : help), center, HELP_Y, 1, capturing ? EMBER : ASH);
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
     * Returns the page shown.
     *
     * @return {@link #MAIN}, {@link #OPTIONS}, {@link #KEYS} or {@link #CRT}.
     */
    int getPage()
    {
        return page;
    }

    /**
     * Returns the chosen option.
     *
     * @return Its label, in the language of the player.
     */
    String getChosen()
    {
        return game.getStrings().get(pages[page][list.getSelected()].label());
    }
}
