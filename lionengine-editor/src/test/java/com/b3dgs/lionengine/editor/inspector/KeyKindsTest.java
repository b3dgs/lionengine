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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Tests of the {@link KeyKinds}: the files offered to a resource key are of the kinds the same value names in the
 * project (desktop-editor.md, "Widgets by kind", ADR-0636).
 */
final class KeyKindsTest
{
    /** The pointer of the picture of the file. */
    private static final String IMAGE = "/image";

    /**
     * Writes a file.
     *
     * @param folder The folder.
     * @param name Its name.
     * @param text Its content.
     * @throws IOException If it cannot be written.
     */
    private static void write(Path folder, String name, String text) throws IOException
    {
        Files.createDirectories(folder.resolve(name).getParent());
        Files.writeString(folder.resolve(name), text, StandardCharsets.UTF_8);
    }

    /**
     * Returns the texts of a value at the places of a pointer.
     *
     * @param text The value.
     * @param tokens The tokens.
     * @return The texts.
     */
    private static Set<String> collect(String text, String... tokens)
    {
        final JsonValue value = new JsonReader().read(text.getBytes(StandardCharsets.UTF_8), Kinds.FILE);
        final Set<String> found = new TreeSet<>();
        KeyKinds.collect(value, Arrays.asList(tokens), found);
        return found;
    }

    /**
     * Writes two pictures, a sound and two data files in a folder of the format.
     *
     * @param temp The folder.
     * @throws IOException If a file cannot be written.
     */
    private static void fill(Path temp) throws IOException
    {
        write(temp, "a.png", "a");
        write(temp, "sub/b.PNG", "b");
        write(temp, "c.ogg", "c");
        write(temp, "other.json", Kinds.TEXT);
        write(temp, "broken.json", "{\"format\": \"test.kinds\"");
    }

    /**
     * Test a value nothing names a file with: every file but the one without a format is offered.
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testUnknown(@TempDir Path temp) throws IOException
    {
        fill(temp);
        final InspectorModel model = Kinds.model(temp);

        assertEquals(List.of("a.png", "c.ogg", Kinds.FILE, "other.json", "sub/b.PNG"), model.getResourceKeys(IMAGE));
        assertThrows(IllegalArgumentException.class, () -> model.getResourceKeys("image"));
    }

    /**
     * Test the kinds known by the file itself, then by another file of its format, opened or saved.
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testKinds(@TempDir Path temp) throws IOException
    {
        fill(temp);
        final List<String> pictures = List.of("a.png", "sub/b.PNG");
        final String named = Kinds.TEXT.replace("\"radius\"", "\"image\": \"a.png\", \"radius\"");

        assertEquals(pictures, Kinds.model(temp, Kinds.registry(), named).getResourceKeys(IMAGE));
        write(temp, "other.json", named);
        final InspectorModel model = Kinds.model(temp);
        assertEquals(pictures, model.getResourceKeys(IMAGE));
        final Workspace workspace = Kinds.open(temp, Kinds.registry(), Kinds.FILE, Kinds.TEXT);
        workspace.open(Kinds.file(temp, "other.json"));
        assertEquals(pictures, new InspectorModel(workspace, Kinds.file(temp, Kinds.FILE)).getResourceKeys(IMAGE));
    }

    /**
     * Test a value that names data files: those of the same format, without the broken one.
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testFormat(@TempDir Path temp) throws IOException
    {
        fill(temp);
        final String named = Kinds.TEXT.replace("\"radius\"", "\"image\": \"other.json\", \"radius\"");

        assertEquals(List.of(Kinds.FILE, "other.json"),
                     Kinds.model(temp, Kinds.registry(), named).getResourceKeys(IMAGE));
    }

    /**
     * Test the pointers of elements and entries, and the texts they hold.
     *
     * @param temp The folder of the files.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testPlaces(@TempDir Path temp) throws IOException
    {
        final List<InspectorRow> rows = Kinds.model(temp).getRows();

        assertEquals(List.of("layers", KeyKinds.ANY, "name"),
                     KeyKinds.generalize(JsonPointer.parse("/layers/1/name"), rows));
        assertEquals(List.of("layers", KeyKinds.ANY), KeyKinds.generalize(JsonPointer.parse("/layers/-"), rows));
        assertEquals(List.of("weights", KeyKinds.ANY), KeyKinds.generalize(JsonPointer.parse("/weights/b"), rows));
        assertEquals(Set.of("x", "y"),
                     collect("{\"l\": [{\"n\": \"x\"}, {\"n\": \"y\"}, {\"n\": 1}]}", "l", KeyKinds.ANY, "n"));
        assertEquals(Set.of("x"), collect("{\"m\": {\"a\": \"x\", \"b\": 2}}", "m", KeyKinds.ANY));
        assertEquals(Set.of(), collect("{\"m\": 1}", "m", "a"));
    }

    /**
     * Test the folder of the keys.
     *
     * @param temp A folder.
     */
    @Test
    void testRoot(@TempDir Path temp)
    {
        assertEquals(temp, KeyKinds.getRoot(temp.resolve("a/b.json").toFile(), "a/b.json"));
        assertNull(KeyKinds.getRoot(new File("/b.json"), "a/a/b.json"));
    }
}
