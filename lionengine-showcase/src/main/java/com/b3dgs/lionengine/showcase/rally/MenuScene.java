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

import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuList;

/**
 * The menu: the title, the options and a help line.
 *
 * <p>
 * The arrows choose an option and change its value, {@code ENTER} activates it, {@code ESCAPE} quits; the mouse
 * chooses the option under the pointer and a click activates it, or changes its value to the next one. A key option
 * waits for the next key pressed ({@code ESCAPE} cancels). An option that does not apply to the current settings is
 * dimmed and skipped ({@link MenuList}). Display changes are requested at once, so the window changes while the menu
 * is open.
 * </p>
 */
final class MenuScene implements Scene, MenuList.Entries
{
    /** Options, in their order on screen. */
    private static final MenuOption[] OPTIONS = MenuOption.values();
    /** Title, first part. */
    private static final String TITLE_START = "NEON ";
    /** Title, second part. */
    private static final String TITLE_END = "RALLY";
    /** Subtitle. */
    private static final String SUBTITLE = "A LIONENGINE SHOWCASE";
    /** Help line. */
    private static final String HELP = "ARROWS OR MOUSE: CHOOSE   ENTER OR CLICK: SELECT   ESC: QUIT";
    /** Start of the help line while a key is captured. */
    private static final String CAPTURE_START = "PRESS THE NEW KEY FOR ";
    /** End of the help line while a key is captured. */
    private static final String CAPTURE_END = "  -  ESC: CANCEL";
    /** Value shown while a key is captured. */
    private static final String WAITING = "...";
    /** Scale of the title. */
    private static final int TITLE_SCALE = 5;
    /** Top of the title. */
    private static final int TITLE_Y = 14;
    /** Top of the subtitle. */
    private static final int SUBTITLE_Y = 60;
    /** Top of the first option. */
    private static final int FIRST_Y = 76;
    /** Height of an option row. */
    private static final int ROW = 17;
    /** Left edge of the labels. */
    private static final int LABEL_X = 136;
    /** Right edge of the values. */
    private static final int VALUE_X = 504;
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

    /** The game. */
    private final Game game;
    /** Options on screen. */
    private final MenuList list;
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
        list.setColors(LAVENDER, DIM, CYAN);
        list.setSelected(MenuOption.PLAY.ordinal());
    }

    @Override
    public void enter()
    {
        game.getCourt().setView(game.getSettings().getView());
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
        if (input.capture(game.getSettings().getKeys(), OPTIONS[list.getSelected()].getSlot()))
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
        if (input.wasPressed(Controls.UP))
        {
            list.move(this, -1);
            game.getSounds().playMenu();
        }
        else if (input.wasPressed(Controls.DOWN))
        {
            list.move(this, 1);
            game.getSounds().playMenu();
        }
        else if (input.wasPressed(Controls.LEFT))
        {
            change(-1);
        }
        else if (input.wasPressed(Controls.RIGHT))
        {
            change(1);
        }
        else if (input.wasPressed(Controls.CONFIRM) || list.isClicked(input, this, Controls.CLICK))
        {
            activate();
        }
        else if (input.wasPressed(Controls.BACK))
        {
            game.quit();
        }
    }

    /**
     * Changes the value of the chosen option.
     *
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    private void change(int step)
    {
        OPTIONS[list.getSelected()].change(game, step);
        game.getSounds().playMenu();
    }

    /**
     * Activates the chosen option: starts a match, quits, waits for a key, or changes the value to the next one.
     */
    private void activate()
    {
        final MenuOption option = OPTIONS[list.getSelected()];
        if (option == MenuOption.PLAY)
        {
            game.showMatch();
        }
        else if (option == MenuOption.QUIT)
        {
            game.quit();
        }
        else if (option.isKey())
        {
            capturePrompt = CAPTURE_START + option.getLabel() + CAPTURE_END;
            game.getControls().getInput().startCapture();
        }
        else
        {
            option.change(game, 1);
        }
        game.getSounds().playMenu();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        game.getCourt().drawBackground(alpha);
        final GameText text = game.getText();
        text.drawTitle(TITLE_START, TITLE_END, Game.WIDTH / 2.0, TITLE_Y, TITLE_SCALE, CYAN, MAGENTA);
        text.drawCentered(SUBTITLE, Game.WIDTH / 2.0, SUBTITLE_Y, 1, LAVENDER);
        list.render(this);
        final boolean capturing = game.getControls().getInput().isCapturing();
        text.drawCentered(capturing ? capturePrompt : HELP, Game.WIDTH / 2.0, HELP_Y, 1, capturing ? CYAN : LAVENDER);
    }

    @Override
    public int size()
    {
        return OPTIONS.length;
    }

    @Override
    public String getLabel(int index)
    {
        return OPTIONS[index].getLabel();
    }

    @Override
    public String getValue(int index)
    {
        final MenuOption option = OPTIONS[index];
        final boolean capturing = game.getControls().getInput().isCapturing();
        final boolean waiting = option.isKey() && index == list.getSelected() && capturing;
        return waiting ? WAITING : option.getValue(game);
    }

    @Override
    public boolean isActive(int index)
    {
        return OPTIONS[index].isActive(game);
    }

    @Override
    public void exit()
    {
        // The menu holds nothing of its own: the images belong to the game.
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }
}
