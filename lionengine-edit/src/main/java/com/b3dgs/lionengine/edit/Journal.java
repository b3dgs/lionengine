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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The journal of the changes made to edit documents: a list of groups, each with the key of its document and the
 * revision and hash of that document before it applied, written as JSON and replayed on other copies of the documents
 * (ADR-0332 decision 5, REQ-EDIT-007, ADR-0345).
 *
 * <p>
 * A journal serves the attachment of the desktop editor to a running game, the changes of a player kept in user
 * storage, the agents and the command {@code apply}. It is a value: built, read, written and replayed on one thread,
 * and it changes documents only through the methods that take them.
 * </p>
 *
 * <p>
 * Recording: {@link #apply(EditDocument, OperationGroup)}, {@link #undo(EditDocument)} and
 * {@link #redo(EditDocument)} do what the document does, then add the group it returned, with the key, revision and
 * hash the document had before: one group per applied group, an undo and a redo included. A group refused by the
 * document is not added. A front-end that applies groups on its own adds them with {@link #add(JournalGroup)}, reading
 * the key, the revision and the hash before the call.
 * </p>
 *
 * <p>
 * File: the format {@value #FORMAT}, version {@value #VERSION}, written by the {@link JsonWriter} in the order of the
 * groups; {@link #getSchema()} gives its schema, closed as the engine formats are, and a member it does not declare is
 * an error when read. {@code comment} is allowed at the root, in a group and in an operation, and is not kept.
 * </p>
 *
 * <p>
 * Replay: the groups are replayed in order on the documents their key names. A group whose base equals the hash of its
 * document is applied as any group. A group whose base differs is applied only if it holds at least one {@code test}
 * and all its {@code test} operations pass; otherwise it is skipped. A group refused by the document (a rule of an
 * operation, the check of the format) is reported, and the replay goes on with the next group; a skipped or refused
 * group changes nothing. The revision of a group is reported, never compared.
 * {@link #replay(EditDocument, JournalGroup)} applies the same rule to one group made elsewhere and records it here.
 * </p>
 *
 * <p>
 * Not thread-safe: one thread uses it at a time.
 * </p>
 *
 * @since 11.0.0
 */
public final class Journal
{
    /** Format of a journal file. */
    public static final String FORMAT = "lionengine.journal";
    /** Newest version of the format this class reads and writes. */
    public static final int VERSION = 1;

    /** Reason: the document of a group is not given. */
    static final String REASON_NO_DOCUMENT = "no document opened for the key";
    /** Reason: a group of another base that has no test. */
    static final String REASON_NO_TEST = "the base differs and the group has no test";
    /** Reason: a group of another base whose test fails, followed by the pointer. */
    static final String REASON_TEST = "the base differs and a test failed at ";
    /** Error: a document or a group is missing. */
    private static final String ERROR_NULL = "Document and group must not be null";

    /**
     * Returns the schema of the root of a journal file, the one its reader reads through.
     *
     * <p>
     * The schema is shared with the reader: no parameter may be declared on it. Used by tools that describe the format
     * (the editor), never by the game. The {@code value} of an operation is declared as a free JSON value, any JSON
     * value an object, an array and {@code null} included (ADR-0346), as the reader accepts it.
     * </p>
     *
     * @return The schema, the same instance at every call.
     */
    public static Schema getSchema()
    {
        return JournalSchema.SCHEMA;
    }

    /**
     * Reads a journal from the root of its file.
     *
     * @param root The root, read by a {@link JsonReader} (never {@code null}).
     * @return The journal.
     * @throws IllegalArgumentException If {@code root} is {@code null}.
     * @throws DefinitionException If the root is not an object, the format or the version is not the expected one, or a
     *             member is unknown, missing, of the wrong kind or refused by its parameter, or an operation is not
     *             valid; located in the file.
     */
    public static Journal read(JsonValue root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException("Root must not be null");
        }
        return JournalFile.read(new Configuration(root.asObject()));
    }

    /**
     * Reads a journal from the bytes of its file, with the default limits of the JSON reader.
     *
     * @param bytes The bytes of the file, in UTF-8 (never {@code null}).
     * @param source The source of the errors, such as the name of the file (never {@code null}).
     * @return The journal.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the bytes are not a journal, as {@link #read(JsonValue)}.
     */
    public static Journal read(byte[] bytes, String source)
    {
        if (bytes == null || source == null)
        {
            throw new IllegalArgumentException("Bytes and source must not be null");
        }
        return read(new JsonReader().read(bytes, source));
    }

    /**
     * Finds the groups' documents by key.
     *
     * @param documents The documents (never {@code null}, no {@code null} element).
     * @return The documents by the text of their key.
     * @throws IllegalArgumentException If the collection is {@code null}, holds {@code null}, or holds two documents of
     *             one key.
     */
    private static Map<String, EditDocument> byKey(Collection<EditDocument> documents)
    {
        if (documents == null)
        {
            throw new IllegalArgumentException("Documents must not be null");
        }
        final Map<String, EditDocument> keyed = new HashMap<>();
        for (final EditDocument document : documents)
        {
            if (document == null)
            {
                throw new IllegalArgumentException("A document must not be null");
            }
            if (keyed.put(document.getKey().path(), document) != null)
            {
                throw new IllegalArgumentException("Two documents of the key " + document.getKey().path());
            }
        }
        return keyed;
    }

    /**
     * Tells whether a group holds a test.
     *
     * @param group The group.
     * @return {@code true} if one of its operations is a {@code test}.
     */
    private static boolean hasTest(OperationGroup group)
    {
        boolean found = false;
        for (int i = 0; !found && i < group.size(); i++)
        {
            found = group.get(i).getKind() == Operation.Kind.TEST;
        }
        return found;
    }

    /**
     * Finds why the replay rule skips a group.
     *
     * @param group The group.
     * @param document The document it names.
     * @return The reason, {@code null} if the group is to be applied: its base is the hash of the document, or all its
     *         tests, one at least, pass.
     */
    private static String findSkip(JournalGroup group, EditDocument document)
    {
        final OperationGroup operations = group.getGroup();
        String reason = null;
        if (!document.getHash().equals(group.getBase()))
        {
            if (hasTest(operations))
            {
                final int failed = document.findFailedTest(operations);
                reason = failed < 0 ? null : REASON_TEST + operations.get(failed).getPath().getText();
            }
            else
            {
                reason = REASON_NO_TEST;
            }
        }
        return reason;
    }

    /**
     * Creates the report of a group.
     *
     * @param index The index of the group in the journal.
     * @param group The group.
     * @param status What became of it.
     * @param reason Why it was not applied, empty when applied.
     * @param refusal What the document threw, {@code null} if nothing.
     * @return The report.
     */
    private static ReplayResult.Entry report(int index,
                                             JournalGroup group,
                                             ReplayResult.Status status,
                                             String reason,
                                             RuntimeException refusal)
    {
        return new ReplayResult.Entry(index, group.getDocument(), group.getRevision(), status, reason, refusal);
    }

    /**
     * Replays a group on a document by the replay rule.
     *
     * @param index The index of the group in the journal.
     * @param group The group.
     * @param document The document it names, {@code null} if none is given.
     * @param into The journal that keeps the group as the document records it, {@code null} for none.
     * @return The report of the group.
     */
    private static ReplayResult.Entry replay(int index, JournalGroup group, EditDocument document, Journal into)
    {
        final String skip = document == null ? null : findSkip(group, document);
        final ReplayResult.Entry entry;
        if (document == null)
        {
            entry = report(index, group, ReplayResult.Status.REFUSED, REASON_NO_DOCUMENT, null);
        }
        else if (skip == null)
        {
            entry = tryApply(index, group, document, into);
        }
        else
        {
            entry = report(index, group, ReplayResult.Status.SKIPPED, skip, null);
        }
        return entry;
    }

    /**
     * Applies a group, as any group.
     *
     * @param index The index of the group in the journal.
     * @param group The group.
     * @param document The document.
     * @param into The journal that keeps the group as the document records it, {@code null} for none.
     * @return The report: applied, or refused with what the document threw.
     */
    private static ReplayResult.Entry tryApply(int index, JournalGroup group, EditDocument document, Journal into)
    {
        ReplayResult.Entry entry = report(index, group, ReplayResult.Status.APPLIED, "", null);
        try
        {
            if (into == null)
            {
                document.apply(group.getGroup());
            }
            else
            {
                into.apply(document, group.getGroup());
            }
        }
        catch (final DefinitionException | ResourceException exception)
        {
            entry = report(index, group, ReplayResult.Status.REFUSED, exception.getMessage(), exception);
        }
        return entry;
    }

    /** The groups, in the order they were applied. */
    private final List<JournalGroup> groups = new ArrayList<>();

    /**
     * Creates an empty journal.
     */
    public Journal()
    {
        super();
    }

    /**
     * Adds a group at the end of the journal.
     *
     * @param group The group (never {@code null}).
     * @throws IllegalArgumentException If {@code group} is {@code null}.
     */
    public void add(JournalGroup group)
    {
        if (group == null)
        {
            throw new IllegalArgumentException("Group must not be null");
        }
        groups.add(group);
    }

    /**
     * Applies a group to a document and adds it to the journal: what {@link EditDocument#apply(OperationGroup)} does,
     * then one group with the key of the document, the revision and the hash it had before the call, and the group as
     * recorded.
     *
     * @param document The document (never {@code null}).
     * @param group The group (never {@code null}).
     * @return The group as recorded, the one the journal keeps.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the document refuses the group; nothing is added then.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing is added then.
     */
    public OperationGroup apply(EditDocument document, OperationGroup group)
    {
        return apply(document, group, false);
    }

    /**
     * Applies a group to a document and adds it to the journal, as {@link #apply(EditDocument, OperationGroup)}, the
     * group being the continuation of the last one when {@code merge} is set
     * ({@link EditDocument#apply(OperationGroup, boolean)}): each group enters the journal, whatever the undo steps.
     *
     * @param document The document (never {@code null}).
     * @param group The group (never {@code null}).
     * @param merge {@code true} to join the last undo step when the group continues it.
     * @return The group as recorded, the one the journal keeps.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the document refuses the group; nothing is added then.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing is added then.
     */
    public OperationGroup apply(EditDocument document, OperationGroup group, boolean merge)
    {
        if (document == null || group == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        final int revision = document.getRevision();
        final String base = document.getHash();
        final OperationGroup recorded = document.apply(group, merge);
        add(new JournalGroup(document.getKey().path(), revision, base, recorded));
        return recorded;
    }

    /**
     * Undoes the last group of a document and adds the group it applied to the journal.
     *
     * @param document The document (never {@code null}).
     * @return The group applied, as recorded, the one the journal keeps.
     * @throws IllegalArgumentException If {@code document} is {@code null}.
     * @throws IllegalStateException If there is nothing to undo.
     * @throws DefinitionException If the document refuses the undo; nothing is added then.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing is added then.
     */
    public OperationGroup undo(EditDocument document)
    {
        checkDocument(document);
        final int revision = document.getRevision();
        final String base = document.getHash();
        final OperationGroup recorded = document.undo();
        add(new JournalGroup(document.getKey().path(), revision, base, recorded));
        return recorded;
    }

    /**
     * Redoes the last group undone of a document and adds the group it applied to the journal.
     *
     * @param document The document (never {@code null}).
     * @return The group applied, as recorded, the one the journal keeps.
     * @throws IllegalArgumentException If {@code document} is {@code null}.
     * @throws IllegalStateException If there is nothing to redo.
     * @throws DefinitionException If the document refuses the redo; nothing is added then.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing is added then.
     */
    public OperationGroup redo(EditDocument document)
    {
        checkDocument(document);
        final int revision = document.getRevision();
        final String base = document.getHash();
        final OperationGroup recorded = document.redo();
        add(new JournalGroup(document.getKey().path(), revision, base, recorded));
        return recorded;
    }

    /**
     * Returns the number of groups.
     *
     * @return The number of groups.
     */
    public int size()
    {
        return groups.size();
    }

    /**
     * Returns a group.
     *
     * @param index The index of the group, in {@code [0, size())}.
     * @return The group (never {@code null}).
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, size())}.
     */
    public JournalGroup get(int index)
    {
        return groups.get(index);
    }

    /**
     * Returns the groups.
     *
     * @return The groups, in the order they were applied; an unmodifiable copy (never {@code null}).
     */
    public List<JournalGroup> getGroups()
    {
        return List.copyOf(groups);
    }

    /**
     * Writes the journal as its file: the format, the version and the groups, in order.
     *
     * @param writer The writer, ready for the root value (never {@code null}).
     * @throws IllegalArgumentException If {@code writer} is {@code null}.
     * @throws IllegalStateException If the writer refuses a value, as {@link JsonWriter} documents.
     */
    public void write(JsonWriter writer)
    {
        if (writer == null)
        {
            throw new IllegalArgumentException("Writer must not be null");
        }
        writer.beginObject().name(Configuration.FORMAT).value(FORMAT);
        writer.name(Configuration.VERSION).value(VERSION);
        writer.name(JournalSchema.GROUPS_NAME).beginArray();
        for (int i = 0; i < groups.size(); i++)
        {
            write(writer, groups.get(i));
        }
        writer.endArray().endObject();
    }

    /**
     * Returns the bytes of the journal file.
     *
     * @return The bytes the {@link JsonWriter} writes for the journal, in UTF-8; a new array owned by the caller.
     */
    public byte[] toBytes()
    {
        final JsonWriter writer = new JsonWriter();
        write(writer);
        return writer.toBytes();
    }

    /**
     * Returns the journal file as text.
     *
     * @return The text of {@link #toBytes()}.
     */
    public String toText()
    {
        return new String(toBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Replays the groups in order on documents, which it changes; the journal itself does not change.
     *
     * <p>
     * Each group is replayed on the document of its key, and reported: applied; skipped, when its base differs from the
     * hash of the document and it has no test or one of its tests fails; or refused, when no document of its key is
     * given or the document refuses it. The replay goes on with the next group whatever became of this one. Applying
     * the groups changes the documents, their revisions and their undo stacks as any group does; writing them back is
     * the caller's.
     * </p>
     *
     * @param documents The documents the journal names, one per key (never {@code null}, no {@code null} element).
     * @return The report, one entry per group, in order (never {@code null}).
     * @throws IllegalArgumentException If the collection is {@code null}, holds {@code null}, or holds two documents of
     *             one key.
     */
    public ReplayResult replay(Collection<EditDocument> documents)
    {
        final Map<String, EditDocument> keyed = byKey(documents);
        final List<ReplayResult.Entry> entries = new ArrayList<>(groups.size());
        for (int i = 0; i < groups.size(); i++)
        {
            final JournalGroup group = groups.get(i);
            entries.add(replay(i, group, keyed.get(group.getDocument()), null));
        }
        return new ReplayResult(entries);
    }

    /**
     * Applies one group made elsewhere (a remote editor, a stored patch) to its document by the replay rule, as
     * {@link #replay(Collection)} does for each group, and keeps it: a group applied is added at the end of this
     * journal as {@link #apply(EditDocument, OperationGroup)} adds it, with the revision and the hash the document had
     * before it and the tests the document inserts, so that it replays on another base as any other. A group skipped or
     * refused changes neither the document nor this journal (ADR-0468).
     *
     * @param document The document (never {@code null}).
     * @param group The group (never {@code null}); refused if it names another document.
     * @return The report, its index the size of this journal before the call.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public ReplayResult.Entry replay(EditDocument document, JournalGroup group)
    {
        if (document == null || group == null)
        {
            throw new IllegalArgumentException(ERROR_NULL);
        }
        final boolean named = document.getKey().path().equals(group.getDocument());
        return replay(groups.size(), group, named ? document : null, this);
    }

    /**
     * Checks a document.
     *
     * @param document The document.
     * @throws IllegalArgumentException If {@code null}.
     */
    private static void checkDocument(EditDocument document)
    {
        if (document == null)
        {
            throw new IllegalArgumentException("Document must not be null");
        }
    }

    /**
     * Writes a group.
     *
     * @param writer The writer, inside the array of groups.
     * @param group The group.
     */
    private static void write(JsonWriter writer, JournalGroup group)
    {
        writer.beginObject().name(JournalSchema.DOCUMENT.getName()).value(group.getDocument());
        writer.name(JournalSchema.REVISION.getName()).value(group.getRevision());
        writer.name(JournalSchema.BASE.getName()).value(group.getBase());
        final OperationGroup operations = group.getGroup();
        if (operations.getLabel() != null)
        {
            writer.name(JournalSchema.LABEL.getName()).value(operations.getLabel());
        }
        writer.name(JournalSchema.OPERATIONS_NAME).beginArray();
        for (int i = 0; i < operations.size(); i++)
        {
            operations.get(i).write(writer);
        }
        writer.endArray().endObject();
    }
}
