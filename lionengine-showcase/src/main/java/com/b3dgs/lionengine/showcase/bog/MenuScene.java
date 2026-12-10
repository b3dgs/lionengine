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
package com.b3dgs.lionengine.showcase.bog;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuActions;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuSteps;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.showcase.MenuWidgets;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The menu, over the picture of the marsh at dusk: play, the options and quit, chosen with the arrows, the D-pad of a
 * gamepad or the mouse (ADR-0272, "Menus, options and settings").
 *
 * <p>
 * The main page holds the settings of a match above play, after one empty row: the faction of the player, the computer
 * and the map (Mire Crossing, Twin Barrows or a random one). The options page holds the fog (off, explored, full), then
 * the standard options of the other games: the display, the resolution, the volumes, the language, the CRT where
 * the platform offers it and the keys. It leads to the page of the keys of a match (the scroll and the pause), each
 * chosen by pressing it, and to the page of the CRT filter. Played by touch, the page of the keys is not offered. The
 * options are the widgets of a {@code ui} screen ({@link MenuWidgets}), made when the menu is entered; a held
 * direction repeats, and the first gamepad plays the menu (the D-pad, {@code A} to activate, {@code B} to go back).
 * The menu theme plays, and the game draws its arrow over the menu.
 * </p>
 */
final class MenuScene implements Scene, UiListener
{
    /** Bone white, the color of the texts. */
    static final int BONE = 0xFFE6DEC6;
    /** Ember, the color of what is chosen. */
    static final int EMBER = 0xFFE8A040;
    /** Ash, the color of the headings and the help. */
    static final int ASH = 0xFF8C8698;
    /** Color of an option that does not apply. */
    static final int DIM = 0xFF5C566A;
    /** Main page. */
    static final int MAIN = 0;
    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 3;
    /** Options page. */
    static final int OPTIONS = 1;
    /** Keys page. */
    static final int KEYS = 2;
    /** CRT page, offered with the CRT. */
    static final int CRT = 3;
    /** The page of network play (ADR-0288). */
    static final int NETWORK = 4;
    /** The page of the games found on the local network (ADR-0288). */
    static final int JOIN = 5;
    /** The lobby of a network match (ADR-0288). */
    static final int ROOM = 6;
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
        "page.main", "page.options", "page.keys", "page.crt", "page.network", "page.join", "page.lobby"
    };
    /** Key of the text of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the text of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** The help line while a line is typed (ADR-0288). */
    private static final String HELP_TYPING = "lobby.help_typing";
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 104, 19, 180, 460);
    /** Key of the text of the help line while a key is captured. */
    private static final String CAPTURE = "menu.capture";
    /** Key of the text of the help line of the game: the keys of the slots are {@code {0}} to {@code {4}}. */
    private static final String PLAY_KEYS = "menu.play";
    /** Capacity of the help line of the game. */
    private static final int LINE_CAPACITY = 128;
    /** Top of the title image, in pixels. */
    private static final int TITLE_Y = 26;
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 84;
    /** Height of the help line of the game, in pixels. */
    private static final int KEYS_Y = 322;
    /** Height of the help line of the menu, in pixels. */
    private static final int HELP_Y = 338;
    /** Layer of the backdrop. */
    private static final int BACK_LAYER = 1;
    /** Layer of the title. */
    private static final int TITLE_LAYER = 2;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the frame behind the heading and the options. */
    private static final int FRAME_COLOR = 0xFF16131E;
    /** Opacity of the frame. */
    private static final float FRAME_ALPHA = 0.6F;
    /** Layer of the frame, over the background and under the fills of the options. */
    private static final int FRAME_LAYER = Assets.TEXT_LAYER - 2;
    /** The frame behind the heading and the options. */
    private static final MenuFrame FRAME = MenuFrame.create(LAYOUT,
                                                                          HEADING_Y,
                                                                      HELP_Y,
                                                                      FRAME_COLOR,
                                                                      FRAME_ALPHA,
                                                                      FRAME_LAYER);

    /** The game. */
    private final Game game;
    /** The input of the screen. */
    private final MenuUi pad;
    /** The pages of network play. */
    private final Lobby lobby;
    /** Options of each page. */
    private final Option[][] rows;
    /** The help line of the game, with the keys of a match. */
    private final StringBuilder line = new StringBuilder(LINE_CAPACITY);
    /** The keys of a match, by slot, as shown in the help line of the game. */
    private final String[] playKeys = new String[Settings.KEY_COUNT];
    /** The revision of the texts of the help line of the game. */
    private int revision;
    /** The screen of the options, created when the menu is entered, on the runtime thread, closed with the scene. */
    private UiScreen screen;
    /** The widgets of the pages. */
    private MenuWidgets<Game, Option> pages;
    /** Page shown. */
    private int page = MAIN;

    /**
     * Creates the menu, on its main page once it is entered.
     *
     * @param game The game.
     */
    MenuScene(Game game)
    {
        super();

        this.game = game;
        pad = new MenuUi(game.getControls().getInput(),
                         new MenuActions(Controls.UP,
                                         Controls.DOWN,
                                         Controls.LEFT,
                                         Controls.RIGHT,
                                         Controls.CONFIRM,
                                         Controls.BACK,
                                         Controls.CLICK));
        rows = buildPages();
        lobby = new Lobby(game);
        describe();
    }

    /**
     * Builds the options of every page: the CRT row and its page are offered where the platform has the CRT, the keys
     * row and its page with a keyboard, which the launcher tells after the creation of the game.
     *
     * @return The options of each page.
     */
    private static Option[][] buildPages()
    {
        final Option back = Option.action("option.back", g -> g.getMenu().back()).withGap();
        final List<Option> list = new ArrayList<>(optionsOfMatch());
        list.add(Option.value("option.display", g -> g.getDisplay().getScreenLabel(g.getStrings()),
                              (g, step) -> g.getDisplay().cycleScreen(step)));
        list.add(Option.value("option.resolution", g -> g.getDisplay().getResolutionLabel(g.getStrings()),
                              (g, step) -> g.getDisplay().cycleResolution(step))
                       .appliesWhen(g -> g.getDisplay().hasResolution()));
        list.add(Option.value("option.music", g -> Settings.label(g.getSettings().getMusic()), (g, step) ->
        {
            g.getSettings().changeMusic(step);
            g.applyVolumes();
        }));
        list.add(Option.value("option.effects", g -> Settings.label(g.getSettings().getEffects()), (g, step) ->
        {
            g.getSettings().changeEffects(step);
            g.applyVolumes();
        }));
        list.add(Option.value("option.language",
                              g -> g.getStrings().getLanguage().getLabel(),
                              (g, step) -> g.getStrings().cycle(step)));
        list.add(Option.action(CRT_LABEL, g -> g.getMenu().open(CRT)).offeredWhen(g -> g.getDisplay().hasCrt()));
        list.add(Option.action(KEYS_LABEL, g -> g.getMenu().open(KEYS)).offeredWhen(g -> !g.getControls().isTouch()));
        list.add(back);
        return new Option[][]
        {
            {
                Option.value("option.faction",
                             g -> g.getStrings().get(g.getSettings().getFaction().getKey()),
                             (g, step) -> g.getSettings().toggleFaction()),
                Option.value("option.computer",
                             g -> g.getStrings().get(g.getSettings().getComputer().getKey()),
                             (g, step) -> g.getSettings().changeComputer(step)),
                Option.value("option.map",
                             g -> g.getStrings().get(g.getSettings().getMap().getKey()),
                             (g, step) -> g.getSettings().changeMap(step)),
                Option.action("option.play", g -> g.getPlay().start(false)).withGap(),
                Option.action("option.demo", g -> g.getPlay().start(true)),
                Option.action("option.network", g -> g.getMenu().open(NETWORK)),
                Option.action(OPTIONS_LABEL, g -> g.getMenu().open(OPTIONS)),
                Option.action("option.quit", Game::quit)
            },
            list.toArray(new Option[0]),
            {
                Option.key("option.scroll_up", Settings.UP),
                Option.key("option.scroll_down", Settings.DOWN),
                Option.key("option.scroll_left", Settings.LEFT),
                Option.key("option.scroll_right", Settings.RIGHT),
                Option.key("option.pause", Settings.PAUSE),
                back
            },
            crtPage(back),
            Lobby.network(back),
            Lobby.join(back),
            Lobby.room(back)
        };
    }

    /**
     * Lists the options of a match that stay on the options page: the faction, the computer and the map are on the
     * main page.
     *
     * @return The fog.
     */
    private static List<Option> optionsOfMatch()
    {
        return List.of(Option.value("option.fog",
                                    g -> g.getStrings().get(g.getSettings().getFog().getKey()),
                                    (g, step) -> g.getSettings().changeFog(step)));
    }

    /**
     * Builds the CRT page.
     *
     * @param back The option that leaves the page.
     * @return The options of the page.
     */
    private static Option[] crtPage(Option back)
    {
        final Option[] crt = new Option[CRT_PARAMETERS + 2];
        crt[0] = Option.value("option.enabled",
                              g -> g.getDisplay().getCrtLabel(g.getStrings()),
                              (g, step) -> g.getDisplay().toggleCrt());
        crt[1 + DisplayOptions.CRT_SCANLINE] = parameter("option.scanlines", DisplayOptions.CRT_SCANLINE);
        crt[1 + DisplayOptions.CRT_MASK] = parameter("option.mask", DisplayOptions.CRT_MASK);
        crt[1 + DisplayOptions.CRT_CURVATURE] = parameter("option.curvature", DisplayOptions.CRT_CURVATURE);
        crt[1 + DisplayOptions.CRT_VIGNETTE] = parameter("option.vignette", DisplayOptions.CRT_VIGNETTE);
        crt[CRT_PARAMETERS + 1] = back;
        return crt;
    }

    /**
     * Creates the option of a parameter of the CRT, which applies while the CRT is on.
     *
     * @param label The key of the text of the label shown.
     * @param parameter The parameter, a constant of {@link DisplayOptions}.
     * @return The option.
     */
    private static Option parameter(String label, int parameter)
    {
        return Option.value(label,
                            g -> g.getDisplay().getCrtParameterLabel(parameter),
                            (g, step) -> g.getDisplay().cycleCrtParameter(parameter, step))
                     .appliesWhen(g -> g.getDisplay().isCrtOn());
    }

    /**
     * Writes the help line of the game from the keys of a match, in the language of the player.
     */
    private void describe()
    {
        final KeySlots keys = game.getSettings().getKeys();
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            playKeys[slot] = keys.getLabel(slot);
        }
        line.setLength(0);
        game.getStrings().append(line, PLAY_KEYS, playKeys);
        revision = game.getStrings().getRevision();
    }

    /**
     * Opens a page, its first option chosen.
     *
     * @param next The page.
     */
    void open(int next)
    {
        game.saveSettings();
        screen.open(pages.get(next));
        page = next;
    }

    /**
     * Goes back to the page the current one was opened from, its option that opened this page chosen, or quits from
     * the main page.
     */
    void back()
    {
        game.saveSettings();
        leave(page);
        if (page == MAIN)
        {
            game.quit();
        }
        else
        {
            screen.closePage();
            page = pages.getIndex(screen.getPage());
        }
    }

    /**
     * Leaves a page: the search of {@code JOIN} stops, the session of the lobby closes.
     *
     * @param left The page left.
     */
    private void leave(int left)
    {
        if (left == JOIN)
        {
            lobby.stopSearch();
        }
        else if (left == ROOM)
        {
            lobby.leave();
        }
    }

    /**
     * Returns the option the choice is on.
     *
     * @return The option, {@code null} while the menu is not entered.
     */
    private Option getSelected()
    {
        Option chosen = null;
        if (screen != null)
        {
            final com.b3dgs.lionengine.ui.Page top = screen.getPage();
            if (top != null)
            {
                chosen = pages.getOption(top.getFocus());
            }
        }
        return chosen;
    }

    /**
     * Tells whether a key option waits for the next key pressed: it is the one chosen, while a key is captured.
     *
     * @param option The option.
     * @return {@code true} if it shows {@code ...}.
     */
    boolean isWaiting(Option option)
    {
        return option.isKey() && game.getControls().getInput().isCapturing() && option.equals(getSelected());
    }

    @Override
    public void enter()
    {
        screen = new UiScreen(MenuUi.theme(game.getAssets().getFont(), LAYOUT.scale(), BONE, DIM, EMBER),
                              game.getAssets().getCache(),
                              game.getTextures());
        pages = new MenuWidgets<>(game, screen, LAYOUT, LAYOUT.getTop(game.getAssets().getFont()), rows,
                                  this::isWaiting);
        screen.setListener(this);
        page = MAIN;
        pages.open(screen, MAIN, rows[MAIN][PLAY_ROW]);
        game.getSounds().playMenuMusic();
    }

    @Override
    public void update(double stepSeconds)
    {
        pages.refresh();
        final MenuInput input = game.getControls().getInput();
        final boolean typed = lobby.update(stepSeconds, page);
        if (!typed && input.isCapturing())
        {
            final Option selected = getSelected();
            if (selected != null && input.capture(game.getSettings().getKeys(), selected.slot()))
            {
                game.getControls().apply(game.getSettings());
                describe();
                game.getSounds().play(Soundboard.MENU_CHOICE);
            }
        }
        else if (!typed)
        {
            pad.update(screen, stepSeconds);
            final int now = pages.getIndex(screen.getPage());
            if (now != page)
            {
                game.saveSettings();
                game.getSounds().play(Soundboard.MENU_BACK);
                leave(page);
                page = now;
            }
        }
        game.getSounds().update(stepSeconds);
    }

    @Override
    public void onFocused(Widget widget)
    {
        game.getSounds().play(Soundboard.MENU_MOVE);
    }

    @Override
    public void onActivated(Widget widget)
    {
        game.getSounds().play(Soundboard.MENU_CHOICE);
        final Option option = pages.getOption(widget);
        if (option.action() != null)
        {
            option.action().accept(game);
        }
        else if (option.isKey())
        {
            game.getControls().getInput().startCapture();
        }
    }

    @Override
    public void onChanged(Widget widget)
    {
        game.getSounds().play(Soundboard.MENU_MOVE);
        final Option option = pages.getOption(widget);
        final int step = MenuSteps.take((Choice) widget);
        option.change().accept(game, pad.isActivation() ? 1 : step);
    }

    @Override
    public void onBack(com.b3dgs.lionengine.ui.Page shown)
    {
        back();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final CommandBuffer commands = game.getCommands();
        final Assets assets = game.getAssets();
        final Image backdrop = assets.getBackdrop();
        commands.add(backdrop.getTexture(),
                     backdrop.getTextureX(),
                     backdrop.getTextureY(),
                     backdrop.getWidth(),
                     backdrop.getHeight())
                .position(0.0F, 0.0F)
                .layer(BACK_LAYER);
        final Image title = assets.getTitle();
        final int left = (Game.WIDTH - title.getWidth()) / 2;
        commands.add(title.getTexture(),
                     title.getTextureX(),
                     title.getTextureY(),
                     title.getWidth(),
                     title.getHeight())
                .position((float) left, TITLE_Y)
                .layer(TITLE_LAYER);
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        final GameStrings strings = game.getStrings();
        text.drawCentered(strings.get(HEADINGS[page]), center, HEADING_Y, 1, ASH);
        FRAME.draw(commands, assets.getSprites().getSpeck(), pages.getBottom(page));
        screen.render(commands, MENU_LAYER);
        lobby.render(text, page);
        final boolean capturing = game.getControls().getInput().isCapturing();
        if (page == MAIN && !game.getControls().isTouch())
        {
            if (revision != strings.getRevision())
            {
                describe();
            }
            text.drawCentered(line, center, KEYS_Y, 1, BONE);
        }
        String help = page == MAIN ? HELP_MAIN : HELP;
        if (lobby.isTyping())
        {
            help = HELP_TYPING;
        }
        text.drawCentered(strings.get(capturing ? CAPTURE : help), center, HELP_Y, 1, capturing ? EMBER : ASH);
        final Controls controls = game.getControls();
        game.getPointer()
            .render(commands,
                    assets.getSprites().getCursor(),
                    Pointer.ARROW,
                    controls.getPointerX(),
                    controls.getPointerY(),
                    controls.isPointerInside());
    }

    @Override
    public void exit()
    {
        game.saveSettings();
    }

    @Override
    public void dispose()
    {
        if (screen != null)
        {
            screen.close();
            screen = null;
        }
    }

    /**
     * Returns the page shown.
     *
     * @return {@link #MAIN}, {@link #OPTIONS}, {@link #KEYS}, {@link #CRT}, {@link #NETWORK}, {@link #JOIN} or
     *         {@link #ROOM}.
     */
    int getPage()
    {
        return page;
    }

    /**
     * Returns the pages of network play.
     *
     * @return The lobby.
     */
    Lobby getLobby()
    {
        return lobby;
    }

    /**
     * Returns the number of options shown, for the tests.
     *
     * @return The number of options of the page on screen.
     */
    int size()
    {
        return pages.size(page);
    }

    /**
     * Returns the vertical bounds of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The top and the bottom of its widget, in pixels.
     */
    int[] getBounds(int index)
    {
        final Widget widget = pages.get(page, index);
        return new int[]
        {
            widget.getY(), widget.getY() + widget.getHeight()
        };
    }

    /**
     * Returns the edges of the frame of the page shown, for the tests.
     *
     * @return The left, top, right and bottom edges, in pixels.
     */
    int[] getFrame()
    {
        return new int[]
        {
            FRAME.getLeft(), FRAME.getTop(), FRAME.getRight(), FRAME.getBottom(pages.getBottom(page))
        };
    }

    /**
     * Returns the label of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The label, in the language of the player.
     */
    String getLabel(int index)
    {
        return pages.get(page, index).getLabel().toString();
    }

    /**
     * Returns the value of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The value, empty for an option that only acts.
     */
    String getValue(int index)
    {
        return pages.get(page, index).getValueText().toString();
    }

    /**
     * Tells whether an option shown can be chosen, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return {@code true} if it is not dimmed.
     */
    boolean isActive(int index)
    {
        return pages.get(page, index).isEnabled();
    }

    /**
     * Returns the chosen option.
     *
     * @return Its label, in the language of the player.
     */
    String getChosen()
    {
        final Option selected = getSelected();
        return selected == null ? "" : game.getStrings().get(selected.label());
    }
}
