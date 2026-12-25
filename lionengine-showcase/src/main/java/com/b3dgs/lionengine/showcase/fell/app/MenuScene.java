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
package com.b3dgs.lionengine.showcase.fell.app;

import java.util.List;

import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuFrame;
import com.b3dgs.lionengine.showcase.MenuLayout;
import com.b3dgs.lionengine.showcase.MenuLook;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.app.input.Controls;
import com.b3dgs.lionengine.showcase.fell.app.input.PlayerKeys;
import com.b3dgs.lionengine.showcase.fell.app.save.Mode;

/**
 * The menu: the title and the pages of options ({@link MenuPages}) on the left, over a duel of the computer that plays
 * on the right ({@link Attract}), and the help lines (ADR-0504).
 *
 * <p>
 * The main page holds what changes the play, then play, the options and quit; under it, the keys of the players and
 * how to aim. A page that arms a soldier shows it beside its options, in place of the duel, which waits
 * ({@link Armory}). Display, volume and gore changes apply at once.
 * </p>
 */
final class MenuScene extends ShowcaseMenu<Game>
{
    /** Where the options are put: the labels on the left, the fight seen on the right. */
    static final MenuLayout LAYOUT = new MenuLayout(2, 84, 20, 34, 374);
    /** Top of the heading, the first line inside the frame. */
    static final int HEADING_Y = 61;
    /** The options of each page, in their order on screen. */
    static final List<List<MenuOption<Game>>> PAGES = MenuPages.create();

    /** Headings under the title, by page. */
    private static final String[] HEADINGS =
    {
        "page.main",
        "page.options",
        "page.arms.left",
        "page.arms.right",
        "page.keys.left",
        "page.keys.right",
        "page.crt",
        "page.moves"
    };
    /** Texts of what each move does, by row of the page of the moves. */
    private static final String[] MOVES =
    {
        "move.scythe", "move.splitter", "move.lunge", "move.crusher", "move.counter"
    };
    /** Title, first part. */
    private static final String TITLE_START = "CRIMSON ";
    /** Title, second part. */
    private static final String TITLE_END = "FELL";
    /** Center of the title and of the headings, over the options. */
    private static final double CENTER = 204.0;
    /** Scale of the title. */
    private static final int TITLE_SCALE = 5;
    /** Top of the title. */
    private static final int TITLE_Y = 8;
    /** Offset of the shadow of the title, in pixels. */
    private static final int SHADOW = 2;
    /** Top of the help line. */
    private static final int HELP_Y = 344;
    /** Height of a line of help, in pixels. */
    private static final int LINE = 12;
    /** Margin of the veil above the first help line, in pixels. */
    private static final int VEIL_MARGIN = 5;
    /** Opacity of the veils. */
    private static final float VEIL_ALPHA = 0.76F;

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

    /** The panel that shows an armed soldier. */
    private final Armory armory;
    /** The lines of the keys of the players, by side. */
    private final String[] keyLines = new String[Side.values().length];
    /** Revision of the texts of the lines of the keys. */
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
                           Palette.PARCHMENT,
                           Palette.DIM,
                           Palette.GOLD),
              MenuFrame.create(LAYOUT, HEADING_Y, HELP_Y, Palette.NIGHT, VEIL_ALPHA, Layers.VEIL),
              PAGES,
              MenuPages.PLAY_ROW);
        armory = new Armory(game);
    }

    /**
     * Writes the lines of the keys of the players, in the language of the player.
     */
    private void writeKeys()
    {
        final GameStrings strings = getGame().getStrings();
        final KeySlots keys = getGame().getSettings().getKeys();
        revision = strings.getRevision();
        for (final Side side : Side.values())
        {
            final CharSequence[] labels = new CharSequence[PlayerKeys.COUNT];
            for (int key = 0; key < labels.length; key++)
            {
                labels[key] = keys.getLabel(PlayerKeys.getSlot(side, key));
            }
            keyLines[side.ordinal()] = strings.append(new StringBuilder(),
                                                      side == Side.LEFT ? "menu.keys.left" : "menu.keys.right",
                                                      labels)
                                              .toString();
        }
    }

    @Override
    protected void play(Cue cue)
    {
        // The player acts: the menu answers at its own speed, not at that of a cut of the duel behind it
        getGame().getSlowMotion().end();
        if (cue == Cue.CHOICE)
        {
            getGame().getSounds().playSelect();
        }
        else
        {
            getGame().getSounds().playMenu();
        }
    }

    @Override
    protected void onKeyBound()
    {
        getGame().getControls().apply();
        writeKeys();
    }

    @Override
    public void enter()
    {
        super.enter();
        writeKeys();
        getGame().getAttract().start();
    }

    @Override
    public void exit()
    {
        getGame().getSlowMotion().end();
        super.exit();
    }

    @Override
    public void update(double stepSeconds)
    {
        if (getArmed() == null)
        {
            getGame().getAttract().update(stepSeconds);
        }
        else
        {
            getGame().getAttract().hold(stepSeconds);
            armory.update(stepSeconds);
        }
        super.update(stepSeconds);
    }

    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        final Game game = getGame();
        game.getSlowMotion().pass(unscaledDeltaSeconds);
        final Side armed = getArmed();
        if (armed == null)
        {
            game.getAttract().render(alpha);
        }
        else
        {
            game.getAttract().renderStage(alpha);
            armory.render(armed);
        }
        final GameText text = game.getText();
        final GameStrings strings = game.getStrings();
        text.drawTitle(TITLE_START,
                       TITLE_END,
                       CENTER + SHADOW,
                       (double) TITLE_Y + SHADOW,
                       TITLE_SCALE,
                       Palette.NIGHT,
                       Palette.NIGHT);
        text.drawTitle(TITLE_START, TITLE_END, CENTER, TITLE_Y, TITLE_SCALE, Palette.CRIMSON, Palette.PARCHMENT);
        text.drawCentered(strings.get(HEADINGS[getPage()]), CENTER, HEADING_Y, 1, Palette.WHITE);
        drawFrame(game.getAssets().getWhite());
        drawOptions(Layers.PANEL);
        renderHelp(text, strings);
    }

    /**
     * Returns the soldier armed by the page shown, which takes the place of the duel.
     *
     * @return The side, {@code null} on the other pages.
     */
    private Side getArmed()
    {
        return switch (getPage())
        {
            case MenuPages.ARM_LEFT -> Side.LEFT;
            case MenuPages.ARM_RIGHT -> Side.RIGHT;
            default -> null;
        };
    }

    /**
     * Draws the help lines over their veil: the keys of the menu, and above them on the main page the keys of the
     * players and how to aim. A player by touch reads one line, the virtual buttons of a match telling what they do.
     *
     * @param text The text drawer.
     * @param strings The texts.
     */
    private void renderHelp(GameText text, GameStrings strings)
    {
        final Mode mode = getGame().getSettings().getMode();
        final boolean touch = getGame().getControls().isTouch() && !isCapturing();
        final boolean main = getPage() == MenuPages.MAIN;
        if (revision != strings.getRevision())
        {
            writeKeys();
        }
        int y = HELP_Y;
        if (touch)
        {
            drawLine(text, strings.get("menu.help.touch"), y, Palette.PARCHMENT);
        }
        else
        {
            drawLine(text, getHelp(main ? "menu.help.main" : "menu.help"), y, Palette.PARCHMENT);
        }
        if (main && !touch && mode != Mode.CPU_VS_CPU)
        {
            y = renderKeys(text, strings, mode, y);
        }
        else if (getPage() == MenuPages.MOVES)
        {
            y = renderMoves(text, strings, y);
        }
        final double top = (double) y - VEIL_MARGIN;
        Draw.bar(getGame().getCommands(),
                 getGame().getAssets().getWhite(),
                 0.0,
                 top,
                 Game.WIDTH,
                 Game.HEIGHT - top)
            .tint(Palette.NIGHT)
            .alpha(VEIL_ALPHA)
            .layer(Layers.VEIL);
    }

    /**
     * Draws the keys of the players and how to aim.
     *
     * @param text The text drawer.
     * @param strings The texts.
     * @param mode Who plays.
     * @param bottom The top of the line under them, in pixels.
     * @return The top of the first line, in pixels.
     */
    private int renderKeys(GameText text, GameStrings strings, Mode mode, int bottom)
    {
        int y = bottom - LINE;
        drawLine(text, strings.get("menu.aim"), y, Palette.PARCHMENT);
        if (mode == Mode.TWO_PLAYERS)
        {
            y -= LINE;
            drawLine(text, getKeyLine(Side.RIGHT), y, Palette.AZURE);
        }
        y -= LINE;
        drawLine(text, getKeyLine(Side.LEFT), y, Palette.CRIMSON);
        return y;
    }

    /**
     * Draws how a special attack is made, and what the move chosen does.
     *
     * @param text The text drawer.
     * @param strings The texts.
     * @param bottom The top of the line under them, in pixels.
     * @return The top of the first line, in pixels.
     */
    private int renderMoves(GameText text, GameStrings strings, int bottom)
    {
        int y = bottom - LINE;
        drawLine(text, strings.get("menu.moves"), y, Palette.PARCHMENT);
        final int rank = getChosenRank();
        if (rank >= 0 && rank < MOVES.length)
        {
            y -= LINE;
            drawLine(text, strings.get(MOVES[rank]), y, Palette.GOLD);
        }
        return y;
    }

    /**
     * Draws a line of help.
     *
     * @param text The text drawer.
     * @param line The line.
     * @param top Its top, in pixels.
     * @param color Its color.
     */
    private static void drawLine(GameText text, String line, int top, int color)
    {
        text.drawCentered(line, Game.WIDTH / 2.0, top, 1, color);
    }

    /**
     * Returns the line of what plays a soldier: the buttons of the gamepad plugged in for its player, or its keys.
     *
     * @param side The side.
     * @return The line, in the language of the player.
     */
    String getKeyLine(Side side)
    {
        final boolean pad = getGame().getControls().getSeats().isConnected(side.ordinal());
        return pad ? getGame().getStrings().get("menu.pad") : keyLines[side.ordinal()];
    }
}
