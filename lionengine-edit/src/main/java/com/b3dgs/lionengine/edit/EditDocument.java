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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * One definition file opened for editing (ADR-0332 decisions 1 to 4 and 6, REQ-EDIT-007, REQ-EDIT-001).
 *
 * <p>
 * A document has its resource key, its format (the text of the {@value Configuration#FORMAT} member of its root),
 * its version (the {@value Configuration#VERSION} member, an integer), the schema of its format, a revision and the
 * hash of its content. It is opened from the bytes of the file, its key, its {@link EditFormat} and the resources of
 * the game (or of the folder of the file): the bytes are read by the strict {@link JsonReader} of {@code core} with
 * the key as source; a root that is not an object, a format that is not the one given, a version that is not an
 * integer, or a file the check of the format refuses cannot be opened, located in the file as given. Its content is a
 * tree private to this module; a front-end reads it through {@link #getRoot()} and changes it only by groups of
 * {@link Operation}s.
 * </p>
 *
 * <p>
 * Canonical bytes: the bytes the {@link JsonWriter} of {@code core} writes for the tree, in its one layout (two
 * spaces of indentation, one member or element per line, a final line feed), the members in their order.
 * {@link #toBytes()} gives them; writing them to a file or a store is the caller's. The first save of a file written
 * by hand rewrites it in that layout without changing a value the engine reads ({@code 1.50} becomes {@code 1.5}, an
 * integer stays an integer); later saves change only the lines of the changed values. The hash is
 * {@code sha-256:} followed by the 64 lower-case hexadecimal digits of the SHA-256 digest of the canonical
 * bytes, so a file written by hand and the same file saved have the same hash.
 * </p>
 *
 * <p>
 * Applying a group: its operations apply in order to a copy of the tree, with the rules of RFC 6902 and a subset: no
 * operation but {@code test} uses the root pointer {@code ""}, no operation changes, removes or moves the
 * {@value Configuration#FORMAT} member of the root, and the {@code copy} operations of a group add at most the size of
 * the largest document the {@link JsonReader} accepts (ADR-0468). The copy is written by the writer, read again by the
 * reader, its header checked as at the opening, then given to the check of the format with resources that serve the
 * new bytes under the key of the document before the resources of the game. Only when all of this passes does the
 * document take the new content, and its revision grow by one; a refused group changes nothing. A new member is
 * appended to its object, a member set again keeps its place, and the order of the other members never changes.
 * </p>
 *
 * <p>
 * Recorded group, undo and redo: the document returns each group as recorded, with a {@code test} of the current
 * value inserted before each {@code replace}, {@code remove} and {@code move} (of the value at its {@code from}) that
 * the tests right before it do not already make; the recorded group is the one a journal keeps and the one redo
 * applies again. It keeps the inverse of each group that changed something: {@link #undo()} applies it through the
 * same path as any group (checked, revision plus one) and moves it to the redo stack, {@link #redo()} applies the
 * recorded group again, and a new group empties the redo stack; a refused undo or redo changes neither the stacks nor
 * the document. A group applied with {@code merge} as the continuation of the last one (a slider dragged through many
 * values) joins it as one undo step when both replace exactly the same pointers. The undo stack holds at most
 * {@link #DEFAULT_HISTORY_LIMIT} groups by default ({@link #setHistoryLimit(int)}); the oldest is dropped.
 * </p>
 *
 * <p>
 * The revision is {@code 0} at the opening and grows by one at each group applied, an undo and a redo included; it is
 * never reused, so a revision names one content of one opening. After each change the root is read again from the
 * canonical bytes, so that its lines, columns and JSON paths are those of the file as it will be saved.
 * </p>
 *
 * <p>
 * Holds no stream, file or native resource and needs no closing. Not thread-safe: one thread uses it at a time, and
 * the check runs on that thread; the root it gives is immutable and may be read by any thread once published.
 * </p>
 *
 * @since 11.0.0
 */
public final class EditDocument
{
    /** Default largest number of groups the undo stack holds. */
    public static final int DEFAULT_HISTORY_LIMIT = 256;
    /** Start of a hash, before the hexadecimal digits of the digest. */
    private static final String HASH_PREFIX = "sha-256:";

    /** Name of the digest algorithm, present on every Java platform and on Android since API 1. */
    private static final String ALGORITHM = "SHA-256";
    /** Bits of a hexadecimal digit. */
    private static final int DIGIT_BITS = 4;
    /** Mask of a hexadecimal digit. */
    private static final int DIGIT_MASK = 0xF;
    /** Radix of the hexadecimal digits. */
    private static final int HEX_RADIX = 16;
    /** Name of the argument in the message of a check. */
    private static final String RESOURCES_NAME = "Resources";

    /**
     * Opens a document.
     *
     * @param bytes The bytes of the file, in UTF-8 (never {@code null}); not kept.
     * @param key The resource key of the file, the source of the errors (never {@code null}).
     * @param format The format of the file, with its check (never {@code null}).
     * @param resources The resources of the game, or of the folder of the file, that its check reads through; they
     *            serve the content checked under {@code key} first (never {@code null}).
     * @return The document, at revision {@code 0}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the bytes are not a JSON document the reader accepts, the root is not an object,
     *             the format is missing or not the one given, the version is missing or not an integer, or the check
     *             of the format refuses the file; located in the file as given.
     * @throws ResourceException If the check cannot read a resource it needs.
     */
    public static EditDocument open(byte[] bytes, ResourceKey key, EditFormat format, Resources resources)
    {
        Checks.notNull(bytes, "Bytes");
        Checks.notNull(key, "Key");
        Checks.notNull(format, "Format");
        Checks.notNull(resources, RESOURCES_NAME);
        final JsonObject root = Content.read(bytes, key.path());
        Content.checkHeader(root, format.name());
        final EditDocument document = new EditDocument(key, format, resources);
        document.check(bytes, root);
        document.take(Content.of(Node.of(root), document.writer, key.path(), format.name()));
        return document;
    }

    /**
     * Computes the hash of canonical bytes.
     *
     * @param bytes The bytes.
     * @return {@code sha-256:} followed by the 64 lower-case hexadecimal digits of their SHA-256 digest.
     */
    private static String hash(byte[] bytes)
    {
        final MessageDigest digest;
        try
        {
            digest = MessageDigest.getInstance(ALGORITHM);
        }
        catch (final NoSuchAlgorithmException exception)
        {
            throw new IllegalStateException(ALGORITHM, exception);
        }
        final byte[] sum = digest.digest(bytes);
        final StringBuilder text = new StringBuilder(HASH_PREFIX);
        for (int i = 0; i < sum.length; i++)
        {
            text.append(Character.forDigit(sum[i] >> DIGIT_BITS & DIGIT_MASK, HEX_RADIX));
            text.append(Character.forDigit(sum[i] & DIGIT_MASK, HEX_RADIX));
        }
        return text.toString();
    }

    /** Writer of the canonical bytes, reused. */
    private final JsonWriter writer = new JsonWriter();
    /** Undo and redo stacks. */
    private final History history = new History(DEFAULT_HISTORY_LIMIT);
    /** Resource key of the file. */
    private final ResourceKey key;
    /** Format of the file, with its check. */
    private final EditFormat format;
    /** Resources of the game, read by the check behind the content to check. */
    private final Resources resources;
    /** Private tree of the content. */
    private Node tree;
    /** Canonical bytes of the tree. */
    private byte[] bytes;
    /** Root read from the canonical bytes. */
    private JsonObject root;
    /** Hash of the canonical bytes. */
    private String hash;
    /** Version of the file. */
    private int version;
    /** Revision, from {@code 0}. */
    private int revision;

    /**
     * Creates a document; its content is set by {@link #take(Content)}.
     *
     * @param key The resource key of the file.
     * @param format The format of the file.
     * @param resources The resources of the game.
     */
    private EditDocument(ResourceKey key, EditFormat format, Resources resources)
    {
        this.key = key;
        this.format = format;
        this.resources = resources;
    }

    /**
     * Returns the resource key of the file.
     *
     * @return The key (never {@code null}).
     */
    public ResourceKey getKey()
    {
        return key;
    }

    /**
     * Returns the format of the file.
     *
     * @return The text of the {@value Configuration#FORMAT} member of the root, which never changes (never
     *         {@code null}).
     */
    public String getFormat()
    {
        return format.name();
    }

    /**
     * Returns the schema of the format of the file.
     *
     * @return The schema of its {@link EditFormat}, {@code null} if the format has none.
     */
    public Schema getSchema()
    {
        return format.schema();
    }

    /**
     * Returns the version of the file.
     *
     * @return The {@value Configuration#VERSION} member of the root.
     */
    public int getVersion()
    {
        return version;
    }

    /**
     * Returns the revision.
     *
     * @return The revision: {@code 0} at the opening, one more at each group applied, an undo and a redo included.
     */
    public int getRevision()
    {
        return revision;
    }

    /**
     * Returns the hash of the content.
     *
     * @return {@code sha-256:} followed by the 64 lower-case hexadecimal digits of the SHA-256 digest of the
     *         canonical bytes (never {@code null}).
     */
    public String getHash()
    {
        return hash;
    }

    /**
     * Returns the root of the content, read from the canonical bytes.
     *
     * @return The root object, immutable, with the key as source and the lines and columns of the canonical bytes
     *         (never {@code null}).
     */
    public JsonObject getRoot()
    {
        return root;
    }

    /**
     * Returns the canonical bytes.
     *
     * @return The bytes the {@link JsonWriter} writes for the content, in UTF-8; a new array owned by the caller.
     */
    public byte[] toBytes()
    {
        return Arrays.copyOf(bytes, bytes.length);
    }

    /**
     * Returns resources that serve this file as edited: the canonical bytes of this revision under the key of the
     * document, every other key from other resources. A game reads the file through its own loader, or the engine's,
     * that takes resources and a key: {@code new ParticleLoader(document.over(resources)).load(document.getKey())}
     * gives the definition after the change, and the files it names come from the game (ADR-0468).
     *
     * @param game The resources that serve the other files, those of the game (never {@code null}); also read by the
     *            resources returned when they are used, so it stays open.
     * @return The resources, read only: a later change of the document does not change what they serve.
     * @throws IllegalArgumentException If {@code game} is {@code null}.
     */
    public Resources over(Resources game)
    {
        Checks.notNull(game, RESOURCES_NAME);
        return EditedResources.over(game, key, bytes);
    }

    /**
     * Applies a group of operations as a new undo step; a refused group changes nothing.
     *
     * @param group The group (never {@code null}).
     * @return The group as recorded: the group applied, with a {@code test} of the current value inserted before each
     *         {@code replace}, {@code remove} and {@code move} that the group does not already test.
     * @throws IllegalArgumentException If {@code group} is {@code null}.
     * @throws DefinitionException If an operation breaks a rule of RFC 6902 or of the subset (the source is the key,
     *             the path the JSON path of the pointer that failed, line and column
     *             {@link DefinitionException#UNKNOWN}, the message such as
     *             {@code Operation 2 (replace): no member maxSped}), the writer refuses the new content, the new
     *             header is not valid, or the check of the format refuses the new content (located in the new
     *             canonical bytes).
     * @throws ResourceException If the check cannot read a resource it needs.
     */
    public OperationGroup apply(OperationGroup group)
    {
        return apply(group, false);
    }

    /**
     * Applies a group of operations; a refused group changes nothing.
     *
     * <p>
     * A group that changes something empties the redo stack and becomes a new undo step, or, with {@code merge}, joins
     * the last step when it was applied right before (no undo or redo in between) and both replace exactly the same
     * pointers and do nothing but replace and test (a slider dragged through many values): the step then undoes both
     * at once. A group that changes nothing (only tests) leaves both stacks unchanged.
     * </p>
     *
     * @param group The group (never {@code null}).
     * @param merge {@code true} to join the last step when the group continues it.
     * @return The group as recorded: the group applied, with a {@code test} of the current value inserted before each
     *         {@code replace}, {@code remove} and {@code move} that the group does not already test.
     * @throws IllegalArgumentException If {@code group} is {@code null}.
     * @throws DefinitionException If an operation breaks a rule, the writer refuses the new content, the new header is
     *             not valid, or the check of the format refuses the new content, as {@link #apply(OperationGroup)}.
     * @throws ResourceException If the check cannot read a resource it needs.
     */
    public OperationGroup apply(OperationGroup group, boolean merge)
    {
        Checks.notNull(group, "Group");
        final Patch patch = change(group);
        final OperationGroup recorded = patch.getRecorded(group.getLabel());
        history.applied(recorded, patch.getInverse(group.getLabel()), merge);
        return recorded;
    }

    /**
     * Tells whether a group can be undone.
     *
     * @return {@code true} if the undo stack is not empty.
     */
    public boolean canUndo()
    {
        return history.canUndo();
    }

    /**
     * Undoes the last group: applies its inverse as any group (checked, revision plus one) and moves it to the redo
     * stack; a refused undo changes neither the stacks nor the document.
     *
     * @return The inverse as recorded, with its tests: the group a journal keeps for the undo.
     * @throws IllegalStateException If there is nothing to undo.
     * @throws DefinitionException If the inverse breaks a rule or the check of the format refuses its result (a check
     *             that changed since the group applied).
     * @throws ResourceException If the check cannot read a resource it needs.
     */
    public OperationGroup undo()
    {
        if (!history.canUndo())
        {
            throw new IllegalStateException("Nothing to undo");
        }
        final OperationGroup inverse = history.getUndo();
        final Patch patch = change(inverse);
        history.undone();
        return patch.getRecorded(inverse.getLabel());
    }

    /**
     * Returns the number of groups that can be undone, so that an editor of several documents knows the order of their
     * changes: it grows with a group, not with one merged in the last group, and comes down with an undo.
     *
     * @return The number of groups of the undo stack, at most the history limit.
     */
    public int getUndoCount()
    {
        return history.getUndoCount();
    }

    /**
     * Tells whether a group can be redone.
     *
     * @return {@code true} if the redo stack is not empty.
     */
    public boolean canRedo()
    {
        return history.canRedo();
    }

    /**
     * Redoes the last group undone: applies its recorded group again as any group (checked, revision plus one) and
     * moves it back to the undo stack; a refused redo changes neither the stacks nor the document.
     *
     * @return The recorded group applied again.
     * @throws IllegalStateException If there is nothing to redo.
     * @throws DefinitionException If the group breaks a rule or the check of the format refuses its result (a check
     *             that changed since the group was undone).
     * @throws ResourceException If the check cannot read a resource it needs.
     */
    public OperationGroup redo()
    {
        if (!history.canRedo())
        {
            throw new IllegalStateException("Nothing to redo");
        }
        final OperationGroup recorded = history.getRedo();
        final Patch patch = change(recorded);
        history.redone(patch.getInverse(recorded.getLabel()));
        return patch.getRecorded(recorded.getLabel());
    }

    /**
     * Sets the largest number of groups the undo stack holds, {@link #DEFAULT_HISTORY_LIMIT} at the opening; its
     * oldest groups beyond it are dropped.
     *
     * @param limit The limit, at least {@code 1}.
     * @throws IllegalArgumentException If {@code limit} is below {@code 1}.
     */
    public void setHistoryLimit(int limit)
    {
        Checks.positive(limit, "History limit");
        history.setLimit(limit);
    }

    /**
     * Finds the test of a group that fails, without changing the document: the operations apply in order to a copy
     * of the tree, as {@link #apply(OperationGroup)} does, up to the first that breaks a rule.
     *
     * @param group The group.
     * @return The index of the operation that broke a rule if it is a {@code test}, {@code -1} if the operations apply
     *         up to the end or the first to break a rule is another operation, which {@link #apply(OperationGroup)}
     *         then refuses with its own message.
     */
    int findFailedTest(OperationGroup group)
    {
        final Patch patch = new Patch(tree.copy(), key.path());
        final int size = group.size();
        int index = 0;
        DefinitionException error = null;
        try
        {
            while (index < size)
            {
                patch.apply(group.get(index), index);
                index++;
            }
        }
        catch (final DefinitionException exception)
        {
            error = exception;
        }
        int failed = -1;
        if (error != null && group.get(index).getKind() == Operation.Kind.TEST)
        {
            failed = index;
        }
        return failed;
    }

    /**
     * Applies a group to a copy of the tree, checks the result and takes it; changes nothing on an error.
     *
     * @param group The group.
     * @return The application, which gives the recorded group and the inverse.
     * @throws DefinitionException If an operation breaks a rule, the writer refuses the new content, the new header is
     *             not valid, or the check refuses the new content.
     */
    private Patch change(OperationGroup group)
    {
        final Node copy = tree.copy();
        final Patch patch = new Patch(copy, key.path());
        final int size = group.size();
        for (int i = 0; i < size; i++)
        {
            patch.apply(group.get(i), i);
        }
        final Content content = Content.of(copy, writer, key.path(), format.name());
        check(content.getBytes(), content.getRoot());
        take(content);
        revision++;
        return patch;
    }

    /**
     * Runs the check of the format on content served under the key of the document first.
     *
     * @param content The bytes of the content.
     * @param object The root read from them.
     * @throws DefinitionException If the check refuses the content.
     */
    private void check(byte[] content, JsonObject object)
    {
        format.check().check(object, EditedResources.over(resources, key, content), key);
    }

    /**
     * Takes a content checked.
     *
     * @param content The content.
     */
    private void take(Content content)
    {
        tree = content.getTree();
        bytes = content.getBytes();
        root = content.getRoot();
        hash = hash(bytes);
        version = content.getVersion();
    }
}
