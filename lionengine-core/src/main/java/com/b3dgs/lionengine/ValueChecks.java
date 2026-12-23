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
package com.b3dgs.lionengine;

import java.util.List;

/**
 * Checks of the values read through a {@link Parameter}: the range of a number, the values of a choice, the alpha of an
 * opaque color, the count of a list, a number not below another and the length of a text (ADR-0331, ADR-0339,
 * ADR-0340). Each refusal is located at the value it concerns and names its parameter (REQ-DEF-002). The messages of
 * every refused value are here, those of {@link ValueReaders} included.
 */
final class ValueChecks
{
    /** Error start: a value below the minimum. */
    static final String ERROR_MIN = "Below the minimum ";
    /** Error start: a value above the maximum. */
    static final String ERROR_MAX = "Above the maximum ";
    /** Error start: a value not in the list of a choice. */
    static final String ERROR_CHOICE = "Unknown value ";
    /** Error start: a text that is not a registry id. */
    static final String ERROR_REGISTRY_ID = "Invalid registry id: ";
    /** Error start: a text that is not a color. */
    static final String ERROR_COLOR = "Invalid color, expected #RRGGBB or #AARRGGBB: ";
    /** Error start: a key of a map that is not of its kind. */
    static final String ERROR_KEY = "Invalid key ";
    /** Error start: a key of a map given twice in two forms. */
    static final String ERROR_KEY_TWICE = "Key given twice: ";
    /** Error start: a color with alpha where an opaque one is expected. */
    static final String ERROR_OPAQUE = "Invalid color, expected #RRGGBB: ";
    /** Error start: a list of fewer elements than its minimum count. */
    static final String ERROR_MIN_COUNT = "Fewer elements than ";
    /** Error start: a list of more elements than its maximum count. */
    static final String ERROR_MAX_COUNT = "More elements than ";
    /** Error start: a list of another count than its other list. */
    static final String ERROR_SAME_COUNT = "Not as many elements as ";
    /** Error start: a number below another member. */
    static final String ERROR_NOT_BELOW = "Below the value of ";
    /** Error start: a range that is not a number nor two numbers. */
    static final String ERROR_RANGE = "Expected a number or an array of two numbers [min, max], found ";
    /** Error start: a range whose minimum is above its maximum. */
    static final String ERROR_RANGE_ORDER = "Minimum above the maximum: ";
    /** Error start: a text shorter than its minimum length. */
    static final String ERROR_MIN_LENGTH = "Shorter than the minimum length ";
    /** Error start: a text longer than its maximum length. */
    static final String ERROR_MAX_LENGTH = "Longer than the maximum length ";

    /** Separator between a bound and the value in an error. */
    private static final String FOUND = ": ";
    /** Middle of the error of a choice. */
    static final String EXPECTED = ", expected one of ";
    /** Separator of the values of a choice and of a range in an error. */
    static final String VALUES_SEPARATOR = ", ";

    /**
     * Compares two numbers of a type.
     *
     * @param type The type of the numbers.
     * @param first The first number.
     * @param second The second number.
     * @return A negative value, zero or a positive value as the first is below, equal to or above the second.
     */
    static int compare(Parameter.Type type, Number first, Number second)
    {
        final int comparison;
        if (type == Parameter.Type.REAL)
        {
            comparison = Double.compare(first.doubleValue(), second.doubleValue());
        }
        else
        {
            comparison = Long.compare(first.longValue(), second.longValue());
        }
        return comparison;
    }

    /**
     * Checks a value read by itself: every constraint of its parameter but the number member it may not be below.
     *
     * @param parameter The parameter of the value.
     * @param configuration The configuration of the object holding the value.
     * @param value The value.
     * @param result The value read.
     * @param member The name the errors give.
     * @throws DefinitionException If the value is invalid.
     */
    static void check(Parameter<?> parameter,
                      Configuration configuration,
                      JsonValue value,
                      Object result,
                      String member)
    {
        final Parameter.Type type = parameter.getType();
        if (type == Parameter.Type.REAL)
        {
            checkRange(parameter, configuration, value, ((Number) result).doubleValue(), member);
        }
        else if (type.isNumber())
        {
            checkRange(parameter, configuration, value, ((Number) result).longValue(), member);
        }
        else if (type == Parameter.Type.CHOICE)
        {
            checkChoice(parameter, configuration, value, (String) result, member);
        }
        else if (type == Parameter.Type.COLOR)
        {
            checkOpaque(parameter, configuration, value, member);
        }
        else if (type == Parameter.Type.LIST)
        {
            checkCount(parameter, configuration, value, ((List<?>) result).size(), member);
        }
        else if (parameter.hasDottedNames())
        {
            ((Configuration) result).prefixMembers(configuration, member);
        }
        else if (result instanceof final String text)
        {
            checkLength(parameter, configuration, value, text, member);
        }
    }

    /**
     * Checks the range of an integer.
     *
     * @param parameter The parameter of the value.
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param number The integer.
     * @param member The name the error gives.
     * @throws DefinitionException If the integer is outside the range.
     */
    static void checkRange(Parameter<?> parameter,
                           Configuration configuration,
                           JsonValue value,
                           long number,
                           String member)
    {
        final Number min = parameter.getMin();
        if (min != null && number < min.longValue())
        {
            throw configuration.createError(value, member, ERROR_MIN + min + FOUND + number);
        }
        final Number max = parameter.getMax();
        if (max != null && number > max.longValue())
        {
            throw configuration.createError(value, member, ERROR_MAX + max + FOUND + number);
        }
    }

    /**
     * Checks the range of a real number. The comparisons are those of {@code <} and {@code >}: {@code -0.0} is not
     * below {@code 0.0}.
     *
     * @param parameter The parameter of the value.
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param number The real number.
     * @param member The name the error gives.
     * @throws DefinitionException If the number is outside the range.
     */
    static void checkRange(Parameter<?> parameter,
                           Configuration configuration,
                           JsonValue value,
                           double number,
                           String member)
    {
        final Number min = parameter.getMin();
        if (min != null && number < min.doubleValue())
        {
            throw configuration.createError(value, member, ERROR_MIN + min + FOUND + number);
        }
        final Number max = parameter.getMax();
        if (max != null && number > max.doubleValue())
        {
            throw configuration.createError(value, member, ERROR_MAX + max + FOUND + number);
        }
    }

    /**
     * Checks that a text is one of the values of a choice.
     *
     * @param parameter The parameter of the value.
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param text The text.
     * @param member The name the error gives.
     * @throws DefinitionException If the text is not one of the values.
     */
    static void checkChoice(Parameter<?> parameter,
                            Configuration configuration,
                            JsonValue value,
                            String text,
                            String member)
    {
        if (!parameter.getChoices().contains(text))
        {
            throw configuration.createError(value,
                                            member,
                                            ERROR_CHOICE
                                                            + text
                                                            + EXPECTED
                                                            + String.join(VALUES_SEPARATOR, parameter.getChoices()));
        }
    }

    /**
     * Checks that a color is opaque, if declared so, once checked as a color.
     *
     * @param parameter The parameter of the value.
     * @param configuration The configuration, for the error.
     * @param value The value, a color.
     * @param member The name the error gives.
     * @throws DefinitionException If the color is declared opaque and written with alpha.
     */
    static void checkOpaque(Parameter<?> parameter, Configuration configuration, JsonValue value, String member)
    {
        if (parameter.isOpaque() && !ColorText.isOpaque(value.asString()))
        {
            throw configuration.createError(value, member, ERROR_OPAQUE + value.asString());
        }
    }

    /**
     * Checks the length of a text, in characters (Unicode code points), against its minimum and maximum (ADR-0340).
     *
     * @param parameter The parameter of the value.
     * @param configuration The configuration, for the error.
     * @param value The value, for the error.
     * @param text The text.
     * @param member The name the error gives.
     * @throws DefinitionException If the text is shorter than the minimum length or longer than the maximum length.
     */
    static void checkLength(Parameter<?> parameter,
                            Configuration configuration,
                            JsonValue value,
                            String text,
                            String member)
    {
        final int length = text.codePointCount(0, text.length());
        if (length < parameter.getMinLength())
        {
            throw configuration.createError(value,
                                            member,
                                            ERROR_MIN_LENGTH + parameter.getMinLength() + FOUND + length);
        }
        if (length > parameter.getMaxLength())
        {
            throw configuration.createError(value,
                                            member,
                                            ERROR_MAX_LENGTH + parameter.getMaxLength() + FOUND + length);
        }
    }

    /**
     * Checks the count of a list: its minimum, its maximum, and the count of its other list if both are present.
     *
     * @param parameter The parameter of the list.
     * @param configuration The configuration of the object holding the list, for the other list and the error.
     * @param value The list value, for the error.
     * @param count The count of the list.
     * @param member The name the error gives.
     * @throws DefinitionException If the count is outside its bounds, or not the one of the other list.
     */
    static void checkCount(Parameter<?> parameter,
                           Configuration configuration,
                           JsonValue value,
                           int count,
                           String member)
    {
        if (count < parameter.getMinCount())
        {
            throw configuration.createError(value,
                                            member,
                                            ERROR_MIN_COUNT + parameter.getMinCount() + FOUND + count);
        }
        if (count > parameter.getMaxCount())
        {
            throw configuration.createError(value,
                                            member,
                                            ERROR_MAX_COUNT + parameter.getMaxCount() + FOUND + count);
        }
        final Parameter<?> sameCount = parameter.getSameCount();
        if (sameCount != null)
        {
            final JsonValue other = configuration.getJson().get(sameCount.getName());
            if (other != null && other.getKind() == JsonValue.Kind.ARRAY && other.asArray().size() != count)
            {
                throw configuration.createError(value,
                                                member,
                                                ERROR_SAME_COUNT
                                                                + sameCount.getName()
                                                                + ' '
                                                                + other.asArray().size()
                                                                + FOUND
                                                                + count);
            }
        }
    }

    /**
     * Checks that a number is no less than its other number member, declared: the value of the other when written as a
     * number of its type, its default when absent; nothing is checked when the other is written otherwise, its own
     * read refusing it, or absent without default.
     *
     * @param parameter The parameter of the number, with its other number.
     * @param configuration The configuration of the object holding both members.
     * @param value The value, for the error.
     * @param number The number.
     * @throws DefinitionException If the number is below the other.
     */
    static void checkNotBelow(Parameter<?> parameter, Configuration configuration, JsonValue value, Number number)
    {
        final Parameter<?> notBelow = parameter.getNotBelow();
        final JsonValue other = configuration.getJson().get(notBelow.getName());
        Number lowest = (Number) notBelow.getDefault();
        if (other != null)
        {
            lowest = toNumber(parameter.getType(), other);
        }
        if (lowest != null && compare(parameter.getType(), number, lowest) < 0)
        {
            throw configuration.createError(value,
                                            parameter.getName(),
                                            ERROR_NOT_BELOW
                                                                 + notBelow.getName()
                                                                 + ' '
                                                                 + lowest
                                                                 + FOUND
                                                                 + number);
        }
    }

    /**
     * Returns the number of a value of a type, without error.
     *
     * @param type The type of the number.
     * @param value The value.
     * @return The number, {@code null} if the value is not a number of the type.
     */
    private static Number toNumber(Parameter.Type type, JsonValue value)
    {
        Number number = null;
        if (value.getKind() == JsonValue.Kind.LONG)
        {
            number = Long.valueOf(value.asLong());
        }
        else if (value.getKind() == JsonValue.Kind.DOUBLE && type == Parameter.Type.REAL)
        {
            number = Double.valueOf(value.asDouble());
        }
        return number;
    }

    /**
     * Private constructor.
     */
    private ValueChecks()
    {
        throw new UnsupportedOperationException();
    }
}
