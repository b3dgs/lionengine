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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link StringTable} and {@link StringTableBuilder}: texts, plural forms, placeholders, fallback and missing keys
 * (REQ-L10N-001 to REQ-L10N-003, ADR-0200).
 */
final class StringTableTest
{
    /** Key of a text without placeholder. */
    private static final String START = "menu.start";
    /** Key of a text with two arguments. */
    private static final String SCORE = "hud.score";
    /** Key of a plural entry. */
    private static final String COINS = "hud.coins";

    /**
     * Creates the English table of the tests.
     *
     * @return The table.
     */
    private static StringTable english()
    {
        return new StringTableBuilder("en").put(START, "Start")
                                           .put(SCORE, "{0}: {1} points {{best}}")
                                           .putPlural(COINS, PluralCategory.ONE, "{n} coin")
                                           .putPlural(COINS, PluralCategory.OTHER, "{n} coins for {0}")
                                           .build();
    }

    /**
     * Formats a plural entry into a new builder.
     *
     * @param table The table.
     * @param key The key.
     * @param count The count.
     * @param arguments The arguments.
     * @return The text.
     */
    private static String plural(StringTable table, String key, long count, CharSequence... arguments)
    {
        return table.appendPlural(new StringBuilder(), key, count, arguments).toString();
    }

    /**
     * Creates the test.
     */
    StringTableTest()
    {
        super();
    }

    /**
     * A text is read as stored and formatted with its arguments; doubled braces write one brace.
     */
    @Test
    void testText()
    {
        final StringTable table = english();

        assertEquals("en", table.getLanguage());
        assertSame(PluralRule.forLanguage("en"), table.getPluralRule());
        assertEquals(List.of(START, SCORE, COINS), table.getKeys());
        assertEquals("Start", table.get(START));
        assertEquals("{0}: {1} points {{best}}", table.get(SCORE));
        assertEquals(">Start", table.append(new StringBuilder(">"), START).toString());
        assertEquals("Ann: 12 points {best}", table.append(new StringBuilder(), SCORE, "Ann", "12").toString());
        assertTrue(table.has(START));
        assertFalse(table.has("absent"));
        assertFalse(table.isPlural(START));
        assertTrue(table.isPlural(COINS));
    }

    /**
     * The form of a plural entry follows the rule of the table; a category the entry lacks reads {@code other}.
     */
    @Test
    void testPlural()
    {
        final StringTable table = english();

        assertEquals("{n} coin", table.getPlural(COINS, 1));
        assertEquals("{n} coins for {0}", table.getPlural(COINS, 0));
        assertEquals("1 coin", plural(table, COINS, 1));
        assertEquals("-1 coin", plural(table, COINS, -1));
        assertEquals("3 coins for Bob", plural(table, COINS, 3, "Bob"));

        final StringTable french = new StringTableBuilder("fr").putPlural(COINS, PluralCategory.ONE, "{n} pi")
                                                               .putPlural(COINS, PluralCategory.OTHER, "{n} pis")
                                                               .build();
        assertEquals("0 pi", plural(french, COINS, 0));
        assertEquals("2000000 pis", plural(french, COINS, 2_000_000));

        final StringTable custom = new StringTableBuilder("xx", count -> null).putPlural(COINS,
                                                                                        PluralCategory.OTHER,
                                                                                        "all")
                                                                             .build();
        assertEquals("all", custom.getPlural(COINS, 1));
    }

    /**
     * A key missing from a table is read from its fallback, with the rule of the fallback; the table is unchanged.
     */
    @Test
    void testFallback()
    {
        final StringTable english = english();
        final StringTable partial = new StringTableBuilder("ru").put(START, "Start ru")
                                                                .putPlural("ru.only", PluralCategory.FEW, "{n} f")
                                                                .putPlural("ru.only", PluralCategory.OTHER, "{n} o")
                                                                .build();
        final StringTable table = partial.withFallback(english);

        assertEquals("Start ru", table.get(START));
        assertEquals("Ann: 1 points {best}", table.append(new StringBuilder(), SCORE, "Ann", "1").toString());
        assertEquals("1 coin", plural(table, COINS, 1));
        assertEquals("21 coins for x", plural(table, COINS, 21, "x"));
        assertEquals("3 f", plural(table, "ru.only", 3));
        assertTrue(table.has(SCORE));
        assertFalse(partial.has(SCORE));
        assertEquals(List.of(START, "ru.only"), table.getKeys());
        assertEquals(List.of(SCORE + ": missing", COINS + ": missing"), table.findProblems(english));
        assertEquals(List.of(), english.findProblems(english));
    }

    /**
     * A key of the other kind is a problem, whatever its placeholders.
     */
    @Test
    void testProblemOfKind()
    {
        final StringTable swapped = new StringTableBuilder("en").putPlural(START, PluralCategory.OTHER, "x")
                                                                .put(SCORE, "y")
                                                                .put(COINS, "z")
                                                                .build();

        assertEquals(List.of(START + ": a plural entry, expected a text",
                             SCORE + ": placeholders none, expected {0} {1}",
                             COINS + ": a text, expected a plural entry"),
                     swapped.findProblems(english()));
    }

    /**
     * A text that lost, gained or changed a placeholder is a problem; their order, their number and the doubled braces
     * do not count. The forms of a plural entry count together: a form may leave the count out.
     */
    @Test
    void testProblemOfPlaceholders()
    {
        final StringTable reference = english();
        final StringTable moved = new StringTableBuilder("fr").put(START, "{{0}} Commencer")
                                                              .put(SCORE, "{1} points pour {0} ({0})")
                                                              .putPlural(COINS, PluralCategory.ONE, "une piece")
                                                              .putPlural(COINS, PluralCategory.OTHER, "{0} : {n} pieces")
                                                              .build();
        assertEquals(List.of(), moved.findProblems(reference));

        final StringTable wrong = new StringTableBuilder("fr").put(START, "Commencer {2}")
                                                              .put(SCORE, "{1} points {{0}}")
                                                              .putPlural(COINS, PluralCategory.OTHER, "{0} pieces")
                                                              .build();
        assertEquals(List.of(START + ": placeholders {2}, expected none",
                             SCORE + ": placeholders {1}, expected {0} {1}",
                             COINS + ": placeholders {0}, expected {0} {n}"),
                     wrong.findProblems(reference));
    }

    /**
     * Reading an unknown key, a key of the other kind, or with a missing argument is refused.
     */
    @Test
    void testReadRefused()
    {
        final StringTable table = english();
        final StringBuilder target = new StringBuilder();

        assertEquals("Unknown string key: absent (language en)",
                     assertThrows(IllegalArgumentException.class, () -> table.get("absent")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> table.isPlural("absent"));
        assertThrows(IllegalArgumentException.class, () -> table.get(COINS));
        assertThrows(IllegalArgumentException.class, () -> table.getPlural(START, 1));
        assertEquals("Missing argument {1}: 1 given",
                     assertThrows(IllegalArgumentException.class,
                                  () -> table.append(target, SCORE, "Ann")).getMessage());
        assertEquals("Ann: ", target.toString());
        assertThrows(IllegalArgumentException.class, () -> table.appendPlural(target, COINS, 2));
        final CharSequence[] nullArgument =
        {
            null
        };
        assertThrows(IllegalArgumentException.class, () -> table.appendPlural(target, COINS, 2, nullArgument));
    }

    /**
     * {@code null} arguments are refused.
     */
    @Test
    void testNullRefused()
    {
        final StringTable table = english();
        final StringBuilder target = new StringBuilder();
        final CharSequence[] none = null;

        assertThrows(IllegalArgumentException.class, () -> table.get(null));
        assertThrows(IllegalArgumentException.class, () -> table.has(null));
        assertThrows(IllegalArgumentException.class, () -> table.append(null, START));
        assertThrows(IllegalArgumentException.class, () -> table.append(target, START, none));
        assertThrows(IllegalArgumentException.class, () -> table.appendPlural(null, COINS, 1));
        assertThrows(IllegalArgumentException.class, () -> table.appendPlural(target, COINS, 1, none));
        assertThrows(IllegalArgumentException.class, () -> table.withFallback(null));
        assertThrows(IllegalArgumentException.class, () -> table.findProblems(null));
    }

    /**
     * The builder refuses invalid keys, texts, placeholders and duplicates, and keeps its built tables unchanged.
     */
    @Test
    void testBuilderRefused()
    {
        final StringTableBuilder builder = new StringTableBuilder("en").put(START, "a");

        assertEquals("Key added twice: menu.start",
                     assertThrows(IllegalArgumentException.class, () -> builder.put(START, "b")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.putPlural(START, PluralCategory.ONE, "b"));
        assertThrows(IllegalArgumentException.class, () -> builder.put("", "b"));
        assertThrows(IllegalArgumentException.class, () -> builder.put(null, "b"));
        assertThrows(IllegalArgumentException.class, () -> builder.put("k", null));
        assertThrows(IllegalArgumentException.class, () -> builder.putPlural("k", null, "b"));
        assertEquals("Invalid placeholder at index 2 (expected {0} to {9} or {{): k",
                     assertThrows(IllegalArgumentException.class, () -> builder.put("k", "a {n}")).getMessage());
        assertEquals("Unmatched } at index 1 (write }} for a brace): k",
                     assertThrows(IllegalArgumentException.class, () -> builder.put("k", "a}")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.put("k", "{"));
        assertThrows(IllegalArgumentException.class, () -> builder.put("k", "{a}"));
        assertThrows(IllegalArgumentException.class, () -> builder.put("k", "{12}"));
        assertThrows(IllegalArgumentException.class, () -> builder.putPlural("k", PluralCategory.ONE, "{x}"));

        builder.putPlural(COINS, PluralCategory.ONE, "{n}");
        assertThrows(IllegalArgumentException.class, () -> builder.put(COINS, "b"));
        assertThrows(IllegalArgumentException.class, () -> builder.putPlural(COINS, PluralCategory.ONE, "b"));
        assertEquals("Plural entry without its other form: hud.coins",
                     assertThrows(IllegalArgumentException.class, builder::build).getMessage());

        builder.putPlural(COINS, PluralCategory.OTHER, "{n}s");
        final StringTable built = builder.build();
        builder.put("later", "x");
        assertFalse(built.has("later"));
    }

    /**
     * The builder refuses a malformed language, a language without rule and a {@code null} rule.
     */
    @Test
    void testBuilderLanguageRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new StringTableBuilder("xx"));
        assertThrows(IllegalArgumentException.class, () -> new StringTableBuilder("e n", count -> null));
        assertThrows(IllegalArgumentException.class, () -> new StringTableBuilder("xx", null));
        assertEquals("xx", new StringTableBuilder("xx", count -> PluralCategory.OTHER).build().getLanguage());
    }
}
