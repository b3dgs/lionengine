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

import java.util.List;

import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuActions;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuLook;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.StandardOptions;

/**
 * The menu: the title over the drifting nebula, the moth beating its wings beside one page of options, the best score
 * of the session on the main page and a help line ({@link ShowcaseMenu}).
 *
 * <p>
 * Main page: the shields of the moth, then, after one empty row, play, the options and quit. Options page: the
 * display and its resolution, the CRT where the platform offers it, the music and effects volumes, the rumble, the
 * language and the way back. The resolution is dimmed and skipped in a full window. Display and volume changes apply
 * at once.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Gold of the sparks, first part of the title. */
    static final int GOLD = 0xFFFFC854;
    /** Pink of the orbs, second part of the title and the markers. */
    static final int PINK = 0xFFFF54C4;
    /** Color of the chosen option and of the main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options and the help. */
    static final int LILAC = 0xFFD8C8FF;
    /** Options page. */
    static final int OPTIONS = 1;
    /** The options of each page, in their order on screen. */
    static final List<List<MenuOption<Game>>> PAGES = pages();

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 1;
    /** Heading under the title. */
    private static final String HEADING = "page.main";
    /** Heading under the title on the options page. */
    private static final String HEADING_OPTIONS = "page.options";
    /** Title, first part. */
    private static final String TITLE_START = "STAR ";
    /** Title, second part. */
    private static final String TITLE_END = "MOTH";
    /** Help line of the main page. */
    private static final String HELP = "menu.help.main";
    /** Help line of the options page. */
    private static final String HELP_OPTIONS = "menu.help";
    /** Label of the best score. */
    private static final String BEST = "menu.best";
    /** Where the options are put. */
    private static final MenuLayout LAYOUT = new MenuLayout(2, 110, 24, 210, 520);
    /** Scale of the title. */
    private static final int TITLE_SCALE = 6;
    /** Top of the title. */
    private static final int TITLE_Y = 14;
    /** Top of the heading. */
    private static final int HEADING_Y = 82;
    /** Top of the best score. */
    private static final int BEST_Y = 316;
    /** Top of the help line. */
    private static final int HELP_Y = 340;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF7A6CA8;
    /** Center of the moth, in pixels. */
    private static final float MOTH_X = 100.0F;
    /** Middle height of the moth, in pixels. */
    private static final int MOTH_Y = 200;
    /** Height of the bob of the moth, in pixels. */
    private static final double BOB = 12.0;
    /** Pulse of the bob of the moth, in radians per second. */
    private static final double BOB_PULSE = 2.2;
    /** Layer of the moth. */
    private static final int MOTH_LAYER = 6;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the frame behind the heading and the options. */
    private static final int FRAME_COLOR = 0xFF1A1038;
    /** Opacity of the frame. */
    private static final float FRAME_ALPHA = 0.6F;
    /** Layer of the frame, over the background and the moth and under the fills of the options. */
    private static final int FRAME_LAYER = Assets.TEXT_LAYER - 2;
    /** Capacity of the buffer of the best score. */
    private static final int CAPACITY = 32;

    /**
     * Lists the options of both pages, in their order on screen.
     *
     * @return The options of each page.
     */
    private static List<List<MenuOption<Game>>> pages()
    {
        final MenuOption<Game> play = MenuOption.action("option.play", Game::showMatch);
        final MenuOption<Game> crt = MenuOption.value("option.crt",
                                                      g -> g.getDisplay().getCrtLabel(g.getStrings()),
                                                      (g, step) -> g.getDisplay().toggleCrt());
        return List.of(List.of(MenuOption.value("option.shields",
                                                g -> Settings.label(g.getSettings().getShields()),
                                                (g, step) -> g.getSettings().changeShields(step)),
                               play.withGap(),
                               MenuOption.page("option.options", OPTIONS),
                               MenuOption.action("option.quit", Game::quit)),
                       List.of(StandardOptions.display(),
                               StandardOptions.resolution(),
                               crt.offeredWhen(g -> g.getDisplay().hasCrt()),
                               MenuOption.value("option.music",
                                                g -> Settings.label(g.getSettings().getMusic()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().changeMusic(step);
                                                    g.applyVolumes();
                                                }),
                               MenuOption.value("option.effects",
                                                g -> Settings.label(g.getSettings().getEffects()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().changeEffects(step);
                                                    g.applyVolumes();
                                                }),
                               MenuOption.value("option.rumble",
                                                g -> g.getStrings().get(g.getSettings().getRumbleKey()),
                                                (g, step) ->
                                                {
                                                    g.getSettings().toggleRumble();
                                                    g.applyRumble();
                                                }),
                               StandardOptions.language(),
                               StandardOptions.back()));
    }

    /** Wings of the moth. */
    private final Animator wings = new Animator();
    /** Line of the best score. */
    private final StringBuilder bestLine = new StringBuilder(CAPACITY);
    /** The revision of the texts of the line of the best score. */
    private int revision;

    /**
     * Creates the menu.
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
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, LILAC, DIM, PINK),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, FRAME_COLOR, FRAME_ALPHA, FRAME_LAYER),
              PAGES,
              PLAY_ROW);

        wings.play(game.getAssets().getMoth().getAnimation(Assets.FLY));
    }

    /**
     * Writes the line of the best score, in the language of the player.
     */
    private void writeBest()
    {
        final GameStrings strings = getGame().getStrings();
        bestLine.setLength(0);
        strings.append(bestLine, BEST, String.valueOf(getGame().getBest()));
        revision = strings.getRevision();
    }

    @Override
    protected void play(Cue cue)
    {
        getGame().getSounds().playMenu();
    }

    @Override
    public void enter()
    {
        super.enter();
        writeBest();
    }

    @Override
    public void update(double stepSeconds)
    {
        wings.update(stepSeconds);
        super.update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        backdrop.render();
        final SpriteSheet sheet = game.getAssets().getMoth();
        final int cell = wings.getFrame();
        final double bob = Math.sin(backdrop.getTime() * BOB_PULSE) * BOB;
        game.getCommands()
            .add(sheet.getImage().getTexture(),
                 sheet.getCellX(cell),
                 sheet.getCellY(cell),
                 sheet.getCellWidth(),
                 sheet.getCellHeight())
            .position(MOTH_X, (float) (MOTH_Y + bob))
            .pivot((float) (sheet.getCellWidth() / 2.0), (float) (sheet.getCellHeight() / 2.0))
            .scale(2.0F, 2.0F)
            .layer(MOTH_LAYER);
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, GOLD, PINK);
        final boolean main = isMain();
        text.drawCentered(strings.get(main ? HEADING : HEADING_OPTIONS), center, HEADING_Y, 1, WHITE);
        drawFrame(game.getAssets().getWhite());
        drawOptions(MENU_LAYER);
        if (isBestShown())
        {
            if (revision != strings.getRevision())
            {
                writeBest();
            }
            text.drawCentered(bestLine, center, BEST_Y, 1, GOLD);
        }
        text.drawCentered(strings.get(main ? HELP : HELP_OPTIONS), center, HELP_Y, 1, LILAC);
    }

    /**
     * Tells whether the best score is drawn: on the main page, where the short page leaves its line free; the longer
     * options page reaches it.
     *
     * @return {@code true} on the main page.
     */
    boolean isBestShown()
    {
        return isMain();
    }

    /**
     * Tells whether the main page is shown.
     *
     * @return {@code true} on the main page, {@code false} on the options page.
     */
    boolean isMain()
    {
        return getPage() == MAIN;
    }

    /**
     * Returns the vertical bounds of the rows shown, for the tests.
     *
     * @return The top of the first option and the bottom of the last one, in pixels.
     */
    int[] getMainBounds()
    {
        return new int[]
        {
            getBounds(0)[0], getBounds(size() - 1)[1]
        };
    }
}
