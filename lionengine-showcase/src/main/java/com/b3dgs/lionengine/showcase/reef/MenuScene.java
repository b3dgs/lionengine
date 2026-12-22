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
package com.b3dgs.lionengine.showcase.reef;

import java.util.ArrayList;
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
 * The menu: the title, a page of options, a help line, and a puffer chased by jellies along the bottom
 * ({@link ShowcaseMenu}).
 *
 * <p>
 * Pages: the main page (the players, their side, the jellies, the maze, the skill of the computer and the lives,
 * then, after one empty row, play, options, quit), the options (the display, the volumes, the CRT, the language and
 * the keys), the CRT page and the keys page of both players. The CRT row turns the CRT on and off and, activated,
 * opens its page. Display and volume changes apply at once.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Color of the first part of the title, the gold of the pearls. */
    static final int GOLD = 0xFFFFD34D;
    /** Color of the second part of the title and of the markers. */
    static final int CORAL = 0xFFFF7AB8;
    /** Color of the chosen option and of the main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options and the help. */
    static final int FOAM = 0xFFB8E8FF;
    /** Options page. */
    static final int OPTIONS = 1;
    /** CRT page, offered with the CRT. */
    static final int CRT = 2;
    /** Keys page. */
    static final int KEYS = 3;
    /** Keys of the texts of the headings of the pages. */
    static final List<String> HEADINGS = List.of("page.main", "page.options", "page.crt", "page.keys");
    /** Keys of the texts of the labels of the keys, by key slot: the moves of player 1, then those of player 2. */
    private static final List<String> KEY_LABELS = List.of("option.p1_up",
                                                           "option.p1_left",
                                                           "option.p1_down",
                                                           "option.p1_right",
                                                           "option.p2_up",
                                                           "option.p2_left",
                                                           "option.p2_down",
                                                           "option.p2_right");
    /** The options of each page, in their order on screen. */
    static final List<List<MenuOption<Game>>> PAGES = pages();

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 6;
    /** Title, first part. */
    private static final String TITLE_START = "PEARL ";
    /** Title, second part. */
    private static final String TITLE_END = "PUFF";
    /** Key of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 86, 22, 150, 490);
    /** Scale of the title. */
    private static final int TITLE_SCALE = 5;
    /** Top of the title. */
    private static final int TITLE_Y = 10;
    /** Top of the heading. */
    private static final int HEADING_Y = 66;
    /** Top of the gamepad label. */
    private static final int PADS_Y = 2;
    /** Margin of the gamepad label to the right edge. */
    private static final int PADS_MARGIN = 6;
    /** Top of the help line. */
    private static final int HELP_Y = 346;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF4A6A8A;
    /** Color of the help line while a key is captured. */
    private static final int AQUA = 0xFF5CF2E6;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the frame behind the heading and the options. */
    private static final int FRAME_COLOR = 0xFF0A2A4A;
    /** Opacity of the frame. */
    private static final float FRAME_ALPHA = 0.6F;
    /** Layer of the frame, over the background and under the fills of the options. */
    private static final int FRAME_LAYER = Assets.TEXT_LAYER - 2;

    /**
     * Lists the options of every page, in their order on screen.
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
                                                    g.getSounds().setVolumes(g.getSettings());
                                                }),
                               MenuOption.value("option.effects",
                                                g -> Settings.number(g.getSettings().getEffects()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().cycleEffects(step);
                                                    g.getSounds().setVolumes(g.getSettings());
                                                }),
                               StandardOptions.crtSwitch(CRT),
                               StandardOptions.language(),
                               MenuOption.page("option.keys", KEYS),
                               back),
                       StandardOptions.crtPage(back),
                       keysPage(back));
    }

    /**
     * Lists the options of the main page: the settings of a game, then play, options and quit.
     *
     * @return The options, in their order on screen.
     */
    private static List<MenuOption<Game>> mainPage()
    {
        final MenuOption<Game> play = MenuOption.action("option.play", Game::showMatch);
        return List.of(MenuOption.value("option.players",
                                        g -> Settings.number(g.getSettings().getPlayers()),
                                        (g, step) -> g.getSettings().cyclePlayers(step)),
                       MenuOption.value("option.side",
                                        g -> g.getStrings().getChoice(g.getSettings().getSide()),
                                        (g, step) -> g.getSettings().cycleSide(step)),
                       MenuOption.value("option.jellies",
                                        g -> Settings.number(g.getSettings().getHunters()),
                                        (g, step) -> g.getSettings().cycleHunters(step)),
                       MenuOption.value("option.maze",
                                        g -> g.getStrings().get(g.getSettings().getMazeKey()),
                                        (g, step) -> g.getSettings().cycleMaze(step)),
                       MenuOption.value("option.difficulty",
                                        g -> g.getStrings().getChoice(g.getSettings().getDifficulty()),
                                        (g, step) -> g.getSettings().cycleDifficulty(step)),
                       MenuOption.value("option.lives",
                                        g -> Settings.number(g.getSettings().getLives()),
                                        (g, step) -> g.getSettings().cycleLives(step)),
                       play.withGap(),
                       MenuOption.page("option.options", OPTIONS),
                       MenuOption.action("option.quit", Game::quit));
    }

    /**
     * Lists the options of the keys page: one per key slot, then the way back.
     *
     * @param back The way back.
     * @return The options, in their order on screen.
     */
    private static List<MenuOption<Game>> keysPage(MenuOption<Game> back)
    {
        final List<MenuOption<Game>> rows = new ArrayList<>();
        for (int slot = 0; slot < KEY_LABELS.size(); slot++)
        {
            rows.add(MenuOption.key(KEY_LABELS.get(slot), MenuScene::keys, slot));
        }
        rows.add(back);
        return rows;
    }

    /**
     * Returns the keys of the players.
     *
     * @param game The game.
     * @return The keys of its settings.
     */
    private static KeySlots keys(Game game)
    {
        return game.getSettings().getKeys();
    }

    /**
     * Creates the menu, on its main page once it is entered, the choice on play.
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
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, FOAM, DIM, CORAL),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, FRAME_COLOR, FRAME_ALPHA, FRAME_LAYER),
              PAGES,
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
        backdrop.render();
        backdrop.renderParade();
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, GOLD, CORAL);
        text.drawCentered(game.getStrings().get(HEADINGS.get(getPage())), center, HEADING_Y, 1, FOAM);
        drawFrame(game.getAssets().getWhite());
        drawOptions(MENU_LAYER);
        text.drawRight(game.getControls().getSeats().getLabel(game.getStrings()),
                       (double) Game.WIDTH - PADS_MARGIN,
                       PADS_Y,
                       1,
                       DIM);
        final String help = getHelp(getPage() == MAIN ? HELP_MAIN : HELP);
        text.drawCentered(help, center, HELP_Y, 1, isCapturing() ? AQUA : FOAM);
    }
}
