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
package com.b3dgs.lionengine.editor.inspector;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The files a resource key can name (desktop-editor.md, "Widgets by kind", ADR-0636), found without a declaration of
 * the game: the files of the kinds the same value names in the files of the same format of the project. The kind of a
 * data file is its format, the one of another file its extension.
 */
final class KeyKinds
{
    /** The log. */
    private static final Logger LOG = Logger.getLogger(KeyKinds.class.getName());
    /** The most files read to find the kinds of a value. */
    private static final int LIMIT = 200;
    /** Matches every token of a pointer. */
    static final String ANY = "//";
    /** Separator of the folders of a key. */
    private static final char SLASH = '/';
    /** Start of an extension. */
    private static final char DOT = '.';

    /**
     * Turns the pointer of a value into the one of the same value in every element and entry.
     *
     * @param pointer The pointer.
     * @param rows The rows of the document.
     * @return The tokens, {@link #ANY} for the index of a list and the key of a map.
     */
    static List<String> generalize(JsonPointer pointer, List<InspectorRow> rows)
    {
        final List<String> tokens = new ArrayList<>();
        final StringBuilder holder = new StringBuilder();
        for (final String token : pointer.getTokens())
        {
            final boolean any = isIndex(token) || isMap(holder.toString(), rows);
            tokens.add(any ? ANY : token);
            holder.append(JsonPointer.ROOT.child(token).getText());
        }
        return tokens;
    }

    /**
     * Tells whether a token is an index.
     *
     * @param token The token.
     * @return {@code true} if it holds digits only, or is the one of the end of a list.
     */
    private static boolean isIndex(String token)
    {
        return JsonPointer.END.equals(token) || !token.isEmpty() && token.chars().allMatch(Character::isDigit);
    }

    /**
     * Tells whether a row of a map has a pointer.
     *
     * @param pointer The pointer.
     * @param rows The rows searched, with those they hold.
     * @return {@code true} if it does.
     */
    private static boolean isMap(String pointer, List<InspectorRow> rows)
    {
        boolean map = false;
        for (int i = 0; !map && i < rows.size(); i++)
        {
            final InspectorRow row = rows.get(i);
            map = row.getKind() == RowKind.MAP && pointer.equals(row.getPointer()) || isMap(pointer, row.getRows());
        }
        return map;
    }

    /**
     * Adds the texts at the places of a pointer.
     *
     * @param value The value searched.
     * @param tokens The tokens from this value, {@link #ANY} for every element or entry.
     * @param found The texts, filled.
     */
    static void collect(JsonValue value, List<String> tokens, Set<String> found)
    {
        if (tokens.isEmpty())
        {
            if (value.getKind() == JsonValue.Kind.STRING)
            {
                found.add(value.asString());
            }
        }
        else
        {
            final List<String> next = tokens.subList(1, tokens.size());
            getMembers(value, tokens.get(0)).forEach(member -> collect(member, next, found));
        }
    }

    /**
     * Returns the values a token names.
     *
     * @param holder The array or the object.
     * @param token The token, {@link #ANY} for all.
     * @return The values, empty if it holds none.
     */
    private static List<JsonValue> getMembers(JsonValue holder, String token)
    {
        final List<JsonValue> members = new ArrayList<>();
        if (holder.getKind() == JsonValue.Kind.ARRAY && ANY.equals(token))
        {
            final JsonArray array = holder.asArray();
            for (int i = 0; i < array.size(); i++)
            {
                members.add(array.get(i));
            }
        }
        else if (holder.getKind() == JsonValue.Kind.OBJECT)
        {
            addMembers(holder.asObject(), token, members);
        }
        return members;
    }

    /**
     * Adds the values of an object a token names.
     *
     * @param object The object.
     * @param token The token, {@link #ANY} for all.
     * @param members The values, filled.
     */
    private static void addMembers(JsonObject object, String token, List<JsonValue> members)
    {
        for (int i = 0; i < object.size(); i++)
        {
            final String name = object.getKey(i);
            if (ANY.equals(token) || token.equals(name))
            {
                members.add(object.get(name));
            }
        }
    }

    /**
     * Returns the folder of the resource root of a document.
     *
     * @param file The file of the document.
     * @param key The path of its key.
     * @return The folder, {@code null} if the key has more folders than the file.
     */
    static Path getRoot(File file, String key)
    {
        Path root = file.getAbsoluteFile().toPath().normalize().getParent();
        for (int i = 0; i < key.length() && root != null; i++)
        {
            if (key.charAt(i) == SLASH)
            {
                root = root.getParent();
            }
        }
        return root;
    }

    /** The workspace. */
    private final Workspace workspace;
    /** The document. */
    private final EditDocument document;
    /** The folder of the keys. */
    private final Path root;
    /** The data files under this folder, by key. */
    private final Map<String, ProjectFile> data = new HashMap<>();

    /**
     * Creates the kinds of the values of a document.
     *
     * @param workspace The workspace.
     * @param file The file of the document.
     * @param document The document.
     */
    KeyKinds(Workspace workspace, File file, EditDocument document)
    {
        super();
        this.workspace = workspace;
        this.document = document;
        root = getRoot(file, document.getKey().path());
        for (final ProjectFile other : workspace.getFiles())
        {
            final Path path = other.file().getAbsoluteFile().toPath().normalize();
            if (root != null && path.startsWith(root))
            {
                data.put(root.relativize(path).toString().replace(File.separatorChar, SLASH), other);
            }
        }
    }

    /**
     * Keeps the files a value can name.
     *
     * @param tokens The place of the value, {@link #ANY} for every element or entry.
     * @param keys The keys of the files under the resource root.
     * @return Those of the kinds the value names in the project, without the files with a problem; all of them but the
     *         technical ones when it names none.
     */
    List<String> filter(List<String> tokens, List<String> keys)
    {
        final Set<String> kinds = find(tokens);
        return keys.stream().filter(key -> kinds.isEmpty() ? !isTechnical(key) : isOffered(key, kinds)).toList();
    }

    /**
     * Finds the kinds of the files a value names.
     *
     * @param tokens The place of the value.
     * @return The kinds, empty for none.
     */
    private Set<String> find(List<String> tokens)
    {
        final Set<String> named = new HashSet<>();
        collect(document.getRoot(), tokens, named);
        int read = 0;
        for (final ProjectFile file : data.values())
        {
            if (read < LIMIT && document.getFormat().equals(file.format()))
            {
                collect(file.file(), tokens, named);
                read++;
            }
        }
        final Set<String> kinds = new HashSet<>();
        for (final String key : named)
        {
            if (data.containsKey(key) || Files.isRegularFile(root.resolve(key)))
            {
                kinds.add(getKind(key));
            }
        }
        return kinds;
    }

    /**
     * Adds the texts of a file of the project at the places of a pointer.
     *
     * @param file The file, as it is opened, else as it is saved.
     * @param tokens The place of the value.
     * @param named The texts, filled.
     */
    private void collect(File file, List<String> tokens, Set<String> named)
    {
        final EditDocument opened = workspace.getDocument(file);
        if (opened != null)
        {
            collect(opened.getRoot(), tokens, named);
        }
        else
        {
            try
            {
                collect(new JsonReader().read(Files.readAllBytes(file.toPath()), file.getName()), tokens, named);
            }
            catch (final IOException | DefinitionException exception)
            {
                // It names nothing: its own problem tells why
                LOG.log(Level.FINE, exception, () -> "No resource key read in " + file);
            }
        }
    }

    /**
     * Returns the kind of a file.
     *
     * @param key Its key.
     * @return Its format, else its extension.
     */
    private String getKind(String key)
    {
        final ProjectFile file = data.get(key);
        return file != null && file.hasFormat() ? file.format()
                                                : key.substring(key.lastIndexOf(DOT) + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * Tells whether a file is of one of the kinds.
     *
     * @param key Its key.
     * @param kinds The kinds.
     * @return {@code true} if it is, and has no problem.
     */
    private boolean isOffered(String key, Set<String> kinds)
    {
        final ProjectFile file = data.get(key);
        return kinds.contains(getKind(key)) && (file == null || !file.hasProblem());
    }

    /**
     * Tells whether a file is technical.
     *
     * @param key Its key.
     * @return {@code true} for a data file of this kind.
     */
    private boolean isTechnical(String key)
    {
        final ProjectFile file = data.get(key);
        return file != null
               && workspace.getRegistry().getFormatData().getKind(file.format()) == FormatKind.TECHNICAL;
    }
}
