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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.SettingsContent;
import com.b3dgs.lionengine.showcase.SettingsReader;

/**
 * Game options chosen in the menu: the shields of the moth and the volumes. The display options belong to
 * {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in the settings file of the game between two runs
 * (REQ-SAVE-006, ADR-0193); the game has no key to change.
 */
final class Settings implements SettingsContent
{
    /** Largest volume. */
    static final int MAX_VOLUME = 10;

    /** Member of the settings file: the shields. */
    private static final String MEMBER_SHIELDS = "shields";
    /** Member of the settings file: the music volume. */
    private static final String MEMBER_MUSIC = "music";
    /** Member of the settings file: the effects volume. */
    private static final String MEMBER_EFFECTS = "effects";
    /** Member of the settings file: the rumble. */
    private static final String MEMBER_RUMBLE = "rumble";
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

    /** Shields of the moth at the start of a flight. */
    private int shields = Tuning.DEFAULT_SHIELDS;
    /** Music volume. */
    private int music = DEFAULT_MUSIC;
    /** Effects volume. */
    private int effects = DEFAULT_EFFECTS;
    /** {@code true} if the devices rumble on a hit. */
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
        writer.name(MEMBER_SHIELDS).value(shields).name(MEMBER_MUSIC).value(music).name(MEMBER_EFFECTS).value(effects)
              .name(MEMBER_RUMBLE).value(rumble);
    }

    @Override
    public void read(SettingsReader reader)
    {
        shields = reader.getInt(MEMBER_SHIELDS, shields, 1, Tuning.MAX_SHIELDS);
        music = reader.getInt(MEMBER_MUSIC, music, 0, MAX_VOLUME);
        effects = reader.getInt(MEMBER_EFFECTS, effects, 0, MAX_VOLUME);
        rumble = reader.getBoolean(MEMBER_RUMBLE, rumble);
    }

    /**
     * Changes the shields, from one to the most, wrapping around.
     *
     * @param step {@code 1} for more, {@code -1} for fewer.
     */
    void changeShields(int step)
    {
        shields = 1 + Math.floorMod(shields - 1 + step, Tuning.MAX_SHIELDS);
    }

    /**
     * Sets the shields of the moth, as the player chose them.
     *
     * @param value The shields, from {@code 1} to {@link Tuning#MAX_SHIELDS}.
     */
    void setShields(int value)
    {
        shields = value;
    }

    /**
     * Sets the music volume, as the player chose it.
     *
     * @param value The volume, from {@code 0} to {@link #MAX_VOLUME}.
     */
    void setMusic(int value)
    {
        music = value;
    }

    /**
     * Sets the effects volume, as the player chose it.
     *
     * @param value The volume, from {@code 0} to {@link #MAX_VOLUME}.
     */
    void setEffects(int value)
    {
        effects = value;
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
     * Returns the shields of the moth at the start of a flight.
     *
     * @return The shields.
     */
    int getShields()
    {
        return shields;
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
