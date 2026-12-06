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

import java.util.Arrays;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuList;

/**
 * The menu: the title, a page of options, a help line, and a puffer chased by jellies along the bottom.
 *
 * <p>
 * The arrows choose an option and change its value, {@code ENTER} activates it, {@code ESCAPE} goes back to the
 * previous page or quits from the main page; the mouse chooses the option under the pointer and a click activates it.
 * A key option waits for the next key pressed ({@code ESCAPE} cancels). An option that does not apply is dimmed and
 * skipped ({@link MenuList}). Display and volume changes apply at once.
 * </p>
 */
final class MenuScene implements Scene, MenuList.Entries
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
    /** Help line of the main page. */
    private static final String HELP_MAIN = "ARROWS OR MOUSE: CHOOSE   ENTER OR CLICK: SELECT   ESC: QUIT";
    /** Help line of the other pages. */
    private static final String HELP = "ARROWS OR MOUSE: CHOOSE   ENTER OR CLICK: SELECT   ESC: BACK";
    /** Start of the help line while a key is captured. */
    private static final String CAPTURE_START = "PRESS THE NEW KEY FOR ";
    /** End of the help line while a key is captured. */
    private static final String CAPTURE_END = "  -  ESC: CANCEL";
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";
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
    /** Top of the first option. */
    private static final int FIRST_Y = 86;
    /** Height of an option row. */
    private static final int ROW = 22;
    /** Left edge of the labels. */
    private static final int LABEL_X = 150;
    /** Right edge of the values. */
    private static final int VALUE_X = 490;
    /** Top of the help line. */
    private static final int HELP_Y = 346;
    /** Color of an option that does not apply. */
    private static final int DIM = 0xFF4A6A8A;
    /** Color of the help line while a key is captured. */
    private static final int AQUA = 0xFF5CF2E6;

    /** The game. */
    private final Game game;
    /** Options on screen. */
    private final MenuList list;
    /** Page shown. */
    private Page page = Page.MAIN;
    /** Options of the page the platform offers, in their order on screen. */
    private Option[] options;
    /** Help line while a key is captured. */
    private String capturePrompt = HELP;

    /**
     * Creates the menu.
     *
     * @param game The game.
     */
    MenuScene(Game game)
    {
        this.game = game;
        list = new MenuList(game.getText(), FIRST_Y, ROW, LABEL_X, VALUE_X);
        list.setColors(FOAM, DIM, CORAL);
        options = page.getOptions(game);
        list.setSelected(indexOf(Option.PLAY));
    }

    /**
     * Returns the index of an option on the page shown.
     *
     * @param option The option.
     * @return The index, {@code 0} if the option is not on the page.
     */
    private int indexOf(Option option)
    {
        return Math.max(0, Arrays.asList(options).indexOf(option));
    }

    /**
     * Shows a page, its first option chosen.
     *
     * @param next The page.
     */
    void open(Page next)
    {
        game.saveSettings();
        page = next;
        options = page.getOptions(game);
        list.setSelected(0);
    }

    /**
     * Goes back to the previous page, its option that opened this page chosen, or quits from the main page.
     */
    void back()
    {
        game.saveSettings();
        if (page == Page.MAIN)
        {
            game.quit();
        }
        else
        {
            final Option opener = getOpener();
            page = page.getParent();
            options = page.getOptions(game);
            list.setSelected(indexOf(opener));
        }
    }

    /**
     * Returns the option of the parent page that opened the page shown.
     *
     * @return The option.
     */
    private Option getOpener()
    {
        final Option opener;
        if (page == Page.KEYS)
        {
            opener = Option.KEYS;
        }
        else
        {
            opener = page == Page.CRT ? Option.CRT : Option.OPTIONS;
        }
        return opener;
    }

    /**
     * Waits for the next key pressed, to bind it to the chosen key option.
     *
     * @param option The key option.
     */
    void capture(Option option)
    {
        capturePrompt = CAPTURE_START + option.getLabel() + CAPTURE_END;
        game.getControls().getInput().startCapture();
    }

    @Override
    public void enter()
    {
        // The menu keeps its page and its choice between two visits.
    }

    @Override
    public void update(double stepSeconds)
    {
        final MenuInput input = game.getControls().getInput();
        if (input.isCapturing())
        {
            capture(input);
        }
        else
        {
            if (list.hover(input, this))
            {
                game.getSounds().playMenu();
            }
            navigate(input);
        }
    }

    /**
     * Binds the key pressed at this step, if any, to the chosen key option.
     *
     * @param input The input.
     */
    private void capture(MenuInput input)
    {
        if (input.capture(game.getSettings().getKeys(), options[list.getSelected()].getSlot()))
        {
            game.getControls().apply(game.getSettings());
            game.getSounds().playMenu();
        }
    }

    /**
     * Applies the menu actions of this step.
     *
     * @param input The input.
     */
    private void navigate(MenuInput input)
    {
        final Option option = options[list.getSelected()];
        final int vertical = step(input, Controls.UP, Controls.DOWN);
        final int horizontal = step(input, Controls.LEFT, Controls.RIGHT);
        final boolean confirmed = input.wasPressed(Controls.CONFIRM) || list.isClicked(input, this, Controls.CLICK);
        if (vertical != 0)
        {
            list.move(this, vertical);
        }
        else if (horizontal != 0)
        {
            option.change(game, horizontal);
        }
        else if (confirmed)
        {
            option.activate(game, this);
        }
        else if (input.wasPressed(Controls.BACK))
        {
            back();
        }
        if (vertical != 0 || horizontal != 0 || confirmed || input.wasPressed(Controls.BACK))
        {
            game.getSounds().playMenu();
        }
    }

    /**
     * Returns the step of a pair of opposite actions pressed at this step.
     *
     * @param input The input.
     * @param previous The action toward the previous item.
     * @param next The action toward the next item.
     * @return {@code -1}, {@code 1}, or {@code 0} if neither was pressed.
     */
    private static int step(MenuInput input, Action previous, Action next)
    {
        final int step;
        if (input.wasPressed(previous))
        {
            step = -1;
        }
        else
        {
            step = input.wasPressed(next) ? 1 : 0;
        }
        return step;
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
        text.drawCentered(page.getHeading(), Game.WIDTH / 2.0, HEADING_Y, 1, FOAM);
        list.render(this);
        text.drawRight(game.getControls().getSeats().getLabel(game.getStrings()),
                       (double) Game.WIDTH - PADS_MARGIN,
                       PADS_Y,
                       1,
                       DIM);
        final boolean capturing = game.getControls().getInput().isCapturing();
        final String help = page == Page.MAIN ? HELP_MAIN : HELP;
        text.drawCentered(capturing ? capturePrompt : help, Game.WIDTH / 2.0, HELP_Y, 1, capturing ? AQUA : FOAM);
    }

    @Override
    public int size()
    {
        return options.length;
    }

    @Override
    public String getLabel(int index)
    {
        return options[index].getLabel();
    }

    @Override
    public String getValue(int index)
    {
        final Option option = options[index];
        final boolean capturing = game.getControls().getInput().isCapturing();
        final boolean waiting = option.isKey() && index == list.getSelected() && capturing;
        return waiting ? WAITING : option.getValue(game);
    }

    @Override
    public boolean isActive(int index)
    {
        return options[index].isActive(game);
    }

    @Override
    public void exit()
    {
        game.saveSettings();
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }

    /**
     * Returns the option the choice is on.
     *
     * @return The option.
     */
    Option getSelected()
    {
        return options[list.getSelected()];
    }

    /**
     * Returns the page shown.
     *
     * @return The page.
     */
    Page getPage()
    {
        return page;
    }
}
