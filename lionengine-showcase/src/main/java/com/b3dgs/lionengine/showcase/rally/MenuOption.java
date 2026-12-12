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

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.MenuRow;

/**
 * The options of the menu, gathered in {@link Page}s: the value of each one, what changing it does, what activating it
 * does, and when it applies. The label of an option is the text of the key {@code option.} and its name in small
 * letters, such as {@code option.play}, in the language of the player (ADR-0204).
 */
enum MenuOption implements MenuRow<Game>
{
    /** Starts a match. */
    PLAY((c, m) -> c.showMatch()),
    /** Opens the options. */
    OPTIONS((c, m) -> m.open(Page.OPTIONS)),
    /** Quits the game. */
    QUIT((c, m) -> c.quit()),
    /** Who plays. */
    MODE(c -> c.getStrings().getChoice(c.getSettings().getMode()), (c, s) -> c.getSettings().cycleMode(s)),
    /** Skill of the computer, only when it plays. */
    DIFFICULTY(c -> c.getStrings().getChoice(c.getSettings().getDifficulty()),
               (c, s) -> c.getSettings().cycleDifficulty(s),
               c -> c.getSettings().getMode() == Settings.Mode.VS_CPU || c.getSettings().getMode().isDemo()),
    /** Game speed. */
    SPEED(c -> c.getStrings().getChoice(c.getSettings().getSpeed()), (c, s) -> c.getSettings().cycleSpeed(s)),
    /** Smoothness of the paddles of the players. */
    SMOOTHNESS(c -> c.getStrings().getChoice(c.getSettings().getSmoothness()),
               (c, s) -> c.getSettings().cycleSmoothness(s)),
    /** Paddle length, or the shrink mode. */
    LENGTH(c -> c.getStrings().getChoice(c.getSettings().getLength()), (c, s) -> c.getSettings().cycleLength(s)),
    /** View of the court; the keys of the keyboard player follow it. */
    VIEW(c -> c.getStrings().getChoice(c.getSettings().getView()), (c, s) ->
    {
        c.getSettings().rotate();
        c.getControls().apply(c.getSettings());
    }),
    /** Window, full window or full screen. */
    DISPLAY(c -> c.getDisplay().getScreenLabel(c.getStrings()), (c, s) -> c.getDisplay().cycleScreen(s)),
    /** Window size, or display mode in full screen. */
    RESOLUTION(c -> c.getDisplay().getResolutionLabel(c.getStrings()),
               (c, s) -> c.getDisplay().cycleResolution(s),
               c -> c.getDisplay().hasResolution()),
    /** The standard CRT, where the platform offers it: switched on and off, and its page opened when activated. */
    CRT(c -> c.getDisplay().getCrtLabel(c.getStrings()),
        (c, s) -> c.getDisplay().toggleCrt(),
        c -> c.getDisplay().hasCrt(),
        (c, m) -> m.open(Page.CRT)),
    /** Language of the texts, shown by its own name. */
    LANGUAGE(c -> c.getStrings().getLanguage().getLabel(), (c, s) -> c.getStrings().cycle(s)),
    /** Opens the keys. */
    KEYS((c, m) -> m.open(Page.KEYS)),
    /** The CRT on or off, on its page. */
    ENABLED(c -> c.getDisplay().getCrtLabel(c.getStrings()), (c, s) -> c.getDisplay().toggleCrt()),
    /** Strength of the scanlines of the CRT. */
    SCANLINES(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE),
              (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_SCANLINE, s),
              c -> c.getDisplay().isCrtOn()),
    /** Strength of the aperture grille of the CRT. */
    MASK(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_MASK),
         (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_MASK, s),
         c -> c.getDisplay().isCrtOn()),
    /** Curvature of the CRT. */
    CURVATURE(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_CURVATURE),
              (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_CURVATURE, s),
              c -> c.getDisplay().isCrtOn()),
    /** Darkness of the corners of the CRT. */
    VIGNETTE(c -> c.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_VIGNETTE),
             (c, s) -> c.getDisplay().cycleCrtParameter(DisplayOptions.CRT_VIGNETTE, s),
             c -> c.getDisplay().isCrtOn()),
    /** Key moving the paddle up, in the horizontal view. */
    UP(Settings.KEY_UP),
    /** Key moving the paddle down, in the horizontal view. */
    DOWN(Settings.KEY_DOWN),
    /** Key moving the paddle left, in the vertical view. */
    LEFT(Settings.KEY_LEFT),
    /** Key moving the paddle right, in the vertical view. */
    RIGHT(Settings.KEY_RIGHT),
    /** Key serving the ball. */
    SERVE(Settings.KEY_SERVE),
    /** Back to the previous page. */
    BACK((c, m) -> m.back());

    /** Start of the key of the text of a label. */
    private static final String KEY_START = "option.";
    /** No key slot. */
    private static final int NO_SLOT = -1;
    /** Empty value, of the options that only act. */
    private static final String NO_VALUE = "";

    /** Key of the text of the label shown in the menu. */
    private final String key = KEY_START + name().toLowerCase(Locale.ROOT);
    /** Value shown in the menu, {@code null} for an action or a key. */
    private final Function<Game, String> value;
    /** Change of the value by a step, {@code null} for an action or a key. */
    private final ObjIntConsumer<Game> change;
    /** Whether the option applies with the current settings. */
    private final Predicate<Game> active;
    /** Whether the option is offered by the platform. */
    private final Predicate<Game> available;
    /** Action, {@code null} for a value that only changes or a key. */
    private final BiConsumer<Game, MenuScene> action;
    /** Key slot, {@link #NO_SLOT} if the option is not a key. */
    private final int slot;

    /**
     * Creates an option with a value that always applies.
     *
     * @param value The value shown in the menu.
     * @param change The change of the value by a step.
     */
    MenuOption(Function<Game, String> value, ObjIntConsumer<Game> change)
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
    MenuOption(Function<Game, String> value, ObjIntConsumer<Game> change, Predicate<Game> active)
    {
        this(value, change, active, c -> true, null, NO_SLOT);
    }

    /**
     * Creates an option with a value that also acts when activated, offered on some platforms only.
     *
     * @param value The value shown in the menu.
     * @param change The change of the value by a step.
     * @param available Whether the platform offers the option.
     * @param action What activating the option does.
     */
    MenuOption(Function<Game, String> value,
               ObjIntConsumer<Game> change,
               Predicate<Game> available,
               BiConsumer<Game, MenuScene> action)
    {
        this(value, change, c -> true, available, action, NO_SLOT);
    }

    /**
     * Creates an option that only acts.
     *
     * @param action What activating the option does.
     */
    MenuOption(BiConsumer<Game, MenuScene> action)
    {
        this(null, null, c -> true, c -> true, action, NO_SLOT);
    }

    /**
     * Creates a key option, bound by pressing the key.
     *
     * @param slot The key slot.
     */
    MenuOption(int slot)
    {
        this(null, null, c -> true, c -> true, null, slot);
    }

    /**
     * Creates an option.
     *
     * @param value The value shown in the menu, {@code null} for an action or a key.
     * @param change The change of the value by a step, {@code null} for an action or a key.
     * @param active Whether the option applies with the current settings.
     * @param available Whether the platform offers the option.
     * @param action What activating the option does, {@code null} to change the value or bind the key.
     * @param slot The key slot, {@link #NO_SLOT} if the option is not a key.
     */
    MenuOption(Function<Game, String> value,
               ObjIntConsumer<Game> change,
               Predicate<Game> active,
               Predicate<Game> available,
               BiConsumer<Game, MenuScene> action,
               int slot)
    {
        this.value = value;
        this.change = change;
        this.active = active;
        this.available = available;
        this.action = action;
        this.slot = slot;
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
        return available.test(game);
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
        return game.getStrings().get(key);
    }

    /**
     * Returns the value shown in the menu.
     *
     * @param game The game.
     * @return The value, the label of the key of a key option, empty for an option that only acts.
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
     * Changes the value; an option that only acts, or a key, does nothing.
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
     * Tells whether the option applies with the current settings.
     *
     * @param game The game.
     * @return {@code true} if active.
     */
    @Override
    public boolean isActive(Game game)
    {
        return active.test(game);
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
     * Returns the key slot of a key option.
     *
     * @return The slot.
     */
    int getSlot()
    {
        return slot;
    }
}
