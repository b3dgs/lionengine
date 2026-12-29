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
package com.b3dgs.lionengine.showcase.ridge.app;

import java.util.List;

import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuLook;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.ridge.Skill;
import com.b3dgs.lionengine.showcase.ridge.app.input.Controls;
import com.b3dgs.lionengine.showcase.ridge.app.input.Device;

/**
 * The menu: the title and the two pages of options ({@link MenuPages}) on the left, over a match of the computer
 * against itself ({@link Attract}), and the help lines. The main page tells the keys of a match and, for a player
 * against the computer, the matches won. The landscape chosen is shown at once.
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Where the options are put: the labels on the left, the match seen on the right. */
    static final MenuLayout LAYOUT = new MenuLayout(2, 92, 20, 34, 374);
    /** Top of the heading, the first line inside the frame. */
    static final int HEADING_Y = 68;
    /** The options of each page, in their order on screen. */
    static final List<List<MenuOption<Game>>> PAGES = MenuPages.create();

    /** Headings under the title, by page. */
    private static final String[] HEADINGS =
    {
        "page.main", "page.options", "page.network"
    };
    /** Title, first part. */
    private static final String TITLE_START = "WINDFALL ";
    /** Title, second part. */
    private static final String TITLE_END = "RIDGE";
    /** Center of the title and of the headings, over the options. */
    private static final double CENTER = 204.0;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 4;
    /** Top of the title. */
    private static final int TITLE_Y = 16;
    /** Offset of the shadow of the title, in pixels. */
    private static final int SHADOW = 2;
    /** Top of the help line of the menu. */
    private static final int HELP_Y = 344;
    /** Height of a line of help, in pixels. */
    private static final int LINE = 12;
    /** Margin of the veil above the first help line, in pixels. */
    private static final int VEIL_MARGIN = 5;
    /** Top of the matches won. */
    private static final int WINS_Y = 157;
    /** Opacity of the veils. */
    private static final float VEIL_ALPHA = 0.72F;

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

    /** The lines that tell how to play. */
    private final String[] lines = new String[KeyLines.COUNT];
    /** The matches won. */
    private String wins = "";
    /** Revision of the texts of the matches won. */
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
              Controls.getMenuActions(),
              new MenuLook(game.getAssets().getFont(),
                           game.getAssets().getCache(),
                           LAYOUT,
                           Palette.WHEAT,
                           Palette.DIM,
                           Palette.GOLD),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, Palette.NIGHT, VEIL_ALPHA, Layers.VEIL),
              PAGES,
              MenuPages.PLAY_ROW);
    }

    /**
     * Writes the matches won, in the language of the player.
     */
    private void writeWins()
    {
        final GameStrings strings = getGame().getStrings();
        final Skill[] skills = Skill.values();
        final CharSequence[] counts = new CharSequence[skills.length];
        for (final Skill skill : skills)
        {
            counts[skill.ordinal()] = Integer.toString(getGame().getSettings().getWins(skill));
        }
        wins = strings.append(new StringBuilder(), "menu.wins", counts).toString();
        revision = strings.getRevision();
    }

    @Override
    protected void play(Cue cue)
    {
        getGame().getSounds().playMenu(cue == Cue.CHOICE ? 1.0 : 0.0);
    }

    @Override
    public void enter()
    {
        super.enter();
        writeWins();
        getGame().getAttract().start();
    }

    @Override
    public void exit()
    {
        super.exit();
        getGame().getDuels().stopLooking();
        getGame().getSounds().stop();
    }

    @Override
    public void update(double stepSeconds)
    {
        getGame().getAttract().update(stepSeconds);
        if (getPage() == MenuPages.NETWORK)
        {
            getGame().getDuels().look(stepSeconds);
        }
        super.update(stepSeconds);
    }

    @Override
    protected void onLeave(int left)
    {
        getGame().getDuels().stopLooking();
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        if (revision != strings.getRevision())
        {
            writeWins();
        }
        game.getAttract().render(alpha);
        text.drawTitle(TITLE_START,
                       TITLE_END,
                       CENTER + SHADOW,
                       (double) TITLE_Y + SHADOW,
                       TITLE_SCALE,
                       Palette.NIGHT,
                       Palette.NIGHT);
        text.drawTitle(TITLE_START, TITLE_END, CENTER, TITLE_Y, TITLE_SCALE, Palette.GOLD, Palette.RUSSET);
        text.drawCentered(strings.get(HEADINGS[getPage()]), CENTER, HEADING_Y, 1, Palette.CREAM);
        drawFrame(game.getAssets().getWhite());
        drawOptions(Layers.PANEL);
        renderHelp(text, strings);
    }

    /**
     * Draws the help lines over their veil: the keys of the menu and, on the main page, those of a match and the
     * matches won.
     *
     * @param text The text drawer.
     * @param strings The texts.
     */
    private void renderHelp(GameText text, GameStrings strings)
    {
        final Device device = getGame().getControls().getDevice();
        final boolean main = getPage() == MenuPages.MAIN;
        int top = HELP_Y;
        if (main)
        {
            KeyLines.fill(strings, device, lines);
            for (int i = lines.length - 1; i >= 0; i--)
            {
                top -= LINE;
                text.drawCentered(lines[i], Game.WIDTH / 2.0, top, 1, Palette.CREAM);
            }
            text.drawCentered(wins, CENTER, WINS_Y, 1, Palette.CREAM);
        }
        final String message = getGame().getDuels().getMessage();
        if (getPage() == MenuPages.NETWORK && message != null)
        {
            top -= LINE;
            text.drawCentered(strings.get(message), Game.WIDTH / 2.0, top, 1, Palette.CREAM);
        }
        text.drawCentered(getHelpLine(strings, main, device), Game.WIDTH / 2.0, HELP_Y, 1, Palette.GOLD);
        final double y = (double) top - VEIL_MARGIN;
        Draw.bar(getGame().getCommands(), getGame().getAssets().getWhite(), 0.0, y, Game.WIDTH, Game.HEIGHT - y)
            .tint(Palette.NIGHT)
            .alpha(VEIL_ALPHA)
            .layer(Layers.VEIL);
    }

    /**
     * Returns the line that tells how to play the menu, for the device used last.
     *
     * @param strings The texts.
     * @param main {@code true} on the main page.
     * @param device What the player plays with.
     * @return The line.
     */
    private String getHelpLine(GameStrings strings, boolean main, Device device)
    {
        return switch (device)
        {
            case GAMEPAD -> strings.get(main ? "menu.help.main.pad" : "menu.help.pad");
            case TOUCH -> strings.get("menu.help.touch");
            default -> getHelp(main ? "menu.help.main" : "menu.help");
        };
    }
}
