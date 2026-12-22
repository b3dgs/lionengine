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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;
import com.b3dgs.lionengine.showcase.meadow.Tuning;

/**
 * Game options chosen in the menu: the lives, the health, the volumes and the keys. The display options belong to
 * {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in the settings file of the game between two runs
 * (REQ-SAVE-006, ADR-0193): the options by their name, then the keys.
 *
 * <p>
 * Keys: slot {@value #LEFT} runs left, {@value #RIGHT} runs right, {@value #JUMP} jumps; by default the arrows and the
 * space bar.
 * </p>
 */
final class Settings implements SettingsContent
{
    /** Key slot of the run to the left. */
    static final int LEFT = 0;
    /** Key slot of the run to the right. */
    static final int RIGHT = 1;
    /** Key slot of the jump. */
    static final int JUMP = 2;
    /** Number of key slots. */
    static final int KEY_COUNT = 3;
    /** Largest volume. */
    static final int MAX_VOLUME = 10;

    /** Member of the settings file: the lives. */
    private static final String MEMBER_LIVES = "lives";
    /** Member of the settings file: the health. */
    private static final String MEMBER_HEALTH = "health";
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the rumble. */
    private static final String MEMBER_RUMBLE = "rumble";
    /** Member of the settings file: the keys, by slot. */
    private static final String MEMBER_KEYS = "keys";
    /** Labels of the numbers, so that the menu allocates nothing. */
    private static final String[] NUMBERS =
    {
        "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10"
    };
    /** Music volume by default. */
    private static final int DEFAULT_MUSIC = 6;
    /** Effects volume by default. */
    private static final int DEFAULT_EFFECTS = 8;

    /**
     * Returns the label of a number.
     *
     * @param value The number, in {@code [0, 10]}.
     * @return The label.
     */
    static String number(int value)
    {
        return NUMBERS[value];
    }

    /**
     * Returns the value after or before a value, wrapping around a range.
     *
     * @param value The value.
     * @param step {@code 1} for the next value, {@code -1} for the previous one.
     * @param min The smallest value.
     * @param max The largest value.
     * @return The new value.
     */
    private static int cycle(int value, int step, int min, int max)
    {
        return min + Math.floorMod(value - min + step, max - min + 1);
    }

    /** Keys, by slot. */
    private final KeySlots keys = new KeySlots(Key.LEFT, Key.RIGHT, Key.SPACE);
    /** Lives at the start. */
    private int lives = Tuning.DEFAULT_LIVES;
    /** Health of each life. */
    private int health = Tuning.DEFAULT_HEALTH;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;
    /** {@code true} if the device rumbles on a hit. */
    private boolean rumble = true;

    /**
     * Creates the default settings.
     */
    Settings()
    {
        super();
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_LIVES)
              .value(lives)
              .name(MEMBER_HEALTH)
              .value(health)
              .name(MEMBER_MUSIC)
              .value(music)
              .name(MEMBER_EFFECTS)
              .value(effects)
              .name(MEMBER_RUMBLE)
              .value(rumble);
        keys.write(writer, MEMBER_KEYS);
    }

    @Override
    public void read(SettingsReader reader)
    {
        lives = reader.getInt(MEMBER_LIVES, lives, 1, Tuning.MAX_LIVES);
        health = reader.getInt(MEMBER_HEALTH, health, 1, Tuning.MAX_HEALTH);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        rumble = reader.getBoolean(MEMBER_RUMBLE, rumble);
        keys.read(reader, MEMBER_KEYS);
    }

    /**
     * Changes the lives.
     *
     * @param step {@code 1} for more, {@code -1} for fewer, wrapping around.
     */
    void cycleLives(int step)
    {
        lives = cycle(lives, step, 1, Tuning.MAX_LIVES);
    }

    /**
     * Changes the health.
     *
     * @param step {@code 1} for more, {@code -1} for less, wrapping around.
     */
    void cycleHealth(int step)
    {
        health = cycle(health, step, 1, Tuning.MAX_HEALTH);
    }

    /**
     * Changes the music volume.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter, wrapping around.
     */
    void cycleMusic(int step)
    {
        music = cycle(music, step, 0, MAX_VOLUME);
    }

    /**
     * Changes the effects volume.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter, wrapping around.
     */
    void cycleEffects(int step)
    {
        effects = cycle(effects, step, 0, MAX_VOLUME);
    }

    /**
     * Turns the rumble on or off.
     */
    void toggleRumble()
    {
        rumble = !rumble;
    }

    /**
     * Tells whether the device rumbles on a hit.
     *
     * @return {@code true} if the rumble is on.
     */
    boolean isRumble()
    {
        return rumble;
    }

    /**
     * Returns the key of the text of the rumble option (ADR-0204).
     *
     * @return {@value DisplayOptions#KEY_ON} or {@value DisplayOptions#KEY_OFF}.
     */
    String getRumbleKey()
    {
        return rumble ? DisplayOptions.KEY_ON : DisplayOptions.KEY_OFF;
    }

    /**
     * Returns the keys.
     *
     * @return The keys, by slot.
     */
    KeySlots getKeys()
    {
        return keys;
    }

    /**
     * Returns the lives at the start.
     *
     * @return The lives.
     */
    int getLives()
    {
        return lives;
    }

    /**
     * Returns the health of each life.
     *
     * @return The health.
     */
    int getHealth()
    {
        return health;
    }

    /**
     * Returns the music volume.
     *
     * @return The volume, from {@code 0} to {@value #MAX_VOLUME}.
     */
    int getMusic()
    {
        return music;
    }

    /**
     * Returns the effects volume.
     *
     * @return The volume, from {@code 0} to {@value #MAX_VOLUME}.
     */
    int getEffects()
    {
        return effects;
    }
}
