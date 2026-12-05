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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * Game options chosen in the menu: the monsters to slay and the volumes. The display options belong to
 * {@link com.b3dgs.lionengine.showcase.DisplayOptions}. Kept in memory for the session.
 */
final class Settings
{
    /** Largest volume. */
    static final int MAX_VOLUME = 10;

    /** Music volume by default. */
    private static final int DEFAULT_MUSIC = 6;
    /** Effects volume by default. */
    private static final int DEFAULT_EFFECTS = 8;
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
     * @return Its digits.
     */
    static String label(int value)
    {
        return LABELS[value];
    }

    /** Monsters to slay. */
    private int foes = Tuning.DEFAULT_FOES;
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

    /**
     * Changes the monsters to slay, around its range.
     *
     * @param step {@code 1} for more, {@code -1} for fewer.
     */
    void changeFoes(int step)
    {
        final int count = Tuning.MAX_FOES / Tuning.FOES_STEP;
        foes = (1 + Math.floorMod(foes / Tuning.FOES_STEP - 1 + step, count)) * Tuning.FOES_STEP;
    }

    /**
     * Changes the music volume, around its range.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter.
     */
    void changeMusic(int step)
    {
        music = Math.floorMod(music + step, MAX_VOLUME + 1);
    }

    /**
     * Changes the effects volume, around its range.
     *
     * @param step {@code 1} for louder, {@code -1} for quieter.
     */
    void changeEffects(int step)
    {
        effects = Math.floorMod(effects + step, MAX_VOLUME + 1);
    }

    /**
     * Returns the monsters to slay.
     *
     * @return The count that ends a hunt.
     */
    int getFoes()
    {
        return foes;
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
