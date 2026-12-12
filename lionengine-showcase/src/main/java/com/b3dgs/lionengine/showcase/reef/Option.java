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
import com.b3dgs.lionengine.showcase.MenuRow;

/**
 * The options of the menu: the value of each one, what changing it does, and what activating it does. A value option
 * changes with the left and right keys and goes to its next value when activated; an action option only acts; a key
 * option waits for the next key pressed. The label of an option is the text of its key in the language of the player
 * (ADR-0204).
 */
enum Option implements MenuRow<Game>
{
    /** Number of players. */
    PLAYERS("option.players", game -> Settings.number(game.getSettings().getPlayers()),
            (game, step) -> game.getSettings().cyclePlayers(step)),
    /** Side of the players: the puffer, the jellies (reverse mode), or the spectator of the computer. */
    SIDE("option.side",
         game -> game.getStrings().getChoice(game.getSettings().getSide()),
         (game, step) -> game.getSettings().cycleSide(step)),
    /** Number of jellies. */
    JELLIES("option.jellies", game -> Settings.number(game.getSettings().getHunters()),
            (game, step) -> game.getSettings().cycleHunters(step)),
    /** Maze of the first level. */
    MAZE("option.maze",
         game -> game.getStrings().get(game.getSettings().getMazeKey()),
         (game, step) -> game.getSettings().cycleMaze(step)),
    /** Starts a game. */
    PLAY("option.play", (game, menu) -> game.showMatch()),
    /** Opens the options. */
    OPTIONS("option.options", (game, menu) -> menu.open(Page.OPTIONS)),
    /** Quits the game. */
    QUIT("option.quit", (game, menu) -> game.quit()),
    /** Skill of the computer. */
    DIFFICULTY("option.difficulty", game -> game.getStrings().getChoice(game.getSettings().getDifficulty()),
               (game, step) -> game.getSettings().cycleDifficulty(step)),
    /** Lives at the start. */
    LIVES("option.lives", game -> Settings.number(game.getSettings().getLives()),
          (game, step) -> game.getSettings().cycleLives(step)),
    /** Window, full window or full screen. */
    DISPLAY("option.display",
            game -> game.getDisplay().getScreenLabel(game.getStrings()),
            (game, step) -> game.getDisplay().cycleScreen(step)),
    /** Window size, or display mode in full screen; not in a full window. */
    RESOLUTION("option.resolution", game -> game.getDisplay().getResolutionLabel(game.getStrings()),
               (game, step) -> game.getDisplay().cycleResolution(step)),
    /** The standard CRT: opens its page, or switches it on and off. */
    CRT("option.crt",
        game -> game.getDisplay().getCrtLabel(game.getStrings()),
        (game, step) -> game.getDisplay().toggleCrt(),
        (game, menu) -> menu.open(Page.CRT)),
    /** The CRT on or off, on its page. */
    CRT_ON("option.enabled",
           game -> game.getDisplay().getCrtLabel(game.getStrings()),
           (game, step) -> game.getDisplay().toggleCrt()),
    /** Strength of the scanlines of the CRT. */
    SCANLINE("option.scanlines",
             game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE),
             (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_SCANLINE, step)),
    /** Strength of the aperture grille of the CRT. */
    MASK("option.mask",
         game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_MASK),
         (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_MASK, step)),
    /** Curvature of the CRT. */
    CURVATURE("option.curvature",
              game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_CURVATURE),
              (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_CURVATURE, step)),
    /** Darkness of the corners of the CRT. */
    VIGNETTE("option.vignette",
             game -> game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_VIGNETTE),
             (game, step) -> game.getDisplay().cycleCrtParameter(DisplayOptions.CRT_VIGNETTE, step)),
    /** Music volume, applied at once. */
    MUSIC("option.music", game -> Settings.number(game.getSettings().getMusic()), (game, step) ->
    {
        game.getSettings().cycleMusic(step);
        game.getSounds().setVolumes(game.getSettings());
    }),
    /** Effects volume, applied at once. */
    EFFECTS("option.effects", game -> Settings.number(game.getSettings().getEffects()), (game, step) ->
    {
        game.getSettings().cycleEffects(step);
        game.getSounds().setVolumes(game.getSettings());
    }),
    /** Language of the texts, shown by its own name. */
    LANGUAGE("option.language",
             game -> game.getStrings().getLanguage().getLabel(),
             (game, step) -> game.getStrings().cycle(step)),
    /** Opens the keys. */
    KEYS("option.keys", (game, menu) -> menu.open(Page.KEYS)),
    /** Key of player 1 moving up. */
    P1_UP("option.p1_up", 0),
    /** Key of player 1 moving left. */
    P1_LEFT("option.p1_left", 1),
    /** Key of player 1 moving down. */
    P1_DOWN("option.p1_down", 2),
    /** Key of player 1 moving right. */
    P1_RIGHT("option.p1_right", 3),
    /** Key of player 2 moving up. */
    P2_UP("option.p2_up", 4),
    /** Key of player 2 moving left. */
    P2_LEFT("option.p2_left", 5),
    /** Key of player 2 moving down. */
    P2_DOWN("option.p2_down", 6),
    /** Key of player 2 moving right. */
    P2_RIGHT("option.p2_right", 7),
    /** Back to the previous page. */
    BACK("option.back", (game, menu) -> menu.back());

    /** No key slot. */
    private static final int NO_SLOT = -1;
    /** Empty value, of the options that only act. */
    private static final String NO_VALUE = "";

    /** Key of the text of the label shown in the menu. */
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
     * @param label The key of the text of the label shown in the menu.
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
     * @param label The key of the text of the label shown in the menu.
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
     * @param label The key of the text of the label shown in the menu.
     * @param action The action.
     */
    Option(String label, BiConsumer<Game, MenuScene> action)
    {
        this(label, NO_SLOT, null, null, action);
    }

    /**
     * Creates a key option.
     *
     * @param label The key of the text of the label shown in the menu.
     * @param slot The key slot.
     */
    Option(String label, int slot)
    {
        this(label, slot, null, null, null);
    }

    /**
     * Creates an option.
     *
     * @param label The key of the text of the label shown in the menu.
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
     * Returns the label shown in the menu, in the language of the player.
     *
     * @param game The game.
     * @return The label.
     */
    @Override
    public String getLabel(Game game)
    {
        return game.getStrings().get(label);
    }

    /**
     * Tells whether the option has a value that changes with the left and right keys.
     *
     * @return {@code true} for a value option, {@code false} for an action or a key.
     */
    @Override
    public boolean hasValue()
    {
        return change != null;
    }

    /**
     * Tells whether activating the option acts, even if it has a value: the CRT opens its page.
     *
     * @return {@code true} for an action option or a value option that also acts.
     */
    boolean hasAction()
    {
        return action != null;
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
    @Override
    public boolean isKey()
    {
        return slot != NO_SLOT;
    }

    /**
     * Returns the value shown in the menu.
     *
     * @param game The game.
     * @return The value, the label of the key of a key option, empty for an action.
     */
    @Override
    public String getValue(Game game)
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
    @Override
    public boolean isActive(Game game)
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

    @Override
    public boolean isGapBefore()
    {
        return this == PLAY || this == BACK;
    }

    /**
     * Tells whether the platform offers the option.
     *
     * @param game The game.
     * @return {@code false} for the CRT when it is not offered.
     */
    @Override
    public boolean isAvailable(Game game)
    {
        return this != CRT || game.getDisplay().hasCrt();
    }
}
