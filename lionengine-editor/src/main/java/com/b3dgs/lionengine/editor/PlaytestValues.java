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
package com.b3dgs.lionengine.editor;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The values of the probes of a game in one state of a play (playtest-bots.md, ADR-0420, ADR-0469): a
 * {@link PlaytestRun} writes the value of each probe its {@link PlaytestGame} declares, by the method of its type
 * ({@link PlaytestRun#read(PlaytestValues)}), then the editor checks them against the script and writes them in the
 * report.
 *
 * <p>
 * A value written for a probe that is not declared, or by the method of another type, is refused at once; the editor
 * refuses a run whose first state misses a declared probe. A value not written again keeps the one of the state before,
 * but an event, which is {@code false} unless written. The test of a run may create the values and read them back.
 * </p>
 *
 * <p>
 * Used on the thread of the run.
 * </p>
 *
 * @since 11.0.0
 */
public final class PlaytestValues
{
    /** Start of an error about a probe. */
    private static final String PROBE = "Probe ";

    /** The probes declared, by name. */
    private final Map<String, PlaytestProbe> probes = new HashMap<>();
    /** The values by name, in the order of the probes, {@code null} until written; an event starts {@code false}. */
    private final Map<String, Object> values = new LinkedHashMap<>();

    /**
     * Creates the values of probes, none written yet: an event did not happen until written, from the first state on.
     *
     * @param probes The probes the game declares ({@link PlaytestGame#getProbes()}, never {@code null}).
     * @throws IllegalArgumentException If the probes or one of them is {@code null}, or two have the same name.
     */
    public PlaytestValues(List<PlaytestProbe> probes)
    {
        super();

        if (probes == null)
        {
            throw new IllegalArgumentException("Probes must not be null");
        }
        for (final PlaytestProbe probe : probes)
        {
            if (probe == null || this.probes.put(probe.name(), probe) != null)
            {
                throw new IllegalArgumentException("Probe null or declared twice: " + probe);
            }
            values.put(probe.name(), probe.event() ? Boolean.FALSE : null);
        }
    }

    /**
     * Writes the value of a number probe.
     *
     * @param probe The name of the probe, declared as a {@link PlaytestProbe.Type#NUMBER} (never {@code null}).
     * @param value The value, in the unit of the probe.
     * @throws IllegalStateException If the game declares no number probe of this name.
     */
    public void number(String probe, double value)
    {
        write(probe, PlaytestProbe.Type.NUMBER, Double.valueOf(value));
    }

    /**
     * Writes the value of a boolean probe, or whether an event happened in the last step.
     *
     * @param probe The name of the probe, declared as a {@link PlaytestProbe.Type#BOOLEAN} (never {@code null}).
     * @param value The value.
     * @throws IllegalStateException If the game declares no boolean probe of this name.
     */
    public void flag(String probe, boolean value)
    {
        write(probe, PlaytestProbe.Type.BOOLEAN, Boolean.valueOf(value));
    }

    /**
     * Writes the value of a text probe.
     *
     * @param probe The name of the probe, declared as a {@link PlaytestProbe.Type#TEXT} (never {@code null}).
     * @param value The value (never {@code null}).
     * @throws IllegalStateException If the game declares no text probe of this name, or the value is {@code null}.
     */
    public void text(String probe, String value)
    {
        write(probe, PlaytestProbe.Type.TEXT, value);
    }

    /**
     * Returns the value of a number probe.
     *
     * @param probe The name of the probe.
     * @return The value written last.
     * @throws IllegalStateException If the game declares no number probe of this name, or it was not written.
     */
    public double getNumber(String probe)
    {
        return ((Double) read(probe, PlaytestProbe.Type.NUMBER)).doubleValue();
    }

    /**
     * Tells whether a boolean probe is {@code true}.
     *
     * @param probe The name of the probe.
     * @return The value written last.
     * @throws IllegalStateException If the game declares no boolean probe of this name, or it was not written.
     */
    public boolean isTrue(String probe)
    {
        return ((Boolean) read(probe, PlaytestProbe.Type.BOOLEAN)).booleanValue();
    }

    /**
     * Returns the value of a text probe.
     *
     * @param probe The name of the probe.
     * @return The value written last.
     * @throws IllegalStateException If the game declares no text probe of this name, or it was not written.
     */
    public String getText(String probe)
    {
        return (String) read(probe, PlaytestProbe.Type.TEXT);
    }

    /**
     * Starts the values of a next state: the events did not happen until written.
     */
    void begin()
    {
        for (final PlaytestProbe probe : probes.values())
        {
            if (probe.event())
            {
                values.put(probe.name(), Boolean.FALSE);
            }
        }
    }

    /**
     * Checks that every probe declared was written.
     *
     * @throws IllegalStateException If the value of a probe is missing, named by the error.
     */
    void checkWritten()
    {
        for (final Map.Entry<String, Object> value : values.entrySet())
        {
            if (value.getValue() == null)
            {
                throw new IllegalStateException(PROBE + value.getKey()
                                                + " declared by the game and not given by its run");
            }
        }
    }

    /**
     * Copies the values.
     *
     * @return The values by name, in the order of the probes; a new map.
     */
    Map<String, Object> copy()
    {
        return new LinkedHashMap<>(values);
    }

    /**
     * Writes a value.
     *
     * @param probe The name of the probe.
     * @param type The type of the value.
     * @param value The value.
     * @throws IllegalStateException If the game declares no probe of this name and type, or the value is {@code null}.
     */
    private void write(String probe, PlaytestProbe.Type type, Object value)
    {
        check(probe, type);
        if (value == null)
        {
            throw new IllegalStateException(PROBE + probe + " given null");
        }
        values.put(probe, value);
    }

    /**
     * Reads a value.
     *
     * @param probe The name of the probe.
     * @param type The type of the value.
     * @return The value.
     * @throws IllegalStateException If the game declares no probe of this name and type, or it was not written.
     */
    private Object read(String probe, PlaytestProbe.Type type)
    {
        check(probe, type);
        final Object value = values.get(probe);
        if (value == null)
        {
            throw new IllegalStateException(PROBE + probe + " not given yet");
        }
        return value;
    }

    /**
     * Checks that a probe is declared with a type.
     *
     * @param probe The name of the probe.
     * @param type The type.
     * @throws IllegalStateException If it is not declared, or with another type.
     */
    private void check(String probe, PlaytestProbe.Type type)
    {
        final PlaytestProbe declared = probes.get(probe);
        if (declared == null)
        {
            throw new IllegalStateException(PROBE + probe + " not declared by the game");
        }
        if (declared.type() != type)
        {
            throw new IllegalStateException(PROBE + probe + " declared as a " + declared.type() + ", given as a "
                                            + type);
        }
    }
}
