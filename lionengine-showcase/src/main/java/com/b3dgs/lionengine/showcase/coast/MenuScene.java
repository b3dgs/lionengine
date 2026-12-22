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
package com.b3dgs.lionengine.showcase.coast;

import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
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
 * The menu: the title and one page of options over the road rolling by itself ({@link Attract}), the best score under
 * the title once there is one, and the help lines ({@link ShowcaseMenu}, ADR-0454).
 *
 * <p>
 * Main page: the difficulty, then, after one empty row, play, the options and quit. Options page: the display and its
 * resolution, the CRT where the platform offers it, the music and effects volumes, the rumble, the language and the way
 * back. The resolution is dimmed and skipped in a full window. Display and volume changes apply at once. A veil lies
 * under the options and another under the help lines, so that they read over the moving road.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Copper of the roadster, first part of the title. */
    static final int COPPER = 0xFFE8894A;
    /** Teal of the sea, second part of the title. */
    static final int TEAL = 0xFF3FC8C0;
    /** Color of the chosen option and of the heading. */
    static final int WHITE = 0xFFFFFFFF;
    /** Sand: the other options, the best score and the help. */
    static final int SAND = 0xFFF2D9A0;
    /** Violet of the dusk: an option that does not apply. */
    static final int DUSK = 0xFF8A6FB8;
    /** Options page. */
    static final int OPTIONS = 1;
    /** Where the options are put. */
    static final MenuLayout LAYOUT = new MenuLayout(2, 110, 24, 160, 480);
    /** The options of each page, in their order on screen. */
    static final List<List<MenuOption<Game>>> PAGES = pages();

    /** Rank of the play option on the main page, the one chosen when the menu is entered. */
    private static final int PLAY_ROW = 1;
    /** Heading under the title. */
    private static final String HEADING = "page.main";
    /** Heading under the title on the options page. */
    private static final String HEADING_OPTIONS = "page.options";
    /** Title, first part. */
    private static final String TITLE_START = "COPPER ";
    /** Title, second part. */
    private static final String TITLE_END = "COAST";
    /** Help line of the main page. */
    private static final String HELP = "menu.help.main";
    /** Help line of the options page. */
    private static final String HELP_OPTIONS = "menu.help";
    /** Help line of both pages when the game is played by touch. */
    private static final String HELP_TOUCH = "menu.help.touch";
    /** Line of the driving keys, on the main page. */
    private static final String DRIVE = "menu.drive";
    /** Label of the best score. */
    private static final String BEST = "menu.best";
    /** Scale of the title. */
    private static final int TITLE_SCALE = 6;
    /** Top of the title. */
    private static final int TITLE_Y = 8;
    /** Top of the heading. */
    private static final int HEADING_Y = 82;
    /** Offset of the shadow of the title, in pixels. */
    private static final int SHADOW = 3;
    /** Top of the best score, the first line inside the frame. */
    private static final int BEST_Y = 66;
    /** Top of the help line. */
    private static final int HELP_Y = 340;
    /** Top of the line of the driving keys. */
    private static final int DRIVE_Y = 324;
    /** Margin of the veil above the first help line, in pixels. */
    private static final int VEIL_MARGIN = 6;
    /** Layer of the fills of the options, under their texts on the text layer. */
    private static final int MENU_LAYER = Assets.TEXT_LAYER - 1;
    /** Color of the veils behind the options and the help, and of the shadow of the title. */
    private static final int FRAME_COLOR = 0xFF14122E;
    /** Opacity of the veils. */
    private static final float FRAME_ALPHA = 0.72F;
    /** Layer of the veils, over the road and under the fills of the options. */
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
        return List.of(List.of(MenuOption.value("option.difficulty",
                                                g -> g.getStrings().getChoice(g.getSettings().getDifficulty()),
                                                (g, step) -> g.getSettings().cycleDifficulty(step)),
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

    /**
     * Creates the menu.
     *
     * @param game The game.
     * @return The menu.
     */
    static MenuScene create(Game game)
    {
        return new MenuScene(game);
    }

    /** Line of the best score. */
    private final StringBuilder bestLine = new StringBuilder(CAPACITY);
    /** The revision of the texts of the line of the best score. */
    private int revision;

    /**
     * Creates the menu.
     *
     * @param game The game.
     */
    private MenuScene(Game game)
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
              new MenuLook(game.getAssets().getFont(), game.getAssets().getCache(), LAYOUT, SAND, DUSK, COPPER),
              MenuFrame.create(LAYOUT, BEST_Y, HELP_Y, FRAME_COLOR, FRAME_ALPHA, FRAME_LAYER),
              PAGES,
              PLAY_ROW);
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

    /**
     * Opens the main page; the best score of the run just ended is written to the settings file at once.
     */
    @Override
    public void enter()
    {
        super.enter();
        writeBest();
        getGame().saveSettings();
    }

    @Override
    public void update(double stepSeconds)
    {
        getGame().getAttract().update(stepSeconds);
        super.update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        game.getAttract().render(alpha);
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START,
                       TITLE_END,
                       center + SHADOW,
                       (double) TITLE_Y + SHADOW,
                       TITLE_SCALE,
                       FRAME_COLOR,
                       FRAME_COLOR);
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, COPPER, TEAL);
        if (isBestShown())
        {
            if (revision != strings.getRevision())
            {
                writeBest();
            }
            text.drawCentered(bestLine, center, BEST_Y, 1, SAND);
        }
        text.drawCentered(strings.get(isMain() ? HEADING : HEADING_OPTIONS), center, HEADING_Y, 1, WHITE);
        drawFrame(game.getAssets().getWhite());
        drawOptions(MENU_LAYER);
        renderHelp(text, center);
    }

    /**
     * Draws the help lines over their veil: the keys of the menu, and on the main page those of the drive above them; a
     * player by touch reads one line, the buttons of a run telling what they do.
     *
     * @param text The text.
     * @param center The center of the lines, in pixels.
     */
    private void renderHelp(GameText text, double center)
    {
        final GameStrings strings = getGame().getStrings();
        final boolean touch = getGame().getControls().isTouch();
        final boolean main = isMain();
        final boolean drive = main && !touch;
        renderVeil((drive ? DRIVE_Y : HELP_Y) - VEIL_MARGIN);
        if (drive)
        {
            text.drawCentered(strings.get(DRIVE), center, DRIVE_Y, 1, SAND);
        }
        final String keys = main ? HELP : HELP_OPTIONS;
        text.drawCentered(strings.get(touch ? HELP_TOUCH : keys), center, HELP_Y, 1, SAND);
    }

    /**
     * Draws the veil of the help lines, as wide as the frame.
     *
     * @param top The top of the veil, in pixels; it ends at the bottom of the frame.
     */
    private void renderVeil(int top)
    {
        final Image white = getGame().getAssets().getWhite();
        getGame().getCommands()
            .add(white.getTexture(), white.getTextureX(), white.getTextureY(), white.getWidth(), white.getHeight())
            .position(0.0F, (float) top)
            .scale((float) ((double) Game.WIDTH / white.getWidth()),
                   (float) ((double) (Game.HEIGHT - top) / white.getHeight()))
            .tint(FRAME_COLOR)
            .alpha(FRAME_ALPHA)
            .layer(FRAME_LAYER);
    }

    /**
     * Tells whether the best score is drawn: on the main page, once a run gave one.
     *
     * @return {@code true} if drawn.
     */
    boolean isBestShown()
    {
        return isMain() && getGame().getBest() > 0;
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
}
