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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds a {@link StringTable} in code: its language, its plural rule, its texts and its plural entries
 * (REQ-L10N-001 to REQ-L10N-003, ADR-0200).
 *
 * <p>
 * Each key is unique in a table, a text or a plural entry, and not empty. Each text is checked for its placeholders
 * when it is added ({@code {0}} to {@code {9}}, {@code {n}} in a plural form only, <code>{{</code> and
 * <code>}}</code>); a plural entry needs its {@link PluralCategory#OTHER} form when the table is built. The builder may
 * go on after {@link #build()}: the tables it built do not change. Not thread-safe; one builder per thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class StringTableBuilder
{
    /** Error start: a key added twice. */
    private static final String ERROR_TWICE = "Key added twice: ";
    /** Number of plural categories. */
    private static final int CATEGORIES = PluralCategory.values().length;

    /** The language tag. */
    private final String language;
    /** The plural rule. */
    private final PluralRule rule;
    /** The texts, by key. */
    private final Map<String, String> texts = new HashMap<>();
    /** The plural forms, by key, indexed by category ordinal. */
    private final Map<String, String[]> plurals = new HashMap<>();
    /** The keys, in the order they were added. */
    private final List<String> keys = new ArrayList<>();

    /**
     * Creates a builder with the built-in plural rule of a language ({@link PluralRule#forLanguage(String)}).
     *
     * @param language The language tag, for example {@code en} or {@code pt-BR} (never {@code null}).
     * @throws IllegalArgumentException If the tag is {@code null}, malformed or of a language without a built-in
     *             rule.
     */
    public StringTableBuilder(String language)
    {
        this(language, PluralRule.forLanguage(language));
    }

    /**
     * Creates a builder with a plural rule given by the game, for a language the engine has no rule for.
     *
     * @param language The language tag (never {@code null}).
     * @param rule The plural rule of the language (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or the tag is malformed (empty, or with a
     *             character other than an ASCII letter, a digit, {@code -} and {@code _}).
     */
    public StringTableBuilder(String language, PluralRule rule)
    {
        super();

        CldrPluralRule.normalize(language);
        StringTable.checkNotNull(rule, "Plural rule");
        this.language = language;
        this.rule = rule;
    }

    /**
     * Adds a text.
     *
     * @param key The key, unique in the table (never {@code null}, not empty).
     * @param text The text, with {@code {0}} to {@code {9}} for its arguments (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the key is empty or already used, or the text
     *             holds an invalid placeholder.
     */
    public StringTableBuilder put(String key, String text)
    {
        checkKey(key);
        checkText(key, text, false);
        if (texts.containsKey(key) || plurals.containsKey(key))
        {
            throw new IllegalArgumentException(ERROR_TWICE + key);
        }
        texts.put(key, text);
        keys.add(key);
        return this;
    }

    /**
     * Adds one form of a plural entry; the first form added creates the entry.
     *
     * @param key The key of the plural entry (never {@code null}, not empty).
     * @param category The category of the form (never {@code null}).
     * @param text The form, with {@code {n}} for the count and {@code {0}} to {@code {9}} for its arguments (never
     *            {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the key is empty or a text, the category is
     *             already given for this key, or the form holds an invalid placeholder.
     */
    public StringTableBuilder putPlural(String key, PluralCategory category, String text)
    {
        checkKey(key);
        StringTable.checkNotNull(category, "Category");
        checkText(key, text, true);
        if (texts.containsKey(key))
        {
            throw new IllegalArgumentException(ERROR_TWICE + key);
        }
        final String[] forms = plurals.computeIfAbsent(key, this::createForms);
        if (forms[category.ordinal()] != null)
        {
            throw new IllegalArgumentException("Plural form added twice: " + key + ' ' + category.getName());
        }
        forms[category.ordinal()] = text;
        return this;
    }

    /**
     * Builds the table, without fallback ({@link StringTable#withFallback(StringTable)}).
     *
     * @return The table.
     * @throws IllegalArgumentException If a plural entry lacks its {@link PluralCategory#OTHER} form.
     */
    public StringTable build()
    {
        final Map<String, String[]> copy = new HashMap<>();
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            final String key = keys.get(i);
            final String[] forms = plurals.get(key);
            if (forms != null)
            {
                if (forms[PluralCategory.OTHER.ordinal()] == null)
                {
                    throw new IllegalArgumentException("Plural entry without its other form: " + key);
                }
                copy.put(key, forms.clone());
            }
        }
        return new StringTable(language,
                               rule,
                               new HashMap<>(texts),
                               copy,
                               Collections.unmodifiableList(new ArrayList<>(keys)),
                               null);
    }

    /**
     * Creates the forms of a new plural entry and records its key.
     *
     * @param key The key of the entry.
     * @return The forms, all absent.
     */
    private String[] createForms(String key)
    {
        keys.add(key);
        return new String[CATEGORIES];
    }

    /**
     * Checks a key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If the key is {@code null} or empty.
     */
    private static void checkKey(String key)
    {
        StringTable.checkNotNull(key, "Key");
        if (key.isEmpty())
        {
            throw new IllegalArgumentException("Key must not be empty");
        }
    }

    /**
     * Checks a text.
     *
     * @param key The key, for the message.
     * @param text The text.
     * @param plural Whether the text is a plural form.
     * @throws IllegalArgumentException If the text is {@code null} or holds an invalid placeholder.
     */
    private static void checkText(String key, String text, boolean plural)
    {
        StringTable.checkNotNull(text, "Text");
        final String error = StringPattern.check(text, plural);
        if (error != null)
        {
            throw new IllegalArgumentException(error + ": " + key);
        }
    }
}
