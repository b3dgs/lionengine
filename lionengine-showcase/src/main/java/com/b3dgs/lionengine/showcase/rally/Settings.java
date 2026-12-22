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

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;

/**
 * Game options chosen in the menu, and their choices; the display options belong to
 * {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in the settings file of the game between two runs
 * (REQ-SAVE-006, ADR-0193): each choice by its name, then the keys. The menu shows each choice with its text in the
 * language of the player ({@link com.b3dgs.lionengine.showcase.GameStrings#getChoice(Enum)}).
 *
 * @since 11.0.0
 */
public final class Settings implements SettingsContent
{
    /**
     * Who plays.
     *
     * @since 11.0.0
     */
    public enum Mode
    {
        /** One player against a wall: the scores are the current and the best run of returns. */
        SOLO_WALL,
        /** One player against the computer. */
        VS_CPU,
        /** Player 1 with the mouse against player 2 with the keyboard. */
        TWO_PLAYERS,
        /** The computer against itself, a demo that starts a new match after the end of one. */
        CPU_VS_CPU;

        /**
         * Tells whether the computer plays player 1 too.
         *
         * @return {@code true} in the demo of the computer against itself.
         */
        public boolean isDemo()
        {
            return this == CPU_VS_CPU;
        }
    }

    /**
     * Skill of the computer: paddle speed, largest aiming error, reaction time.
     *
     * @since 11.0.0
     */
    public enum Difficulty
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

    /**
     * Game speed: a factor on the ball, the keyboard paddles and the computer, never on the clock.
     *
     * @since 11.0.0
     */
    public enum Speed
    {
        /** The tuned speed. */
        STANDARD(1.0),
        /** Everything moves faster. */
        FAST(Tuning.FAST_FACTOR);

        /** Speed factor. */
        private final double factor;

        /**
         * Creates a speed.
         *
         * @param factor The speed factor.
         */
        Speed(double factor)
        {
            this.factor = factor;
        }

        /**
         * Returns the speed factor.
         *
         * @return The factor on the ball, the keyboard paddles and the computer.
         */
        public double getFactor()
        {
            return factor;
        }
    }

    /**
     * How smoothly the paddles of the players move: the rate at which a paddle closes the distance to the mouse, and
     * the largest change of its speed; the higher, the later the paddle follows.
     *
     * @since 11.0.0
     */
    public enum Smoothness
    {
        /** At once at full speed, and onto the mouse. */
        OFF(0.0, 0.0),
        /** Slightly eased: the paddle follows almost at once. */
        LOW(Tuning.LOW_FOLLOW, Tuning.LOW_ACCELERATION),
        /** Eased. */
        MEDIUM(Tuning.MEDIUM_FOLLOW, Tuning.MEDIUM_ACCELERATION),
        /** Strongly eased: the paddle glides. */
        HIGH(Tuning.HIGH_FOLLOW, Tuning.HIGH_ACCELERATION);

        /** Rate at which the paddle closes the distance to the mouse, per second; unused when {@link #OFF}. */
        final double follow;
        /** Largest change of the speed, in court units per second squared; unused when {@link #OFF}. */
        final double acceleration;

        /**
         * Creates a smoothness.
         *
         * @param follow The rate at which the paddle closes the distance to the mouse.
         * @param acceleration The largest change of the speed.
         */
        Smoothness(double follow, double acceleration)
        {
            this.follow = follow;
            this.acceleration = acceleration;
        }

        /**
         * Tells whether the paddle is eased.
         *
         * @return {@code false} for {@link #OFF}.
         */
        boolean isSmooth()
        {
            return this != OFF;
        }
    }

    /**
     * Paddle length, fixed or shrinking at each return.
     *
     * @since 11.0.0
     */
    public enum Length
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
        final double size;

        /**
         * Creates a length.
         *
         * @param size The length at each serve.
         */
        Length(double size)
        {
            this.size = size;
        }
    }

    /**
     * How the court is shown; the controls follow it.
     *
     * @since 11.0.0
     */
    public enum View
    {
        /** Player 1 on the left, the paddles move up and down. */
        HORIZONTAL,
        /** Player 1 at the bottom, the paddles move left and right. */
        VERTICAL
    }

    /** Key slot moving the paddle up, in the horizontal view. */
    public static final int KEY_UP = 0;
    /** Key slot moving the paddle down, in the horizontal view. */
    public static final int KEY_DOWN = 1;
    /** Key slot moving the paddle left, in the vertical view. */
    public static final int KEY_LEFT = 2;
    /** Key slot moving the paddle right, in the vertical view. */
    public static final int KEY_RIGHT = 3;
    /** Key slot serving the ball. */
    public static final int KEY_SERVE = 4;

    /** Member of the settings file: the mode. */
    private static final String MEMBER_MODE = "mode";
    /** Member of the settings file: the difficulty. */
    private static final String MEMBER_DIFFICULTY = "difficulty";
    /** Member of the settings file: the speed. */
    private static final String MEMBER_SPEED = "speed";
    /** Member of the settings file: the smoothness of the paddles. */
    private static final String MEMBER_SMOOTHNESS = "smoothness";
    /** Member of the settings file: the paddle length. */
    private static final String MEMBER_LENGTH = "length";
    /** Member of the settings file: the view. */
    private static final String MEMBER_VIEW = "view";
    /** Member of the settings file: the keys, by slot. */
    private static final String MEMBER_KEYS = "keys";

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

    /** Keys of the keyboard player, by slot. */
    private final KeySlots keys = new KeySlots(Key.UP, Key.DOWN, Key.LEFT, Key.RIGHT, Key.SPACE);
    /** Who plays. */
    private Mode mode = Mode.VS_CPU;
    /** Skill of the computer. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Game speed. */
    private Speed speed = Speed.STANDARD;
    /** Smoothness of the paddles. */
    private Smoothness smoothness = Smoothness.LOW;
    /** Paddle length. */
    private Length length = Length.NORMAL;
    /** View of the court. */
    private View view = View.HORIZONTAL;

    /**
     * Creates the default settings: against the normal computer, standard speed, slightly smooth normal paddles,
     * horizontal view, arrows and space.
     */
    public Settings()
    {
        super();
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_MODE)
              .value(mode.name())
              .name(MEMBER_DIFFICULTY)
              .value(difficulty.name())
              .name(MEMBER_SPEED)
              .value(speed.name())
              .name(MEMBER_SMOOTHNESS)
              .value(smoothness.name())
              .name(MEMBER_LENGTH)
              .value(length.name())
              .name(MEMBER_VIEW)
              .value(view.name());
        keys.write(writer, MEMBER_KEYS);
    }

    @Override
    public void read(SettingsReader reader)
    {
        mode = reader.getEnum(MEMBER_MODE, Mode.class, mode);
        difficulty = reader.getEnum(MEMBER_DIFFICULTY, Difficulty.class, difficulty);
        speed = reader.getEnum(MEMBER_SPEED, Speed.class, speed);
        smoothness = reader.getEnum(MEMBER_SMOOTHNESS, Smoothness.class, smoothness);
        length = reader.getEnum(MEMBER_LENGTH, Length.class, length);
        view = reader.getEnum(MEMBER_VIEW, View.class, view);
        keys.read(reader, MEMBER_KEYS);
    }

    /**
     * Changes the mode.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleMode(int step)
    {
        mode = cycle(mode, step);
    }

    /**
     * Changes the difficulty.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleDifficulty(int step)
    {
        difficulty = cycle(difficulty, step);
    }

    /**
     * Changes the speed.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleSpeed(int step)
    {
        speed = cycle(speed, step);
    }

    /**
     * Changes the smoothness of the paddles.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleSmoothness(int step)
    {
        smoothness = cycle(smoothness, step);
    }

    /**
     * Changes the paddle length.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    public void cycleLength(int step)
    {
        length = cycle(length, step);
    }

    /**
     * Switches between the horizontal and the vertical view.
     */
    public void rotate()
    {
        view = cycle(view, 1);
    }

    /**
     * Returns the keys of the keyboard player.
     *
     * @return The keys, by slot, such as {@link #KEY_SERVE}.
     */
    public KeySlots getKeys()
    {
        return keys;
    }

    /**
     * Returns the mode.
     *
     * @return The mode.
     */
    public Mode getMode()
    {
        return mode;
    }

    /**
     * Returns the difficulty.
     *
     * @return The difficulty.
     */
    public Difficulty getDifficulty()
    {
        return difficulty;
    }

    /**
     * Returns the speed.
     *
     * @return The speed.
     */
    public Speed getSpeed()
    {
        return speed;
    }

    /**
     * Returns the smoothness of the paddles.
     *
     * @return The smoothness.
     */
    public Smoothness getSmoothness()
    {
        return smoothness;
    }

    /**
     * Returns the paddle length.
     *
     * @return The length.
     */
    public Length getLength()
    {
        return length;
    }

    /**
     * Returns the view.
     *
     * @return The view.
     */
    public View getView()
    {
        return view;
    }
}
