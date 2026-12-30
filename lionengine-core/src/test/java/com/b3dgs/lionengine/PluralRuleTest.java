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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Test {@link PluralRule} and {@link PluralCategory}: the built-in CLDR integer rules of each listed language
 * (REQ-L10N-002, ADR-0200).
 */
final class PluralRuleTest
{
    /** Letters of the categories, in ordinal order. */
    private static final String LETTERS = "z12fmo";

    /**
     * Returns the categories of counts as letters: {@code z} zero, {@code 1} one, {@code 2} two, {@code f} few,
     * {@code m} many, {@code o} other.
     *
     * @param rule The rule.
     * @param counts The counts.
     * @return The letters, one per count.
     */
    private static String select(PluralRule rule, long... counts)
    {
        final StringBuilder letters = new StringBuilder();
        for (final long count : counts)
        {
            letters.append(LETTERS.charAt(rule.select(count).ordinal()));
        }
        return letters.toString();
    }

    /**
     * Creates the test.
     */
    PluralRuleTest()
    {
        super();
    }

    /**
     * Each category has its CLDR name.
     */
    @Test
    void testCategoryNames()
    {
        assertEquals("zero", PluralCategory.ZERO.getName());
        assertEquals("one", PluralCategory.ONE.getName());
        assertEquals("two", PluralCategory.TWO.getName());
        assertEquals("few", PluralCategory.FEW.getName());
        assertEquals("many", PluralCategory.MANY.getName());
        assertEquals("other", PluralCategory.OTHER.getName());
    }

    /**
     * Japanese and the other languages without plural use {@code other} only.
     */
    @Test
    void testOtherOnly()
    {
        assertEquals("oooo", select(PluralRule.forLanguage("ja"), 0, 1, 2, 1_000_000));
        assertSame(PluralRule.forLanguage("ja"), PluralRule.forLanguage("zh-Hant-TW"));
    }

    /**
     * English: {@code one} for 1 and -1 only.
     */
    @Test
    void testEnglish()
    {
        assertEquals("o1oooo1", select(PluralRule.forLanguage("en"), 0, 1, 2, 11, 21, 1_000_001, -1));
        assertSame(PluralRule.forLanguage("en"), PluralRule.forLanguage("EN_us"));
    }

    /**
     * Spanish: {@code one} for 1, {@code many} for whole millions.
     */
    @Test
    void testSpanish()
    {
        assertEquals("o1oomomo", select(PluralRule.forLanguage("es"), 0, 1, 2, 999_999, 1_000_000, 1_000_001,
                                       -2_000_000, Long.MIN_VALUE));
        assertSame(PluralRule.forLanguage("es"), PluralRule.forLanguage("pt-PT"));
    }

    /**
     * French and Brazilian Portuguese: {@code one} for 0 and 1, {@code many} for whole millions.
     */
    @Test
    void testFrench()
    {
        assertEquals("11oom", select(PluralRule.forLanguage("fr"), 0, 1, 2, 100, 3_000_000));
        assertSame(PluralRule.forLanguage("fr"), PluralRule.forLanguage("pt-BR"));
        assertSame(PluralRule.forLanguage("fr"), PluralRule.forLanguage("fr-CA"));
    }

    /**
     * Russian and Ukrainian: {@code one}, {@code few} and {@code many} by the last digits, the teens apart.
     */
    @Test
    void testRussian()
    {
        assertEquals("m1fffmmmmmmm1fm1f",
                     select(PluralRule.forLanguage("ru"), 0, 1, 2, 3, 4, 5, 10, 11, 12, 14, 19, 20, 21, 22, 25, 101,
                            -1_000_002));
        assertSame(PluralRule.forLanguage("ru"), PluralRule.forLanguage("uk"));
    }

    /**
     * Polish: {@code one} for 1 only, {@code few} and {@code many} by the last digits.
     */
    @Test
    void testPolish()
    {
        assertEquals("m1ffmmmmff", select(PluralRule.forLanguage("pl"), 0, 1, 2, 4, 5, 12, 21, 112, 22, 104));
    }

    /**
     * Czech and Slovak: {@code one} for 1, {@code few} for 2 to 4.
     */
    @Test
    void testCzech()
    {
        assertEquals("o1fffooo", select(PluralRule.forLanguage("cs"), 0, 1, 2, 3, 4, 5, 22, 1_000_002));
        assertSame(PluralRule.forLanguage("cs"), PluralRule.forLanguage("sk"));
    }

    /**
     * Arabic: the six categories.
     */
    @Test
    void testArabic()
    {
        assertEquals("z12ffmmooofm",
                     select(PluralRule.forLanguage("ar"), 0, 1, 2, 3, 10, 11, 99, 100, 101, 102, 103, 1_000_011));
    }

    /**
     * Hindi: {@code one} for 0 and 1.
     */
    @Test
    void testHindi()
    {
        assertEquals("11ooo1", select(PluralRule.forLanguage("hi"), 0, 1, 2, 11, 1_000_000, -1));
    }

    /**
     * Hebrew: {@code one} for 1, {@code two} for 2.
     */
    @Test
    void testHebrew()
    {
        assertEquals("o12ooo2", select(PluralRule.forLanguage("he"), 0, 1, 2, 3, 12, 1_000_002, -2));
    }

    /**
     * A malformed tag and a language without rule are refused.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> PluralRule.forLanguage(null));
        assertThrows(IllegalArgumentException.class, () -> PluralRule.forLanguage(""));
        assertThrows(IllegalArgumentException.class, () -> PluralRule.forLanguage("en US"));
        assertEquals("No built-in plural rule for the language: xx-YY",
                     assertThrows(IllegalArgumentException.class, () -> PluralRule.forLanguage("xx-YY")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> PluralRule.forLanguage("xx"));
    }
}
