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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the recorded group, the inverse, undo and redo of {@link EditDocument} (REQ-EDIT-007, ADR-0332 decision 4,
 * ADR-0344): the inverse of each operation gives the same canonical bytes back, the recorded tests, the stacks, the
 * merging of slider groups, the history limit and a refused undo or redo.
 */
final class UndoRedoTest
{
    /** Key of the documents. */
    private static final ResourceKey KEY = new ResourceKey("data/doc.json");
    /** The document the groups apply to, with apostrophes for quotes. */
    private static final String BASE = "{'format': 't', 'version': 1, 'a': 1, 'b': {'x': 1, 'y': 2, 'z': 3},"
                                       + " 'c': [10, 20, 30], 'd': [1], 'e': 's', 'g': {'k': 1, 'm~/n': 2}}";
    /** Member of the slider of the merging tests. */
    private static final String MEMBER = "a";

    /**
     * Creates the test.
     */
    UndoRedoTest()
    {
        super();
    }

    /**
     * Opens a document of {@link #BASE} whose check refuses a value of {@code a} out of a range.
     *
     * @param range The accepted range of {@code a}, {@code [min, max]}, read at each check.
     * @return The document.
     */
    private static EditDocument open(long[] range)
    {
        final EditFormat format = new EditFormat("t", null, (root, resources, key) ->
        {
            final JsonValue value = root.asObject().get(MEMBER);
            final boolean integer = value != null && value.getKind() == JsonValue.Kind.LONG;
            if (integer && (value.asLong() < range[0] || value.asLong() > range[1]))
            {
                throw new Configuration(root.asObject()).createError(MEMBER, "Out of range: " + value.asLong());
            }
        });
        return EditDocument.open(EditTesting.quote(BASE).getBytes(StandardCharsets.UTF_8),
                                 KEY,
                                 format,
                                 new Resources());
    }

    /**
     * Opens a document of {@link #BASE} whose check accepts every value of {@code a}.
     *
     * @return The document.
     */
    private static EditDocument open()
    {
        return open(new long[]
        {
            Long.MIN_VALUE, Long.MAX_VALUE
        });
    }

    /**
     * Returns the replace of the slider, with the test of its value, as a front-end sends it.
     *
     * @param from The value before.
     * @param to The value after.
     * @return The group.
     */
    private static OperationGroup slide(long from, long to)
    {
        return EditTesting.group("[{'op': 'test', 'path': '/a', 'value': " + from + "}, {'op': 'replace', 'path': '/a',"
                                 + " 'value': " + to + "}]");
    }

    /**
     * The groups whose inverse is checked: each operation, its cases and a group of several.
     *
     * @return The names and the groups.
     */
    static Stream<Arguments> groups()
    {
        return Stream.of(Arguments.of("add a new member", "[{'op': 'add', 'path': '/n', 'value': 5}]"),
                         Arguments.of("add over a member", "[{'op': 'add', 'path': '/b/y', 'value': 9}]"),
                         Arguments.of("add an element", "[{'op': 'add', 'path': '/c/1', 'value': 15}]"),
                         Arguments.of("add at the end", "[{'op': 'add', 'path': '/c/-', 'value': 40}]"),
                         Arguments.of("remove a member", "[{'op': 'remove', 'path': '/b/x'}]"),
                         Arguments.of("remove a root member", "[{'op': 'remove', 'path': '/a'}]"),
                         Arguments.of("remove before an escaped name", "[{'op': 'remove', 'path': '/g/k'}]"),
                         Arguments.of("remove an element", "[{'op': 'remove', 'path': '/c/0'}]"),
                         Arguments.of("replace", "[{'op': 'replace', 'path': '/b/z', 'value': {'k': [1]}}]"),
                         Arguments.of("move to a new member", "[{'op': 'move', 'from': '/b/x', 'path': '/b/w'}]"),
                         Arguments.of("move over a member", "[{'op': 'move', 'from': '/b/x', 'path': '/b/z'}]"),
                         Arguments.of("move over a member elsewhere", "[{'op': 'move', 'from': '/a', 'path': '/e'}]"),
                         Arguments.of("move to the end", "[{'op': 'move', 'from': '/c/0', 'path': '/c/-'}]"),
                         Arguments.of("move back in an array", "[{'op': 'move', 'from': '/c/2', 'path': '/c/0'}]"),
                         Arguments.of("move between arrays", "[{'op': 'move', 'from': '/c/2', 'path': '/d/0'}]"),
                         Arguments.of("move into a later member", "[{'op': 'move', 'from': '/a', 'path': '/b/q'}]"),
                         Arguments.of("copy to a new member", "[{'op': 'copy', 'from': '/b', 'path': '/f'}]"),
                         Arguments.of("copy over a member", "[{'op': 'copy', 'from': '/a', 'path': '/e'}]"),
                         Arguments.of("copy into an array", "[{'op': 'copy', 'from': '/d', 'path': '/c/1'}]"),
                         Arguments.of("several",
                                      "[{'op': 'add', 'path': '/n', 'value': 1}, {'op': 'remove', 'path': '/b/y'},"
                                              + " {'op': 'move', 'from': '/c/0', 'path': '/d/-'},"
                                              + " {'op': 'replace', 'path': '/a', 'value': 'two'},"
                                              + " {'op': 'test', 'path': '/a', 'value': 'two'},"
                                              + " {'op': 'copy', 'from': '/d', 'path': '/c/1'},"
                                              + " {'op': 'move', 'from': '/b/x', 'path': '/b/z'}]"));
    }

    /**
     * Applying a group then undoing it gives the same canonical bytes; redo gives the changed bytes again.
     *
     * @param name The name of the case.
     * @param patch The group.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("groups")
    void testInverse(String name, String patch)
    {
        final EditDocument document = open();
        final byte[] base = document.toBytes();
        final String hash = document.getHash();

        document.apply(EditTesting.group(patch));
        final byte[] changed = document.toBytes();
        assertNotEquals(hash, document.getHash(), name);
        assertTrue(document.canUndo(), name);
        assertFalse(document.canRedo(), name);

        document.undo();
        assertArrayEquals(base, document.toBytes(), name);
        assertEquals(hash, document.getHash(), name);
        assertFalse(document.canUndo(), name);
        assertTrue(document.canRedo(), name);

        document.redo();
        assertArrayEquals(changed, document.toBytes(), name);
        document.undo();
        assertArrayEquals(base, document.toBytes(), name);
        assertEquals(4, document.getRevision(), name);
    }

    /**
     * Writes a group from its operations.
     *
     * @param operations The operations, with apostrophes for quotes.
     * @return The JSON Patch document.
     */
    private static String patch(String... operations)
    {
        return "[" + String.join(", ", operations) + "]";
    }

    /**
     * The groups and their recorded form.
     *
     * @return The groups and the recorded groups.
     */
    static Stream<Arguments> recorded()
    {
        final String testA1 = "{'op': 'test', 'path': '/a', 'value': 1}";
        final String testA2 = "{'op': 'test', 'path': '/a', 'value': 2}";
        final String replaceA2 = "{'op': 'replace', 'path': '/a', 'value': 2}";
        final String replaceA3 = "{'op': 'replace', 'path': '/a', 'value': 3}";
        final String testE = "{'op': 'test', 'path': '/e', 'value': 's'}";
        final String addN = "{'op': 'add', 'path': '/n', 'value': 1}";
        final String removeX = "{'op': 'remove', 'path': '/b/x'}";
        final String move = "{'op': 'move', 'from': '/c/0', 'path': '/c/-'}";
        final String copy = "{'op': 'copy', 'from': '/b', 'path': '/m'}";
        return Stream.of(Arguments.of(patch(replaceA2), patch(testA1, replaceA2)),
                         Arguments.of(patch(testA1, replaceA2), patch(testA1, replaceA2)),
                         Arguments.of(patch(testA1, testE, replaceA2), patch(testA1, testE, replaceA2)),
                         Arguments.of(patch(replaceA2, replaceA3), patch(testA1, replaceA2, testA2, replaceA3)),
                         Arguments.of(patch(testA1, addN, replaceA2), patch(testA1, addN, testA1, replaceA2)),
                         Arguments.of(patch(removeX),
                                      patch("{'op': 'test', 'path': '/b/x', 'value': 1}", removeX)),
                         Arguments.of(patch(move), patch("{'op': 'test', 'path': '/c/0', 'value': 10}", move)),
                         Arguments.of(patch(addN, copy), patch(addN, copy)));
    }

    /**
     * A test of the current value is inserted before each replace, remove and move the tests right before it do not
     * already make; the recorded group applied again on the same base is recorded as itself.
     *
     * @param patch The group.
     * @param expected The recorded group.
     */
    @ParameterizedTest
    @MethodSource("recorded")
    void testRecorded(String patch, String expected)
    {
        final OperationGroup recorded = open().apply(EditTesting.group(patch));

        assertEquals(EditTesting.text(EditTesting.group(expected)), EditTesting.text(recorded));
        assertEquals(EditTesting.text(recorded), EditTesting.text(open().apply(recorded)));
    }

    /**
     * Undo and redo return the groups they applied, as recorded: the inverse of a move is a move back from the index
     * where the element was inserted; the inverse of the removal of a member puts the members after it back after it.
     */
    @Test
    void testUndoRedoGroups()
    {
        final EditDocument document = open();
        final OperationGroup move = EditTesting.group("[{'op': 'move', 'from': '/c/0', 'path': '/c/-'}]");
        final OperationGroup recorded = document.apply(move);

        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'test', 'path': '/c/2', 'value': 10},"
                                                        + " {'op': 'move', 'from': '/c/2', 'path': '/c/0'}]")),
                     EditTesting.text(document.undo()));
        assertEquals(EditTesting.text(recorded), EditTesting.text(document.redo()));

        document.apply(EditTesting.group("[{'op': 'remove', 'path': '/b/x'}]"));
        assertEquals(EditTesting.text(EditTesting.group("[{'op': 'add', 'path': '/b/x', 'value': 1},"
                                                        + " {'op': 'test', 'path': '/b/y', 'value': 2},"
                                                        + " {'op': 'remove', 'path': '/b/y'},"
                                                        + " {'op': 'add', 'path': '/b/y', 'value': 2},"
                                                        + " {'op': 'test', 'path': '/b/z', 'value': 3},"
                                                        + " {'op': 'remove', 'path': '/b/z'},"
                                                        + " {'op': 'add', 'path': '/b/z', 'value': 3}]")),
                     EditTesting.text(document.undo()));
    }

    /**
     * A new group empties the redo stack; undo and redo each add one to the revision.
     */
    @Test
    void testNewGroupEmptiesRedo()
    {
        final EditDocument document = open();
        document.apply(slide(1L, 2L));
        document.apply(slide(2L, 3L));
        document.undo();
        assertTrue(document.canRedo());
        assertEquals(3, document.getRevision());

        document.apply(slide(2L, 4L));

        assertFalse(document.canRedo());
        assertEquals(4, document.getRevision());
        assertThrows(IllegalStateException.class, document::redo);
        document.undo();
        document.undo();
        assertEquals(1L, document.getRoot().get(MEMBER).asLong());
        assertFalse(document.canUndo());
        assertThrows(IllegalStateException.class, document::undo);
    }

    /**
     * A group that changes nothing (only tests, or a move to its own path) leaves both stacks unchanged.
     */
    @Test
    void testGroupChangingNothing()
    {
        final EditDocument document = open();
        document.apply(slide(1L, 2L));
        document.undo();

        document.apply(EditTesting.group("[{'op': 'test', 'path': '/a', 'value': 1}]"));
        document.apply(EditTesting.group("[{'op': 'move', 'from': '/a', 'path': '/a'}]"));

        assertTrue(document.canRedo());
        assertFalse(document.canUndo());
        assertEquals(4, document.getRevision());
    }

    /**
     * The step of a long drag holds one group of the length of one change, the first tests with the last values
     * (ADR-0468).
     */
    @Test
    void testMergedStepLength()
    {
        final EditDocument document = open();
        for (long value = 1L; value < 100L; value++)
        {
            document.apply(slide(value, value + 1L), true);
        }
        document.undo();

        final OperationGroup redone = document.redo();

        assertEquals(EditTesting.text(slide(1L, 100L)), EditTesting.text(redone));
        assertEquals(100L, document.getRoot().get(MEMBER).asLong());
    }

    /**
     * Merged groups that test a value they replaced, or replace a value inside another one they replace, keep every
     * operation, and their redo gives the same content.
     */
    @Test
    void testMergeDependent()
    {
        final EditDocument document = open();
        document.apply(EditTesting.group("[{'op': 'add', 'path': '/m', 'value': {'x': 0}}]"));
        document.apply(EditTesting.group("[{'op': 'replace', 'path': '/m', 'value': {'x': 1}},"
                                         + " {'op': 'test', 'path': '/m/x', 'value': 1},"
                                         + " {'op': 'replace', 'path': '/m/x', 'value': 2}]"),
                       true);
        document.apply(EditTesting.group("[{'op': 'replace', 'path': '/m', 'value': {'x': 5}},"
                                         + " {'op': 'test', 'path': '/m/x', 'value': 5},"
                                         + " {'op': 'replace', 'path': '/m/x', 'value': 6}]"),
                       true);
        final byte[] changed = document.toBytes();

        document.undo();
        assertEquals(0L, document.getRoot().get("m").asObject().get("x").asLong());
        document.redo();
        assertArrayEquals(changed, document.toBytes());
    }

    /**
     * Slider groups applied with merge become one undo step, whose redo applies them all again.
     */
    @Test
    void testMerge()
    {
        final EditDocument document = open();
        final byte[] base = document.toBytes();
        document.apply(slide(1L, 2L), true);
        document.apply(slide(2L, 3L), true);
        document.apply(slide(3L, 4L), true);
        final byte[] dragged = document.toBytes();

        document.undo();

        assertArrayEquals(base, document.toBytes());
        assertFalse(document.canUndo());
        document.redo();
        assertArrayEquals(dragged, document.toBytes());
        assertEquals(5, document.getRevision());
    }

    /**
     * Groups are not merged without merge, after an undo, or when they do not replace exactly the same pointers.
     */
    @Test
    void testNoMerge()
    {
        final EditDocument document = open();
        document.apply(slide(1L, 2L));
        document.apply(slide(2L, 3L));
        document.undo();
        document.apply(slide(2L, 4L), true);
        document.apply(slide(4L, 5L));
        document.apply(EditTesting.group("[{'op': 'replace', 'path': '/e', 'value': 't'}]"), true);
        document.apply(EditTesting.group("[{'op': 'replace', 'path': '/e', 'value': 'u'},"
                                         + " {'op': 'add', 'path': '/n', 'value': 1}]"),
                       true);
        document.apply(EditTesting.group("[{'op': 'add', 'path': '/o', 'value': 1}]"), true);
        document.apply(EditTesting.group("[{'op': 'add', 'path': '/p', 'value': 1}]"), true);

        int steps = 0;
        while (document.canUndo())
        {
            document.undo();
            steps++;
        }
        assertEquals(7, steps);
        assertEquals(1L, document.getRoot().get(MEMBER).asLong());
    }

    /**
     * The undo stack holds at most its limit, 256 by default; the oldest groups are dropped.
     */
    @Test
    void testLimit()
    {
        final EditDocument document = open();
        assertEquals(256, EditDocument.DEFAULT_HISTORY_LIMIT);

        document.setHistoryLimit(2);
        document.apply(slide(1L, 2L));
        document.apply(slide(2L, 3L));
        document.apply(slide(3L, 4L));
        document.undo();
        document.undo();

        assertFalse(document.canUndo());
        assertEquals(2L, document.getRoot().get(MEMBER).asLong());

        document.redo();
        document.redo();
        document.setHistoryLimit(1);
        document.undo();
        assertFalse(document.canUndo());
        assertEquals(3L, document.getRoot().get(MEMBER).asLong());
        assertThrows(IllegalArgumentException.class, () -> document.setHistoryLimit(0));
    }

    /**
     * An undo or a redo refused by a check that changed in between leaves both stacks and the document unchanged.
     */
    @Test
    void testRefusedUndoRedo()
    {
        final long[] range =
        {
            0L, 100L
        };
        final EditDocument document = open(range);
        document.apply(slide(1L, 50L));
        final byte[] changed = document.toBytes();
        range[0] = 20L;

        final DefinitionException undo = assertThrows(DefinitionException.class, document::undo);

        assertEquals("Out of range: 1 (data/doc.json:4:8, $.a, a)", undo.getMessage());
        assertArrayEquals(changed, document.toBytes());
        assertEquals(1, document.getRevision());
        assertTrue(document.canUndo());
        assertFalse(document.canRedo());

        range[0] = 0L;
        document.undo();
        range[1] = 20L;

        assertThrows(DefinitionException.class, document::redo);
        assertEquals(1L, document.getRoot().get(MEMBER).asLong());
        assertEquals(2, document.getRevision());
        assertTrue(document.canRedo());
        assertFalse(document.canUndo());
    }
}
