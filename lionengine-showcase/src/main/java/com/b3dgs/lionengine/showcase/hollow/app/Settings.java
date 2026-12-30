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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;
import com.b3dgs.lionengine.showcase.hollow.Drops;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Game options chosen in the menu: the monsters to slay, the hollow hunted in, the share of the loot, the weather,
 * the day or the night (ADR-0619), the volumes and the keys of the hunt (ADR-0188), the zoom of the camera included:
 * {@code +} and {@code -} by default,
 * a key or a notch of the mouse wheel (ADR-0352). The display options belong to
 * {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in the settings file of the game between two runs
 * (REQ-SAVE-006, ADR-0193): the options by their name, then the keys.
 */
final class Settings implements SettingsContent
{
    /** Key slot of the walk up. */
    static final int UP = 0;
    /** Key slot of the walk down. */
    static final int DOWN = 1;
    /** Key slot of the walk to the left. */
    static final int LEFT = 2;
    /** Key slot of the walk to the right. */
    static final int RIGHT = 3;
    /** Key slot of the run. */
    static final int RUN = 4;
    /** Key slot of the swing. */
    static final int SWING = 5;
    /** Key slot of the backpack. */
    static final int BAG = 6;
    /** Key slot of the zoom in of the camera: a key or a notch of the mouse wheel (ADR-0352). */
    static final int ZOOM_IN = 7;
    /** Key slot of the zoom out of the camera: a key or a notch of the mouse wheel (ADR-0352). */
    static final int ZOOM_OUT = 8;
    /** Number of key slots. */
    static final int KEY_COUNT = 9;
    /** Largest volume. */
    static final int MAX_VOLUME = 10;
    /** Member of the settings file: the monsters to slay. */
    private static final String MEMBER_FOES = "foes";
    /** Member of the settings file: the share of the loot, in percent. */
    private static final String MEMBER_LOOT = "loot";
    /** Member of the settings file: whether the hollow is a random one. */
    private static final String MEMBER_RANDOM = "random";
    /** Member of the settings file: whether the weather changes. */
    private static final String MEMBER_WEATHER = "weather";
    /** Member of the settings file: whether the hunt takes place at night. */
    private static final String MEMBER_NIGHT = "night";
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the keys, by slot. */
    private static final String MEMBER_KEYS = "keys";
    /** Music volume by default. */
    private static final int DEFAULT_MUSIC = 6;
    /** Effects volume by default. */
    private static final int DEFAULT_EFFECTS = 8;
    /** Keys of the texts of the shares of the loot, from the smallest (ADR-0204). */
    private static final String[] LOOTS =
    {
        "loot.low", "loot.normal", "loot.high", "loot.plenty"
    };
    /** Key of the text of the hollow drawn for the game. */
    private static final String HOLLOW = "map.hollow";
    /** Key of the text of a random hollow. */
    private static final String RANDOM_KEY = "map.random";
    /** Key of the text of a hunt by day. */
    private static final String DAY_KEY = "hour.day";
    /** Key of the text of a hunt at night. */
    private static final String NIGHT_KEY = "hour.night";
    /** Labels of the values, from {@code 0} to the most monsters, so that the menu allocates nothing. */
    private static final String[] LABELS = new String[Tuning.MAX_FOES + 1];

    static
    {
        for (int value = 0; value < LABELS.length; value++)
        {
            LABELS[value] = Integer.toString(value);
        }
    }

    /**
     * Returns the label of a value.
     *
     * @param value The value, from {@code 0} to the most monsters.
     * @return Its label.
     */
    static String label(int value)
    {
        return LABELS[value];
    }

    /** Keys of the hunt, by slot. */
    private final KeySlots keys = new KeySlots(Key.W,
                                               Key.S,
                                               Key.A,
                                               Key.D,
                                               Key.SHIFT_LEFT,
                                               Key.SPACE,
                                               Key.I,
                                               Key.EQUAL,
                                               Key.MINUS);
    /** Monsters to slay. */
    private int foes = Tuning.DEFAULT_FOES;
    /** Share of the loot, in percent. */
    private int loot = Tuning.DEFAULT_LOOT;
    /** {@code true} to hunt in a random hollow. */
    private boolean random;
    /** {@code true} for a weather that changes. */
    private boolean weather = true;
    /** {@code true} to hunt at night. */
    private boolean night = true;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;

    /**
     * Creates the default options.
     */
    Settings()
    {
        super();
    }

    @Override
    public void write(JsonWriter writer)
    {
        writer.name(MEMBER_FOES)
              .value(foes)
              .name(MEMBER_LOOT)
              .value(loot)
              .name(MEMBER_RANDOM)
              .value(random)
              .name(MEMBER_WEATHER)
              .value(weather)
              .name(MEMBER_NIGHT)
              .value(night)
              .name(MEMBER_MUSIC)
              .value(music)
              .name(MEMBER_EFFECTS)
              .value(effects);
        keys.write(writer, MEMBER_KEYS);
    }

    @Override
    public void read(SettingsReader reader)
    {
        foes = reader.getInt(MEMBER_FOES, foes, Tuning.FOES_STEP, Tuning.MAX_FOES, Tuning.FOES_STEP);
        loot = reader.getInt(MEMBER_LOOT, loot, Tuning.LOOT_STEP, Tuning.MAX_LOOT, Tuning.LOOT_STEP);
        random = reader.getBoolean(MEMBER_RANDOM, random);
        weather = reader.getBoolean(MEMBER_WEATHER, weather);
        night = reader.getBoolean(MEMBER_NIGHT, night);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        keys.read(reader, MEMBER_KEYS);
    }

    /**
     * Changes the monsters to slay, cyclically, by steps of {@value Tuning#FOES_STEP}.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeFoes(int step)
    {
        final int count = Tuning.MAX_FOES / Tuning.FOES_STEP;
        foes = (1 + Math.floorMod(foes / Tuning.FOES_STEP - 1 + step, count)) * Tuning.FOES_STEP;
    }

    /**
     * Changes the share of the loot, cyclically, by steps of {@value Tuning#LOOT_STEP} percent up to
     * {@value Tuning#MAX_LOOT}.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeLoot(int step)
    {
        final int count = Tuning.MAX_LOOT / Tuning.LOOT_STEP;
        loot = (1 + Math.floorMod(loot / Tuning.LOOT_STEP - 1 + step, count)) * Tuning.LOOT_STEP;
    }

    /**
     * Switches between the hollow drawn for the game and a random one.
     */
    void toggleMap()
    {
        random = !random;
    }

    /**
     * Switches the weather between one that changes and a clear sky that stays.
     */
    void toggleWeather()
    {
        weather = !weather;
    }

    /**
     * Switches between a hunt by day and a hunt at night.
     */
    void toggleNight()
    {
        night = !night;
    }

    /**
     * Changes the music volume, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeMusic(int step)
    {
        music = Math.floorMod(music + step, MAX_VOLUME + 1);
    }

    /**
     * Changes the effects volume, cyclically.
     *
     * @param step The direction, {@code -1} or {@code 1}.
     */
    void changeEffects(int step)
    {
        effects = Math.floorMod(effects + step, MAX_VOLUME + 1);
    }

    /**
     * Returns the keys of the hunt.
     *
     * @return The keys, by slot.
     */
    KeySlots getKeys()
    {
        return keys;
    }

    /**
     * Returns the monsters to slay.
     *
     * @return The count.
     */
    int getFoes()
    {
        return foes;
    }

    /**
     * Returns the share of the loot.
     *
     * @return The share, in percent of the odds of the tables of {@link Drops}.
     */
    int getLoot()
    {
        return loot;
    }

    /**
     * Returns the key of the text of the share of the loot.
     *
     * @return The key, such as {@code loot.normal}.
     */
    String getLootKey()
    {
        return LOOTS[loot / Tuning.LOOT_STEP - 1];
    }

    /**
     * Tells whether the hunt takes place in a random hollow.
     *
     * @return {@code true} for a random hollow, {@code false} for the one drawn for the game.
     */
    boolean isRandom()
    {
        return random;
    }

    /**
     * Returns the key of the text of the hollow hunted in.
     *
     * @return The key, {@code map.random} or {@code map.hollow}.
     */
    String getMapKey()
    {
        return random ? RANDOM_KEY : HOLLOW;
    }

    /**
     * Tells whether the weather changes.
     *
     * @return {@code true} for rain, storms and wind now and then, {@code false} for a clear sky.
     */
    boolean isWeather()
    {
        return weather;
    }

    /**
     * Returns the key of the text of the weather.
     *
     * @return The key, {@value DisplayOptions#KEY_ON} or {@value DisplayOptions#KEY_OFF}.
     */
    String getWeatherKey()
    {
        return weather ? DisplayOptions.KEY_ON : DisplayOptions.KEY_OFF;
    }

    /**
     * Tells whether the hunt takes place at night.
     *
     * @return {@code true} at night, {@code false} by day.
     */
    boolean isNight()
    {
        return night;
    }

    /**
     * Returns the key of the text of the hour of the hunt.
     *
     * @return The key, {@code hour.night} or {@code hour.day}.
     */
    String getHourKey()
    {
        return night ? NIGHT_KEY : DAY_KEY;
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
