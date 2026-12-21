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

import com.b3dgs.lionengine.graphics.Image;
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
 * The menu: the title and one page of options over the road rolling by itself ({@link Attract}), the best score under
 * the title once there is one, and the help lines (ADR-0454).
 *
 * <p>
 * Main page: the difficulty, then, after one empty row, play, the options and quit. Options page: the display and its
 * resolution, the CRT where the platform offers it, the music and effects volumes, the rumble, the language and the way
 * back. They are the widgets of a {@code ui} screen ({@link MenuPage}): the arrows or the pad choose an option and
 * change its value, a held arrow repeats, {@code ENTER} or the button {@code A} activates it, {@code ESCAPE} goes back
 * from the options page or quits from the main page; the pointer or the finger chooses the option under it and a click
 * or a tap activates it. The resolution is dimmed and skipped in a full window. Display and volume changes apply at
 * once. A veil lies under the options and another under the help lines, so that they read over the moving road.
 * </p>
 */
final class MenuScene implements Scene, UiListener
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
    /** The frame behind the best score, the heading and the options. */
    private static final MenuFrame FRAME = MenuFrame.create(new MenuLayout(MenuPage.SCALE,
                                                                           MenuPage.FIRST_Y,
                                                                           MenuPage.ROW,
                                                                           MenuPage.LABEL_X,
                                                                           MenuPage.VALUE_X),
                                                            BEST_Y,
                                                            HELP_Y,
                                                            FRAME_COLOR,
                                                            FRAME_ALPHA,
                                                            FRAME_LAYER);
    /** Capacity of the buffer of the best score. */
    private static final int CAPACITY = 32;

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

    /** The game. */
    private final Game game;
    /** The input of the screen. */
    private final MenuUi pad;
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
    private MenuScene(Game game)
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
    }

    @Override
    public void enter()
    {
        screen = new UiScreen(MenuUi.theme(game.getAssets().getFont(), MenuPage.SCALE, SAND, DUSK, COPPER),
                              game.getAssets().getCache(),
                              game.getTextures());
        options = new MenuPage(game, screen);
        screen.setListener(this);
        options.openMain();
        options.refresh();
        writeBest();
        game.saveSettings();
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
        game.getAttract().update(stepSeconds);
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
        game.getAttract().render(alpha);
        final GameText text = game.getText();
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
            text.drawCentered(bestLine, center, BEST_Y, 1, SAND);
        }
        final String heading = options.isMain() ? HEADING : HEADING_OPTIONS;
        text.drawCentered(game.getStrings().get(heading), center, HEADING_Y, 1, WHITE);
        FRAME.draw(game.getCommands(), game.getAssets().getWhite(), options.getBottom());
        screen.render(game.getCommands(), MENU_LAYER);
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
        final boolean touch = game.getControls().isTouch();
        final boolean main = options.isMain();
        final boolean drive = main && !touch;
        renderVeil((drive ? DRIVE_Y : HELP_Y) - VEIL_MARGIN);
        if (drive)
        {
            text.drawCentered(game.getStrings().get(DRIVE), center, DRIVE_Y, 1, SAND);
        }
        final String keys = main ? HELP : HELP_OPTIONS;
        text.drawCentered(game.getStrings().get(touch ? HELP_TOUCH : keys), center, HELP_Y, 1, SAND);
    }

    /**
     * Draws the veil of the help lines, as wide as the frame.
     *
     * @param top The top of the veil, in pixels; it ends at the bottom of the frame.
     */
    private void renderVeil(int top)
    {
        final Image white = game.getAssets().getWhite();
        game.getCommands()
            .add(white.getTexture(), white.getTextureX(), white.getTextureY(), white.getWidth(), white.getHeight())
            .position(0.0F, (float) top)
            .scale((float) ((double) Game.WIDTH / white.getWidth()),
                   (float) ((double) (Game.HEIGHT - top) / white.getHeight()))
            .tint(FRAME_COLOR)
            .alpha(FRAME_ALPHA)
            .layer(FRAME_LAYER);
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
     * Tells whether the best score is drawn: on the main page, once a run gave one.
     *
     * @return {@code true} if drawn.
     */
    boolean isBestShown()
    {
        return options.isMain() && game.getBest() > 0;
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
     * Returns the vertical bounds of an option, whatever the page, for the tests.
     *
     * @param entry The option.
     * @return The top and the bottom of its widget, in pixels.
     */
    int[] getBounds(MenuEntry entry)
    {
        final Widget widget = options.get(entry);
        return new int[]
        {
            widget.getY(), widget.getY() + widget.getHeight()
        };
    }

    /**
     * Returns the vertical edges of the frame of the page shown, for the tests.
     *
     * @return The top and the bottom edges, in pixels.
     */
    int[] getFrame()
    {
        return new int[]
        {
            FRAME.getTop(), FRAME.getBottom(options.getBottom())
        };
    }
}
