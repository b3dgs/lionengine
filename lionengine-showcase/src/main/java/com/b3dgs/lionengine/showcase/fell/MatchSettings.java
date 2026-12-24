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
package com.b3dgs.lionengine.showcase.fell;

/**
 * What a match is played with: the loadouts of the two armies, who plays them, the rounds that win it, and the seed
 * that makes it the same match again. Immutable.
 *
 * @param left The loadout of {@link Side#LEFT}.
 * @param right The loadout of {@link Side#RIGHT}.
 * @param leftCpu The difficulty of the {@link Cpu} that plays {@link Side#LEFT}, {@code null} for a player.
 * @param rightCpu The difficulty of the {@link Cpu} that plays {@link Side#RIGHT}, {@code null} for a player.
 * @param rounds The rounds to win, from {@code 1} to {@value Tuning#MAX_ROUNDS}.
 * @param seed The seed of the match: that of its {@link Cpu}s, and of anything the application draws from it.
 *
 * @since 11.0.0
 */
public record MatchSettings(Loadout left,
                            Loadout right,
                            Difficulty leftCpu,
                            Difficulty rightCpu,
                            int rounds,
                            long seed)
{
    /**
     * Creates the settings of a match.
     *
     * @param left The loadout of {@link Side#LEFT}.
     * @param right The loadout of {@link Side#RIGHT}.
     * @param leftCpu The difficulty of the left {@link Cpu}, {@code null} for a player.
     * @param rightCpu The difficulty of the right {@link Cpu}, {@code null} for a player.
     * @param rounds The rounds to win.
     * @param seed The seed.
     * @throws IllegalArgumentException If the rounds to win are out of range.
     */
    public MatchSettings
    {
        if (rounds < 1 || rounds > Tuning.MAX_ROUNDS)
        {
            throw new IllegalArgumentException("Invalid number of rounds: " + rounds);
        }
    }

    /**
     * Returns the loadout of a side.
     *
     * @param side The side.
     * @return The loadout.
     */
    public Loadout getLoadout(Side side)
    {
        return side == Side.LEFT ? left : right;
    }

    /**
     * Returns the difficulty of the {@link Cpu} of a side.
     *
     * @param side The side.
     * @return The difficulty, or {@code null} for a side played by a player.
     */
    public Difficulty getCpu(Side side)
    {
        return side == Side.LEFT ? leftCpu : rightCpu;
    }
}
