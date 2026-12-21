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
 * The menu: the title, a page of options and a help line, over the animated background ({@link ShowcaseMenu}).
 *
 * <p>
 * Pages: the main page (who plays, the skill of the computer, the game speed, then, after one empty row, play,
 * options, quit), the options (the paddles, the view, the display, the CRT and the keys), the CRT page and the keys
 * page. The skill of the computer is dimmed and skipped unless a computer plays. The CRT row turns the CRT on and off
 * and, activated, opens its page. Display changes are requested at once, so the window changes while the menu is
 * open.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Options page. */
    static final int OPTIONS = 1;
    /** CRT page, offered with the CRT. */
    static final int CRT = 2;
    /** Keys page. */
    static final int KEYS = 3;
    /** Keys of the texts of the headings of the pages. */
    static final List<String> HEADINGS = List.of("page.main", "page.options", "page.crt", "page.keys");
    /** The options of each page, in their order on screen. */
    static final List<List<MenuOption<Game>>> PAGES = pages();

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 3;
    /** Title, first part. */
    private static final String TITLE_START = "NEON ";
    /** Title, second part. */
    private static final String TITLE_END = "RALLY";
    /** Key of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 86, 23, 136, 504);
    /** Scale of the title. */
    private static final int TITLE_SCALE = 5;
    /** Top of the title. */
    private static final int TITLE_Y = 12;
    /** Top of the heading. */
    private static final int HEADING_Y = 66;
    /** Top of the gamepad label. */
    private static final int PADS_Y = 2;
    /** Margin of the gamepad label to the right edge. */
    private static final int PADS_MARGIN = 6;
    /** Top of the help line. */
    private static final int HELP_Y = 344;
    /** Color of player 1, the first part of the title and the markers. */
    private static final int CYAN = 0xFF2DE2E6;
    /** Color of player 2, the second part of the title. */
    private static final int MAGENTA = 0xFFFF3F9E;
    /** Color of the other options. */
    private static final int LAVENDER = 0xFFB4AADC;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF5A5478;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the frame behind the heading and the options. */
    private static final int FRAME_COLOR = 0xFF0C0A24;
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
        final MenuOption<Game> difficulty = MenuOption.value("option.difficulty",
                                                             g -> g.getStrings()
                                                                   .getChoice(g.getSettings().getDifficulty()),
                                                             (g, step) -> g.getSettings().cycleDifficulty(step));
        final MenuOption<Game> play = MenuOption.action("option.play", Game::showMatch);
        return List.of(List.of(MenuOption.value("option.mode",
                                                g -> g.getStrings().getChoice(g.getSettings().getMode()),
                                                (g, step) -> g.getSettings().cycleMode(step)),
                               difficulty.appliesWhen(g -> g.getSettings().getMode() == Settings.Mode.VS_CPU
                                                           || g.getSettings().getMode().isDemo()),
                               MenuOption.value("option.speed",
                                                g -> g.getStrings().getChoice(g.getSettings().getSpeed()),
                                                (g, step) -> g.getSettings().cycleSpeed(step)),
                               play.withGap(),
                               MenuOption.page("option.options", OPTIONS),
                               MenuOption.action("option.quit", Game::quit)),
                       List.of(MenuOption.value("option.smoothness",
                                                g -> g.getStrings().getChoice(g.getSettings().getSmoothness()),
                                                (g, step) -> g.getSettings().cycleSmoothness(step)),
                               MenuOption.value("option.length",
                                                g -> g.getStrings().getChoice(g.getSettings().getLength()),
                                                (g, step) -> g.getSettings().cycleLength(step)),
                               MenuOption.value("option.view",
                                                g -> g.getStrings().getChoice(g.getSettings().getView()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().rotate();
                                                    g.getControls().apply(g.getSettings());
                                                }),
                               StandardOptions.display(),
                               StandardOptions.resolution(),
                               StandardOptions.crtSwitch(CRT),
                               StandardOptions.language(),
                               MenuOption.page("option.keys", KEYS),
                               back),
                       StandardOptions.crtPage(back),
                       List.of(MenuOption.key("option.up", MenuScene::keys, Settings.KEY_UP),
                               MenuOption.key("option.down", MenuScene::keys, Settings.KEY_DOWN),
                               MenuOption.key("option.left", MenuScene::keys, Settings.KEY_LEFT),
                               MenuOption.key("option.right", MenuScene::keys, Settings.KEY_RIGHT),
                               MenuOption.key("option.serve", MenuScene::keys, Settings.KEY_SERVE),
                               back));
    }

    /**
     * Returns the keys of the keyboard player.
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
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, LAVENDER, DIM, CYAN),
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
    public void enter()
    {
        super.enter();
        final Game game = getGame();
        game.getCourt().setView(game.getSettings().getView());
    }

    @Override
    public void update(double stepSeconds)
    {
        getGame().getCourt().update(stepSeconds);
        super.update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        game.getCourt().drawBackground(alpha);
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, CYAN, MAGENTA);
        text.drawCentered(game.getStrings().get(HEADINGS.get(getPage())), center, HEADING_Y, 1, LAVENDER);
        drawFrame(game.getAssets().getWhite());
        drawOptions(MENU_LAYER);
        text.drawRight(game.getControls().getSeats().getLabel(game.getStrings()),
                       (double) Game.WIDTH - PADS_MARGIN,
                       PADS_Y,
                       1,
                       DIM);
        final String help = getHelp(getPage() == MAIN ? HELP_MAIN : HELP);
        text.drawCentered(help, center, HELP_Y, 1, isCapturing() ? CYAN : LAVENDER);
    }
}
