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

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

import com.b3dgs.lionengine.showcase.DisplayOptions;

/**
 * The options of the menu, in their order on screen: the value of each one, what changing it does, and when it
 * applies. The label of an option is its name, with spaces for the underscores.
 */
enum MenuOption
{
    /** Who plays. */
    MODE(c -> Settings.label(c.getSettings().getMode()), (c, s) -> c.getSettings().cycleMode(s)),
    /** Skill of the computer, only against it. */
    DIFFICULTY(c -> Settings.label(c.getSettings().getDifficulty()),
               (c, s) -> c.getSettings().cycleDifficulty(s),
               c -> c.getSettings().getMode() == Settings.Mode.VS_CPU),
    /** Game speed. */
    SPEED(c -> Settings.label(c.getSettings().getSpeed()), (c, s) -> c.getSettings().cycleSpeed(s)),
    /** Motion of the paddles of the players. */
    PADDLE(c -> Settings.label(c.getSettings().getMotion()), (c, s) -> c.getSettings().cycleMotion(s)),
    /** Paddle length, or the shrink mode. */
    LENGTH(c -> Settings.label(c.getSettings().getLength()), (c, s) -> c.getSettings().cycleLength(s)),
    /** View of the court; the keys of the keyboard player follow it. */
    VIEW(c -> Settings.label(c.getSettings().getView()), (c, s) ->
    {
        c.getSettings().rotate();
        c.getControls().apply(c.getSettings());
    }),
    /** Window, full window or full screen. */
    DISPLAY(c -> c.getDisplay().getScreenLabel(), (c, s) -> c.getDisplay().cycleScreen(s)),
    /** Window size, or display mode in full screen. */
    RESOLUTION(c -> c.getDisplay().getResolutionLabel(),
               (c, s) -> c.getDisplay().cycleResolution(s),
               c -> c.getDisplay().hasResolution()),
    /** The standard CRT, offered on the LWJGL platform only. */
    CRT(c -> c.getDisplay().getCrtLabel(),
        (c, s) -> c.getDisplay().toggleCrt(),
        c -> true,
        c -> c.getDisplay().hasCrt()),
    /** Strength of the scanlines of the CRT. */
    CRT_SCANLINE(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE),
                 (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_SCANLINE, s),
                 c -> c.getDisplay().isCrtOn(),
                 c -> c.getDisplay().hasCrt()),
    /** Strength of the aperture grille of the CRT. */
    CRT_MASK(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_MASK),
             (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_MASK, s),
             c -> c.getDisplay().isCrtOn(),
             c -> c.getDisplay().hasCrt()),
    /** Curvature of the CRT. */
    CRT_CURVATURE(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_CURVATURE),
                  (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_CURVATURE, s),
                  c -> c.getDisplay().isCrtOn(),
                  c -> c.getDisplay().hasCrt()),
    /** Darkness of the corners of the CRT. */
    CRT_VIGNETTE(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_VIGNETTE),
                 (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_VIGNETTE, s),
                 c -> c.getDisplay().isCrtOn(),
                 c -> c.getDisplay().hasCrt()),
    /** Key moving the paddle up, in the horizontal view. */
    KEY_UP(Settings.KEY_UP),
    /** Key moving the paddle down, in the horizontal view. */
    KEY_DOWN(Settings.KEY_DOWN),
    /** Key moving the paddle left, in the vertical view. */
    KEY_LEFT(Settings.KEY_LEFT),
    /** Key moving the paddle right, in the vertical view. */
    KEY_RIGHT(Settings.KEY_RIGHT),
    /** Key serving the ball. */
    KEY_SERVE(Settings.KEY_SERVE),
    /** Starts a match. */
    PLAY(MenuOption.NO_SLOT),
    /** Quits the game. */
    QUIT(MenuOption.NO_SLOT);

    /** No key slot. */
    private static final int NO_SLOT = -1;

    /** Label shown in the menu. */
    private final String label = name().replace('_', ' ');
    /** Value shown in the menu. */
    private final Function<Game, String> value;
    /** Change of the value by a step. */
    private final BiConsumer<Game, Integer> change;
    /** Whether the option applies with the current settings. */
    private final Predicate<Game> active;
    /** Whether the option is offered by the platform. */
    private final Predicate<Game> available;
    /** Key slot, {@link #NO_SLOT} if the option is not a key. */
    private final int slot;

    /**
     * Creates an option that always applies.
     *
     * @param value The value shown in the menu.
     * @param change The change of the value by a step.
     */
    MenuOption(Function<Game, String> value, BiConsumer<Game, Integer> change)
    {
        this(value, change, c -> true);
    }

    /**
     * Creates an option with a value.
     *
     * @param value The value shown in the menu.
     * @param change The change of the value by a step.
     * @param active Whether the option applies with the current settings.
     */
    MenuOption(Function<Game, String> value, BiConsumer<Game, Integer> change, Predicate<Game> active)
    {
        this(value, change, active, c -> true);
    }

    /**
     * Creates an option with a value, offered on some platforms only.
     *
     * @param value The value shown in the menu.
     * @param change The change of the value by a step.
     * @param active Whether the option applies with the current settings.
     * @param available Whether the platform offers the option.
     */
    MenuOption(Function<Game, String> value,
               BiConsumer<Game, Integer> change,
               Predicate<Game> active,
               Predicate<Game> available)
    {
        this.value = value;
        this.change = change;
        this.active = active;
        this.available = available;
        slot = NO_SLOT;
    }

    /**
     * Creates a key option, or an option that only acts.
     *
     * @param slot The key slot, {@link #NO_SLOT} for an option that only acts.
     */
    MenuOption(int slot)
    {
        value = c -> "";
        change = (c, s) ->
        {
            // An option without value acts when activated instead.
        };
        active = c -> true;
        available = c -> true;
        this.slot = slot;
    }

    /**
     * Tells whether the platform offers the option.
     *
     * @param game The game.
     * @return {@code false} for a CRT setting when the CRT is not offered.
     */
    boolean isAvailable(Game game)
    {
        return available.test(game);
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
     * Returns the value shown in the menu.
     *
     * @param game The game.
     * @return The value, empty for an option that only acts.
     */
    String getValue(Game game)
    {
        return isKey() ? game.getSettings().getKeys().getLabel(slot) : value.apply(game);
    }

    /**
     * Changes the value.
     *
     * @param game The game.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     */
    void change(Game game, int step)
    {
        change.accept(game, Integer.valueOf(step));
    }

    /**
     * Tells whether the option applies with the current settings.
     *
     * @param game The game.
     * @return {@code true} if active.
     */
    boolean isActive(Game game)
    {
        return active.test(game);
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
     * Returns the key slot of a key option.
     *
     * @return The slot.
     */
    int getSlot()
    {
        return slot;
    }
}

