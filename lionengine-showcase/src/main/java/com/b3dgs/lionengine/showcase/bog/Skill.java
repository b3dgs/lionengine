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
package com.b3dgs.lionengine.showcase.bog;

/**
 * The levels of the computer player (real-time-strategy.md, "The computer player", ADR-0287): the option
 * {@code COMPUTER}, the values of the table of levels.
 *
 * @since 11.0.0
 */
public enum Skill
{
    /** Easy: a decision every 2 s, 8 workers, 1 barracks, a first attack of 4 soldiers not before 8:00. */
    EASY("level.easy", new Pace(2.0, 8, 1), new Waves(4, 480.0, 180.0, 2), 0),
    /** Normal: a decision every second, 12 workers, 2 barracks, a first attack of 6 soldiers not before 5:30. */
    NORMAL("level.normal", new Pace(1.0, 12, 2), new Waves(6, 330.0, 150.0, 3), 1000),
    /** Hard: a decision every 0.5 s, 16 workers, 3 barracks, a first attack of 8 soldiers not before 4:00. */
    HARD("level.hard", new Pace(0.5, 16, 3), new Waves(8, 240.0, 120.0, 4), 1500);

    /** The levels, in order. */
    private static final Skill[] VALUES = values();

    /** Key of the text of its name. */
    private final String key;
    /** Its economy. */
    private final Pace pace;
    /** Its attacks. */
    private final Waves waves;
    /** Gold left in its mine under which it builds a second town hall, {@code 0} for never. */
    private final int expansion;

    /**
     * Creates a level.
     *
     * @param key The key of the text of its name.
     * @param pace Its economy.
     * @param waves Its attacks.
     * @param expansion Gold left in its mine under which it builds a second town hall, {@code 0} for never.
     */
    Skill(String key, Pace pace, Waves waves, int expansion)
    {
        this.key = key;
        this.pace = pace;
        this.waves = waves;
        this.expansion = expansion;
    }

    /**
     * Returns the key of the text of its name.
     *
     * @return The key, such as {@code level.hard}.
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns the next level, cyclically.
     *
     * @param step The step, {@code 1} or {@code -1}.
     * @return The level.
     */
    public Skill next(int step)
    {
        return VALUES[Math.floorMod(ordinal() + step, VALUES.length)];
    }

    /**
     * Returns the time between two decisions.
     *
     * @return The time, in seconds.
     */
    double getThinking()
    {
        return pace.thinking();
    }

    /**
     * Returns the workers it keeps.
     *
     * @return The count.
     */
    int getWorkers()
    {
        return pace.workers();
    }

    /**
     * Returns the barracks it builds at most.
     *
     * @return The count.
     */
    int getBarracks()
    {
        return pace.barracks();
    }

    /**
     * Returns the size of the army of its first attack.
     *
     * @return The soldiers.
     */
    int getFirstArmy()
    {
        return waves.army();
    }

    /**
     * Returns the time of the match before which it does not attack.
     *
     * @return The time, in seconds.
     */
    double getFirstTime()
    {
        return waves.first();
    }

    /**
     * Returns the time between two attacks.
     *
     * @return The time, in seconds.
     */
    double getInterval()
    {
        return waves.every();
    }

    /**
     * Returns the soldiers its army grows by from an attack to the next.
     *
     * @return The soldiers.
     */
    int getGrowth()
    {
        return waves.growth();
    }

    /**
     * Returns the gold left in its mine under which it builds a second town hall near a middle mine.
     *
     * @return The gold, {@code 0} for never.
     */
    int getExpansion()
    {
        return expansion;
    }

    /**
     * The economy of a level.
     *
     * @param thinking The time between two decisions, in seconds.
     * @param workers The workers kept.
     * @param barracks The barracks at most.
     */
    private record Pace(double thinking, int workers, int barracks)
    {
    }

    /**
     * The attacks of a level.
     *
     * @param army The soldiers of the first attack.
     * @param first The time of the match before which it does not attack, in seconds.
     * @param every The time between two attacks, in seconds.
     * @param growth The soldiers the army grows by from an attack to the next.
     */
    private record Waves(int army, double first, double every, int growth)
    {
    }
}
