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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the {@link Journal} (REQ-EDIT-007, ADR-0332 decision 5, ADR-0345): one group per applied group, undo and redo
 * included, written then read, and replayed on the same base, on a changed base with passing and failing tests,
 * without test, and refused by the check.
 */
final class JournalTest
{
    /** Key of the document. */
    private static final ResourceKey KEY = new ResourceKey("data/doc.json");
    /** The document, with apostrophes for quotes. */
    private static final String BASE = "{'format': 't', 'version': 1, 'a': 1, 'b': {'x': 1, 'y': 2}, 'c': [10, 20]}";
    /** The same document after another change: its hash differs, its member {@code a} does not. */
    private static final String CHANGED = "{'format': 't', 'version': 1, 'a': 1, 'b': {'x': 1, 'y': 3}, 'c': [10, 20]}";
    /** The same document with another {@code a}. */
    private static final String OTHER_A = "{'format': 't', 'version': 1, 'a': 2, 'b': {'x': 1, 'y': 2}, 'c': [10, 20]}";
    /** Group that replaces {@code a}: its recorded form tests it. */
    private static final String REPLACE_A = "[{'op': 'replace', 'path': '/a', 'value': 5}]";
    /** Source of the journals read. */
    private static final String SOURCE = "journal.json";
    /** The opening of a journal file, with apostrophes for quotes. */
    private static final String HEAD = "{'format': 'lionengine.journal', 'version': 1, 'groups': [";
    /** A valid group, with apostrophes for quotes. */
    private static final String GROUP = "{'document': 'data/doc.json', 'revision': 0, 'base': 'sha-256:00',"
                                        + " 'operations': [{'op': 'test', 'path': '/a', 'value': 1}]}";

    /** Largest accepted value of {@code a}, read at each check. */
    private final long[] limit =
    {
        100L
    };

    /**
     * Creates the test.
     */
    JournalTest()
    {
        super();
    }

    /**
     * Returns the invalid journals: a file the reader refuses, with the parameter it names.
     *
     * @return The names, the files with apostrophes for quotes, and the member named.
     */
    static Stream<Arguments> invalid()
    {
        return Stream.of(Arguments.of("another format", "{'format': 'x', 'version': 1, 'groups': []}", "format"),
                         Arguments.of("a version above", "{'format': 'lionengine.journal', 'version': 2, 'groups': []}",
                                      "version"),
                         Arguments.of("no groups", "{'format': 'lionengine.journal', 'version': 1}", "groups"),
                         Arguments.of("an unknown member",
                                      "{'format': 'lionengine.journal', 'version': 1, 'groups': [], 'x': 1}",
                                      "x"),
                         Arguments.of("an unknown member of a group",
                                      HEAD + GROUP.replace("'revision'", "'oops': 1, 'revision'") + "]}",
                                      "oops"),
                         Arguments.of("a negative revision", HEAD + GROUP.replace("'revision': 0", "'revision': -1") + "]}",
                                      "revision"),
                         Arguments.of("an empty base", HEAD + GROUP.replace("sha-256:00", "") + "]}", "base"),
                         Arguments.of("no document", HEAD + GROUP.replace("'document': 'data/doc.json', ", "") + "]}",
                                      "document"),
                         Arguments.of("a text for operations",
                                      HEAD + "{'document': 'data/doc.json', 'revision': 0, 'base': 'h',"
                                           + " 'operations': 'x'}]}",
                                      "operations"),
                         Arguments.of("no operation", HEAD + GROUP.replace("[{'op': 'test', 'path': '/a', 'value': 1}]", "[]")
                                                      + "]}", "operations"),
                         Arguments.of("an unknown member of an operation",
                                      HEAD + GROUP.replace("'op': 'test'", "'op': 'test', 'oops': 1") + "]}",
                                      "operations.oops"),
                         Arguments.of("an unknown operation", HEAD + GROUP.replace("'test'", "'twist'") + "]}", "op"),
                         Arguments.of("a from of the wrong kind",
                                      HEAD + GROUP.replace("'op': 'test'", "'op': 'test', 'from': 5") + "]}",
                                      "operations.from"),
                         Arguments.of("an invalid pointer", HEAD + GROUP.replace("'/a'", "'a'") + "]}", "path"),
                         Arguments.of("a missing value", HEAD + GROUP.replace(", 'value': 1", "") + "]}", "value"));
    }

    /**
     * Opens a document whose check refuses a value of {@code a} above the limit.
     *
     * @param content The content, with apostrophes for quotes.
     * @return The document.
     */
    private EditDocument open(String content)
    {
        final EditFormat format = new EditFormat("t", null, (root, resources, key) ->
        {
            final JsonValue value = root.asObject().get("a");
            if (value != null && value.getKind() == JsonValue.Kind.LONG && value.asLong() > limit[0])
            {
                throw new Configuration(root.asObject()).createError("a", "Above the limit: " + value.asLong());
            }
        });
        return EditDocument.open(EditTesting.quote(content).getBytes(StandardCharsets.UTF_8),
                                 KEY,
                                 format,
                                 new Resources());
    }

    /**
     * Reads a journal.
     *
     * @param text The file, with apostrophes for quotes.
     * @return The journal.
     */
    private static Journal read(String text)
    {
        return Journal.read(EditTesting.quote(text).getBytes(StandardCharsets.UTF_8), SOURCE);
    }

    /**
     * Returns a group with a label.
     *
     * @param patch The operations.
     * @param label The label.
     * @return The group.
     */
    private static OperationGroup labeled(String patch, String label)
    {
        return new OperationGroup(EditTesting.group(patch).getOperations(), label);
    }

    /**
     * Records a journal of one document: two groups, an undo and a redo.
     *
     * @param document The document, at its opening.
     * @return The journal.
     */
    private static Journal recordOf(EditDocument document)
    {
        final Journal journal = new Journal();
        journal.apply(document, labeled(REPLACE_A, "drag"));
        journal.apply(document, EditTesting.group("[{'op': 'add', 'path': '/n', 'value': {'k': [1, 2.5, null, true]}}]"));
        journal.undo(document);
        journal.redo(document);
        return journal;
    }

    /**
     * Tests that a group is added per applied group, undo and redo included, with the key, the revision and the hash
     * the document had before.
     */
    @Test
    void testRecord()
    {
        final EditDocument document = open(BASE);
        final String hash = document.getHash();
        final Journal journal = new Journal();
        final OperationGroup recorded = journal.apply(document, labeled(REPLACE_A, "drag"));

        assertEquals(1, journal.size());
        assertEquals("data/doc.json", journal.get(0).getDocument());
        assertEquals(0, journal.get(0).getRevision());
        assertEquals(hash, journal.get(0).getBase());
        assertSame(recorded, journal.get(0).getGroup());
        assertEquals("drag", recorded.getLabel());
        assertEquals(2, recorded.size());

        final String after = document.getHash();
        journal.undo(document);
        assertEquals(2, journal.size());
        assertEquals(1, journal.get(1).getRevision());
        assertEquals(after, journal.get(1).getBase());
        assertEquals(hash, document.getHash());

        journal.redo(document);
        assertEquals(3, journal.size());
        assertEquals(2, journal.get(2).getRevision());
        assertEquals(hash, journal.get(2).getBase());
        assertEquals(after, document.getHash());
        assertEquals(3, journal.getGroups().size());
    }

    /**
     * Tests that a merged group enters the journal too.
     */
    @Test
    void testRecordMerged()
    {
        final EditDocument document = open(BASE);
        final Journal journal = new Journal();
        journal.apply(document, EditTesting.group("[{'op': 'replace', 'path': '/a', 'value': 3}]"), false);
        journal.apply(document, EditTesting.group("[{'op': 'replace', 'path': '/a', 'value': 4}]"), true);

        assertEquals(2, journal.size());
        assertFalse(document.canRedo());
    }

    /**
     * Tests that a group the document refuses is not added.
     */
    @Test
    void testRecordRefused()
    {
        final EditDocument document = open(BASE);
        final Journal journal = new Journal();
        final OperationGroup refused = EditTesting.group("[{'op': 'replace', 'path': '/a', 'value': 500}]");

        assertThrows(DefinitionException.class, () -> journal.apply(document, refused));
        assertEquals(0, journal.size());
        assertThrows(IllegalStateException.class, () -> journal.undo(document));
        assertThrows(IllegalStateException.class, () -> journal.redo(document));
        assertEquals(0, journal.size());
    }

    /**
     * Tests the arguments of the recording.
     */
    @Test
    void testRecordArguments()
    {
        final Journal journal = new Journal();
        final EditDocument document = open(BASE);
        final OperationGroup group = EditTesting.group(REPLACE_A);

        assertThrows(IllegalArgumentException.class, () -> journal.apply(null, group));
        assertThrows(IllegalArgumentException.class, () -> journal.apply(document, null));
        assertThrows(IllegalArgumentException.class, () -> journal.undo(null));
        assertThrows(IllegalArgumentException.class, () -> journal.redo(null));
        assertThrows(IllegalArgumentException.class, () -> journal.add(null));
    }

    /**
     * Tests that a journal written then read gives equal groups, and the same bytes when written again.
     */
    @Test
    void testWriteThenRead()
    {
        final Journal journal = recordOf(open(BASE));
        final byte[] bytes = journal.toBytes();
        final Journal read = Journal.read(bytes, SOURCE);

        assertEquals(journal.size(), read.size());
        for (int i = 0; i < journal.size(); i++)
        {
            assertEquals(journal.get(i).getDocument(), read.get(i).getDocument());
            assertEquals(journal.get(i).getRevision(), read.get(i).getRevision());
            assertEquals(journal.get(i).getBase(), read.get(i).getBase());
            assertEquals(journal.get(i).getGroup().getLabel(), read.get(i).getGroup().getLabel());
            assertEquals(EditTesting.text(journal.get(i).getGroup()), EditTesting.text(read.get(i).getGroup()));
        }
        assertArrayEquals(bytes, read.toBytes());
        assertEquals(new String(bytes, StandardCharsets.UTF_8), journal.toText());
    }

    /**
     * Tests the layout of the file: the format, the version, then the groups, the label only when there is one.
     */
    @Test
    void testFile()
    {
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/doc.json", 3, "sha-256:ab", labeled(REPLACE_A, "drag")));
        journal.add(new JournalGroup("data/doc.json", 4, "sha-256:cd", EditTesting.group("[{'op': 'remove', 'path': '/c'}]")));

        final String text = journal.toText();
        final JsonValue root = new JsonReader().read(text, SOURCE);

        assertTrue(text.startsWith("{\n  \"format\": \"lionengine.journal\",\n  \"version\": 1,\n  \"groups\": ["));
        assertTrue(text.endsWith("\n"));
        assertEquals("drag", root.asObject().get("groups").asArray().get(0).asObject().get("label").asString());
        assertFalse(root.asObject().get("groups").asArray().get(1).asObject().has("label"));
        assertEquals(Journal.FORMAT, root.asObject().get("format").asString());
        assertEquals("{\"format\":\"lionengine.journal\",\"version\":1,\"groups\":[]}",
                     new Journal().toText().replace(" ", "").replace("\n", ""));
    }

    /**
     * Tests that a comment is allowed at the root, in a group and in an operation, and is not kept.
     */
    @Test
    void testComment()
    {
        final Journal journal = read("{'comment': 'c', 'format': 'lionengine.journal', 'version': 1, 'groups': ["
                                     + GROUP.replace("'document'", "'comment': 'g', 'document'")
                                            .replace("'op': 'test'", "'comment': 'o', 'op': 'test'")
                                     + "]}");

        assertEquals(1, journal.size());
        assertFalse(journal.toText().contains("comment"));
    }

    /**
     * Tests the label and the members of an operation a kind does not use, which are ignored as in RFC 6902.
     */
    @Test
    void testReadOperations()
    {
        final Journal journal = read(HEAD
                                     + GROUP.replace("'operations': [{'op': 'test', 'path': '/a', 'value': 1}]",
                                                     "'label': 'l', 'operations': [{'op': 'remove', 'path': '/a',"
                                                                                                                           + " 'from': '/b'},"
                                                                                       + " {'op': 'move', 'from': '/b/x', 'path': '/b/z'},"
                                                                                       + " {'op': 'copy', 'from': '/b', 'path': '/f'},"
                                                                                       + " {'op': 'add', 'path': '/g', 'value': [1, {'k': null}]}]")
                                     + "]}");
        final OperationGroup group = journal.get(0).getGroup();

        assertEquals("l", group.getLabel());
        assertEquals(4, group.size());
        assertEquals(Operation.Kind.REMOVE, group.get(0).getKind());
        assertNull(group.get(0).getFrom());
        assertEquals("/b/x", group.get(1).getFrom().getText());
        assertEquals(Operation.Kind.ADD, group.get(3).getKind());
    }

    /**
     * Tests that a file the reader refuses names the member.
     *
     * @param name The case.
     * @param text The file, with apostrophes for quotes.
     * @param member The member named by the error.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("invalid")
    void testInvalid(String name, String text, String member)
    {
        final DefinitionException error = assertThrows(DefinitionException.class, () -> read(text));

        assertTrue(error.getMessage().contains(member) || error.getParameter() != null && error.getParameter().contains(member),
                   error.getMessage());
        assertEquals(SOURCE, error.getSource());
    }

    /**
     * Tests the reading of what is not an object and of the arguments.
     */
    @Test
    void testReadArguments()
    {
        final byte[] bytes = new byte[0];
        final Journal journal = new Journal();

        assertThrows(DefinitionException.class, () -> read("[]"));
        assertThrows(IllegalArgumentException.class, () -> Journal.read((JsonValue) null));
        assertThrows(IllegalArgumentException.class, () -> Journal.read(null, SOURCE));
        assertThrows(IllegalArgumentException.class, () -> Journal.read(bytes, null));
        assertThrows(IllegalArgumentException.class, () -> journal.write(null));
    }

    /**
     * Tests the group of a journal.
     */
    @Test
    void testJournalGroup()
    {
        final OperationGroup group = EditTesting.group(REPLACE_A);
        final JournalGroup journalGroup = new JournalGroup("k", 0, "h", group);

        assertEquals("k", journalGroup.getDocument());
        assertEquals("h", journalGroup.getBase());
        assertSame(group, journalGroup.getGroup());
        assertThrows(IllegalArgumentException.class, () -> new JournalGroup(null, 0, "h", group));
        assertThrows(IllegalArgumentException.class, () -> new JournalGroup("", 0, "h", group));
        assertThrows(IllegalArgumentException.class, () -> new JournalGroup("k", 0, null, group));
        assertThrows(IllegalArgumentException.class, () -> new JournalGroup("k", 0, "", group));
        assertThrows(IllegalArgumentException.class, () -> new JournalGroup("k", -1, "h", group));
        assertThrows(IllegalArgumentException.class, () -> new JournalGroup("k", 0, "h", null));
    }

    /**
     * Tests the schema: the same instance, with the members of the file.
     */
    @Test
    void testSchema()
    {
        assertSame(Journal.getSchema(), Journal.getSchema());
        assertEquals(3, Journal.getSchema().getCount());
        assertEquals("format", Journal.getSchema().get(0).getName());
        assertEquals("groups", Journal.getSchema().get(2).getName());
    }

    /**
     * Tests that the {@code value} of an operation is declared as a free JSON value (ADR-0346), as the reader reads it.
     */
    @Test
    void testSchemaValue()
    {
        final Schema group = Journal.getSchema().get(2).getElement().getSchema();
        final Schema operation = group.get(group.getCount() - 1).getElement().getSchema();
        final Parameter<?> value = operation.get(operation.getCount() - 1);

        assertEquals(Operation.VALUE, value.getName());
        assertEquals(Parameter.Type.VALUE, value.getType());
        assertFalse(value.isRequired());
        assertTrue(value.getForms().isEmpty());
    }

    /**
     * Tests that a member of an operation the schema does not declare is refused at its value, with its file, line,
     * column, JSON path and the name of the operations, after the values of every JSON kind were read.
     */
    @Test
    void testUnknownOperationMemberLocated()
    {
        final String operations = "[{'op': 'add', 'path': '/o', 'value': {'k': [1, null]}},"
                                  + " {'op': 'add', 'path': '/n', 'value': null, 'oops': 7}]";
        final String text = HEAD + GROUP.replace("[{'op': 'test', 'path': '/a', 'value': 1}]", operations) + "]}";

        final DefinitionException error = assertThrows(DefinitionException.class, () -> read(text));

        assertEquals(SOURCE, error.getSource());
        assertEquals(1, error.getLine());
        assertEquals(text.indexOf('7') + 1, error.getColumn());
        assertEquals("$.groups[0].operations[1].oops", error.getPath());
        assertEquals("operations.oops", error.getParameter());
    }

    /**
     * Tests the replay on the same base: each group applies, and the document ends as the one that recorded.
     */
    @Test
    void testReplaySameBase()
    {
        final EditDocument recorder = open(BASE);
        final Journal journal = recordOf(recorder);
        final EditDocument copy = open(BASE);

        final ReplayResult result = Journal.read(journal.toBytes(), SOURCE).replay(List.of(copy));

        assertTrue(result.isComplete());
        assertEquals(4, result.getApplied());
        assertEquals(0, result.getSkipped());
        assertEquals(0, result.getRefused());
        assertEquals(4, result.getEntries().size());
        assertEquals(new ReplayResult.Entry(2, "data/doc.json", 2, ReplayResult.Status.APPLIED, ""),
                     result.getEntries().get(2));
        assertEquals(recorder.getHash(), copy.getHash());
        assertArrayEquals(recorder.toBytes(), copy.toBytes());
        assertEquals(4, copy.getRevision());
    }

    /**
     * Tests that the revision is reported and never compared.
     */
    @Test
    void testReplayRevisionNotCompared()
    {
        final EditDocument document = open(BASE);
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/doc.json", 99, document.getHash(), EditTesting.group(REPLACE_A)));

        final ReplayResult result = journal.replay(List.of(document));

        assertEquals(1, result.getApplied());
        assertEquals(99, result.getEntries().get(0).revision());
    }

    /**
     * Tests the replay on a changed base whose tests pass: the group applies.
     */
    @Test
    void testReplayChangedBasePassing()
    {
        final Journal journal = new Journal();
        journal.apply(open(BASE), EditTesting.group(REPLACE_A));
        final EditDocument changed = open(CHANGED);
        final String before = changed.getHash();

        final ReplayResult result = journal.replay(List.of(changed));

        assertNotEquals(journal.get(0).getBase(), before);
        assertEquals(ReplayResult.Status.APPLIED, result.getEntries().get(0).status());
        assertEquals(5L, changed.getRoot().get("a").asLong());
        assertEquals(3L, changed.getRoot().get("b").asObject().get("y").asLong());
        assertNotEquals(before, changed.getHash());
    }

    /**
     * Tests the replay on a changed base whose test fails: the group is skipped with the pointer, the document does
     * not change and the replay goes on.
     */
    @Test
    void testReplayChangedBaseFailing()
    {
        final EditDocument recorder = open(BASE);
        final Journal journal = new Journal();
        journal.apply(recorder, EditTesting.group(REPLACE_A));
        journal.apply(recorder, EditTesting.group("[{'op': 'replace', 'path': '/b/y', 'value': 9}]"));
        final EditDocument other = open(OTHER_A);
        final String before = other.getHash();

        final ReplayResult result = journal.replay(List.of(other));

        assertFalse(result.isComplete());
        assertEquals(1, result.getApplied());
        assertEquals(1, result.getSkipped());
        assertEquals(0, result.getRefused());
        assertEquals(new ReplayResult.Entry(0,
                                            "data/doc.json",
                                            0,
                                            ReplayResult.Status.SKIPPED,
                                            "the base differs and a test failed at /a"),
                     result.getEntries().get(0));
        assertEquals(ReplayResult.Status.APPLIED, result.getEntries().get(1).status());
        assertEquals(2L, other.getRoot().get("a").asLong());
        assertEquals(9L, other.getRoot().get("b").asObject().get("y").asLong());
        assertNotEquals(before, other.getHash());
        assertEquals(1, other.getRevision());
    }

    /**
     * Tests that a test failing after an earlier change of the group counts, and one that passes on the changed
     * content does not.
     */
    @Test
    void testReplayChangedBaseTestAfterChange()
    {
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/doc.json",
                                     0,
                                     "sha-256:00",
                                     EditTesting.group("[{'op': 'replace', 'path': '/a', 'value': 7},"
                                                       + " {'op': 'test', 'path': '/a', 'value': 8}]")));
        journal.add(new JournalGroup("data/doc.json",
                                     1,
                                     "sha-256:00",
                                     EditTesting.group("[{'op': 'replace', 'path': '/a', 'value': 7},"
                                                       + " {'op': 'test', 'path': '/a', 'value': 7}]")));
        final EditDocument document = open(BASE);

        final ReplayResult result = journal.replay(List.of(document));

        assertEquals("the base differs and a test failed at /a", result.getEntries().get(0).reason());
        assertEquals(ReplayResult.Status.APPLIED, result.getEntries().get(1).status());
        assertEquals(7L, document.getRoot().get("a").asLong());
    }

    /**
     * Tests that a test of a member that does not exist fails the group.
     */
    @Test
    void testReplayChangedBaseMissingMember()
    {
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/doc.json",
                                     0,
                                     "sha-256:00",
                                     EditTesting.group("[{'op': 'test', 'path': '/gone', 'value': 1}]")));

        final ReplayResult result = journal.replay(List.of(open(BASE)));

        assertEquals(ReplayResult.Status.SKIPPED, result.getEntries().get(0).status());
        assertEquals("the base differs and a test failed at /gone", result.getEntries().get(0).reason());
    }

    /**
     * Tests the replay on a changed base of a group without test: skipped.
     */
    @Test
    void testReplayChangedBaseWithoutTest()
    {
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/doc.json",
                                     0,
                                     "sha-256:00",
                                     EditTesting.group("[{'op': 'add', 'path': '/n', 'value': 1}]")));
        final EditDocument document = open(BASE);
        final String before = document.getHash();

        final ReplayResult result = journal.replay(List.of(document));

        assertEquals(1, result.getSkipped());
        assertEquals("the base differs and the group has no test", result.getEntries().get(0).reason());
        assertEquals(before, document.getHash());
        assertEquals(0, document.getRevision());
    }

    /**
     * Tests that a group with a rule broken by another operation than a test is refused with the rule, not skipped.
     */
    @Test
    void testReplayChangedBaseRuleBroken()
    {
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/doc.json",
                                     0,
                                     "sha-256:00",
                                     EditTesting.group("[{'op': 'test', 'path': '/a', 'value': 1},"
                                                       + " {'op': 'add', 'path': '/q/r', 'value': 1}]")));

        final ReplayResult result = journal.replay(List.of(open(BASE)));

        assertEquals(1, result.getRefused());
        assertEquals(ReplayResult.Status.REFUSED, result.getEntries().get(0).status());
        assertTrue(result.getEntries().get(0).reason().contains("Operation 1 (add)"), result.getEntries().get(0).reason());
    }

    /**
     * Tests the replay of a group the check refuses, on the same base and on a changed one: refused with the message
     * of the check, and the document does not change.
     */
    @Test
    void testReplayRefusedByCheck()
    {
        final EditDocument recorder = open(BASE);
        final Journal journal = new Journal();
        journal.apply(recorder, EditTesting.group(REPLACE_A));
        limit[0] = 3L;
        final EditDocument same = open(BASE);
        final EditDocument changed = open(CHANGED);
        final String before = same.getHash();

        final ReplayResult sameResult = journal.replay(List.of(same));
        final ReplayResult changedResult = journal.replay(List.of(changed));

        assertEquals(1, sameResult.getRefused());
        assertEquals(ReplayResult.Status.REFUSED, sameResult.getEntries().get(0).status());
        assertTrue(sameResult.getEntries().get(0).reason().contains("Above the limit: 5"),
                   sameResult.getEntries().get(0).reason());
        assertEquals(before, same.getHash());
        assertEquals(ReplayResult.Status.REFUSED, changedResult.getEntries().get(0).status());
        assertEquals(0, changed.getRevision());
    }

    /**
     * Tests that a group of a document that is not given is refused, and that the groups of two documents are
     * replayed each on its own.
     */
    @Test
    void testReplayDocuments()
    {
        final EditDocument document = open(BASE);
        final Journal journal = new Journal();
        journal.add(new JournalGroup("data/other.json", 0, "sha-256:00", EditTesting.group(REPLACE_A)));
        journal.add(new JournalGroup("data/doc.json", 0, document.getHash(), EditTesting.group(REPLACE_A)));

        final ReplayResult result = journal.replay(List.of(document));

        assertEquals(ReplayResult.Status.REFUSED, result.getEntries().get(0).status());
        assertEquals("no document opened for the key", result.getEntries().get(0).reason());
        assertEquals("data/other.json", result.getEntries().get(0).document());
        assertEquals(ReplayResult.Status.APPLIED, result.getEntries().get(1).status());
        assertEquals(1, result.getRefused());
        assertEquals(1, result.getApplied());
    }

    /**
     * One group made elsewhere follows the replay rule on its document; applied, it enters the journal as the document
     * recorded it, with its tests, so that it applies again on another base (ADR-0468).
     */
    @Test
    void testReplayOne()
    {
        final EditDocument document = open(BASE);
        final String base = document.getHash();
        final Journal journal = new Journal();

        final ReplayResult.Entry applied = journal.replay(document,
                                                          new JournalGroup("data/doc.json",
                                                                           9,
                                                                           base,
                                                                           EditTesting.group(REPLACE_A)));

        assertEquals(new ReplayResult.Entry(0, "data/doc.json", 9, ReplayResult.Status.APPLIED, ""), applied);
        assertEquals(1, journal.size());
        assertEquals(base, journal.get(0).getBase());
        assertEquals(0, journal.get(0).getRevision());
        assertEquals(Operation.Kind.TEST, journal.get(0).getGroup().get(0).getKind());
        assertTrue(journal.replay(List.of(open(CHANGED))).isComplete());

        final ReplayResult.Entry skipped = journal.replay(document,
                                                          new JournalGroup("data/doc.json",
                                                                           0,
                                                                           base,
                                                                           EditTesting.group(REPLACE_A)));
        final ReplayResult.Entry other = journal.replay(document,
                                                        new JournalGroup("data/other.json",
                                                                         0,
                                                                         document.getHash(),
                                                                         EditTesting.group(REPLACE_A)));
        assertEquals(ReplayResult.Status.SKIPPED, skipped.status());
        assertNull(skipped.refusal());
        assertEquals(1, skipped.index());
        assertEquals(ReplayResult.Status.REFUSED, other.status());
        assertEquals("no document opened for the key", other.reason());
        assertEquals(1, journal.size());
        assertEquals(1, document.getRevision());
        final JournalGroup recorded = journal.get(0);
        assertThrows(IllegalArgumentException.class, () -> journal.replay(null, recorded));
        assertThrows(IllegalArgumentException.class, () -> journal.replay(document, null));
    }

    /**
     * A group the document refuses is reported with what it threw, and does not enter the journal.
     */
    @Test
    void testReplayOneRefused()
    {
        final EditDocument document = open(BASE);
        final Journal journal = new Journal();
        final JournalGroup group = new JournalGroup("data/doc.json",
                                                    0,
                                                    document.getHash(),
                                                    EditTesting.group("[{'op': 'remove', 'path': '/none'}]"));

        final ReplayResult.Entry refused = journal.replay(document, group);

        assertEquals(ReplayResult.Status.REFUSED, refused.status());
        assertInstanceOf(DefinitionException.class, refused.refusal());
        assertEquals(refused.refusal().getMessage(), refused.reason());
        assertEquals(0, journal.size());
        assertEquals(0, document.getRevision());
    }

    /**
     * Tests that the replay does not change the journal, and the arguments of the replay.
     */
    @Test
    void testReplayArguments()
    {
        final EditDocument document = open(BASE);
        final Journal journal = recordOf(open(BASE));
        final List<EditDocument> twice = List.of(document, document);
        final List<EditDocument> withNull = new ArrayList<>();
        withNull.add(null);

        journal.replay(List.of(document));

        assertEquals(4, journal.size());
        assertThrows(IllegalArgumentException.class, () -> journal.replay(null));
        assertThrows(IllegalArgumentException.class, () -> journal.replay(twice));
        assertThrows(IllegalArgumentException.class, () -> journal.replay(withNull));
        assertEquals(0, new Journal().replay(List.of()).getEntries().size());
        assertTrue(new Journal().replay(List.of()).isComplete());
    }

    /**
     * A result built by a front-end counts its entries, and refuses no list or a {@code null} entry.
     */
    @Test
    void testResultBuilt()
    {
        final List<ReplayResult.Entry> entries = new ArrayList<>();
        entries.add(new ReplayResult.Entry(0, "a.json", 1, ReplayResult.Status.APPLIED, ""));
        entries.add(new ReplayResult.Entry(1, "a.json", 2, ReplayResult.Status.SKIPPED, "test failed"));
        entries.add(new ReplayResult.Entry(2, "a.json", 3, ReplayResult.Status.REFUSED, "out of scope"));
        final ReplayResult result = new ReplayResult(entries);
        entries.clear();

        assertEquals(3, result.getEntries().size());
        assertEquals(1, result.getApplied());
        assertEquals(1, result.getSkipped());
        assertEquals(1, result.getRefused());
        assertFalse(result.isComplete());

        final List<ReplayResult.Entry> withNull = new ArrayList<>();
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, () -> new ReplayResult(null));
        assertThrows(IllegalArgumentException.class, () -> new ReplayResult(withNull));
    }
}
