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

import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuActions;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuUi;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The menu: the title over the drifting nebula, the moth beating its wings beside one page of options, the best score
 * of the session on the main page and a help line.
 *
 * <p>
 * Main page: the shields of the moth, then, after one empty row, play, the options and quit. Options page: the
 * display and its resolution, the CRT where the platform offers it, the music and effects volumes, the rumble, the
 * language and the way back. They are the widgets of a {@code ui} screen ({@link MenuPage}): the arrows or the pad
 * choose an option and change its value, a held arrow repeats, {@code ENTER} or the button {@code A} activates it,
 * {@code ESCAPE} goes back from the options page or quits from the main page; the pointer chooses the option under it
 * and a click activates it. The resolution is dimmed and skipped in a full window. Display and volume changes apply
 * at once.
 * </p>
 */
final class MenuScene implements Scene, UiListener
{
    /** Gold of the sparks, first part of the title. */
    static final int GOLD = 0xFFFFC854;
    /** Pink of the orbs, second part of the title and the markers. */
    static final int PINK = 0xFFFF54C4;
    /** Color of the chosen option and of the main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options and the help. */
    static final int LILAC = 0xFFD8C8FF;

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
    /** The frame behind the heading and the options. */
    private static final MenuFrame FRAME = MenuFrame.create(new MenuLayout(MenuPage.SCALE,
                                                                           MenuPage.FIRST_Y,
                                                                           MenuPage.ROW,
                                                                           MenuPage.LABEL_X,
                                                                           MenuPage.VALUE_X),
                                                            HEADING_Y,
                                                            HELP_Y,
                                                            FRAME_COLOR,
                                                            FRAME_ALPHA,
                                                            FRAME_LAYER);
    /** Capacity of the buffer of the best score. */
    private static final int CAPACITY = 32;

    /** The game. */
    private final Game game;
    /** The input of the screen. */
    private final MenuUi pad;
    /** Wings of the moth. */
    private final Animator wings = new Animator();
    /** Line of the best score. */
    private final StringBuilder bestLine = new StringBuilder(CAPACITY);
    /** The screen of the options, created when the menu is entered, on the runtime thread, closed with the scene. */
    private UiScreen screen;
    /** The widgets of the options. */
    private MenuPage options;

    /**
     * Creates the menu.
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
        wings.play(game.getAssets().getMoth().getAnimation(Assets.FLY));
    }

    @Override
    public void enter()
    {
        screen = new UiScreen(MenuUi.theme(game.getAssets().getFont(), MenuPage.SCALE, LILAC, DIM, PINK),
                              game.getAssets().getCache(),
                              game.getTextures());
        options = new MenuPage(game, screen);
        screen.setListener(this);
        options.openMain();
        options.refresh();
        writeBest();
    }

    /**
     * Writes the line of the best score, in the language of the player.
     */
    private void writeBest()
    {
        bestLine.setLength(0);
        game.getStrings().append(bestLine, BEST, String.valueOf(game.getBest()));
    }

    @Override
    public void update(double stepSeconds)
    {
        wings.update(stepSeconds);
        options.refresh();
        pad.update(screen, stepSeconds);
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
        final MenuEntry entry = options.getEntry(widget);
        if (entry == MenuEntry.PLAY)
        {
            game.showMatch();
        }
        else if (entry == MenuEntry.OPTIONS)
        {
            options.openOptions();
        }
        else if (entry == MenuEntry.BACK)
        {
            options.back();
        }
        else if (entry == MenuEntry.QUIT)
        {
            game.quit();
        }
    }

    @Override
    public void onChanged(Widget widget)
    {
        game.getSounds().playMenu();
        if (options.change(widget) == MenuEntry.LANGUAGE)
        {
            writeBest();
        }
    }

    @Override
    public void onBack(Page page)
    {
        if (options.isMain())
        {
            game.quit();
        }
        else
        {
            options.back();
        }
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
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
        final double center = Game.WIDTH / 2.0;
        text.drawTitle(TITLE_START, TITLE_END, center, TITLE_Y, TITLE_SCALE, GOLD, PINK);
        final boolean main = options.isMain();
        text.drawCentered(game.getStrings().get(main ? HEADING : HEADING_OPTIONS), center, HEADING_Y, 1, WHITE);
        FRAME.draw(game.getCommands(), game.getAssets().getWhite(), options.getBottom());
        screen.render(game.getCommands(), MENU_LAYER);
        if (isBestShown())
        {
            text.drawCentered(bestLine, center, BEST_Y, 1, GOLD);
        }
        text.drawCentered(game.getStrings().get(main ? HELP : HELP_OPTIONS), center, HELP_Y, 1, LILAC);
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
     * Tells whether the best score is drawn: on the main page only, the options page having rows where it stands.
     *
     * @return {@code true} on the main page, {@code false} on the options page.
     */
    boolean isBestShown()
    {
        return options.isMain();
    }

    /**
     * Returns the option chosen, for the tests.
     *
     * @return The option.
     */
    MenuEntry getChosen()
    {
        return options.getChosen();
    }

    /**
     * Returns the number of options shown, for the tests.
     *
     * @return The number of options on screen.
     */
    int size()
    {
        return options.size();
    }

    /**
     * Tells whether the main page is shown, for the tests.
     *
     * @return {@code true} for the main page, {@code false} for the options page.
     */
    boolean isMain()
    {
        return options.isMain();
    }

    /**
     * Tells whether an option is shown on its page, for the tests.
     *
     * @param entry The option.
     * @return {@code false} for the CRT on a platform without it.
     */
    boolean isShown(MenuEntry entry)
    {
        return options.get(entry).isVisible();
    }

    /**
     * Returns the label of an option, whatever the page, for the tests.
     *
     * @param entry The option.
     * @return The label, in the language of the player.
     */
    String getLabel(MenuEntry entry)
    {
        return options.get(entry).getLabel().toString();
    }

    /**
     * Returns the value of an option, whatever the page, for the tests.
     *
     * @param entry The option.
     * @return The value, empty for an option that only acts.
     */
    String getValue(MenuEntry entry)
    {
        return options.get(entry).getValueText().toString();
    }

    /**
     * Tells whether an option can be chosen, whatever the page, for the tests.
     *
     * @param entry The option.
     * @return {@code true} if it is not dimmed.
     */
    boolean isActive(MenuEntry entry)
    {
        return options.get(entry).isEnabled();
    }

    /**
     * Returns the vertical bounds of the rows of the main page, for the tests.
     *
     * @return The top of the first row and the bottom of the last one, in pixels.
     */
    int[] getMainBounds()
    {
        return new int[]
        {
            options.get(MenuEntry.SHIELDS).getY(),
            options.get(MenuEntry.QUIT).getY() + options.get(MenuEntry.QUIT).getHeight()
        };
    }

    /**
     * Returns the vertical bounds of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The top and the bottom of its widget, in pixels.
     */
    int[] getBounds(int index)
    {
        final Widget widget = options.get(index);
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
            FRAME.getLeft(), FRAME.getTop(), FRAME.getRight(), FRAME.getBottom(options.getBottom())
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
        return options.get(index).getLabel().toString();
    }

    /**
     * Returns the value of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The value, empty for an option that only acts.
     */
    String getValue(int index)
    {
        return options.get(index).getValueText().toString();
    }

    /**
     * Tells whether an option shown can be chosen, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return {@code true} if it is not dimmed.
     */
    boolean isActive(int index)
    {
        return options.get(index).isEnabled();
    }
}
