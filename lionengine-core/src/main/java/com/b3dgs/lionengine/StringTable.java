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
import java.util.List;
import java.util.Map;

/**
 * The texts of a game in one language, by key, with their plural forms and their placeholders (REQ-L10N-001 to
 * REQ-L10N-003, ADR-0200).
 *
 * <p>
 * An entry is either a <b>text</b> or a <b>plural</b> entry: one text per {@link PluralCategory}, {@code other}
 * always present, the form of a count chosen by the {@link PluralRule} of the table. A text may hold the placeholders
 * {@code {0}} to {@code {9}}, replaced by the arguments given to
 * {@link #append(StringBuilder, String, CharSequence...)} and
 * {@link #appendPlural(StringBuilder, String, long, CharSequence...)}; a plural form may also hold {@code {n}},
 * replaced by the count; <code>{{</code> and <code>}}</code> write one brace. Built in code with
 * {@link StringTableBuilder}, or read from a strings file with {@link #read(JsonValue)} (opened by key with the
 * {@code StringTableLoader} of {@code resources}).
 * </p>
 *
 * <p>
 * Strings file ({@link Configuration#FORMAT} {@value #FORMAT}, {@link Configuration#VERSION} {@value #VERSION}), one
 * file per language:
 * </p>
 *
 * <pre>
 * {
 *   "format": "lionengine.strings",
 *   "version": 1,
 *   "language": "fr",
 *   "strings": {
 *     "menu.start": "Commencer",
 *     "hud.score": "Score : {0}",
 *     "hud.coins": {"one": "{n} pi&#232;ce", "other": "{n} pi&#232;ces"}
 *   }
 * }
 * </pre>
 *
 * <p>
 * {@code language} is a language tag (BCP 47); {@code strings} maps each key to a text or to an object of plural
 * forms named by {@link PluralCategory#getName()}. {@code comment} is allowed at the top level, in {@code strings} (so
 * no entry is named {@code comment}) and in a plural object. Refused with a {@link DefinitionException} giving the
 * file, line, column and JSON path: a wrong header, a missing or malformed language, a language without a built-in
 * rule when none is given, an empty key, an entry neither a string nor an object, an unknown category, a plural
 * entry without {@code other}, an invalid placeholder and any other member.
 * </p>
 *
 * <p>
 * A table may fall back on another, usually the language the game is written in ({@link #withFallback(StringTable)}): a
 * key it lacks is read from the fallback, with the plural rule of the fallback. A key found in neither is a programming
 * error ({@link IllegalArgumentException}); {@link #findProblems(StringTable)} lists in a test what a translation lacks
 * or has wrong, placeholders included. The engine does not choose the language: the game does, from its settings or
 * from the language of the system ({@code java.util.Locale.getDefault().getLanguage()}).
 * </p>
 *
 * <p>
 * Immutable: any thread may read a table. Reading and formatting allocate nothing, given a builder of enough capacity
 * and an argument array the caller keeps (a varargs call with arguments creates its array).
 * </p>
 *
 * @since 11.0.0
 */
public final class StringTable
{
    /** Kind of a strings file. */
    public static final String FORMAT = "lionengine.strings";
    /** Newest version of a strings file. */
    public static final int VERSION = 1;

    /** Name of the key argument, for the messages. */
    private static final String KEY = "Key";
    /** Name of the target argument, for the messages. */
    private static final String TARGET = "Target";
    /** Name of the arguments, for the messages. */
    private static final String ARGUMENTS = "Arguments";
    /** No argument. */
    private static final CharSequence[] NO_ARGUMENTS = new CharSequence[0];

    /**
     * Reads a table from a strings file, with the built-in plural rule of its language.
     *
     * @param root The root value of the parsed file (never {@code null}).
     * @return The table, without fallback.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws DefinitionException If the file is not a valid strings file of version 1, or its language has no
     *             built-in rule ({@link PluralRule#forLanguage(String)}).
     */
    public static StringTable read(JsonValue root)
    {
        return StringTableReader.read(root, null);
    }

    /**
     * Reads a table from a strings file, with a plural rule given by the game.
     *
     * @param root The root value of the parsed file (never {@code null}).
     * @param rule The plural rule of the language of the file (never {@code null}).
     * @return The table, without fallback.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the file is not a valid strings file of version 1.
     */
    public static StringTable read(JsonValue root, PluralRule rule)
    {
        if (rule == null)
        {
            throw new IllegalArgumentException("Plural rule must not be null");
        }
        return StringTableReader.read(root, rule);
    }

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /** The language tag, as given. */
    private final String language;
    /** The plural rule. */
    private final PluralRule rule;
    /** The texts, by key. */
    private final Map<String, String> texts;
    /** The plural forms, by key, indexed by category ordinal, {@code null} for an absent form. */
    private final Map<String, String[]> plurals;
    /** The keys of this table, without its fallback, in the order they were added. */
    private final List<String> keys;
    /** The fallback, {@code null} if none. */
    private final StringTable fallback;

    /**
     * Creates a table.
     *
     * @param language The language tag.
     * @param rule The plural rule.
     * @param texts The texts, owned by the table.
     * @param plurals The plural forms, owned by the table.
     * @param keys The keys, owned by the table.
     * @param fallback The fallback, {@code null} if none.
     */
    StringTable(String language,
                PluralRule rule,
                Map<String, String> texts,
                Map<String, String[]> plurals,
                List<String> keys,
                StringTable fallback)
    {
        super();

        this.language = language;
        this.rule = rule;
        this.texts = texts;
        this.plurals = plurals;
        this.keys = keys;
        this.fallback = fallback;
    }

    /**
     * Returns the language tag of the table, as written in its file or given to its builder.
     *
     * @return The language tag.
     */
    public String getLanguage()
    {
        return language;
    }

    /**
     * Returns the plural rule of the table.
     *
     * @return The plural rule.
     */
    public PluralRule getPluralRule()
    {
        return rule;
    }

    /**
     * Returns the keys of this table, without those of its fallback, in file order (or the order of the builder).
     *
     * @return The keys, unmodifiable.
     */
    public List<String> getKeys()
    {
        return keys;
    }

    /**
     * Returns a table with the entries of this one, reading the keys it lacks from a fallback. This table is
     * unchanged.
     *
     * @param fallback The fallback, itself with or without a fallback (never {@code null}).
     * @return The new table.
     * @throws IllegalArgumentException If the fallback is {@code null}.
     */
    public StringTable withFallback(StringTable fallback)
    {
        checkNotNull(fallback, "Fallback");
        return new StringTable(language, rule, texts, plurals, keys, fallback);
    }

    /**
     * Tells whether a key is in this table or in its fallbacks.
     *
     * @param key The key (never {@code null}).
     * @return {@code true} if a text or a plural entry has this key.
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    public boolean has(String key)
    {
        checkNotNull(key, KEY);
        return find(key) != null;
    }

    /**
     * Tells whether a key is a plural entry, in the first table of the fallback chain that has it.
     *
     * @param key The key (never {@code null}).
     * @return {@code true} for a plural entry, {@code false} for a text.
     * @throws IllegalArgumentException If the key is {@code null} or unknown.
     */
    public boolean isPlural(String key)
    {
        return require(key).plurals.containsKey(key);
    }

    /**
     * Returns a text as stored, its placeholders and doubled braces unchanged: a text without placeholder is drawn as
     * it is.
     *
     * @param key The key of a text (never {@code null}).
     * @return The text.
     * @throws IllegalArgumentException If the key is {@code null}, unknown or a plural entry.
     */
    public String get(String key)
    {
        final StringTable owner = require(key);
        final String text = owner.texts.get(key);
        if (text == null)
        {
            throw new IllegalArgumentException("Plural entry read as a text: " + key);
        }
        return text;
    }

    /**
     * Returns the form of a plural entry for a count, as stored, its placeholders and doubled braces unchanged.
     *
     * @param key The key of a plural entry (never {@code null}).
     * @param count The count, which chooses the form with the rule of the table that has the key.
     * @return The form of the category of the count, or the {@code other} form when the entry lacks that category.
     * @throws IllegalArgumentException If the key is {@code null}, unknown or a text.
     */
    public String getPlural(String key, long count)
    {
        final StringTable owner = require(key);
        final String[] forms = owner.plurals.get(key);
        if (forms == null)
        {
            throw new IllegalArgumentException("Text read as a plural entry: " + key);
        }
        final PluralCategory category = owner.rule.select(count);
        final String form = category == null ? null : forms[category.ordinal()];
        if (form == null)
        {
            return forms[PluralCategory.OTHER.ordinal()];
        }
        return form;
    }

    /**
     * Appends a text to a builder, {@code {0}} to {@code {9}} replaced by the arguments.
     *
     * @param target The builder (never {@code null}).
     * @param key The key of a text (never {@code null}).
     * @param arguments The arguments, by index (never {@code null}, nor any argument the text names).
     * @return The builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the key is unknown or a plural entry, or the
     *             text names an argument that is absent or {@code null} (the start of the text is then appended).
     */
    public StringBuilder append(StringBuilder target, String key, CharSequence... arguments)
    {
        checkNotNull(target, TARGET);
        checkNotNull(arguments, ARGUMENTS);
        return StringPattern.append(target, get(key), 0L, arguments);
    }

    /**
     * Appends the form of a plural entry for a count to a builder, {@code {n}} replaced by the count in decimal digits
     * and {@code {0}} to {@code {9}} by the arguments.
     *
     * @param target The builder (never {@code null}).
     * @param key The key of a plural entry (never {@code null}).
     * @param count The count, which chooses the form ({@link #getPlural(String, long)}).
     * @param arguments The arguments, by index (never {@code null}, nor any argument the form names).
     * @return The builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the key is unknown or a text, or the form names
     *             an argument that is absent or {@code null} (the start of the form is then appended).
     */
    public StringBuilder appendPlural(StringBuilder target, String key, long count, CharSequence... arguments)
    {
        checkNotNull(target, TARGET);
        checkNotNull(arguments, ARGUMENTS);
        return StringPattern.append(target, getPlural(key, count), count, arguments);
    }

    /**
     * Appends a text without argument to a builder: the same as {@link #append(StringBuilder, String, CharSequence...)}
     * with no argument, allocating no array.
     *
     * @param target The builder (never {@code null}).
     * @param key The key of a text without argument (never {@code null}).
     * @return The builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the key is unknown or a plural entry, or the
     *             text names an argument.
     */
    public StringBuilder append(StringBuilder target, String key)
    {
        return append(target, key, NO_ARGUMENTS);
    }

    /**
     * Appends the form of a plural entry for a count to a builder without argument: the same as
     * {@link #appendPlural(StringBuilder, String, long, CharSequence...)} with no argument, allocating no array.
     *
     * @param target The builder (never {@code null}).
     * @param key The key of a plural entry (never {@code null}).
     * @param count The count.
     * @return The builder.
     * @throws IllegalArgumentException If an argument is {@code null}, the key is unknown or a text, or the form names
     *             an argument.
     */
    public StringBuilder appendPlural(StringBuilder target, String key, long count)
    {
        return appendPlural(target, key, count, NO_ARGUMENTS);
    }

    /**
     * Lists what a translation has wrong against a reference table (ADR-0458), one line per key of the reference.
     *
     * <p>
     * A line gives the key, then the reason:
     * </p>
     *
     * <ul>
     * <li>{@code hud.score: missing}: this table lacks the key;</li>
     * <li>{@code hud.coins: a text, expected a plural entry}, or the reverse: it holds the other kind;</li>
     * <li>{@code hud.score: placeholders {0}, expected {0} {1}}: its text does not use the same placeholders, so it
     * would drop a value or fail when shown. The forms of a plural entry are taken together, {@code {n}} included: a
     * form such as {@code one} may write its count in words, or leave a value out, when another form of the entry holds
     * it.</li>
     * </ul>
     *
     * <p>
     * The fallback of neither table is read. A test of the game calls it for each translation and expects an empty
     * list; called on the reference with the translation as argument, it also lists the keys the reference does not
     * have.
     * </p>
     *
     * @param reference The reference table, usually the language the game is written in (never {@code null}).
     * @return The problems, in the order of the keys of the reference, empty if none (a new list, unmodifiable).
     * @throws IllegalArgumentException If the reference is {@code null}.
     */
    public List<String> findProblems(StringTable reference)
    {
        checkNotNull(reference, "Reference");
        final List<String> problems = new ArrayList<>();
        final int count = reference.keys.size();
        for (int i = 0; i < count; i++)
        {
            final String key = reference.keys.get(i);
            final String problem = describeProblem(reference, key);
            if (problem != null)
            {
                problems.add(key + problem);
            }
        }
        return Collections.unmodifiableList(problems);
    }

    /**
     * Describes what is wrong with an entry against the reference.
     *
     * @param reference The reference table, which has the key.
     * @param key The key.
     * @return The end of the line of the problem, {@code null} if none.
     */
    private String describeProblem(StringTable reference, String key)
    {
        final boolean plural = reference.plurals.containsKey(key);
        final String problem;
        if (!texts.containsKey(key) && !plurals.containsKey(key))
        {
            problem = ": missing";
        }
        else if (plural && texts.containsKey(key))
        {
            problem = ": a text, expected a plural entry";
        }
        else if (!plural && plurals.containsKey(key))
        {
            problem = ": a plural entry, expected a text";
        }
        else
        {
            final int expected = reference.findPlaceholders(key);
            final int actual = findPlaceholders(key);
            problem = expected == actual ? null
                                         : ": placeholders "
                                           + StringPattern.describePlaceholders(actual)
                                           + ", expected "
                                           + StringPattern.describePlaceholders(expected);
        }
        return problem;
    }

    /**
     * Finds the placeholders of an entry of this table, those of every form of a plural entry together.
     *
     * @param key The key of an entry of this table.
     * @return The set of placeholders of {@link StringPattern#findPlaceholders(String)}.
     */
    private int findPlaceholders(String key)
    {
        final String[] forms = plurals.get(key);
        int placeholders = 0;
        if (forms == null)
        {
            placeholders = StringPattern.findPlaceholders(texts.get(key));
        }
        else
        {
            for (int i = 0; i < forms.length; i++)
            {
                if (forms[i] != null)
                {
                    placeholders |= StringPattern.findPlaceholders(forms[i]);
                }
            }
        }
        return placeholders;
    }

    /**
     * Finds the first table of the fallback chain that has a key.
     *
     * @param key The key.
     * @return The table, {@code null} if none has it.
     */
    private StringTable find(String key)
    {
        StringTable table = this;
        while (table != null && !table.texts.containsKey(key) && !table.plurals.containsKey(key))
        {
            table = table.fallback;
        }
        return table;
    }

    /**
     * Finds the first table of the fallback chain that has a key, which must exist.
     *
     * @param key The key.
     * @return The table.
     * @throws IllegalArgumentException If the key is {@code null} or unknown.
     */
    private StringTable require(String key)
    {
        checkNotNull(key, KEY);
        final StringTable owner = find(key);
        if (owner == null)
        {
            throw new IllegalArgumentException("Unknown string key: " + key + " (language " + language + ')');
        }
        return owner;
    }
}
