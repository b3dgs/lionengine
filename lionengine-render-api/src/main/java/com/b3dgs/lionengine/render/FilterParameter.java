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
package com.b3dgs.lionengine.render;

import java.util.Collections;
import java.util.List;

/**
 * Tunable value of an output filter: a named {@code float} with a default value and a range, declared by the filter
 * and set by the game through {@link RenderBackend#setParameter(OutputFilter, String, float)} (ADR-0131,
 * REQ-FILTER-005).
 *
 * <p>
 * A GPU backend gives the value to the shaders of the filter as a {@code uniform float} named as the parameter; a CPU
 * backend gives it to the {@link CpuFilter} through {@link CpuFilter#setParameter(String, float)}. The name is a GLSL
 * identifier: an ASCII letter, then ASCII letters, digits or {@code _}, at most {@value #MAX_NAME} characters, not
 * starting with {@code gl_}, {@code u_}, {@code a_} or {@code v_} (the prefixes of GLSL and of the engine) and without
 * {@code __}. The standard CRT declares {@link #CRT_SCANLINE}, {@link #CRT_MASK}, {@link #CRT_CURVATURE} and
 * {@link #CRT_VIGNETTE} ({@link #standard(OutputFilter)}).
 * </p>
 *
 * <p>
 * Immutable and thread-safe.
 * </p>
 *
 * @param name The name of the parameter, the name of its uniform.
 * @param defaultValue The value before the game sets one, within the range.
 * @param minimum The lowest value, included, finite.
 * @param maximum The highest value, included, finite, not below the minimum.
 * @since 11.0.0
 */
public record FilterParameter(String name, float defaultValue, float minimum, float maximum)
{
    /** Longest name, in characters. */
    public static final int MAX_NAME = 64;
    /**
     * Strength of the CRT scanlines: the darkest part of each row of the logical frame keeps {@code 1} less this value
     * ({@code 0.3} by default, {@code 0} to {@code 1}).
     */
    public static final FilterParameter CRT_SCANLINE = new FilterParameter("scanline", 0.3F, 0.0F, 1.0F);
    /**
     * Strength of the CRT aperture grille: in each group of three device columns, from the left of the presented
     * frame, the first keeps its red, the second its green and the third its blue, and the other two channels keep
     * {@code 1} less this value ({@code 0}, no grille, by default; {@code 0} to {@code 1}).
     */
    public static final FilterParameter CRT_MASK = new FilterParameter("mask", 0.0F, 0.0F, 1.0F);
    /**
     * Curvature of the CRT: each centered coordinate (from {@code -1} to {@code 1}) is multiplied by {@code 1} plus
     * this value times the square of the other one, so that the corners are cut by this fraction of the half size
     * ({@code 0.03} by default, {@code 0} to {@code 0.25}).
     */
    public static final FilterParameter CRT_CURVATURE = new FilterParameter("curvature", 0.03F, 0.0F, 0.25F);
    /**
     * Darkness of the CRT vignette: the corners keep {@code 1} less this value, the center is unchanged ({@code 0.2} by
     * default, {@code 0} to {@code 1}).
     */
    public static final FilterParameter CRT_VIGNETTE = new FilterParameter("vignette", 0.2F, 0.0F, 1.0F);

    /** Parameters of the standard CRT, in their order. */
    private static final List<FilterParameter> CRT = List.of(CRT_SCANLINE, CRT_MASK, CRT_CURVATURE, CRT_VIGNETTE);
    /** Error message of an invalid parameter. */
    private static final String ERROR = "Invalid filter parameter: ";

    /**
     * Returns the parameters a standard filter declares.
     *
     * @param filter The filter (never {@code null}).
     * @return {@link #CRT_SCANLINE}, {@link #CRT_MASK}, {@link #CRT_CURVATURE} and {@link #CRT_VIGNETTE} for
     *         {@link OutputFilter#CRT}, an empty list for every other filter, custom ones included (they declare theirs
     *         with {@link CustomFilter#getParameters()}); unmodifiable.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    public static List<FilterParameter> standard(OutputFilter filter)
    {
        if (filter == null)
        {
            throw new IllegalArgumentException("Filter must not be null");
        }
        if (OutputFilter.CRT.equals(filter))
        {
            return CRT;
        }
        return Collections.emptyList();
    }

    /**
     * Tells whether a name is a valid parameter name.
     *
     * @param name The name.
     * @return {@code true} if it is a GLSL identifier of at most {@value #MAX_NAME} characters, outside the reserved
     *         prefixes and without {@code __}.
     */
    private static boolean isValidName(String name)
    {
        final boolean sized = name != null && !name.isEmpty() && name.length() <= MAX_NAME;
        boolean valid = sized && isLetter(name.charAt(0)) && !name.contains("__");
        for (int i = 1; valid && i < name.length(); i++)
        {
            valid = isNameCharacter(name.charAt(i));
        }
        return valid && !isReserved(name);
    }

    /**
     * Tells whether a character may follow the first letter of a name.
     *
     * @param c The character.
     * @return {@code true} for an ASCII letter, a digit or {@code _}.
     */
    private static boolean isNameCharacter(char c)
    {
        return isLetter(c) || c >= '0' && c <= '9' || c == '_';
    }

    /**
     * Tells whether a name starts with a reserved prefix: GLSL, then the uniforms, attributes and varyings of the
     * engine.
     *
     * @param name The name.
     * @return {@code true} if it starts with {@code gl_}, {@code u_}, {@code a_} or {@code v_}.
     */
    private static boolean isReserved(String name)
    {
        return name.startsWith("gl_") || name.startsWith("u_") || name.startsWith("a_") || name.startsWith("v_");
    }

    /**
     * Tells whether a value is within a range.
     *
     * @param value The value.
     * @param minimum The lowest value, included.
     * @param maximum The highest value, included.
     * @return {@code true} if the value is from the minimum to the maximum; {@code false} for {@code NaN}.
     */
    private static boolean isWithin(float value, float minimum, float maximum)
    {
        return value >= minimum && value <= maximum;
    }

    /**
     * Tells whether a character is an ASCII letter.
     *
     * @param c The character.
     * @return {@code true} if it is in {@code [a-zA-Z]}.
     */
    private static boolean isLetter(char c)
    {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
    }

    /**
     * Creates a parameter.
     *
     * @param name The name of the parameter, the name of its uniform (never {@code null}).
     * @param defaultValue The value before the game sets one, within the range.
     * @param minimum The lowest value, included, finite.
     * @param maximum The highest value, included, finite, not below the minimum.
     * @throws IllegalArgumentException If the name is not valid, a value is not finite, the minimum is above the
     *             maximum, or the default value is outside the range.
     */
    public FilterParameter
    {
        if (!isValidName(name))
        {
            throw new IllegalArgumentException(ERROR + name);
        }
        final boolean finite = Float.isFinite(minimum) && Float.isFinite(maximum);
        if (!finite || minimum > maximum || !isWithin(defaultValue, minimum, maximum))
        {
            throw new IllegalArgumentException(ERROR
                                               + name
                                               + ' '
                                               + defaultValue
                                               + " in ["
                                               + minimum
                                               + ", "
                                               + maximum
                                               + ']');
        }
    }

    /**
     * Tells whether a value may be given to this parameter.
     *
     * @param value The value.
     * @return {@code true} if it is from {@link #minimum()} to {@link #maximum()} included; {@code false} for
     *         {@code NaN}.
     */
    public boolean accepts(float value)
    {
        return isWithin(value, minimum, maximum);
    }
}
