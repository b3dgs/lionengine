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

/**
 * Reads a strings file into a {@link StringTable} (REQ-L10N-001, REQ-DEF-001, ADR-0032, ADR-0200).
 *
 * <p>
 * The file members are described by {@link StringTable}; every refusal is a {@link DefinitionException} located at the
 * faulty value.
 * </p>
 */
final class StringTableReader
{
    /** Member giving the language tag. */
    static final String LANGUAGE = "language";
    /** Member holding the entries. */
    static final String STRINGS = "strings";

    /**
     * Reads a table.
     *
     * @param root The root value of the parsed file.
     * @param given The plural rule given by the game, {@code null} for the built-in rule of the language.
     * @return The table.
     * @throws IllegalArgumentException If the root is {@code null}.
     * @throws DefinitionException If the file is not a valid strings file.
     */
    static StringTable read(JsonValue root, PluralRule given)
    {
        StringTable.checkNotNull(root, "Root");
        final Configuration file = new Configuration(root.asObject());
        file.checkFormat(StringTable.FORMAT, StringTable.VERSION);
        final StringTableBuilder builder = createBuilder(file, given);
        final Configuration strings = file.getObject(STRINGS);
        final JsonObject entries = strings.getJson();
        final int count = entries.size();
        for (int i = 0; i < count; i++)
        {
            final String key = entries.getKey(i);
            if (!Configuration.COMMENT.equals(key))
            {
                readEntry(builder, strings, key, entries.getValue(i));
            }
        }
        file.checkAllRead();
        return builder.build();
    }

    /**
     * Creates the builder of the language of the file.
     *
     * @param file The file.
     * @param given The plural rule given by the game, {@code null} for the built-in rule.
     * @return The builder.
     * @throws DefinitionException If the language is missing, malformed or without a built-in rule.
     */
    private static StringTableBuilder createBuilder(Configuration file, PluralRule given)
    {
        final String language = file.getString(LANGUAGE);
        final String error = CldrPluralRule.checkTag(language);
        if (error != null)
        {
            throw file.createError(LANGUAGE, error);
        }
        final PluralRule rule = given == null ? CldrPluralRule.lookupRule(language) : given;
        if (rule == null)
        {
            throw file.createError(LANGUAGE, CldrPluralRule.ERROR_NO_RULE + language);
        }
        return new StringTableBuilder(language, rule);
    }

    /**
     * Reads one entry.
     *
     * @param builder The builder.
     * @param strings The entries.
     * @param key The key of the entry.
     * @param value The value of the entry.
     * @throws DefinitionException If the entry is invalid.
     */
    private static void readEntry(StringTableBuilder builder, Configuration strings, String key, JsonValue value)
    {
        if (key.isEmpty())
        {
            throw new DefinitionException("Key must not be empty", value, null, key);
        }
        if (value.getKind() == JsonValue.Kind.STRING)
        {
            final String text = strings.getString(key);
            final String error = StringPattern.check(text, false);
            if (error != null)
            {
                throw strings.createError(key, error);
            }
            builder.put(key, text);
        }
        else if (value.getKind() == JsonValue.Kind.OBJECT)
        {
            readPlural(builder, strings.getObject(key), key);
        }
        else
        {
            throw new DefinitionException("Expected a string or an object of plural forms", value, null, key);
        }
    }

    /**
     * Reads the forms of a plural entry; {@link Configuration#checkAllRead()} of the file refuses an unknown category.
     *
     * @param builder The builder.
     * @param forms The forms.
     * @param key The key of the entry.
     * @throws DefinitionException If the other form is missing, or a form is not a string or holds an invalid
     *             placeholder.
     */
    private static void readPlural(StringTableBuilder builder, Configuration forms, String key)
    {
        forms.getString(PluralCategory.OTHER.getName());
        for (final PluralCategory category : PluralCategory.values())
        {
            final String name = category.getName();
            final String text = forms.getString(name, null);
            if (text != null)
            {
                final String error = StringPattern.check(text, true);
                if (error != null)
                {
                    throw forms.createError(name, error);
                }
                builder.putPlural(key, category, text);
            }
        }
    }

    /**
     * Private constructor.
     */
    private StringTableReader()
    {
        throw new UnsupportedOperationException();
    }
}
