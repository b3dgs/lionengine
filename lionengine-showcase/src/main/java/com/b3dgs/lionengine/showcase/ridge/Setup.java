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
package com.b3dgs.lionengine.showcase.ridge;

import java.util.Iterator;
import java.util.List;
import java.util.Objects;

/**
 * What a match starts from beside its seed, as a text that a replay file and a match over the network carry.
 *
 * @param landscape The landscape.
 * @param first Who plays the first crew.
 * @param second Who plays the second crew.
 * @param skill How well the computer plays.
 * @since 11.0.0
 */
public record Setup(Landscape landscape, Seat first, Seat second, Skill skill)
{
    /** The name of the game, for its replays and its matches over the network. */
    public static final String GAME = "showcase:ridge";
    /**
     * The version of the rules. It changes with everything that makes the same seed, setup and commands give another
     * match: a number of {@link Tuning}, the crops, a rule, the layout of {@link Command}.
     */
    public static final int RULES = 2;
    /** The separator of the values. */
    private static final String SEPARATOR = " ";
    /** The number of values. */
    private static final int VALUES = 4;

    /**
     * Creates the setup.
     *
     * @throws NullPointerException If a value is {@code null}.
     */
    public Setup
    {
        Objects.requireNonNull(landscape);
        Objects.requireNonNull(first);
        Objects.requireNonNull(second);
        Objects.requireNonNull(skill);
    }

    /**
     * Reads a setup.
     *
     * @param text The text {@link #encode()} gave.
     * @return The setup.
     * @throws IllegalArgumentException If the text is not the one of a setup.
     */
    public static Setup decode(String text)
    {
        final String[] values = text.split(SEPARATOR);
        if (values.length != VALUES)
        {
            throw new IllegalArgumentException("Not a setup: " + text);
        }
        final Iterator<String> next = List.of(values).iterator();
        final Landscape landscape = Landscape.valueOf(next.next());
        final Seat first = Seat.valueOf(next.next());
        final Seat second = Seat.valueOf(next.next());
        return new Setup(landscape, first, second, Skill.valueOf(next.next()));
    }

    /**
     * Writes the setup.
     *
     * @return The text, read by {@link #decode(String)}.
     */
    public String encode()
    {
        return String.join(SEPARATOR, landscape.name(), first.name(), second.name(), skill.name());
    }
}
