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

import java.util.Locale;

/**
 * The built-in plural rules: the integer rules of the Unicode CLDR for the languages listed by
 * {@link PluralRule#forLanguage(String)} (REQ-L10N-002, ADR-0200).
 *
 * <p>
 * Every rule reads the absolute value of the count from its remainder by one million, so that no count overflows:
 * its last digit, its last two digits, whether it is below one million and whether it is a whole non-zero number of
 * millions. No rule allocates.
 * </p>
 */
enum CldrPluralRule implements PluralRule
{
    /** {@code other} only. */
    OTHER_ONLY("ja", "zh", "ko", "vi", "th", "id", "ms")
    {
        @Override
        public PluralCategory select(long count)
        {
            return PluralCategory.OTHER;
        }
    },
    /** {@code one} for 1. */
    ONE("en", "de", "nl", "sv", "da", "nb", "nn", "no", "fi", "et", "el", "hu", "tr", "bg")
    {
        @Override
        public PluralCategory select(long count)
        {
            return isSmall(count, 1L) ? PluralCategory.ONE : PluralCategory.OTHER;
        }
    },
    /** {@code one} for 1, {@code many} for whole millions. */
    ONE_MILLIONS("es", "it", "ca", "pt-pt")
    {
        @Override
        public PluralCategory select(long count)
        {
            if (isSmall(count, 1L))
            {
                return PluralCategory.ONE;
            }
            return isMillions(count) ? PluralCategory.MANY : PluralCategory.OTHER;
        }
    },
    /** {@code one} for 0 and 1, {@code many} for whole millions. */
    ZERO_ONE_MILLIONS("fr", "pt")
    {
        @Override
        public PluralCategory select(long count)
        {
            if (isSmall(count, 0L) || isSmall(count, 1L))
            {
                return PluralCategory.ONE;
            }
            return isMillions(count) ? PluralCategory.MANY : PluralCategory.OTHER;
        }
    },
    /** {@code one} for 0 and 1. */
    ZERO_ONE("hi")
    {
        @Override
        public PluralCategory select(long count)
        {
            return isSmall(count, 0L) || isSmall(count, 1L) ? PluralCategory.ONE : PluralCategory.OTHER;
        }
    },
    /** {@code one} for 1, {@code two} for 2. */
    ONE_TWO("he")
    {
        @Override
        public PluralCategory select(long count)
        {
            if (isSmall(count, 1L))
            {
                return PluralCategory.ONE;
            }
            return isSmall(count, 2L) ? PluralCategory.TWO : PluralCategory.OTHER;
        }
    },
    /** {@code one}, {@code few} and {@code many} by the last digits. */
    EAST_SLAVIC("ru", "uk")
    {
        @Override
        public PluralCategory select(long count)
        {
            final long digit = lastDigit(count);
            final boolean teen = isTeen(count);
            if (digit == 1L && !teen)
            {
                return PluralCategory.ONE;
            }
            return isFewDigit(digit, teen) ? PluralCategory.FEW : PluralCategory.MANY;
        }
    },
    /** {@code one} for 1, {@code few} and {@code many} by the last digits. */
    POLISH("pl")
    {
        @Override
        public PluralCategory select(long count)
        {
            if (isSmall(count, 1L))
            {
                return PluralCategory.ONE;
            }
            return isFewDigit(lastDigit(count), isTeen(count)) ? PluralCategory.FEW : PluralCategory.MANY;
        }
    },
    /** {@code one} for 1, {@code few} for 2 to 4. */
    CZECH("cs", "sk")
    {
        @Override
        public PluralCategory select(long count)
        {
            if (isSmall(count, 1L))
            {
                return PluralCategory.ONE;
            }
            final long rest = rest(count);
            final boolean few = isSmall(count, rest) && rest >= FEW_FIRST && rest <= FEW_LAST;
            return few ? PluralCategory.FEW : PluralCategory.OTHER;
        }
    },
    /** Six categories. */
    ARABIC("ar")
    {
        @Override
        public PluralCategory select(long count)
        {
            final long rest = rest(count);
            if (isSmall(count, rest) && rest < ARABIC_SMALL.length)
            {
                return ARABIC_SMALL[(int) rest];
            }
            return selectArabicLastTwo(rest % HUNDRED);
        }
    };

    /** The Arabic categories of 0, 1 and 2. */
    private static final PluralCategory[] ARABIC_SMALL =
    {
        PluralCategory.ZERO, PluralCategory.ONE, PluralCategory.TWO
    };
    /** Error start: a language without rule. */
    static final String ERROR_NO_RULE = "No built-in plural rule for the language: ";
    /** Error start: a malformed tag. */
    private static final String ERROR_TAG = "Invalid language tag: ";
    /** One million. */
    static final long MILLION = 1_000_000L;
    /** One hundred, for the last two digits. */
    private static final long HUNDRED = 100L;
    /** Ten, for the last digit. */
    private static final long TEN = 10L;
    /** First last digit of the paucal form. */
    private static final long FEW_FIRST = 2L;
    /** Last last digit of the paucal form. */
    private static final long FEW_LAST = 4L;
    /** First last two digits excluded from the paucal and singular forms. */
    private static final long TEEN_FIRST = 11L;
    /** Last last two digits excluded from the paucal and singular forms. */
    private static final long TEEN_LAST = 14L;
    /** First last two digits of the Arabic paucal form. */
    private static final long ARABIC_FEW_FIRST = 3L;
    /** Last last two digits of the Arabic paucal form. */
    private static final long ARABIC_FEW_LAST = 10L;

    /**
     * Returns the rule of a language tag.
     *
     * @param language The language tag.
     * @return The rule.
     * @throws IllegalArgumentException If the tag is {@code null}, malformed or of a language without a rule.
     */
    static PluralRule find(String language)
    {
        normalize(language);
        final PluralRule rule = lookupRule(language);
        if (rule == null)
        {
            throw new IllegalArgumentException(ERROR_NO_RULE + language);
        }
        return rule;
    }

    /**
     * Returns the rule of a well-formed language tag, the whole tag first, then its first subtag.
     *
     * @param language The language tag, well-formed ({@link #checkTag(String)}).
     * @return The rule, {@code null} if none lists the language.
     */
    static PluralRule lookupRule(String language)
    {
        final String tag = language.replace('_', '-').toLowerCase(Locale.ROOT);
        final CldrPluralRule whole = lookup(tag);
        if (whole != null)
        {
            return whole;
        }
        final int separator = tag.indexOf('-');
        return separator < 0 ? null : lookup(tag.substring(0, separator));
    }

    /**
     * Checks a language tag.
     *
     * @param language The language tag.
     * @return The description of the error, {@code null} if the tag is well-formed: not {@code null}, not empty, made
     *         of ASCII letters, digits, {@code -} and {@code _}.
     */
    static String checkTag(String language)
    {
        boolean valid = language != null && !language.isEmpty();
        final int length = valid ? language.length() : 0;
        for (int i = 0; i < length && valid; i++)
        {
            valid = isTagCharacter(language.charAt(i));
        }
        return valid ? null : ERROR_TAG + language;
    }

    /**
     * Checks a language tag and returns it in lower case with {@code -} between its subtags.
     *
     * @param language The language tag.
     * @return The normalized tag.
     * @throws IllegalArgumentException If the tag is {@code null} or malformed.
     */
    static String normalize(String language)
    {
        final String error = checkTag(language);
        if (error != null)
        {
            throw new IllegalArgumentException(error);
        }
        return language.replace('_', '-').toLowerCase(Locale.ROOT);
    }

    /**
     * Tells whether a character may appear in a language tag.
     *
     * @param c The character.
     * @return {@code true} for an ASCII letter, a digit, {@code -} or {@code _}.
     */
    private static boolean isTagCharacter(char c)
    {
        final boolean letter = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
        final boolean digit = c >= '0' && c <= '9';
        return letter || digit || c == '-' || c == '_';
    }

    /**
     * Finds the rule listing a normalized tag.
     *
     * @param tag The normalized tag.
     * @return The rule, {@code null} if none lists it.
     */
    private static CldrPluralRule lookup(String tag)
    {
        for (final CldrPluralRule rule : values())
        {
            for (final String language : rule.languages)
            {
                if (language.equals(tag))
                {
                    return rule;
                }
            }
        }
        return null;
    }

    /**
     * Returns the Arabic category of a count above 2 from its last two digits.
     *
     * @param lastTwo The last two digits.
     * @return {@code few} for 3 to 10, {@code many} for 11 to 99, {@code other} for 0 to 2.
     */
    static PluralCategory selectArabicLastTwo(long lastTwo)
    {
        final PluralCategory category;
        if (lastTwo >= ARABIC_FEW_FIRST && lastTwo <= ARABIC_FEW_LAST)
        {
            category = PluralCategory.FEW;
        }
        else if (lastTwo > ARABIC_FEW_LAST)
        {
            category = PluralCategory.MANY;
        }
        else
        {
            category = PluralCategory.OTHER;
        }
        return category;
    }

    /**
     * Returns the remainder of the absolute value of a count by one million.
     *
     * @param count The count.
     * @return The remainder, in [0, 999999].
     */
    static long rest(long count)
    {
        return Math.abs(count % MILLION);
    }

    /**
     * Tells whether the absolute value of a count equals a small value.
     *
     * @param count The count.
     * @param value The value, in [0, 999999].
     * @return {@code true} if the absolute value of the count is the value.
     */
    static boolean isSmall(long count, long value)
    {
        return count > -MILLION && count < MILLION && rest(count) == value;
    }

    /**
     * Tells whether a count is a whole non-zero number of millions.
     *
     * @param count The count.
     * @return {@code true} for a whole non-zero number of millions, negative or not.
     */
    static boolean isMillions(long count)
    {
        return count != 0L && rest(count) == 0L;
    }

    /**
     * Returns the last digit of the absolute value of a count.
     *
     * @param count The count.
     * @return The digit.
     */
    static long lastDigit(long count)
    {
        return rest(count) % TEN;
    }

    /**
     * Tells whether the last two digits of the absolute value of a count are 11 to 14.
     *
     * @param count The count.
     * @return {@code true} if they are.
     */
    static boolean isTeen(long count)
    {
        final long lastTwo = rest(count) % HUNDRED;
        return lastTwo >= TEEN_FIRST && lastTwo <= TEEN_LAST;
    }

    /**
     * Tells whether a last digit gives the paucal form.
     *
     * @param digit The last digit.
     * @param teen Whether the last two digits are 11 to 14.
     * @return {@code true} for 2 to 4 out of the teens.
     */
    static boolean isFewDigit(long digit, boolean teen)
    {
        return digit >= FEW_FIRST && digit <= FEW_LAST && !teen;
    }

    /** The normalized tags of the languages of the rule. */
    private final String[] languages;

    /**
     * Creates a rule.
     *
     * @param languages The normalized tags of its languages.
     */
    CldrPluralRule(String... languages)
    {
        this.languages = languages;
    }
}
