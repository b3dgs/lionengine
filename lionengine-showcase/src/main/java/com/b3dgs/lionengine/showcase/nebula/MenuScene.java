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
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuList;

/**
 * The menu: the title over the drifting nebula, the moth beating its wings beside one page of options, the best score
 * of the session and a help line.
 *
 * <p>
 * Options: play, the shields of the moth, the display and its resolution, the CRT where the platform offers it, the
 * music and effects volumes, the rumble, quit. The arrows or the pad choose an option and change its value,
 * {@code ENTER} or the button {@code A} activates it, {@code ESCAPE} quits; the pointer chooses the option under it
 * and a click activates it. The resolution is dimmed and skipped in a full window ({@link MenuList}). Display and
 * volume changes apply at once.
 * </p>
 */
final class MenuScene implements Scene, MenuList.Entries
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
    /** Title, first part. */
    private static final String TITLE_START = "STAR ";
    /** Title, second part. */
    private static final String TITLE_END = "MOTH";
    /** Help line. */
    private static final String HELP = "menu.help.main";
    /** Label of the best score. */
    private static final String BEST = "menu.best";
    /** Scale of the title. */
    private static final int TITLE_SCALE = 6;
    /** Top of the title. */
    private static final int TITLE_Y = 14;
    /** Top of the heading. */
    private static final int HEADING_Y = 82;
    /** Top of the first option. */
    private static final int FIRST_Y = 110;
    /** Height of an option row. */
    private static final int ROW = 24;
    /** Left edge of the labels. */
    private static final int LABEL_X = 210;
    /** Right edge of the values. */
    private static final int VALUE_X = 520;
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
    /** Capacity of the buffer of the best score. */
    private static final int CAPACITY = 32;

    /** The game. */
    private final Game game;
    /** Options on screen. */
    private final MenuList list;
    /** Wings of the moth. */
    private final Animator wings = new Animator();
    /** Line of the best score. */
    private final StringBuilder bestLine = new StringBuilder(CAPACITY);
    /** Options listed: with the CRT once the launcher offered it, after the creation of the game. */
    private MenuEntry[] entries = MenuEntry.list(false);

    /**
     * Creates the menu.
     *
     * @param game The game.
     */
    MenuScene(Game game)
    {
        this.game = game;
        list = new MenuList(game.getText(), FIRST_Y, ROW, LABEL_X, VALUE_X);
        list.setColors(LILAC, DIM, PINK);
        wings.play(game.getAssets().getMoth().getAnimation(Assets.FLY));
    }

    @Override
    public void enter()
    {
        entries = MenuEntry.list(game.getDisplay().hasCrt());
        list.setSelected(0);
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
        final MenuInput input = game.getControls().getInput();
        final int vertical = direction(input, Controls.UP, Controls.DOWN);
        final int horizontal = direction(input, Controls.LEFT, Controls.RIGHT);
        boolean acted = list.hover(input, this);
        if (vertical != 0)
        {
            list.move(this, vertical);
            acted = true;
        }
        else if (horizontal != 0)
        {
            acted = change(horizontal);
        }
        else if (input.wasPressed(Controls.CONFIRM) || list.isClicked(input, this, Controls.CLICK))
        {
            activate();
            acted = true;
        }
        else if (input.wasPressed(Controls.BACK))
        {
            game.quit();
        }
        if (acted)
        {
            game.getSounds().playMenu();
        }
    }

    /**
     * Returns the direction two opposite actions ask at this step.
     *
     * @param input The input.
     * @param back The action of the direction {@code -1}.
     * @param forth The action of the direction {@code 1}.
     * @return {@code -1}, {@code 1}, or {@code 0} for none or both.
     */
    private static int direction(MenuInput input, Action back, Action forth)
    {
        return (input.wasPressed(forth) ? 1 : 0) - (input.wasPressed(back) ? 1 : 0);
    }

    /**
     * Changes the value of the option chosen; play and quit have none.
     *
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     * @return {@code true} if the option has a value.
     */
    private boolean change(int step)
    {
        final Settings settings = game.getSettings();
        final DisplayOptions display = game.getDisplay();
        boolean changed = true;
        switch (entries[list.getSelected()])
        {
            case SHIELDS -> settings.changeShields(step);
            case DISPLAY -> display.cycleScreen(step);
            case RESOLUTION -> display.cycleResolution(step);
            case CRT -> display.toggleCrt();
            case MUSIC -> settings.changeMusic(step);
            case EFFECTS -> settings.changeEffects(step);
            case RUMBLE -> settings.toggleRumble();
            case LANGUAGE ->
            {
                game.getStrings().cycle(step);
                writeBest();
            }
            default -> changed = false;
        }
        game.applyVolumes();
        game.applyRumble();
        return changed;
    }

    /**
     * Activates the option chosen: play starts a flight, quit ends the game, a value goes to the next one.
     */
    private void activate()
    {
        switch (entries[list.getSelected()])
        {
            case PLAY -> game.showMatch();
            case QUIT -> game.quit();
            default -> change(1);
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
        text.drawCentered(game.getStrings().get(HEADING), center, HEADING_Y, 1, WHITE);
        list.render(this);
        text.drawCentered(bestLine, center, BEST_Y, 1, GOLD);
        text.drawCentered(game.getStrings().get(HELP), center, HELP_Y, 1, LILAC);
    }

    @Override
    public int size()
    {
        return entries.length;
    }

    @Override
    public String getLabel(int index)
    {
        return game.getStrings().get(entries[index].getKey());
    }

    @Override
    public String getValue(int index)
    {
        final Settings settings = game.getSettings();
        final DisplayOptions display = game.getDisplay();
        return switch (entries[index])
        {
            case SHIELDS -> Settings.label(settings.getShields());
            case DISPLAY -> display.getScreenLabel(game.getStrings());
            case RESOLUTION -> display.getResolutionLabel(game.getStrings());
            case CRT -> display.getCrtLabel(game.getStrings());
            case MUSIC -> Settings.label(settings.getMusic());
            case EFFECTS -> Settings.label(settings.getEffects());
            case RUMBLE -> game.getStrings().get(settings.getRumbleKey());
            case LANGUAGE -> game.getStrings().getLanguage().getLabel();
            default -> "";
        };
    }

    @Override
    public boolean isActive(int index)
    {
        return entries[index] != MenuEntry.RESOLUTION || game.getDisplay().hasResolution();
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
     * Returns the option chosen, for the tests.
     *
     * @return The option.
     */
    MenuEntry getChosen()
    {
        return entries[list.getSelected()];
    }
}
