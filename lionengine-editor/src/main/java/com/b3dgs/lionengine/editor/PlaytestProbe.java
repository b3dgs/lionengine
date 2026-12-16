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

/**
 * A value of a game a playtest script reads (playtest-bots.md decision 3, ADR-0420): declared by the
 * {@link PlaytestGame}, read after each step, compared by the expectations of a script and listed in its report.
 *
 * <p>
 * An event is a boolean true in the step it happened (a jump, a coin taken, a life lost), listed with its step in the
 * report. Immutable.
 * </p>
 *
 * @param name The name of the probe in the scripts: a letter, then letters, digits, {@code _} or {@code .} (never
 *            {@code null}); {@value #ENDED} is the editor's.
 * @param type The type of its values (never {@code null}).
 * @param unit The unit of a number, such as {@code m} or {@code s}, empty for none (never {@code null}; empty for a
 *            boolean or a text).
 * @param description What the value is, for an agent (never {@code null}).
 * @param event {@code true} if the probe is an event, then of type {@link Type#BOOLEAN}.
 * @since 11.0.0
 */
public record PlaytestProbe(String name, PlaytestProbe.Type type, String unit, String description, boolean event)
{
    /** The probe of the editor: whether the play ended ({@link PlaytestRun#isEnded()}). */
    public static final String ENDED = "ended";

    /**
     * The type of the values of a probe.
     *
     * @since 11.0.0
     */
    public enum Type
    {
        /** A number, compared with {@code equals}, {@code atLeast} and {@code atMost}. */
        NUMBER,
        /** A boolean, compared with {@code equals}. */
        BOOLEAN,
        /** A text, compared with {@code equals}. */
        TEXT
    }

    /**
     * Creates a probe.
     *
     * @param name The name of the probe (never {@code null}).
     * @param type The type of its values (never {@code null}).
     * @param unit The unit of a number, empty for none (never {@code null}).
     * @param description What the value is (never {@code null}).
     * @param event {@code true} if the probe is an event.
     * @throws IllegalArgumentException If an argument is {@code null}, the name is not valid or is {@value #ENDED}, a
     *             unit is given to a value that is not a number, or an event is not a boolean.
     */
    public PlaytestProbe
    {
        check(name, type, unit, description);
        if (!isName(name) || ENDED.equals(name))
        {
            throw new IllegalArgumentException("Probe name not valid: " + name);
        }
        if (!unit.isEmpty() && type != Type.NUMBER)
        {
            throw new IllegalArgumentException("Unit of a probe that is not a number: " + name);
        }
        if (event && type != Type.BOOLEAN)
        {
            throw new IllegalArgumentException("Event probe not a boolean: " + name);
        }
    }

    /**
     * Creates a probe of a number.
     *
     * @param name The name of the probe (never {@code null}).
     * @param unit The unit, empty for none (never {@code null}).
     * @param description What the value is (never {@code null}).
     * @return The probe.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    public static PlaytestProbe number(String name, String unit, String description)
    {
        return new PlaytestProbe(name, Type.NUMBER, unit, description, false);
    }

    /**
     * Creates a probe of a boolean.
     *
     * @param name The name of the probe (never {@code null}).
     * @param description What the value is (never {@code null}).
     * @return The probe.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    public static PlaytestProbe bool(String name, String description)
    {
        return new PlaytestProbe(name, Type.BOOLEAN, "", description, false);
    }

    /**
     * Creates a probe of a text.
     *
     * @param name The name of the probe (never {@code null}).
     * @param description What the value is (never {@code null}).
     * @return The probe.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    public static PlaytestProbe text(String name, String description)
    {
        return new PlaytestProbe(name, Type.TEXT, "", description, false);
    }

    /**
     * Creates the probe of an event, true in the step it happened.
     *
     * @param name The name of the probe (never {@code null}).
     * @param description What happened (never {@code null}).
     * @return The probe.
     * @throws IllegalArgumentException If an argument is not valid.
     */
    public static PlaytestProbe event(String name, String description)
    {
        return new PlaytestProbe(name, Type.BOOLEAN, "", description, true);
    }

    /**
     * Checks that the members of a probe are given.
     *
     * @param name The name.
     * @param type The type.
     * @param unit The unit.
     * @param description The description.
     * @throws IllegalArgumentException If one is {@code null}.
     */
    private static void check(String name, Type type, String unit, String description)
    {
        final boolean text = name == null || unit == null;
        if (text || type == null || description == null)
        {
            throw new IllegalArgumentException("Probe name, type, unit and description must not be null");
        }
    }

    /**
     * Tells whether a text is a valid probe name.
     *
     * @param name The text (not {@code null}).
     * @return {@code true} if it starts with a letter, then holds letters, digits, {@code _} or {@code .} only.
     */
    private static boolean isName(String name)
    {
        boolean valid = !name.isEmpty() && isLetter(name.charAt(0));
        for (int i = 1; valid && i < name.length(); i++)
        {
            final char c = name.charAt(i);
            final boolean mark = c == '_' || c == '.';
            valid = isLetter(c) || c >= '0' && c <= '9' || mark;
        }
        return valid;
    }

    /**
     * Tells whether a character is an ASCII letter.
     *
     * @param c The character.
     * @return {@code true} for {@code a} to {@code z} and {@code A} to {@code Z}.
     */
    private static boolean isLetter(char c)
    {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }
}
