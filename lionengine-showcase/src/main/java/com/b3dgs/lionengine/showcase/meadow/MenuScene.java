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
import java.util.List;

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameText;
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
 * The menu: the title over the meadow, a page of options, a help line, and the fox running from a hedgehog along the
 * bottom.
 *
 * <p>
 * Pages: the main page (lives and health, then, after one empty row, play, options, play my meadow, edit my meadow,
 * reset my meadow ({@link MyMeadow}, dimmed without a writable storage), quit), the options (display,
 * resolution, music and effects volumes, the rumble, the language, the CRT where the platform offers it, keys), the
 * CRT (on or off and its four parameters) and the keys (run left, run right, jump). The arrows or the D-pad choose an
 * option and change its value, a held one repeats, {@code ENTER} or the button A activates it, {@code ESCAPE} or the
 * button B goes back to the previous page or quits from the main page; the mouse chooses the option under the pointer
 * and a click activates it. A key option waits for the next key pressed ({@code ESCAPE} cancels). The resolution is
 * dimmed and skipped in a full window. The options are the widgets of a {@code ui} screen ({@link MenuWidgets}), made
 * when the menu is entered. Display and volume changes apply at once.
 * </p>
 */
final class MenuScene implements Scene, UiListener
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
    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 2;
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
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 104, 22, 160, 480);
    /** Scale of the title. */
    private static final int TITLE_SCALE = 6;
    /** Top of the title. */
    private static final int TITLE_Y = 14;
    /** Top of the heading. */
    private static final int HEADING_Y = 82;
    /** Top of the help line. */
    private static final int HELP_Y = 340;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF8AA0B0;
    /** Scroll of the background in the menu, in pixels per second. */
    private static final double SCROLL = 30.0;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Layer of the panel behind the heading and the options, over the background and its parade. */
    static final int PANEL_LAYER = MENU_LAYER - 1;
    /** Opacity of the panel, of the color of the band of the display. */
    static final float PANEL_ALPHA = 0.6F;
    /** The panel behind the heading and the options, a dark veil of the color of the band of the display. */
    private static final MenuFrame FRAME = MenuFrame.create(LAYOUT,
                                                                          HEADING_Y,
                                                                      HELP_Y,
                                                                      Hud.BAND_COLOR,
                                                                      PANEL_ALPHA,
                                                                      PANEL_LAYER);

    /** The game. */
    private final Game game;
    /** The input of the screen. */
    private final MenuUi pad;
    /** Options of each page. */
    private final Option[][] rows;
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
    }

    /**
     * Builds the options of every page: the CRT row of the options page and its page are offered only where the
     * platform has the CRT, which the launcher can offer after the creation of the game.
     *
     * @return The options of each page.
     */
    private Option[][] buildPages()
    {
        final Option back = Option.action("option.back", MenuScene::back).withGap();
        final List<Option> list = new ArrayList<>(List.of(
            Option.value("option.display", g -> g.getDisplay().getScreenLabel(g.getStrings()),
                         (g, step) -> g.getDisplay().cycleScreen(step)),
            Option.value("option.resolution", g -> g.getDisplay().getResolutionLabel(g.getStrings()),
                         (g, step) -> g.getDisplay().cycleResolution(step))
                  .appliesWhen(g -> g.getDisplay().hasResolution()),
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
            }),
            Option.action(CRT_LABEL, menu -> menu.open(CRT)).offeredWhen(g -> g.getDisplay().hasCrt()),
            Option.value("option.language",
                         g -> g.getStrings().getLanguage().getLabel(),
                         (g, step) -> g.getStrings().cycle(step)),
            Option.action(KEYS_LABEL, menu -> menu.open(KEYS)),
            back));
        return new Option[][]
        {
            {
                Option.value("option.lives", g -> Settings.number(g.getSettings().getLives()),
                             (g, step) -> g.getSettings().cycleLives(step)),
                Option.value("option.health", g -> Settings.number(g.getSettings().getHealth()),
                             (g, step) -> g.getSettings().cycleHealth(step)),
                Option.action("option.play", menu -> game.getMyMeadow().start(MyMeadow.Mode.SHIPPED)).withGap(),
                Option.action(OPTIONS_LABEL, menu -> menu.open(OPTIONS)),
                Option.action("option.my_play", menu -> game.getMyMeadow().start(MyMeadow.Mode.PLAY))
                      .appliesWhen(g -> g.getMyMeadow().isAvailable()),
                Option.action("option.my_edit", menu -> game.getMyMeadow().start(MyMeadow.Mode.EDIT))
                      .appliesWhen(g -> g.getMyMeadow().isAvailable()),
                Option.action("option.my_reset", menu -> game.getMyMeadow().reset())
                      .appliesWhen(g -> g.getMyMeadow().isAvailable()),
                Option.action("option.quit", menu -> game.quit())
            },
            list.toArray(new Option[0]),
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
     * @param label The key of the text of the label.
     * @param parameter The parameter, as {@link DisplayOptions#CRT_SCANLINE}.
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
     * Shows a page, its first option chosen.
     *
     * @param next The page.
     */
    private void open(int next)
    {
        game.saveSettings();
        screen.open(pages.get(next));
        page = next;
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
            screen.closePage();
            page = pages.getIndex(screen.getPage());
        }
    }

    /**
     * Returns the option the choice is on.
     *
     * @return The option, {@code null} while the menu is not entered or shows no page.
     */
    private Option getChosen()
    {
        return pages == null ? null : pages.getOption(getFocus());
    }

    /**
     * Returns the widget the choice is on.
     *
     * @return The widget, {@code null} while the menu is not entered or shows no page.
     */
    private Widget getFocus()
    {
        Widget focus = null;
        if (screen != null)
        {
            final com.b3dgs.lionengine.ui.Page top = screen.getPage();
            if (top != null)
            {
                focus = top.getFocus();
            }
        }
        return focus;
    }

    /**
     * Tells whether a key option waits for the next key pressed: it is the one chosen, while a key is captured.
     *
     * @param option The option.
     * @return {@code true} if it shows {@code ...}.
     */
    boolean isWaiting(Option option)
    {
        return option.isKey() && game.getControls().getInput().isCapturing() && option.equals(getChosen());
    }

    @Override
    public void enter()
    {
        screen = new UiScreen(MenuUi.theme(game.getAssets().getFont(), LAYOUT.scale(), CREAM, DIM, GREEN),
                              game.getAssets().getCache(),
                              game.getTextures());
        pages = new MenuWidgets<>(game, screen, LAYOUT, LAYOUT.getTop(game.getAssets().getFont()), rows,
                                  this::isWaiting);
        screen.setListener(this);
        page = MAIN;
        pages.open(screen, MAIN, rows[MAIN][PLAY_ROW]);
    }

    @Override
    public void update(double stepSeconds)
    {
        pages.refresh();
        final MenuInput input = game.getControls().getInput();
        if (input.isCapturing())
        {
            final Option chosen = getChosen();
            if (chosen != null && input.capture(game.getSettings().getKeys(), chosen.slot()))
            {
                game.getControls().apply(game.getSettings());
                game.getSounds().playMenu();
            }
        }
        else
        {
            pad.update(screen, stepSeconds);
            final int now = pages.getIndex(screen.getPage());
            if (now != page)
            {
                game.saveSettings();
                game.getSounds().playMenu();
                page = now;
            }
        }
    }

    @Override
    public void onFocused(Widget widget)
    {
        game.getSounds().playMenu();
    }

    @Override
    public void onActivated(Widget widget)
    {
        game.getSounds().playMenu();
        final Option option = pages.getOption(widget);
        if (option.action() != null)
        {
            option.action().accept(this);
        }
        else if (option.isKey())
        {
            game.getControls().getInput().startCapture();
        }
    }

    @Override
    public void onChanged(Widget widget)
    {
        game.getSounds().playMenu();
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
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        final double scroll = backdrop.getTime() * SCROLL;
        backdrop.render(scroll);
        backdrop.renderParade(scroll);
        renderPanel();
        final GameText text = game.getText();
        text.drawTitle(TITLE_START, TITLE_END, Game.WIDTH / 2.0, TITLE_Y, TITLE_SCALE, ORANGE, GREEN);
        text.drawCentered(game.getStrings().get(HEADINGS[page]), Game.WIDTH / 2.0, HEADING_Y, 1, WHITE);
        screen.render(game.getCommands(), MENU_LAYER);
        final boolean capturing = game.getControls().getInput().isCapturing();
        final String help = page == MAIN ? HELP_MAIN : HELP;
        final String shown = game.getStrings().get(capturing ? CAPTURE : help);
        text.drawCentered(shown, Game.WIDTH / 2.0, HELP_Y, 1, capturing ? ORANGE : CREAM);
    }

    /**
     * Draws the panel behind the heading and the options of the page shown: a dark veil, so that their pale text
     * reads over the clouds, the snow and the far meadow of the background (ADR-0301). It ends above the help line,
     * which a long page reaches: a margin is left between the two.
     */
    private void renderPanel()
    {
        FRAME.draw(game.getCommands(), game.getAssets().getWhite(), pages.getBottom(page));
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
     * Returns the page shown, for the tests.
     *
     * @return {@code 0} main, {@code 1} options, {@code 2} keys, {@code 3} CRT.
     */
    int getPage()
    {
        return page;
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
     * Returns the rank of the option the choice is on, for the tests.
     *
     * @return The rank among the options shown, {@code -1} for none.
     */
    int getChosenRank()
    {
        final Widget chosen = getFocus();
        int rank = -1;
        for (int i = 0; i < size(); i++)
        {
            if (pages.get(page, i) == chosen)
            {
                rank = i;
            }
        }
        return rank;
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
}
