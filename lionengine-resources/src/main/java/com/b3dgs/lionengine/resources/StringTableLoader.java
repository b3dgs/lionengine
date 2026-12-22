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
package com.b3dgs.lionengine.resources;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.PluralRule;
import com.b3dgs.lionengine.StringTable;

/**
 * Loads a {@link StringTable} from its strings file through the resources (REQ-L10N-001, REQ-DEF-001, ADR-0032,
 * ADR-0163, ADR-0200).
 *
 * <p>
 * The file is opened by its key, read whole up to the document limit of the JSON reader
 * ({@link JsonReader#DEFAULT_MAX_DOCUMENT_SIZE} by default), parsed, then checked by
 * {@link StringTable#read(com.b3dgs.lionengine.JsonValue)}, whose format it takes: a larger file, invalid JSON and
 * every refusal of the file are a {@link DefinitionException} giving the key of the file, the line, the column and the
 * JSON path. The same loader works on every platform, with the providers of the game.
 * </p>
 *
 * <p>
 * The engine chooses no folder and no language. A game that keeps one file per language named by its tag, such as
 * {@code strings/fr.json}, loads a language with its fallback in one call
 * ({@link #load(String, String, String)}, ADR-0457); a game with another layout loads each file by its key and chains
 * them ({@link StringTable#withFallback(StringTable)}).
 * </p>
 *
 * <p>
 * The loader keeps no state between loads. It may run on any thread: the resources and the reader are thread-safe and
 * the tables it returns are immutable.
 * </p>
 *
 * @since 11.0.0
 */
public final class StringTableLoader
{
    /** Name of the key argument, for the messages. */
    private static final String KEY = "Key";
    /** Extension of the strings file of a language. */
    private static final String EXTENSION = ".json";

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    private static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /** The resources of the strings files. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the strings files are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public StringTableLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the strings files are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public StringTableLoader(Resources resources, JsonReader reader)
    {
        super();

        checkNotNull(resources, "Resources");
        checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
    }

    /**
     * Loads a table with the built-in plural rule of the language of its file.
     *
     * @param key The resource key of the strings file (never {@code null}).
     * @return The table, without fallback ({@link StringTable#withFallback(StringTable)}).
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is larger than the document limit of the reader, is not valid JSON, is
     *             not a valid strings file of version 1, or its language has no built-in rule.
     */
    public StringTable load(ResourceKey key)
    {
        checkNotNull(key, KEY);
        return StringTable.read(resources.readJson(key, reader));
    }

    /**
     * Loads a table with a plural rule given by the game, for a language the engine has no rule for.
     *
     * @param key The resource key of the strings file (never {@code null}).
     * @param rule The plural rule of the language of the file (never {@code null}).
     * @return The table, without fallback.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If the file is missing ({@code MISSING}) or cannot be read ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file is larger than the document limit of the reader, is not valid JSON or
     *             is not a valid strings file of version 1.
     */
    public StringTable load(ResourceKey key, PluralRule rule)
    {
        checkNotNull(key, KEY);
        checkNotNull(rule, "Rule");
        return StringTable.read(resources.readJson(key, reader), rule);
    }

    /**
     * Loads the table of a language, falling back on the reference language of the game: the files
     * {@code <folder>/<reference>.json} and {@code <folder>/<language>.json}.
     *
     * <p>
     * A key the language lacks is read from the reference ({@link StringTable#withFallback(StringTable)}). When the
     * resources have no file for the language, or the language is the reference, the reference table is returned alone,
     * so a game may give the language of the system as it is; {@link StringTable#getLanguage()} then tells it. The
     * language is compared exactly: {@code fr-CA} is not read from {@code fr.json}. Both files use the built-in plural
     * rule of their language.
     * </p>
     *
     * @param folder The folder of the strings files, for example {@code strings}: {@code ""} for the root, otherwise a
     *            path following the rules of {@link ResourceKey} (never {@code null}).
     * @param reference The reference language, whose file must exist and has every key, for example {@code en} (never
     *            {@code null}).
     * @param language The language asked, for example {@code fr} (never {@code null}).
     * @return The table of the language with the reference as its fallback, or the reference table alone.
     * @throws IllegalArgumentException If an argument is {@code null}, or if the folder or the key of a file is not a
     *             valid path.
     * @throws ResourceException If the file of the reference is missing ({@code MISSING}), or a file cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If a file is refused, as by {@link #load(ResourceKey)}.
     * @since 11.0.0
     */
    public StringTable load(String folder, String reference, String language)
    {
        checkNotNull(reference, "Reference");
        checkNotNull(language, "Language");
        final String prefix = KeySpace.toPrefix(folder);
        final ResourceKey file = new ResourceKey(prefix + language + EXTENSION);
        final StringTable fallback = load(new ResourceKey(prefix + reference + EXTENSION));
        final StringTable table;
        if (reference.equals(language) || !resources.exists(file))
        {
            table = fallback;
        }
        else
        {
            table = load(file).withFallback(fallback);
        }
        return table;
    }
}
