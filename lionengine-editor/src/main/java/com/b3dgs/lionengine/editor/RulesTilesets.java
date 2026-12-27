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
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tilesets of a folder of resources that name an auto-tiling rules file (ADR-0469): the tileset files of the engine
 * ({@value TilesetLoader#FORMAT}, their member {@code autoTileRules}), then the Tiled tilesets ({@code *.tsj}, their
 * custom property {@code autotile}, a path relative to the tileset). They give the tile count the rules are checked
 * for, so that a game does not repeat it.
 *
 * <p>
 * The folder is walked at each search, as a project is; a file is read again only when its date or its size changed, a
 * file edited at each search, as edited (ADR-0491). A file that cannot be read names no rules, and is told with its
 * reason by {@link #describeUnread(File, Function)}. A tileset embedded in a Tiled map is not looked for.
 * </p>
 */
final class RulesTilesets
{
    /** Extension of a Tiled tileset. */
    private static final String TILED = ".tsj";
    /** Nothing named. */
    private static final Named NONE = new Named(null, 0, null);
    /** Separator of the files not read. */
    private static final String SEPARATOR = "; ";

    /**
     * Reads the rules a tileset file names, and its tile count.
     *
     * @param folder The folder of the resources of the file.
     * @param file The file.
     * @param edited Its bytes as edited, {@code null} to read the file.
     * @return The rules named, {@link #NONE} if none or if the file is not a tileset, the reason if it cannot be read.
     */
    private static Named read(File folder, File file, byte[] edited)
    {
        Named named;
        try
        {
            final byte[] bytes = edited == null ? Files.readAllBytes(file.toPath()) : edited;
            final JsonValue root = new JsonReader().read(bytes, file.getPath());
            if (file.getName().endsWith(TILED))
            {
                named = readTiled(file, root.asObject());
            }
            else if (TilesetLoader.FORMAT.equals(DataFiles.formatOf(root)))
            {
                named = readTileset(folder, root.asObject());
            }
            else
            {
                named = NONE;
            }
        }
        catch (final DefinitionException exception)
        {
            named = new Named(null, 0, Diagnostics.line(relativize(folder, file), exception));
        }
        catch (final IOException exception)
        {
            named = new Named(null, 0, relativize(folder, file) + ": " + Problem.describe(exception));
        }
        return named;
    }

    /**
     * Gives the path of a file in its folder.
     *
     * @param folder The folder.
     * @param file The file, found in the folder.
     * @return The path, with {@code /} separators.
     */
    private static String relativize(File folder, File file)
    {
        return folder.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/');
    }

    /**
     * Reads a tileset file of the engine.
     *
     * @param folder The folder of its resources.
     * @param root The root of the file.
     * @return The rules named, {@link #NONE} if none.
     * @throws DefinitionException If a member is not of its type.
     */
    private static Named readTileset(File folder, JsonObject root)
    {
        final JsonValue rules = root.get("autoTileRules");
        final Named named;
        if (rules == null)
        {
            named = NONE;
        }
        else
        {
            named = name(new File(folder, rules.asString()), size(root, "columns") * size(root, "rows"));
        }
        return named;
    }

    /**
     * Reads a Tiled tileset.
     *
     * @param file The file.
     * @param root The root of the file.
     * @return The rules named, {@link #NONE} if none.
     * @throws DefinitionException If a member is not of its type.
     */
    private static Named readTiled(File file, JsonObject root)
    {
        final JsonValue properties = root.get("properties");
        Named named = NONE;
        if (properties != null)
        {
            final JsonArray list = properties.asArray();
            for (int i = 0; named == NONE && i < list.size(); i++)
            {
                final JsonObject property = list.get(i).asObject();
                if ("autotile".equals(property.get("name").asString()))
                {
                    named = name(new File(file.getParentFile(), property.get("value").asString()),
                                 size(root, "tilecount"));
                }
            }
        }
        return named;
    }

    /**
     * Reads a size.
     *
     * @param root The root of a tileset.
     * @param name The name of the member.
     * @return The size, {@code 0} if missing.
     * @throws DefinitionException If it is not an integer.
     */
    private static long size(JsonObject root, String name)
    {
        final JsonValue value = root.get(name);
        return value == null ? 0L : value.asInt();
    }

    /**
     * Creates the rules named by a tileset.
     *
     * @param rules The rules file.
     * @param count The tile count of the tileset.
     * @return The rules named, {@link #NONE} if the count is not one of a tileset.
     */
    private static Named name(File rules, long count)
    {
        return count < 1L || count > TileMap.MAX_FILE_TILES ? NONE : new Named(normalize(rules), (int) count, null);
    }

    /**
     * Normalizes a file.
     *
     * @param file The file.
     * @return The file, absolute and normalized.
     */
    private static File normalize(File file)
    {
        return file.toPath().toAbsolutePath().normalize().toFile();
    }

    /** The files read, by file. */
    private final Map<File, Read> reads = new HashMap<>();

    /**
     * Creates the search, nothing read yet.
     */
    RulesTilesets()
    {
        super();
    }

    /**
     * Finds the tile count of the tilesets that name a rules file: the smallest when there are several, so that the
     * rules hold for each.
     *
     * @param folder The folder of the resources, which holds the rules and the tilesets.
     * @param rules The path of the rules file in the folder.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The tile count, {@code 0} if no tileset names the rules.
     */
    int findTileCount(File folder, String rules, Function<ResourceKey, byte[]> edited)
    {
        final List<File> tilesets = new ArrayList<>();
        DataFiles.collect(folder, tilesets);
        int count = findTileCount(folder, tilesets, normalize(new File(folder, rules)), edited);
        if (count == 0)
        {
            final List<File> tiled = new ArrayList<>();
            DataFiles.collect(folder, tiled, TILED);
            count = findTileCount(folder, tiled, normalize(new File(folder, rules)), edited);
        }
        return count;
    }

    /**
     * Describes the files of the folder that may be tilesets and cannot be read: a file that is not JSON, or a tileset
     * with a member of a wrong type.
     *
     * @param folder The folder of the resources, which holds the tilesets.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The report line of each file, its path in the folder then the reason, the {@code *.json} files first;
     *         empty if every file is read.
     */
    String describeUnread(File folder, Function<ResourceKey, byte[]> edited)
    {
        final List<File> files = new ArrayList<>();
        DataFiles.collect(folder, files);
        DataFiles.collect(folder, files, TILED);
        final StringBuilder text = new StringBuilder();
        for (final File file : files)
        {
            final String reason = get(folder, file, edited).unread();
            if (reason != null)
            {
                if (!text.isEmpty())
                {
                    text.append(SEPARATOR);
                }
                text.append(reason);
            }
        }
        return text.toString();
    }

    /**
     * Finds the smallest tile count of the tilesets that name a rules file.
     *
     * @param folder The folder of the resources.
     * @param files The files to read.
     * @param rules The rules file, absolute and normalized.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The tile count, {@code 0} if none names the rules.
     */
    private int findTileCount(File folder, List<File> files, File rules, Function<ResourceKey, byte[]> edited)
    {
        int count = 0;
        for (final File file : files)
        {
            final Named named = get(folder, file, edited);
            if (rules.equals(named.rules()) && (count == 0 || named.tileCount() < count))
            {
                count = named.tileCount();
            }
        }
        return count;
    }

    /**
     * Gives the rules a file names: as edited, else of the file, read again when it changed.
     *
     * @param folder The folder of the resources.
     * @param file The file.
     * @param edited Gives the bytes of a file of the folder as edited, {@code null} for a file not edited.
     * @return The rules named, {@link #NONE} if none.
     */
    private Named get(File folder, File file, Function<ResourceKey, byte[]> edited)
    {
        final byte[] bytes = edited.apply(new ResourceKey(relativize(folder, file)));
        return bytes == null ? get(folder, file) : read(folder, file, bytes);
    }

    /**
     * Gives the rules a file names, read again when the file changed.
     *
     * @param folder The folder of the resources.
     * @param file The file.
     * @return The rules named, {@link #NONE} if none.
     */
    private Named get(File folder, File file)
    {
        final long date = file.lastModified();
        final long length = file.length();
        Read read = reads.get(file);
        if (read == null || read.date() != date || read.length() != length)
        {
            read = new Read(date, length, read(folder, file, null));
            reads.put(file, read);
        }
        return read.named();
    }

    /**
     * The rules a tileset names.
     *
     * @param rules The rules file, absolute and normalized, {@code null} if none.
     * @param tileCount The tile count of the tileset.
     * @param unread The path of the file and why it cannot be read, {@code null} if it was read.
     */
    private record Named(File rules, int tileCount, String unread)
    {
        // Data only.
    }

    /**
     * A file read.
     *
     * @param date Its date when read.
     * @param length Its size when read.
     * @param named The rules it names.
     */
    private record Read(long date, long length, Named named)
    {
        // Data only.
    }
}
