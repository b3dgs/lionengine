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

import com.b3dgs.lionengine.runtime.Scene;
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
 * The menu: the title, a page of options, a help line, and a puffer chased by jellies along the bottom.
 *
 * <p>
 * The arrows choose an option and change its value, a held arrow repeats, {@code ENTER} activates it, {@code ESCAPE}
 * goes back to the previous page or quits from the main page; the mouse chooses the option under the pointer and a
 * click activates it. A key option waits for the next key pressed ({@code ESCAPE} cancels). An option that does not
 * apply is dimmed and skipped. The options are the widgets of a {@code ui} screen ({@link MenuWidgets}), made when the
 * menu is entered. Display and volume changes apply at once.
 * </p>
 */
final class MenuScene implements Scene, UiListener
{
    /** Color of the first part of the title, the gold of the pearls. */
    static final int GOLD = 0xFFFFD34D;
    /** Color of the second part of the title and of the markers. */
    static final int CORAL = 0xFFFF7AB8;
    /** Color of the chosen option and of the main text. */
    static final int WHITE = 0xFFFFFFFF;
    /** Color of the other options and the help. */
    static final int FOAM = 0xFFB8E8FF;

    /** Title, first part. */
    private static final String TITLE_START = "PEARL ";
    /** Title, second part. */
    private static final String TITLE_END = "PUFF";
    /** Key of the help line of the main page. */
    private static final String HELP_MAIN = "menu.help.main";
    /** Key of the help line of the other pages. */
    private static final String HELP = "menu.help";
    /** Key of the help line while a key is captured, the label of the key option its argument. */
    private static final String CAPTURE = "menu.capture";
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
    /** The screen of the options, created when the menu is entered, on the runtime thread, closed with the scene. */
    private UiScreen screen;
    /** The widgets of the pages. */
    private MenuWidgets<Game, Option> pages;
    /** Page shown. */
    private Page shown = Page.MAIN;
    /** Help line while a key is captured, built when the capture starts. */
    private String capturePrompt = "";

    /**
     * Creates the menu, on its main page once it is entered, the choice on {@code PLAY}.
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
    }

    /**
     * Shows a page, its first option chosen.
     *
     * @param next The page.
     */
    void open(Page next)
    {
        game.saveSettings();
        screen.open(pages.get(next.ordinal()));
        shown = next;
    }

    /**
     * Goes back to the previous page, its option that opened this page chosen, or quits from the main page.
     */
    void back()
    {
        game.saveSettings();
        if (shown == Page.MAIN)
        {
            game.quit();
        }
        else
        {
            screen.closePage();
            shown = Page.of(pages.getIndex(screen.getPage()));
        }
    }

    /**
     * Waits for the next key pressed, to bind it to the chosen key option.
     *
     * @param option The key option.
     */
    void capture(Option option)
    {
        capturePrompt = game.getStrings().append(new StringBuilder(), CAPTURE, option.getLabel(game)).toString();
        game.getControls().getInput().startCapture();
    }

    /**
     * Tells whether a key option waits for the next key pressed: it is the one chosen, while a key is captured.
     *
     * @param option The option.
     * @return {@code true} if it shows {@code ...}.
     */
    boolean isWaiting(Option option)
    {
        return option.isKey() && game.getControls().getInput().isCapturing() && getSelected() == option;
    }

    @Override
    public void enter()
    {
        screen = new UiScreen(MenuUi.theme(game.getAssets().getFont(), LAYOUT.scale(), FOAM, DIM, CORAL),
                              game.getAssets().getCache(),
                              game.getTextures());
        pages = new MenuWidgets<>(game, screen, LAYOUT, LAYOUT.getTop(game.getAssets().getFont()), Page.getRows(),
                                  this::isWaiting);
        screen.setListener(this);
        shown = Page.MAIN;
        pages.open(screen, Page.MAIN.ordinal(), Option.PLAY);
    }

    @Override
    public void update(double stepSeconds)
    {
        pages.refresh();
        final MenuInput input = game.getControls().getInput();
        if (input.isCapturing())
        {
            capture(input);
        }
        else
        {
            pad.update(screen, stepSeconds);
            final Page now = Page.of(pages.getIndex(screen.getPage()));
            if (now != shown)
            {
                game.saveSettings();
                game.getSounds().playMenu();
                shown = now;
            }
        }
    }

    /**
     * Binds the key pressed at this step, if any, to the chosen key option.
     *
     * @param input The input.
     */
    private void capture(MenuInput input)
    {
        final Option selected = getSelected();
        if (selected != null && input.capture(game.getSettings().getKeys(), selected.getSlot()))
        {
            game.getControls().apply(game.getSettings());
            game.getSounds().playMenu();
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
        pages.getOption(widget).activate(game, this);
    }

    @Override
    public void onChanged(Widget widget)
    {
        game.getSounds().playMenu();
        final Option option = pages.getOption(widget);
        final int step = MenuSteps.take((Choice) widget);
        if (pad.isActivation())
        {
            option.activate(game, this);
        }
        else
        {
            option.change(game, step);
        }
    }

    @Override
    public void onBack(com.b3dgs.lionengine.ui.Page page)
    {
        back();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Backdrop backdrop = game.getBackdrop();
        backdrop.advance(unscaledDeltaSeconds);
        backdrop.render();
        backdrop.renderParade();
        final GameText text = game.getText();
        text.drawTitle(TITLE_START, TITLE_END, Game.WIDTH / 2.0, TITLE_Y, TITLE_SCALE, GOLD, CORAL);
        text.drawCentered(shown.getHeading(game), Game.WIDTH / 2.0, HEADING_Y, 1, FOAM);
        FRAME.draw(game.getCommands(), game.getAssets().getWhite(), pages.getBottom(shown.ordinal()));
        screen.render(game.getCommands(), MENU_LAYER);
        text.drawRight(game.getControls().getSeats().getLabel(game.getStrings()),
                       (double) Game.WIDTH - PADS_MARGIN,
                       PADS_Y,
                       1,
                       DIM);
        final boolean capturing = game.getControls().getInput().isCapturing();
        final String help = game.getStrings().get(shown == Page.MAIN ? HELP_MAIN : HELP);
        text.drawCentered(capturing ? capturePrompt : help, Game.WIDTH / 2.0, HELP_Y, 1, capturing ? AQUA : FOAM);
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
     * Returns the option the choice is on.
     *
     * @return The option, {@code null} while the menu is not entered or shows no page.
     */
    Option getSelected()
    {
        Option selected = null;
        if (screen != null)
        {
            final com.b3dgs.lionengine.ui.Page top = screen.getPage();
            if (top != null)
            {
                selected = pages.getOption(top.getFocus());
            }
        }
        return selected;
    }

    /**
     * Returns the page shown.
     *
     * @return The page.
     */
    Page getPage()
    {
        return shown;
    }

    /**
     * Returns the number of options shown, for the tests.
     *
     * @return The number of options of the page on screen.
     */
    int size()
    {
        return pages.size(shown.ordinal());
    }

    /**
     * Returns the vertical bounds of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The top and the bottom of its widget, in pixels.
     */
    int[] getBounds(int index)
    {
        final Widget widget = pages.get(shown.ordinal(), index);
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
            FRAME.getLeft(), FRAME.getTop(), FRAME.getRight(), FRAME.getBottom(pages.getBottom(shown.ordinal()))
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
        return pages.get(shown.ordinal(), index).getLabel().toString();
    }

    /**
     * Returns the value of an option shown, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return The value, empty for an option that only acts.
     */
    String getValue(int index)
    {
        return pages.get(shown.ordinal(), index).getValueText().toString();
    }

    /**
     * Tells whether an option shown can be chosen, for the tests.
     *
     * @param index The rank of the option on screen.
     * @return {@code true} if it is not dimmed.
     */
    boolean isActive(int index)
    {
        return pages.get(shown.ordinal(), index).isEnabled();
    }
}
