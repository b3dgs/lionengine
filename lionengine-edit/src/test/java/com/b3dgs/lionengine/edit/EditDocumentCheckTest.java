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
package com.b3dgs.lionengine.edit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * Test the check of the format of an {@link EditDocument} (REQ-EDIT-007, ADR-0332 decision 3, ADR-0344): a group
 * refused by the check names the field and the parameter and changes nothing, and the check reads the new bytes
 * through the resources before the files of the game.
 */
final class EditDocumentCheckTest
{
    /** Name of the format of the documents. */
    private static final String FORMAT = "test.drag";
    /** Key of the document. */
    private static final ResourceKey KEY = new ResourceKey("data/dust.json");
    /** Key of another file of the game, which the check reads too. */
    private static final ResourceKey OTHER = new ResourceKey("data/other.json");
    /** Key of a file no resource has. */
    private static final ResourceKey MISSING = new ResourceKey("data/missing.json");
    /** Schema of the format. */
    private static final Schema SCHEMA = new Schema();
    /** The drag, zero or positive, as an engine reader declares it. */
    private static final Parameter<Double> DRAG = SCHEMA.real("drag")
                                                .description("Speed lost per second.")
                                                .min(0.0)
                                                .defaultValue(0.0);
    /** The file, as written by hand. */
    private static final String FILE = """
        {"format": "test.drag", "version": 1,
         "rate": 8, "drag": 4}
        """;
    /** Size limit of a read. */
    private static final int LIMIT = 1 << 16;
    /** Drag that makes the check read a missing file. */
    private static final long READ_MISSING = 7L;

    /** Bytes the check read under the key of the document, in order. */
    private final List<byte[]> read = new ArrayList<>();
    /** Roots the check was given, in order. */
    private final List<JsonValue> roots = new ArrayList<>();
    /** Resources of the game: an older content under the key of the document, and another file. */
    private final StreamProvider game = new StreamProvider();

    /**
     * Creates the test.
     */
    EditDocumentCheckTest()
    {
        super();
    }

    /**
     * The check of the format: reads the file through the resources, as a loader does, and its drag through its
     * parameter; reads the other file of the game too.
     *
     * @param root The root given.
     * @param resources The resources given.
     * @param key The key of the document.
     */
    private void check(JsonValue root, Resources resources, ResourceKey key)
    {
        roots.add(root);
        final byte[] bytes = resources.readBytes(key, LIMIT);
        read.add(bytes);
        resources.readBytes(OTHER, LIMIT);
        final JsonObject file = new JsonReader().read(bytes, key.path()).asObject();
        final double drag = DRAG.readDouble(new Configuration(file));
        if (Double.compare(drag, READ_MISSING) == 0)
        {
            resources.readBytes(MISSING, LIMIT);
        }
    }

    /**
     * Opens a document of the format.
     *
     * @param file The file.
     * @return The document.
     */
    private EditDocument open(String file)
    {
        game.register(KEY, () -> new ByteArrayInputStream(FILE.replace("4", "9").getBytes(StandardCharsets.UTF_8)));
        game.register(OTHER, () -> new ByteArrayInputStream(new byte[0]));
        return EditDocument.open(file.getBytes(StandardCharsets.UTF_8),
                                 KEY,
                                 new EditFormat(FORMAT, SCHEMA, this::check),
                                 new Resources(game));
    }

    /**
     * Applies a group that must be refused, and checks that the document did not change.
     *
     * @param document The document.
     * @param group The group.
     * @return The error.
     */
    private static RuntimeException refuse(EditDocument document, OperationGroup group)
    {
        final byte[] bytes = document.toBytes();
        final String hash = document.getHash();
        final JsonObject root = document.getRoot();
        final int revision = document.getRevision();

        final RuntimeException error = assertThrows(RuntimeException.class, () -> document.apply(group));

        assertArrayEquals(bytes, document.toBytes());
        assertEquals(hash, document.getHash());
        assertSame(root, document.getRoot());
        assertEquals(revision, document.getRevision());
        assertFalse(document.canUndo());
        return error;
    }

    /**
     * A group the check refuses names the field and the parameter, located in the new canonical bytes, and changes
     * neither the document, nor its revision, nor its hash.
     */
    @Test
    void testRefusedGroup()
    {
        final EditDocument document = open(FILE);
        final OperationGroup group = new OperationGroup(List.of(Operation.replace("/drag", -1L)));

        final DefinitionException error = (DefinitionException) refuse(document, group);

        assertEquals("Below the minimum 0.0: -1.0 (data/dust.json:5:11, $.drag, drag)", error.getMessage());
        assertEquals("$.drag", error.getPath());
        assertEquals("drag", error.getParameter());
    }

    /**
     * The check reads the new bytes under the key of the document, before the older content of the game, and the
     * other files from the game; it is given the root of the new content.
     */
    @Test
    void testNewBytesServedFirst()
    {
        final EditDocument document = open(FILE);

        document.apply(new OperationGroup(List.of(Operation.replace("/drag", 6L))));

        assertEquals(2, read.size());
        assertArrayEquals(FILE.getBytes(StandardCharsets.UTF_8), read.get(0));
        assertArrayEquals(document.toBytes(), read.get(1));
        assertEquals(6L, roots.get(1).asObject().get("drag").asLong());
        assertEquals(1, document.getRevision());
    }

    /**
     * A file the check refuses cannot be opened; the error is located in the file as given.
     */
    @Test
    void testOpenRefused()
    {
        final String file = FILE.replace("4", "-4");

        final DefinitionException error = assertThrows(DefinitionException.class, () -> open(file));

        assertEquals("$.drag", error.getPath());
        assertEquals("drag", error.getParameter());
        assertEquals(2, error.getLine());
    }

    /**
     * A check that cannot read a resource it needs refuses the group with the resource error, changing nothing.
     */
    @Test
    void testResourceError()
    {
        final EditDocument document = open(FILE);
        final OperationGroup group = new OperationGroup(List.of(Operation.replace("/drag", READ_MISSING)));

        final ResourceException error = (ResourceException) refuse(document, group);

        assertEquals(ResourceException.Reason.MISSING, error.getReason());
    }

    /**
     * The document gives the schema of its format; a format without schema gives none.
     */
    @Test
    void testSchema()
    {
        final EditDocument document = open(FILE);
        final EditFormat none = new EditFormat("t", null, this::check);

        assertSame(SCHEMA, document.getSchema());
        assertEquals(FORMAT, document.getFormat());
        assertNull(none.schema());
        assertEquals("t", none.name());
        assertThrows(IllegalArgumentException.class, () -> new EditFormat(null, SCHEMA, this::check));
        assertThrows(IllegalArgumentException.class, () -> new EditFormat(FORMAT, SCHEMA, null));
    }

    /**
     * The resources over a document serve its canonical bytes at the call under its key, the other files from the
     * resources given, and write nothing.
     */
    @Test
    void testOver()
    {
        final ResourceKey other = new ResourceKey("other.txt");
        final ResourceKey missing = new ResourceKey("missing.txt");
        final byte[] bytes =
        {
            1, 2
        };
        game.register(other, () -> new ByteArrayInputStream(bytes));
        final EditDocument document = open(FILE);
        final byte[] before = document.toBytes();

        final Resources resources = document.over(new Resources(game));

        assertArrayEquals(before, resources.readBytes(KEY, Integer.MAX_VALUE));
        assertArrayEquals(bytes, resources.readBytes(other, Integer.MAX_VALUE));
        assertTrue(resources.exists(KEY));
        assertTrue(resources.exists(other));
        assertFalse(resources.exists(missing));
        assertThrows(ResourceException.class, () -> resources.open(missing));
        assertFalse(resources.isWritable());
        assertThrows(IllegalStateException.class, () -> resources.openWrite(KEY));
        assertThrows(IllegalArgumentException.class, () -> document.over(null));
    }
}
