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

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;

import com.b3dgs.lionengine.showcase.DisplayOptions;

/**
 * The options of the menu: the value of each one, what changing it does, and what activating it does. A value option
 * changes with the left and right keys and goes to its next value when activated; an action option only acts; a key
 * option waits for the next key pressed.
 */
enum Option
{
    /** Number of players. */
    PLAYERS("PLAYERS", game -> Settings.number(game.getSettings().getPlayers()),
            (game, step) -> game.getSettings().cyclePlayers(step)),
    /** Side of the players: the puffer, or the jellies (reverse mode). */
    SIDE("SIDE", game -> game.getSettings().getSideLabel(), (game, step) -> game.getSettings().switchSide()),
    /** Number of jellies. */
    JELLIES("JELLIES", game -> Settings.number(game.getSettings().getHunters()),
            (game, step) -> game.getSettings().cycleHunters(step)),
    /** Maze of the first level. */
    MAZE("MAZE", game -> game.getSettings().getMazeLabel(), (game, step) -> game.getSettings().cycleMaze(step)),
    /** Starts a game. */
    PLAY("PLAY", (game, menu) -> game.showMatch()),
    /** Opens the options. */
    OPTIONS("OPTIONS", (game, menu) -> menu.open(Page.OPTIONS)),
    /** Quits the game. */
    QUIT("QUIT", (game, menu) -> game.quit()),
    /** Skill of the computer. */
    DIFFICULTY("DIFFICULTY", game -> game.getSettings().getDifficulty().getLabel(),
               (game, step) -> game.getSettings().cycleDifficulty(step)),
    /** Lives at the start. */
    LIVES("LIVES", game -> Settings.number(game.getSettings().getLives()),
          (game, step) -> game.getSettings().cycleLives(step)),
    /** Window, full window or full screen. */
    DISPLAY("DISPLAY",
            game -> game.getDisplay().getScreenLabel(game.getStrings()),
            (game, step) -> game.getDisplay().cycleScreen(step)),
    /** Window size, or display mode in full screen; not in a full window. */
    RESOLUTION("RESOLUTION", game -> game.getDisplay().getResolutionLabel(game.getStrings()),
               (game, step) -> game.getDisplay().cycleResolution(step)),
    /** The standard CRT: opens its page, or switches it on and off. */
    CRT("CRT",
        game -> game.getDisplay().getCrtLabel(game.getStrings()),
        (game, step) -> game.getDisplay().toggleCrt(),
        (game, menu) -> menu.open(Page.CRT)),
    /** The CRT on or off, on its page. */
    CRT_ON("ENABLED",
           game -> game.getDisplay().getCrtLabel(game.getStrings()),
           (game, step) -> game.getDisplay().toggleCrt()),
    /** Strength of the scanlines of the CRT. */
    SCANLINE("SCANLINES",
             game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE),
             (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_SCANLINE, step)),
    /** Strength of the aperture grille of the CRT. */
    MASK("MASK",
         game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_MASK),
         (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_MASK, step)),
    /** Curvature of the CRT. */
    CURVATURE("CURVATURE",
              game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_CURVATURE),
              (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_CURVATURE, step)),
    /** Darkness of the corners of the CRT. */
    VIGNETTE("VIGNETTE",
             game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_VIGNETTE),
             (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_VIGNETTE, step)),
    /** Music volume, applied at once. */
    MUSIC("MUSIC", game -> Settings.number(game.getSettings().getMusic()), (game, step) ->
    {
        game.getSettings().cycleMusic(step);
        game.getSounds().setVolumes(game.getSettings());
    }),
    /** Effects volume, applied at once. */
    EFFECTS("EFFECTS", game -> Settings.number(game.getSettings().getEffects()), (game, step) ->
    {
        game.getSettings().cycleEffects(step);
        game.getSounds().setVolumes(game.getSettings());
    }),
    /** Opens the keys. */
    KEYS("KEYS", (game, menu) -> menu.open(Page.KEYS)),
    /** Key of player 1 moving up. */
    P1_UP("P1 UP", 0),
    /** Key of player 1 moving left. */
    P1_LEFT("P1 LEFT", 1),
    /** Key of player 1 moving down. */
    P1_DOWN("P1 DOWN", 2),
    /** Key of player 1 moving right. */
    P1_RIGHT("P1 RIGHT", 3),
    /** Key of player 2 moving up. */
    P2_UP("P2 UP", 4),
    /** Key of player 2 moving left. */
    P2_LEFT("P2 LEFT", 5),
    /** Key of player 2 moving down. */
    P2_DOWN("P2 DOWN", 6),
    /** Key of player 2 moving right. */
    P2_RIGHT("P2 RIGHT", 7),
    /** Back to the previous page. */
    BACK("BACK", (game, menu) -> menu.back());

    /** No key slot. */
    private static final int NO_SLOT = -1;
    /** Empty value, of the options that only act. */
    private static final String NO_VALUE = "";

    /** Label shown in the menu. */
    private final String label;
    /** Key slot, {@link #NO_SLOT} if the option is not a key. */
    private final int slot;
    /** Value shown, {@code null} for an action or a key. */
    private final Function<Game, String> value;
    /** Change of the value by a step, {@code null} for an action or a key. */
    private final ObjIntConsumer<Game> change;
    /** Action, {@code null} for a value or a key. */
    private final BiConsumer<Game, MenuScene> action;

    /**
     * Creates a value option.
     *
     * @param label The label shown in the menu.
     * @param value The value shown.
     * @param change The change of the value by a step, {@code 1} or {@code -1}.
     */
    Option(String label, Function<Game, String> value, ObjIntConsumer<Game> change)
    {
        this(label, NO_SLOT, value, change, null);
    }

    /**
     * Creates a value option that also acts when activated.
     *
     * @param label The label shown in the menu.
     * @param value The value shown in the menu.
     * @param change The change of the value by a step.
     * @param action What activating the option does.
     */
    Option(String label,
           Function<Game, String> value,
           ObjIntConsumer<Game> change,
           BiConsumer<Game, MenuScene> action)
    {
        this(label, NO_SLOT, value, change, action);
    }

    /**
     * Creates an action option.
     *
     * @param label The label shown in the menu.
     * @param action The action.
     */
    Option(String label, BiConsumer<Game, MenuScene> action)
    {
        this(label, NO_SLOT, null, null, action);
    }

    /**
     * Creates a key option.
     *
     * @param label The label shown in the menu.
     * @param slot The key slot.
     */
    Option(String label, int slot)
    {
        this(label, slot, null, null, null);
    }

    /**
     * Creates an option.
     *
     * @param label The label shown in the menu.
     * @param slot The key slot, {@link #NO_SLOT} if the option is not a key.
     * @param value The value shown, {@code null} for an action or a key.
     * @param change The change of the value, {@code null} for an action or a key.
     * @param action The action, {@code null} for a value or a key.
     */
    Option(String label,
           int slot,
           Function<Game, String> value,
           ObjIntConsumer<Game> change,
           BiConsumer<Game, MenuScene> action)
    {
        this.label = label;
        this.slot = slot;
        this.value = value;
        this.change = change;
        this.action = action;
    }

    /**
     * Returns the label shown in the menu.
     *
     * @return The label.
     */
    String getLabel()
    {
        return label;
    }

    /**
     * Returns the key slot of a key option.
     *
     * @return The slot, negative if the option is not a key.
     */
    int getSlot()
    {
        return slot;
    }

    /**
     * Tells whether the option is a key, bound by pressing it.
     *
     * @return {@code true} for a key.
     */
    boolean isKey()
    {
        return slot != NO_SLOT;
    }

    /**
     * Returns the value shown in the menu.
     *
     * @param game The game.
     * @return The value, the label of the key of a key option, empty for an action.
     */
    String getValue(Game game)
    {
        final String shown;
        if (isKey())
        {
            shown = game.getSettings().getKeys().getLabel(slot);
        }
        else
        {
            shown = value == null ? NO_VALUE : value.apply(game);
        }
        return shown;
    }

    /**
     * Changes the value; an action or a key does nothing.
     *
     * @param game The game.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    void change(Game game, int step)
    {
        if (change != null)
        {
            change.accept(game, step);
        }
    }

    /**
     * Activates the option: an action acts, a key waits for the next key pressed, a value goes to the next one.
     *
     * @param game The game.
     * @param menu The menu.
     */
    void activate(Game game, MenuScene menu)
    {
        if (action != null)
        {
            action.accept(game, menu);
        }
        else if (isKey())
        {
            menu.capture(this);
        }
        else
        {
            change(game, 1);
        }
    }

    /**
     * Tells whether the option can be chosen: the resolution is not, in a full window, nor a parameter of the CRT
     * while it is off.
     *
     * @param game The game.
     * @return {@code true} if active.
     */
    boolean isActive(Game game)
    {
        final boolean resolution = this != RESOLUTION || game.getDisplay().hasResolution();
        return resolution && (!isCrtParameter() || game.getDisplay().isCrtOn());
    }

    /**
     * Tells whether the option is a parameter of the CRT, which applies while the CRT is on.
     *
     * @return {@code true} for the scanlines, the mask, the curvature and the vignette.
     */
    private boolean isCrtParameter()
    {
        return this == SCANLINE || this == MASK || this == CURVATURE || this == VIGNETTE;
    }

    /**
     * Tells whether the platform offers the option.
     *
     * @param game The game.
     * @return {@code false} for the CRT when it is not offered.
     */
    boolean isAvailable(Game game)
    {
        return this != CRT || game.getDisplay().hasCrt();
    }
}
