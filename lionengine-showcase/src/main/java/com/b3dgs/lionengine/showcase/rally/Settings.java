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

import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;

/**
 * Game options chosen in the menu: mode, difficulty, speed, view and the keys of the keyboard player. The display
 * options belong to {@link Display}. Kept in memory for the session.
 */
final class Settings
{
    /** Key slot moving the paddle up, in the horizontal view. */
    static final int KEY_UP = 0;
    /** Key slot moving the paddle down, in the horizontal view. */
    static final int KEY_DOWN = 1;
    /** Key slot moving the paddle left, in the vertical view. */
    static final int KEY_LEFT = 2;
    /** Key slot moving the paddle right, in the vertical view. */
    static final int KEY_RIGHT = 3;
    /** Key slot serving the ball. */
    static final int KEY_SERVE = 4;
    /** Number of key slots. */
    static final int KEYS = 5;

    /** Modes, cached ({@code values()} copies its array). */
    private static final Mode[] MODES = Mode.values();
    /** Difficulties, cached. */
    private static final Difficulty[] DIFFICULTIES = Difficulty.values();
    /** Speeds, cached. */
    private static final Speed[] SPEEDS = Speed.values();
    /** Views, cached. */
    private static final View[] VIEWS = View.values();

    /**
     * Returns the value after or before the current one, wrapping around.
     *
     * @param <E> The enum type.
     * @param values The values, in order.
     * @param current The current value.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     * @return The new value.
     */
    static <E extends Enum<E>> E cycle(E[] values, E current, int step)
    {
        return values[Math.floorMod(current.ordinal() + step, values.length)];
    }

    /**
     * Returns the menu label of a key: its definition-file name without the {@code KEY_} prefix.
     *
     * @param code The key code.
     * @return The label, such as {@code SPACE}.
     */
    static String label(int code)
    {
        return InputCodes.getName(code).substring(InputCodes.KEY_PREFIX.length()).replace('_', ' ');
    }

    /** Keys of the keyboard player, by slot. */
    private final int[] codes =
    {
        Key.UP, Key.DOWN, Key.LEFT, Key.RIGHT, Key.SPACE
    };
    /** Menu labels of the keys, by slot, computed when a key changes. */
    private final String[] keyLabels = new String[KEYS];
    /** Who plays. */
    private Mode mode = Mode.CPU;
    /** Skill of the computer. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Game speed. */
    private Speed speed = Speed.STANDARD;
    /** View of the court. */
    private View view = View.HORIZONTAL;

    /**
     * Creates the default settings: against the normal computer, at the standard speed, horizontal view, arrows and
     * space.
     */
    Settings()
    {
        for (int slot = 0; slot < KEYS; slot++)
        {
            keyLabels[slot] = label(codes[slot]);
        }
    }

    /**
     * Changes the mode.
     *
     * @param step {@code 1} for the next mode, {@code -1} for the previous one.
     */
    void cycleMode(int step)
    {
        mode = cycle(MODES, mode, step);
    }

    /**
     * Changes the difficulty.
     *
     * @param step {@code 1} for the next difficulty, {@code -1} for the previous one.
     */
    void cycleDifficulty(int step)
    {
        difficulty = cycle(DIFFICULTIES, difficulty, step);
    }

    /**
     * Changes the speed.
     *
     * @param step {@code 1} for the next speed, {@code -1} for the previous one.
     */
    void cycleSpeed(int step)
    {
        speed = cycle(SPEEDS, speed, step);
    }

    /**
     * Switches between the horizontal and the vertical view.
     */
    void rotate()
    {
        view = cycle(VIEWS, view, 1);
    }

    /**
     * Sets the key of a slot. A key already used by another slot moves to it the previous key of this slot, so that
     * every slot keeps its own key.
     *
     * @param slot The slot, such as {@link #KEY_SERVE}.
     * @param code The key code.
     */
    void setKey(int slot, int code)
    {
        for (int other = 0; other < KEYS; other++)
        {
            if (other != slot && codes[other] == code)
            {
                codes[other] = codes[slot];
                keyLabels[other] = keyLabels[slot];
            }
        }
        codes[slot] = code;
        keyLabels[slot] = label(code);
    }

    /**
     * Returns the key of a slot.
     *
     * @param slot The slot.
     * @return The key code.
     */
    int getKey(int slot)
    {
        return codes[slot];
    }

    /**
     * Returns the menu label of the key of a slot.
     *
     * @param slot The slot.
     * @return The label.
     */
    String getKeyLabel(int slot)
    {
        return keyLabels[slot];
    }

    /**
     * Returns the mode.
     *
     * @return The mode.
     */
    Mode getMode()
    {
        return mode;
    }

    /**
     * Returns the difficulty.
     *
     * @return The difficulty.
     */
    Difficulty getDifficulty()
    {
        return difficulty;
    }

    /**
     * Returns the speed.
     *
     * @return The speed.
     */
    Speed getSpeed()
    {
        return speed;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    View getView()
    {
        return view;
    }
}
