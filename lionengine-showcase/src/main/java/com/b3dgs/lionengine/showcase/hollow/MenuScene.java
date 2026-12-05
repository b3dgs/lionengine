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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.MenuList;

/**
 * The menu: play, the settings and quit, chosen with the arrows or the mouse, over the picture of the hollow.
 */
final class MenuScene implements Scene, MenuList.Entries
{
    /** Bone white, the color of the texts. */
    static final int BONE = 0xFFE4DCC4;
    /** Ember, the color of what is chosen and of the gold. */
    static final int EMBER = 0xFFE8A040;
    /** Blood red. */
    static final int BLOOD = 0xFFC83030;
    /** Ash, the color of what is dimmed. */
    static final int ASH = 0xFF8A8474;

    /** Heading under the title. */
    private static final String HEADING = "A LIONENGINE SHOWCASE";
    /** Help line of the menu. */
    private static final String HELP = "ARROWS OR MOUSE: CHOOSE   ENTER OR CLICK: SELECT   ESC: QUIT";
    /** Help line of the game. */
    private static final String KEYS = "WASD: WALK   SHIFT: RUN   MOUSE: SWING   I: BAG   1-4: FLASKS";
    /** Top of the title image, in pixels. */
    private static final int TITLE_Y = 26;
    /** Height of the heading, in pixels. */
    private static final int HEADING_Y = 84;
    /** Height of the first entry, in pixels. */
    private static final int FIRST_Y = 112;
    /** Height of a row, in pixels. */
    private static final int ROW = 24;
    /** Left edge of the labels, in pixels. */
    private static final int LABEL_X = 180;
    /** Right edge of the values, in pixels. */
    private static final int VALUE_X = 460;
    /** Height of the help line of the game, in pixels. */
    private static final int KEYS_Y = 318;
    /** Height of the help line of the menu, in pixels. */
    private static final int HELP_Y = 338;
    /** Color of an entry that cannot be changed. */
    private static final int DIM = 0xFF5C5648;
    /** Layer of the backdrop. */
    private static final int BACK_LAYER = 1;
    /** Layer of the title. */
    private static final int TITLE_LAYER = 2;

    /** The game. */
    private final Game game;
    /** The list of entries. */
    private final MenuList list;
    /** The entries shown. */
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
        list.setColors(BONE, DIM, EMBER);
    }

    @Override
    public void enter()
    {
        entries = MenuEntry.list(game.getDisplay().hasCrt());
        list.setSelected(0);
    }

    @Override
    public void update(double stepSeconds)
    {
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
     * Returns the direction pressed in this step.
     *
     * @param input The input.
     * @param back The action going back.
     * @param forth The action going forth.
     * @return {@code -1}, {@code 0} or {@code 1}.
     */
    private static int direction(MenuInput input, Action back, Action forth)
    {
        return (input.wasPressed(forth) ? 1 : 0) - (input.wasPressed(back) ? 1 : 0);
    }

    /**
     * Changes the value of the selected entry.
     *
     * @param step The direction.
     * @return {@code true} if the entry has a value.
     */
    private boolean change(int step)
    {
        final Settings settings = game.getSettings();
        final DisplayOptions display = game.getDisplay();
        boolean changed = true;
        switch (entries[list.getSelected()])
        {
            case FOES -> settings.changeFoes(step);
            case DISPLAY -> display.cycleScreen(step);
            case RESOLUTION -> display.cycleResolution(step);
            case CRT -> display.toggleCrt();
            case MUSIC -> settings.changeMusic(step);
            case EFFECTS -> settings.changeEffects(step);
            default -> changed = false;
        }
        game.applyVolumes();
        return changed;
    }

    /**
     * Activates the selected entry.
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
        final CommandBuffer commands = game.getCommands();
        final Assets assets = game.getAssets();
        final Image backdrop = assets.getBackdrop();
        commands.add(backdrop.getTexture(), 0, 0, backdrop.getWidth(), backdrop.getHeight())
                .position(0.0F, 0.0F)
                .layer(BACK_LAYER);
        final Image title = assets.getTitle();
        final int left = (Game.WIDTH - title.getWidth()) / 2;
        commands.add(title.getTexture(), 0, 0, title.getWidth(), title.getHeight())
                .position((float) left, TITLE_Y)
                .layer(TITLE_LAYER);
        final GameText text = game.getText();
        final double center = Game.WIDTH / 2.0;
        text.drawCentered(HEADING, center, HEADING_Y, 1, ASH);
        list.render(this);
        text.drawCentered(KEYS, center, KEYS_Y, 1, BONE);
        text.drawCentered(HELP, center, HELP_Y, 1, ASH);
    }

    @Override
    public int size()
    {
        return entries.length;
    }

    @Override
    public String getLabel(int index)
    {
        return entries[index].getLabel();
    }

    @Override
    public String getValue(int index)
    {
        final Settings settings = game.getSettings();
        final DisplayOptions display = game.getDisplay();
        return switch (entries[index])
        {
            case FOES -> Settings.label(settings.getFoes());
            case DISPLAY -> display.getScreenLabel();
            case RESOLUTION -> display.getResolutionLabel();
            case CRT -> display.getCrtLabel();
            case MUSIC -> Settings.label(settings.getMusic());
            case EFFECTS -> Settings.label(settings.getEffects());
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
        // The menu holds nothing of its own: the images belong to the game.
    }

    @Override
    public void dispose()
    {
        // Nothing to release.
    }

    /**
     * Returns the selected entry.
     *
     * @return The entry.
     */
    MenuEntry getChosen()
    {
        return entries[list.getSelected()];
    }
}
