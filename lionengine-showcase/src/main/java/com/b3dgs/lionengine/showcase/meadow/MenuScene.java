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

import java.util.List;

import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuActions;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuLook;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.StandardOptions;

/**
 * The menu: the title over the meadow, a page of options, a help line, and the fox running from a hedgehog along the
 * bottom ({@link ShowcaseMenu}).
 *
 * <p>
 * Pages: the main page (lives and health, then, after one empty row, play, options, play my meadow, edit my meadow,
 * reset my meadow ({@link MyMeadow}, dimmed without a writable storage), quit), the options (display,
 * resolution, music and effects volumes, the rumble, the CRT where the platform offers it, the language, keys), the
 * keys (run left, run right, jump) and the CRT (on or off and its four parameters). The resolution is dimmed and
 * skipped in a full window. Display and volume changes apply at once.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Orange of the fox, first part of the title. */
    static final int ORANGE = 0xFFFF9A2E;
    /** Green of the meadow, second part of the title and the markers. */
    static final int GREEN = 0xFF7CE04A;
    /** Color of the chosen option and of the main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options and the help. */
    static final int CREAM = 0xFFFFF4D6;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Layer of the panel behind the heading and the options, over the background and its parade. */
    static final int PANEL_LAYER = MENU_LAYER - 1;
    /** Opacity of the panel, of the color of the band of the display. */
    static final float PANEL_ALPHA = 0.6F;

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 2;
    /** Options page. */
    private static final int OPTIONS = 1;
    /** Keys page. */
    private static final int KEYS = 2;
    /** CRT page, offered with the CRT. */
    private static final int CRT = 3;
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

    /**
     * Lists the options of every page: the CRT row and its page are offered where the platform has the CRT.
     *
     * @return The options of each page.
     */
    private static List<List<MenuOption<Game>>> pages()
    {
        final MenuOption<Game> back = StandardOptions.back();
        return List.of(mainPage(),
                       List.of(StandardOptions.display(),
                               StandardOptions.resolution(),
                               MenuOption.value("option.music",
                                                g -> Settings.number(g.getSettings().getMusic()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().cycleMusic(step);
                                                    g.applyVolumes();
                                                }),
                               MenuOption.value("option.effects",
                                                g -> Settings.number(g.getSettings().getEffects()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().cycleEffects(step);
                                                    g.applyVolumes();
                                                }),
                               MenuOption.value("option.rumble",
                                                g -> g.getStrings().get(g.getSettings().getRumbleKey()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().toggleRumble();
                                                    g.applyRumble();
                                                }),
                               StandardOptions.crt(CRT),
                               StandardOptions.language(),
                               MenuOption.page("option.keys", KEYS),
                               back),
                       List.of(MenuOption.key("option.run_left", MenuScene::keys, Settings.LEFT),
                               MenuOption.key("option.run_right", MenuScene::keys, Settings.RIGHT),
                               MenuOption.key("option.jump", MenuScene::keys, Settings.JUMP),
                               back),
                       StandardOptions.crtPage(back));
    }

    /**
     * Lists the options of the main page: the meadow of the player is dimmed without a writable storage.
     *
     * @return The options, in their order on screen.
     */
    private static List<MenuOption<Game>> mainPage()
    {
        final MenuOption<Game> play = MenuOption.action("option.play",
                                                        g -> g.getMyMeadow().start(MyMeadow.Mode.SHIPPED));
        final MenuOption<Game> myPlay = MenuOption.action("option.my_play",
                                                          g -> g.getMyMeadow().start(MyMeadow.Mode.PLAY));
        final MenuOption<Game> myEdit = MenuOption.action("option.my_edit",
                                                          g -> g.getMyMeadow().start(MyMeadow.Mode.EDIT));
        final MenuOption<Game> myReset = MenuOption.action("option.my_reset", g -> g.getMyMeadow().reset());
        return List.of(MenuOption.value("option.lives",
                                        g -> Settings.number(g.getSettings().getLives()),
                                        (g, step) -> g.getSettings().cycleLives(step)),
                       MenuOption.value("option.health",
                                        g -> Settings.number(g.getSettings().getHealth()),
                                        (g, step) -> g.getSettings().cycleHealth(step)),
                       play.withGap(),
                       MenuOption.page("option.options", OPTIONS),
                       myPlay.appliesWhen(g -> g.getMyMeadow().isAvailable()),
                       myEdit.appliesWhen(g -> g.getMyMeadow().isAvailable()),
                       myReset.appliesWhen(g -> g.getMyMeadow().isAvailable()),
                       MenuOption.action("option.quit", Game::quit));
    }

    /**
     * Returns the keys of the game.
     *
     * @param game The game.
     * @return The keys of its settings.
     */
    private static KeySlots keys(Game game)
    {
        return game.getSettings().getKeys();
    }

    /**
     * Creates the menu, on its main page once it is entered.
     *
     * @param game The game.
     */
    MenuScene(Game game)
    {
        super(game,
              game.getControls().getInput(),
              new MenuActions(Controls.UP,
                              Controls.DOWN,
                              Controls.LEFT,
                              Controls.RIGHT,
                              Controls.CONFIRM,
                              Controls.BACK,
                              Controls.CLICK),
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, CREAM, DIM, GREEN),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, Hud.BAND_COLOR, PANEL_ALPHA, PANEL_LAYER),
              pages(),
              PLAY_ROW);
    }

    @Override
    protected void play(Cue cue)
    {
        getGame().getSounds().playMenu();
    }

    @Override
    protected void onKeyBound()
    {
        final Game game = getGame();
        game.getControls().apply(game.getSettings());
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        final double scroll = backdrop.getTime() * SCROLL;
        backdrop.render(scroll);
        backdrop.renderParade(scroll);
        drawFrame(game.getAssets().getWhite());
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, ORANGE, GREEN);
        text.drawCentered(game.getStrings().get(HEADINGS[getPage()]), center, HEADING_Y, 1, WHITE);
        drawOptions(MENU_LAYER);
        final String help = getHelp(getPage() == MAIN ? HELP_MAIN : HELP);
        text.drawCentered(help, center, HELP_Y, 1, isCapturing() ? ORANGE : CREAM);
    }
}
