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
package com.b3dgs.lionengine.graphics;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads the definition of a theme file, of format {@value #FORMAT}, version {@value #VERSION} (REQ-RASTER-006,
 * REQ-DEF-001, REQ-DEF-002, ADR-0439, features/themes.md).
 *
 * <p>
 * One theme per file, strict JSON, every member optional with its default:
 * </p>
 * <ul>
 * <li>{@code colorDepth}: {@code 8} (default) or {@code 4} bits per component; at {@code 4}, every color read or
 * interpolated is rounded, component by component, to the nearest multiple of {@code 17};</li>
 * <li>{@code steps}: the steps of a fade from this theme, in {@code [2, 64]}, default {@code 16};</li>
 * <li>{@code sky}: {@code anchor} ({@code TOP} or {@code HORIZON}), {@code band} (lines, default {@code 1}) and
 * {@code stops} ({@code {line, color}}, at least one, lines strictly increasing): bands of colors drawn under every
 * layer;</li>
 * <li>{@code gradation}: {@code palette} (the key of a raster palette image, required), {@code band} (level lines,
 * default {@code 16}) and {@code colors} ({@code {source, stops}}, each source a source color of the palette, given
 * once, its stops in level lines);</li>
 * <li>{@code tints}: {@code {group, color, amount}}, each group named once, the amount in {@code [0, 1]}, default
 * {@code 0.5};</li>
 * <li>{@code background} and {@code water}: the keys of a {@value BackgroundLoader#FORMAT} file and of a
 * {@value WaterLoader#FORMAT} file, read with the theme by their own loaders.</li>
 * </ul>
 *
 * <p>
 * Every mistake is reported with the file, the line and the field. The palette image, the background file and the
 * water file are read from the same resources; a missing one is reported by its own loader, with its key.
 * </p>
 *
 * @since 11.0.0
 */
public final class ThemeLoader
{
    /** Format of a theme file. */
    public static final String FORMAT = "lionengine.theme";
    /** Newest version of the format this loader reads. */
    public static final int VERSION = 1;

    /** Error start: a color depth that is neither 4 nor 8. */
    static final String ERROR_DEPTH = "Color depth not 4 or 8: ";

    /**
     * Returns the schema of the root of a theme file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game.
     * </p>
     *
     * @return The schema, the same instance at every call.
     * @since 11.0.0
     */
    public static Schema getSchema()
    {
        return ThemeSchema.SCHEMA;
    }

    /**
     * Loads a definition with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the definition and the files it names are read from (never {@code null}).
     * @param key The resource key of the theme file (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If the file or a file it names is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file or a file it names is not valid: JSON, format, version, an unknown,
     *             wrongly typed or refused field, or a rule between members.
     */
    public static ThemeDefinition load(Resources resources, ResourceKey key)
    {
        return load(resources, key, new JsonReader());
    }

    /**
     * Loads a definition with a JSON reader of chosen limits, also used for the background and the water files.
     *
     * @param resources The resources the definition and the files it names are read from (never {@code null}).
     * @param key The resource key of the theme file (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException If the file or a file it names is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}).
     * @throws DefinitionException If the file or a file it names is not valid: JSON, format, version, an unknown,
     *             wrongly typed or refused field, or a rule between members.
     */
    public static ThemeDefinition load(Resources resources, ResourceKey key, JsonReader reader)
    {
        ImageCache.checkNotNull(resources, "Resources");
        ImageCache.checkNotNull(key, "Key");
        ImageCache.checkNotNull(reader, "Reader");
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        final JsonObject root = reader.read(bytes, key.path()).asObject();
        return read(new Configuration(root), new ThemeResources(resources, reader));
    }

    /**
     * Reads the definition of a document, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @param files The files the theme names (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, refused by its parameter or by a rule between members, or a file it names is not
     *             valid.
     */
    static ThemeDefinition read(Configuration file, ThemeFiles files)
    {
        final ThemeDefinition definition = new ThemeDefinition(file, files);
        file.checkAllRead();
        return definition;
    }

    /**
     * Private constructor.
     */
    private ThemeLoader()
    {
        throw new UnsupportedOperationException();
    }
}
