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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test {@link EditDocument} (REQ-EDIT-007, REQ-EDIT-001): each operation and each error of RFC 6902 with the examples
 * of its appendix A, the pointers of RFC 6901, the subset refusals, the member order, the kind of numbers, the
 * revision, the hash and the canonical bytes.
 */
final class EditDocumentTest
{
    /** Key of the documents. */
    private static final ResourceKey KEY = new ResourceKey("data/doc.json");
    /** Format of the documents. */
    private static final String FORMAT = "t";
    /** Edit format of the documents, whose check accepts everything. */
    private static final EditFormat EDIT_FORMAT = new EditFormat(FORMAT, null, (root, resources, key) ->
    {
        // Accepts every content: this test checks the rules of the operations only.
    });
    /** Resources of the documents, empty. */
    private static final Resources RESOURCES = new Resources();
    /** Header of the documents, quotes written as apostrophes. */
    private static final String HEADER = "'format': 't', 'version': 1";
    /** Start of a document without other member, quotes written as apostrophes. */
    private static final String EMPTY = "{" + HEADER + "}";
    /** Hash of the canonical bytes of {@link #EMPTY}, computed apart. */
    private static final String EMPTY_HASH = "sha-256:3b9691174b8e87fb32217b7291643a5a112fea979fe4577e319f58ab65960076";
    /** Location of the operation errors, without line and column. */
    private static final String LOCATION = " (data/doc.json:0:0, ";

    /**
     * Creates the test.
     */
    EditDocumentTest()
    {
        super();
    }

    /**
     * Writes JSON with apostrophes for quotes, for readability.
     *
     * @param json The text, with apostrophes.
     * @return The text, with quotes.
     */
    private static String quote(String json)
    {
        return EditTesting.quote(json);
    }

    /**
     * Wraps members after the header of the documents.
     *
     * @param members The members, with apostrophes for quotes, empty for none.
     * @return The document, with quotes.
     */
    private static String document(String members)
    {
        final String text;
        if (members.isEmpty())
        {
            text = EMPTY;
        }
        else
        {
            text = "{" + HEADER + ", " + members + "}";
        }
        return quote(text);
    }

    /**
     * Opens a document.
     *
     * @param json The document, with quotes.
     * @return The document.
     */
    private static EditDocument open(String json)
    {
        return EditDocument.open(json.getBytes(StandardCharsets.UTF_8), KEY, EDIT_FORMAT, RESOURCES);
    }

    /**
     * Reads a group from a JSON Patch document.
     *
     * @param patch The array of operations, with apostrophes for quotes.
     * @return The group.
     */
    private static OperationGroup group(String patch)
    {
        return EditTesting.group(patch);
    }

    /**
     * Returns the canonical text of a document.
     *
     * @param document The document.
     * @return Its canonical bytes as text.
     */
    private static String text(EditDocument document)
    {
        return EditTesting.text(document);
    }

    /**
     * Returns the canonical text of the members of a document.
     *
     * @param members The members, with apostrophes for quotes.
     * @return The canonical text.
     */
    private static String canonical(String members)
    {
        return text(open(document(members)));
    }

    /**
     * Applies a group that must be refused, and checks that the document did not change.
     *
     * @param document The document.
     * @param group The group.
     * @return The error.
     */
    private static DefinitionException refuse(EditDocument document, OperationGroup group)
    {
        final byte[] bytes = document.toBytes();
        final String hash = document.getHash();
        final JsonObject root = document.getRoot();
        final int revision = document.getRevision();

        final DefinitionException error = assertThrows(DefinitionException.class, () -> document.apply(group));

        assertArrayEquals(bytes, document.toBytes());
        assertEquals(hash, document.getHash());
        assertSame(root, document.getRoot());
        assertEquals(revision, document.getRevision());
        return error;
    }

    /**
     * The examples of RFC 6902 appendix A that apply, the document members, the patch and the members expected.
     *
     * @return The examples.
     */
    static Stream<Arguments> appendix()
    {
        return Stream.of(Arguments.of("A.1", "'foo': 'bar'", "[{'op': 'add', 'path': '/baz', 'value': 'qux'}]",
                                      "'foo': 'bar', 'baz': 'qux'"),
                         Arguments.of("A.2", "'foo': ['bar', 'baz']",
                                      "[{'op': 'add', 'path': '/foo/1', 'value': 'qux'}]",
                                      "'foo': ['bar', 'qux', 'baz']"),
                         Arguments.of("A.3", "'baz': 'qux', 'foo': 'bar'", "[{'op': 'remove', 'path': '/baz'}]",
                                      "'foo': 'bar'"),
                         Arguments.of("A.4", "'foo': ['bar', 'qux', 'baz']", "[{'op': 'remove', 'path': '/foo/1'}]",
                                      "'foo': ['bar', 'baz']"),
                         Arguments.of("A.5", "'baz': 'qux', 'foo': 'bar'",
                                      "[{'op': 'replace', 'path': '/baz', 'value': 'boo'}]",
                                      "'baz': 'boo', 'foo': 'bar'"),
                         Arguments.of("A.6", "'foo': {'bar': 'baz', 'waldo': 'fred'}, 'qux': {'corge': 'grault'}",
                                      "[{'op': 'move', 'from': '/foo/waldo', 'path': '/qux/thud'}]",
                                      "'foo': {'bar': 'baz'}, 'qux': {'corge': 'grault', 'thud': 'fred'}"),
                         Arguments.of("A.7", "'foo': ['all', 'grass', 'cows', 'eat']",
                                      "[{'op': 'move', 'from': '/foo/1', 'path': '/foo/3'}]",
                                      "'foo': ['all', 'cows', 'eat', 'grass']"),
                         Arguments.of("A.8", "'baz': 'qux', 'foo': ['a', 2, 'c']",
                                      "[{'op': 'test', 'path': '/baz', 'value': 'qux'},"
                                                                                + " {'op': 'test', 'path': '/foo/1',"
                                                                                + " 'value': 2}]",
                                      "'baz': 'qux', 'foo': ['a', 2, 'c']"),
                         Arguments.of("A.10", "'foo': 'bar'",
                                      "[{'op': 'add', 'path': '/child', 'value': {'grandchild': {}}}]",
                                      "'foo': 'bar', 'child': {'grandchild': {}}"),
                         Arguments.of("A.11", "'foo': 'bar'",
                                      "[{'op': 'add', 'path': '/baz', 'value': 'qux', 'xyz': 123}]",
                                      "'foo': 'bar', 'baz': 'qux'"),
                         Arguments.of("A.14", "'/': 9, '~1': 10", "[{'op': 'test', 'path': '/~01', 'value': 10}]",
                                      "'/': 9, '~1': 10"),
                         Arguments.of("A.16", "'foo': ['bar']",
                                      "[{'op': 'add', 'path': '/foo/-', 'value': ['abc', 'def']}]",
                                      "'foo': ['bar', ['abc', 'def']]"));
    }

    /**
     * Each example of RFC 6902 appendix A gives the expected document, its members in the order of the writer.
     *
     * @param name The name of the example.
     * @param members The members of the document.
     * @param patch The patch.
     * @param expected The members expected.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("appendix")
    void testAppendix(String name, String members, String patch, String expected)
    {
        final EditDocument document = open(document(members));

        document.apply(group(patch));

        assertEquals(canonical(expected), text(document), name);
        assertEquals(1, document.getRevision(), name);
    }

    /**
     * The error examples of RFC 6902 appendix A: each refused, naming the operation, the rule and the path, and
     * changing nothing.
     *
     * @return The examples: the document members, the patch, the expected message.
     */
    static Stream<Arguments> appendixErrors()
    {
        return Stream.of(Arguments.of("'baz': 'qux'", "[{'op': 'test', 'path': '/baz', 'value': 'bar'}]",
                                      "Operation 0 (test): the value differs" + LOCATION + "$.baz)"),
                         Arguments.of("'foo': 'bar'", "[{'op': 'add', 'path': '/baz/bat', 'value': 'qux'}]",
                                      "Operation 0 (add): no member baz" + LOCATION + "$.baz.bat)"),
                         Arguments.of("'/': 9, '~1': 10", "[{'op': 'test', 'path': '/~01', 'value': '10'}]",
                                      "Operation 0 (test): the value differs" + LOCATION + "$['~1'])"));
    }

    /**
     * The error examples of RFC 6902 appendix A (A.9, A.12, A.15) are refused and change nothing.
     *
     * @param members The members of the document.
     * @param patch The patch.
     * @param message The expected message.
     */
    @ParameterizedTest
    @MethodSource("appendixErrors")
    void testAppendixErrors(String members, String patch, String message)
    {
        final DefinitionException error = refuse(open(document(members)), group(patch));

        assertEquals(message, error.getMessage());
        assertEquals("data/doc.json", error.getSource());
        assertEquals(DefinitionException.UNKNOWN, error.getLine());
        assertEquals(DefinitionException.UNKNOWN, error.getColumn());
    }

    /**
     * A patch document with an operation of two {@code op} members is not valid JSON for the strict reader
     * (RFC 6902 appendix A.13).
     */
    @Test
    void testInvalidPatchDocument()
    {
        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> group("[{'op': 'add', 'path': '/baz', 'value': 'qux',"
                                                                   + " 'op': 'remove'}]"));

        assertTrue(error.getMessage().startsWith("Duplicate key"), error.getMessage());
    }

    /**
     * Every pointer of the examples of RFC 6901 section 5 names its value.
     */
    @Test
    void testPointerExamples()
    {
        final String members = "'foo': ['bar', 'baz'], '': 0, 'a/b': 1, 'c%d': 2, 'e^f': 3, 'g|h': 4,"
                               + " 'i\\\\j': 5, 'k\\'l': 6, ' ': 7, 'm~n': 8";
        final EditDocument document = open(document(members));
        final String before = text(document);

        document.apply(group("[{'op': 'test', 'path': '/foo', 'value': ['bar', 'baz']},"
                             + " {'op': 'test', 'path': '/foo/0', 'value': 'bar'},"
                             + " {'op': 'test', 'path': '/', 'value': 0},"
                             + " {'op': 'test', 'path': '/a~1b', 'value': 1},"
                             + " {'op': 'test', 'path': '/c%d', 'value': 2},"
                             + " {'op': 'test', 'path': '/e^f', 'value': 3},"
                             + " {'op': 'test', 'path': '/g|h', 'value': 4},"
                             + " {'op': 'test', 'path': '/i\\\\j', 'value': 5},"
                             + " {'op': 'test', 'path': '/k\\'l', 'value': 6},"
                             + " {'op': 'test', 'path': '/ ', 'value': 7},"
                             + " {'op': 'test', 'path': '/m~0n', 'value': 8}]"));

        assertEquals(before, text(document));
        assertEquals(1, document.getRevision());
    }

    /**
     * The errors of the operations: the rule, and the JSON path of the pointer that failed, an index where the value
     * is an array and a member where it is an object.
     *
     * @return The cases: the patch and the expected message, on the document {@code a: [1, 2], s: 'x', o: {p: 1},
     *         m: {'3': 1}}.
     */
    static Stream<Arguments> operationErrors()
    {
        return Stream.of(Arguments.of("[{'op': 'remove', 'path': '/missing'}]",
                                      "Operation 0 (remove): no member missing" + LOCATION + "$.missing)"),
                         Arguments.of("[{'op': 'replace', 'path': '/a/5', 'value': 0}]",
                                      "Operation 0 (replace): no element 5" + LOCATION + "$.a[5])"),
                         Arguments.of("[{'op': 'add', 'path': '/a/3', 'value': 0}]",
                                      "Operation 0 (add): no element 3" + LOCATION + "$.a[3])"),
                         Arguments.of("[{'op': 'add', 'path': '/a/01', 'value': 0}]",
                                      "Operation 0 (add): not an array index: 01" + LOCATION + "$.a[01])"),
                         Arguments.of("[{'op': 'remove', 'path': '/a/x'}]",
                                      "Operation 0 (remove): not an array index: x" + LOCATION + "$.a[x])"),
                         Arguments.of("[{'op': 'remove', 'path': '/a/-'}]",
                                      "Operation 0 (remove): no element -" + LOCATION + "$.a[-])"),
                         Arguments.of("[{'op': 'test', 'path': '/a/-', 'value': 1}]",
                                      "Operation 0 (test): no element -" + LOCATION + "$.a[-])"),
                         Arguments.of("[{'op': 'add', 'path': '/s/x', 'value': 0}]",
                                      "Operation 0 (add): the parent is not an object or an array" + LOCATION
                                                                                         + "$.s.x)"),
                         Arguments.of("[{'op': 'move', 'from': '/o', 'path': '/o/q'}]",
                                      "Operation 0 (move): a value cannot move into itself" + LOCATION + "$.o)"),
                         Arguments.of("[{'op': 'move', 'from': '/z', 'path': '/y'}]",
                                      "Operation 0 (move): no member z" + LOCATION + "$.z)"),
                         Arguments.of("[{'op': 'copy', 'from': '/missing', 'path': '/b'}]",
                                      "Operation 0 (copy): no member missing" + LOCATION + "$.missing)"),
                         Arguments.of("[{'op': 'copy', 'from': '/o', 'path': '/x/y'}]",
                                      "Operation 0 (copy): no member x" + LOCATION + "$.x.y)"),
                         Arguments.of("[{'op': 'test', 'path': '/m/4', 'value': 1}]",
                                      "Operation 0 (test): no member 4" + LOCATION + "$.m['4'])"),
                         Arguments.of("[{'op': 'replace', 'path': '/x/y/z', 'value': 1}]",
                                      "Operation 0 (replace): no member x" + LOCATION + "$.x.y.z)"),
                         Arguments.of("[{'op': 'test', 'path': '/o/p', 'value': 1}, {'op': 'remove', 'path': '/a/0'},"
                                      + " {'op': 'replace', 'path': '/o/maxSped', 'value': 2}]",
                                      "Operation 2 (replace): no member maxSped" + LOCATION + "$.o.maxSped)"));
    }

    /**
     * Each error of an operation refuses the whole group, names the operation by its index and the rule, and changes
     * nothing, the operations before it included.
     *
     * @param patch The patch.
     * @param message The expected message.
     */
    @ParameterizedTest
    @MethodSource("operationErrors")
    void testOperationErrors(String patch, String message)
    {
        final EditDocument document = open(document("'a': [1, 2], 's': 'x', 'o': {'p': 1}, 'm': {'3': 1}"));

        assertEquals(message, refuse(document, group(patch)).getMessage());
    }

    /**
     * The subset: no operation but {@code test} on the root pointer, and none that changes, removes or moves the
     * {@code format} member.
     *
     * @return The refused patches and their messages, on the document {@code a: 1}.
     */
    static Stream<Arguments> subset()
    {
        final String root = "only test may use the root pointer" + LOCATION + "$)";
        final String format = "the format member cannot change" + LOCATION + "$.format)";
        return Stream.of(Arguments.of("[{'op': 'replace', 'path': '', 'value': {}}]", "Operation 0 (replace): " + root),
                         Arguments.of("[{'op': 'add', 'path': '', 'value': {}}]", "Operation 0 (add): " + root),
                         Arguments.of("[{'op': 'remove', 'path': ''}]", "Operation 0 (remove): " + root),
                         Arguments.of("[{'op': 'move', 'from': '', 'path': '/b'}]", "Operation 0 (move): " + root),
                         Arguments.of("[{'op': 'copy', 'from': '', 'path': '/b'}]", "Operation 0 (copy): " + root),
                         Arguments.of("[{'op': 'remove', 'path': '/format'}]", "Operation 0 (remove): " + format),
                         Arguments.of("[{'op': 'replace', 'path': '/format', 'value': 'u'}]",
                                      "Operation 0 (replace): " + format),
                         Arguments.of("[{'op': 'add', 'path': '/format', 'value': 't'}]",
                                      "Operation 0 (add): " + format),
                         Arguments.of("[{'op': 'move', 'from': '/format', 'path': '/b'}]",
                                      "Operation 0 (move): " + format),
                         Arguments.of("[{'op': 'move', 'from': '/a', 'path': '/format'}]",
                                      "Operation 0 (move): " + format),
                         Arguments.of("[{'op': 'copy', 'from': '/a', 'path': '/format'}]",
                                      "Operation 0 (copy): " + format));
    }

    /**
     * The subset refusals change nothing.
     *
     * @param patch The patch.
     * @param message The expected message.
     */
    @ParameterizedTest
    @MethodSource("subset")
    void testSubset(String patch, String message)
    {
        assertEquals(message, refuse(open(document("'a': 1")), group(patch)).getMessage());
    }

    /**
     * The subset allows a test of the root and of the format, and a copy of the format.
     */
    @Test
    void testSubsetAllowed()
    {
        final EditDocument document = open(document("'a': 1"));

        document.apply(group("[{'op': 'test', 'path': '', 'value': {'version': 1, 'a': 1.0, 'format': 't'}},"
                             + " {'op': 'test', 'path': '/format', 'value': 't'},"
                             + " {'op': 'copy', 'from': '/format', 'path': '/b'}]"));

        assertEquals(canonical("'a': 1, 'b': 't'"), text(document));
    }

    /**
     * Member order: a new member is appended, a member set again keeps its place, a member moved or copied into an
     * object is new there; the other members never move.
     */
    @Test
    void testMemberOrder()
    {
        final EditDocument document = open(document("'a': 1, 'b': {'x': 1, 'y': 2}, 'c': 3, 'd': 4"));

        document.apply(group("[{'op': 'add', 'path': '/e', 'value': 5}, {'op': 'add', 'path': '/a', 'value': 0},"
                             + " {'op': 'replace', 'path': '/c', 'value': 30},"
                             + " {'op': 'move', 'from': '/b/x', 'path': '/b/z'},"
                             + " {'op': 'copy', 'from': '/d', 'path': '/b/w'}, {'op': 'remove', 'path': '/d'},"
                             + " {'op': 'move', 'from': '/a', 'path': '/a'}]"));

        assertEquals("""
            {
              "format": "t",
              "version": 1,
              "a": 0,
              "b": {
                "y": 2,
                "z": 1,
                "w": 4
              },
              "c": 30,
              "e": 5
            }
            """, text(document));
    }

    /**
     * Numbers keep their kind: an integer stays an integer, a real number a real number, written as the writer
     * writes it; a value set by an operation keeps the kind it was given.
     */
    @Test
    void testNumberKinds()
    {
        final EditDocument document = open(quote("{'format': 't', 'version': 1, 'i': 2, 'r': 1.50, 'e': 1e3,"
                                                 + " 'z': -0.0, 'big': 9007199254740993}"));

        document.apply(new OperationGroup(List.of(Operation.add("/one", 1.0),
                                                  Operation.add("/two", 2L),
                                                  Operation.replace("/i", 3L),
                                                  Operation.replace("/r", 2.0))));

        assertEquals("""
            {
              "format": "t",
              "version": 1,
              "i": 3,
              "r": 2.0,
              "e": 1000.0,
              "z": -0.0,
              "big": 9007199254740993,
              "one": 1.0,
              "two": 2
            }
            """, text(document));
    }

    /**
     * A test compares by kind and value: numbers by value whatever their kind, members whatever their order,
     * elements in order.
     *
     * @return The passing tests on the document of {@link #testTestEquality(String, boolean)}.
     */
    static Stream<Arguments> equality()
    {
        return Stream.of(Arguments.of("{'op': 'test', 'path': '/i', 'value': 1.0}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/r', 'value': 2}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/r', 'value': 2.5}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/z', 'value': 0.0}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/z', 'value': 0}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/h', 'value': 0.5}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/h', 'value': 1}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/big', 'value': 9007199254740992.0}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/i', 'value': 1e300}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/i', 'value': 1.5}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/i', 'value': '1'}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/i', 'value': 2}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/s', 'value': 'x'}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/s', 'value': 'y'}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/b', 'value': true}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/b', 'value': false}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/n', 'value': null}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/n', 'value': false}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/o', 'value': {'q': [1, 2], 'p': 1}}", Boolean.TRUE),
                         Arguments.of("{'op': 'test', 'path': '/o', 'value': {'p': 1}}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/o', 'value': {'p': 1, 'r': [1, 2]}}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/o', 'value': {'p': 1, 'q': [2, 1]}}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/o/q', 'value': [1, 2, 3]}", Boolean.FALSE),
                         Arguments.of("{'op': 'test', 'path': '/o/q', 'value': {}}", Boolean.FALSE));
    }

    /**
     * Each test passes or is refused as RFC 6902 section 4.6 compares the values.
     *
     * @param test The test operation.
     * @param passes Whether the test passes.
     */
    @ParameterizedTest
    @MethodSource("equality")
    void testTestEquality(String test, boolean passes)
    {
        final EditDocument document = open(document("'i': 1, 'r': 2.0, 'z': -0.0, 'h': 0.5, 'big': 9007199254740993,"
                                                    + " 's': 'x', 'b': true, 'n': null, 'o': {'p': 1, 'q': [1, 2]}"));
        final OperationGroup group = group("[" + test + "]");

        if (passes)
        {
            document.apply(group);
            assertEquals(1, document.getRevision());
        }
        else
        {
            assertTrue(refuse(document, group).getMessage().startsWith("Operation 0 (test): the value differs"));
        }
    }

    /**
     * The revision starts at 0 and grows by one at each group applied, not at a refused one; the hash is the SHA-256
     * of the canonical bytes; the root is read from the canonical bytes.
     */
    @Test
    void testRevisionAndHash()
    {
        final EditDocument document = open(quote(EMPTY));

        assertEquals(0, document.getRevision());
        assertEquals(EMPTY_HASH, document.getHash());

        final OperationGroup add = new OperationGroup(List.of(Operation.add("/a", 1L)), "add");
        final OperationGroup recorded = document.apply(add);
        assertEquals(1, recorded.size());
        assertSame(add.get(0), recorded.get(0));
        assertEquals("add", recorded.getLabel());
        assertEquals(1, document.getRevision());
        assertNotEquals(EMPTY_HASH, document.getHash());
        assertTrue(document.getHash().matches("sha-256:[0-9a-f]{64}"), document.getHash());
        assertEquals(4, document.getRoot().get("a").getLine());
        assertEquals("data/doc.json", document.getRoot().getSource());

        refuse(document, new OperationGroup(List.of(Operation.remove("/a"), Operation.remove("/a"))));
        assertEquals(1, document.getRevision());

        document.apply(new OperationGroup(List.of(Operation.remove("/a"))));
        assertEquals(2, document.getRevision());
        assertEquals(EMPTY_HASH, document.getHash());
    }

    /**
     * A file written by hand and the same file saved have the same hash and the same canonical bytes; saving the saved
     * file gives the same bytes again.
     */
    @Test
    void testHandWrittenHash()
    {
        final String handWritten = quote("""
            {'format':'t','version':1,
                'speed': [1.50, 3],   'gravity':[0,-9.8],
              'color': {'start': '#FFE060', 'end': '#C02000'}, 'name': 'caf\\u00e9 \\/'}""");
        final EditDocument document = open(handWritten);
        final EditDocument saved = open(text(document));

        assertEquals(document.getHash(), saved.getHash());
        assertArrayEquals(document.toBytes(), saved.toBytes());
        assertArrayEquals(saved.toBytes(), open(text(saved)).toBytes());
        assertEquals("""
            {
              "format": "t",
              "version": 1,
              "speed": [
                1.5,
                3
              ],
              "gravity": [
                0,
                -9.8
              ],
              "color": {
                "start": "#FFE060",
                "end": "#C02000"
              },
              "name": "café /"
            }
            """, text(document));
    }

    /**
     * The getters give the key, the format and the version; the canonical bytes are a copy.
     */
    @Test
    void testGetters()
    {
        final EditDocument document = open(quote("{'format': 't', 'version': 3}"));
        final byte[] bytes = document.toBytes();
        bytes[0] = 0;

        assertEquals(KEY, document.getKey());
        assertEquals(FORMAT, document.getFormat());
        assertEquals(3, document.getVersion());
        assertEquals('{', document.toBytes()[0]);
        assertThrows(IllegalArgumentException.class, () -> document.apply(null));
    }

    /**
     * A file that is not JSON, whose root is not an object, whose format is missing or another, or whose version is
     * missing or not an integer cannot be opened; the error is located in the file as given.
     *
     * @return The files and the expected messages.
     */
    static Stream<Arguments> openErrors()
    {
        return Stream.of(Arguments.of("[]", "Expected an object, found an array (data/doc.json:1:1, $)"),
                         Arguments.of("{'version': 1}", "Missing value (data/doc.json:1:1, $, format)"),
                         Arguments.of("{\n'format': 'u', 'version': 1}",
                                      "Unknown format u, expected t (data/doc.json:2:11, $.format, format)"),
                         Arguments.of("{'format': 't'}", "Missing value (data/doc.json:1:1, $, version)"),
                         Arguments.of("{'format': 't', 'version': 1.0}",
                                      "Expected an integer, found a real number (data/doc.json:1:28, $.version,"
                                                                                       + " version)"),
                         Arguments.of("{'format': 't', 'version': 1,}",
                                      "Trailing comma (data/doc.json:1:30, $)"));
    }

    /**
     * The opening errors.
     *
     * @param json The file, with apostrophes for quotes.
     * @param message The expected message.
     */
    @ParameterizedTest
    @MethodSource("openErrors")
    void testOpenErrors(String json, String message)
    {
        final String file = quote(json);
        final DefinitionException error = assertThrows(DefinitionException.class, () -> open(file));

        assertEquals(message, error.getMessage());
    }

    /**
     * A {@code null} argument is refused.
     */
    @Test
    void testOpenNull()
    {
        final byte[] bytes = quote(EMPTY).getBytes(StandardCharsets.UTF_8);

        assertThrows(IllegalArgumentException.class, () -> EditDocument.open(null, KEY, EDIT_FORMAT, RESOURCES));
        assertThrows(IllegalArgumentException.class, () -> EditDocument.open(bytes, null, EDIT_FORMAT, RESOURCES));
        assertThrows(IllegalArgumentException.class, () -> EditDocument.open(bytes, KEY, null, RESOURCES));
        assertThrows(IllegalArgumentException.class, () -> EditDocument.open(bytes, KEY, EDIT_FORMAT, null));
    }

    /**
     * A group that leaves the document without an integer version is refused, located in the new canonical bytes.
     */
    @Test
    void testHeaderAfterGroup()
    {
        final EditDocument document = open(document("'a': 1"));

        assertEquals("Missing value (data/doc.json:1:1, $, version)",
                     refuse(document, group("[{'op': 'remove', 'path': '/version'}]")).getMessage());
        assertEquals("Expected an integer, found a string (data/doc.json:3:14, $.version, version)",
                     refuse(document, group("[{'op': 'replace', 'path': '/version', 'value': 'two'}]")).getMessage());

        document.apply(group("[{'op': 'replace', 'path': '/version', 'value': 2}]"));
        assertEquals(2, document.getVersion());
    }

    /**
     * A content the writer refuses, deeper than its nesting limit, refuses the group.
     */
    @Test
    void testWriterRefusal()
    {
        final EditDocument document = open(document("'o': {}"));
        final int depth = JsonReader.DEFAULT_MAX_DEPTH - 1;
        final String nested = "[".repeat(depth) + "]".repeat(depth);
        final OperationGroup group = new OperationGroup(List.of(Operation.add("/o/x",
                                                                              new JsonReader().read(nested, "v"))));

        final DefinitionException error = refuse(document, group);

        assertTrue(error.getMessage().startsWith("Cannot write the document: "), error.getMessage());
        assertEquals("data/doc.json", error.getSource());
    }
}
