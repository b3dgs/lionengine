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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;
import com.b3dgs.lionengine.showcase.coast.Difficulty;

/**
 * Game options chosen in the menu, the difficulty, the volumes and the rumble, and the best score. The display options
 * belong to {@link DisplayOptions}. Kept in the settings file of the game between two runs (REQ-SAVE-006, ADR-0193);
 * the game has no key to change (ADR-0455).
 */
final class Settings implements SettingsContent
{
    /** Largest volume. */
    static final int MAX_VOLUME = 10;

    /** Member of the settings file: the difficulty. */
    private static final String MEMBER_DIFFICULTY = "difficulty";
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the rumble. */
    private static final String MEMBER_RUMBLE = "rumble";
    /** Member of the settings file: the best score. */
    private static final String MEMBER_BEST = "best";
    /** Music volume by default. */
    private static final int DEFAULT_MUSIC = 6;
    /** Effects volume by default. */
    private static final int DEFAULT_EFFECTS = 8;
    /** Labels of the values, from {@code 0} to the largest volume, so that the menu allocates nothing. */
    private static final String[] LABELS = new String[MAX_VOLUME + 1];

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
     * @param value The value, from {@code 0} to {@value #MAX_VOLUME}.
     * @return The label.
     */
    static String label(int value)
    {
        return LABELS[value];
    }

    /** How hard a run is. */
    private Difficulty difficulty = Difficulty.NORMAL;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;
    /** {@code true} if the devices rumble on a hit. */
    private boolean rumble = true;
    /** Best score of the runs ended. */
    private int best;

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
        writer.name(MEMBER_DIFFICULTY).value(difficulty.name())
              .name(MEMBER_MUSIC).value(music)
              .name(MEMBER_EFFECTS).value(effects)
              .name(MEMBER_RUMBLE).value(rumble)
              .name(MEMBER_BEST).value(best);
    }

    @Override
    public void read(SettingsReader reader)
    {
        difficulty = reader.getEnum(MEMBER_DIFFICULTY, Difficulty.class, difficulty);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        rumble = reader.getBoolean(MEMBER_RUMBLE, rumble);
        best = reader.getInt(MEMBER_BEST, best, 0, Integer.MAX_VALUE);
    }

    /**
     * Changes the difficulty, wrapping around.
     *
     * @param step {@code 1} for the next one, {@code -1} for the previous one.
     */
    void cycleDifficulty(int step)
    {
        final Difficulty[] values = Difficulty.values();
        difficulty = values[Math.floorMod(difficulty.ordinal() + step, values.length)];
    }

    /**
     * Changes the music volume, wrapping around.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter.
     */
    void changeMusic(int step)
    {
        music = Math.floorMod(music + step, MAX_VOLUME + 1);
    }

    /**
     * Changes the effects volume, wrapping around.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter.
     */
    void changeEffects(int step)
    {
        effects = Math.floorMod(effects + step, MAX_VOLUME + 1);
    }

    /**
     * Turns the rumble on or off.
     */
    void toggleRumble()
    {
        rumble = !rumble;
    }

    /**
     * Tells whether the devices rumble on a hit.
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
     * Sets the best score; {@link Game#keepBest(int)} never lowers it.
     *
     * @param score The best score of the runs ended, from {@code 0}.
     */
    void setBest(int score)
    {
        best = score;
    }

    /**
     * Returns the best score of the runs ended, kept between two runs of the game.
     *
     * @return The best score, {@code 0} before the first run ended.
     */
    int getBest()
    {
        return best;
    }

    /**
     * Returns how hard a run is.
     *
     * @return The difficulty.
     */
    Difficulty getDifficulty()
    {
        return difficulty;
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
