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

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.Key;

/**
 * Game options chosen in the menu, and their choices; the display options belong to {@link Display}. Kept in memory
 * for the session. The menu label of a choice is its name, with spaces for the underscores.
 */
final class Settings
{
    /** Who plays. */
    enum Mode
    {
        /** One player against a wall: the scores are the current and the best run of returns. */
        SOLO_WALL,
        /** One player against the computer. */
        VS_CPU,
        /** Player 1 with the mouse against player 2 with the keyboard. */
        TWO_PLAYERS
    }

    /** Skill of the computer: paddle speed, largest aiming error, reaction time. */
    enum Difficulty
    {
        /** Slow, imprecise and late. */
        EASY(Tuning.EASY_SPEED, Tuning.EASY_ERROR, Tuning.EASY_REACTION),
        /** A fair opponent. */
        NORMAL(Tuning.NORMAL_SPEED, Tuning.NORMAL_ERROR, Tuning.NORMAL_REACTION),
        /** Fast and precise. */
        HARD(Tuning.HARD_SPEED, Tuning.HARD_ERROR, Tuning.HARD_REACTION);

        /** Paddle speed, in court units per second. */
        final double speed;
        /** Largest aiming error, in court units. */
        final double error;
        /** Reaction time, in seconds. */
        final double reaction;

        /**
         * Creates a difficulty.
         *
         * @param speed The paddle speed.
         * @param error The largest aiming error.
         * @param reaction The reaction time.
         */
        Difficulty(double speed, double error, double reaction)
        {
            this.speed = speed;
            this.error = error;
            this.reaction = reaction;
        }
    }

    /** Game speed: a factor on the ball, the keyboard paddles and the computer, never on the clock. */
    enum Speed
    {
        /** The tuned speed. */
        STANDARD(1.0),
        /** Everything moves faster. */
        FAST(Tuning.FAST_FACTOR);

        /** Speed factor. */
        final double factor;

        /**
         * Creates a speed.
         *
         * @param factor The speed factor.
         */
        Speed(double factor)
        {
            this.factor = factor;
        }
    }

    /** How the paddles of the players move. */
    enum Motion
    {
        /** At once at full speed, and onto the mouse. */
        DIRECT,
        /** With acceleration and easing. */
        SMOOTH
    }

    /** Paddle length, fixed or shrinking at each return. */
    enum Length
    {
        /** Short paddles. */
        SHORT(Tuning.SHORT_LENGTH),
        /** Normal paddles. */
        NORMAL(Tuning.NORMAL_LENGTH),
        /** Long paddles. */
        LONG(Tuning.LONG_LENGTH),
        /** Long at each serve, shorter after each return, down to a minimum. */
        SHRINK(Tuning.SHRINK_START);

        /** Length at each serve, across the court. */
        final double length;

        /**
         * Creates a length.
         *
         * @param length The length at each serve.
         */
        Length(double length)
        {
            this.length = length;
        }
    }

    /** How the court is shown; the controls follow it. */
    enum View
    {
        /** Player 1 on the left, the paddles move up and down. */
        HORIZONTAL,
        /** Player 1 at the bottom, the paddles move left and right. */
        VERTICAL
    }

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
    static final int SLOTS = 5;

    /** Menu labels of the choices, computed once each, so that drawing the menu allocates nothing. */
    private static final Map<Enum<?>, String> LABELS = new HashMap<>();

    /**
     * Returns the value after or before one, wrapping around.
     *
     * @param <E> The enum type.
     * @param current The current value.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     * @return The new value.
     */
    static <E extends Enum<E>> E cycle(E current, int step)
    {
        final E[] values = current.getDeclaringClass().getEnumConstants();
        return values[Math.floorMod(current.ordinal() + step, values.length)];
    }

    /**
     * Returns the menu label of a choice.
     *
     * @param choice The choice.
     * @return Its name with spaces, such as {@code VS CPU}, computed once.
     */
    static String label(Enum<?> choice)
    {
        return LABELS.computeIfAbsent(choice, key -> key.name().replace('_', ' '));
    }

    /**
     * Returns the menu label of a key: its definition-file name without the {@code KEY_} prefix.
     *
     * @param code The key code.
     * @return The label, such as {@code SPACE}.
     */
    private static String keyLabel(int code)
    {
        return InputCodes.getName(code).substring(InputCodes.KEY_PREFIX.length()).replace('_', ' ');
    }

    /** Keys of the keyboard player, by slot. */
    private final int[] codes =
    {
        Key.UP, Key.DOWN, Key.LEFT, Key.RIGHT, Key.SPACE
    };
    /** Menu labels of the keys, by slot. */
    private final String[] keyLabels = new String[SLOTS];
    /** Who plays. */
    private Mode mode = Mode.VS_CPU;
    /** Skill of the computer. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Game speed. */
    private Speed speed = Speed.STANDARD;
    /** Motion of the paddles. */
    private Motion motion = Motion.SMOOTH;
    /** Paddle length. */
    private Length length = Length.NORMAL;
    /** View of the court. */
    private View view = View.HORIZONTAL;

    /**
     * Creates the default settings: against the normal computer, standard speed, smooth normal paddles, horizontal
     * view, arrows and space.
     */
    Settings()
    {
        for (int slot = 0; slot < SLOTS; slot++)
        {
            keyLabels[slot] = keyLabel(codes[slot]);
        }
    }

    /**
     * Changes the mode.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    void cycleMode(int step)
    {
        mode = cycle(mode, step);
    }

    /**
     * Changes the difficulty.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    void cycleDifficulty(int step)
    {
        difficulty = cycle(difficulty, step);
    }

    /**
     * Changes the speed.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    void cycleSpeed(int step)
    {
        speed = cycle(speed, step);
    }

    /**
     * Changes the motion of the paddles.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    void cycleMotion(int step)
    {
        motion = cycle(motion, step);
    }

    /**
     * Changes the paddle length.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    void cycleLength(int step)
    {
        length = cycle(length, step);
    }

    /**
     * Switches between the horizontal and the vertical view.
     */
    void rotate()
    {
        view = cycle(view, 1);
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
        for (int other = 0; other < SLOTS; other++)
        {
            if (codes[other] == code)
            {
                codes[other] = codes[slot];
                keyLabels[other] = keyLabels[slot];
            }
        }
        codes[slot] = code;
        keyLabels[slot] = keyLabel(code);
    }

    /**
     * Returns the menu label of the key of a slot.
     *
     * @param slot The slot.
     * @return The label, such as {@code SPACE}.
     */
    String getKeyLabel(int slot)
    {
        return keyLabels[slot];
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
     * Returns the motion of the paddles.
     *
     * @return The motion.
     */
    Motion getMotion()
    {
        return motion;
    }

    /**
     * Returns the paddle length.
     *
     * @return The length.
     */
    Length getLength()
    {
        return length;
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
