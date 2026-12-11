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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * One definition file opened for editing (ADR-0332 decisions 1, 2 and 6, REQ-EDIT-007, REQ-EDIT-001).
 *
 * <p>
 * A document has its resource key, its format (the text of the {@value Configuration#FORMAT} member of its root),
 * its version (the {@value Configuration#VERSION} member, an integer), a revision and the hash of its content. It is
 * opened from the bytes of the file, read by the strict {@link JsonReader} of {@code core} with the key as source: a
 * root that is not an object, a format that is not the one given or a version that is not an integer cannot be
 * opened. Its content is a tree private to this module; a front-end reads it through {@link #getRoot()} and changes
 * it only by groups of {@link Operation}s.
 * </p>
 *
 * <p>
 * Canonical bytes: the bytes the {@link JsonWriter} of {@code core} writes for the tree, in its one layout (two
 * spaces of indentation, one member or element per line, a final line feed), the members in their order.
 * {@link #toBytes()} gives them; writing them to a file or a store is the caller's. The first save of a file written
 * by hand rewrites it in that layout without changing a value the engine reads ({@code 1.50} becomes {@code 1.5}, an
 * integer stays an integer); later saves change only the lines of the changed values. The hash is
 * {@value #HASH_PREFIX} followed by the 64 lower-case hexadecimal digits of the SHA-256 digest of the canonical
 * bytes, so a file written by hand and the same file saved have the same hash.
 * </p>
 *
 * <p>
 * Applying a group: its operations apply in order to a copy of the tree, with the rules of RFC 6902 and a subset: no
 * operation but {@code test} uses the root pointer {@code ""}, and no operation changes, removes or moves the
 * {@value Configuration#FORMAT} member of the root. The copy is written by the writer, read again by the reader and
 * its header checked as at the opening. Only when all of this passes does the document take the new content, and
 * its revision grow by one; a refused group changes nothing. A new member is appended to its object, a member set
 * again keeps its place, and the order of the other members never changes. The rules of the format itself are not
 * checked by this document.
 * </p>
 *
 * <p>
 * The revision is {@code 0} at the opening and grows by one at each group applied; it is never reused, so a revision
 * names one content of one opening. After each change the root is read again from the canonical bytes, so that its
 * lines, columns and JSON paths are those of the file as it will be saved.
 * </p>
 *
 * <p>
 * Holds no stream, file or native resource and needs no closing. Not thread-safe: one thread uses it at a time; the
 * root it gives is immutable and may be read by any thread once published.
 * </p>
 *
 * @since 11.0.0
 */
public final class EditDocument
{
    /** Start of a hash, before the hexadecimal digits of the digest. */
    public static final String HASH_PREFIX = "sha-256:";

    /** Name of the digest algorithm, present on every Java platform and on Android since API 1. */
    private static final String ALGORITHM = "SHA-256";
    /** Bits of a hexadecimal digit. */
    private static final int DIGIT_BITS = 4;
    /** Mask of a hexadecimal digit. */
    private static final int DIGIT_MASK = 0xF;
    /** Radix of the hexadecimal digits. */
    private static final int HEX_RADIX = 16;
    /** Error start: the format is not the expected one. */
    private static final String ERROR_FORMAT = "Unknown format ";
    /** End of the format error. */
    private static final String EXPECTED = ", expected ";
    /** Error start: the writer refused the tree. */
    private static final String ERROR_WRITE = "Cannot write the document: ";
    /** Reader of the documents; immutable and thread-safe. */
    private static final JsonReader READER = new JsonReader();

    /**
     * Opens a document.
     *
     * @param bytes The bytes of the file, in UTF-8 (never {@code null}); not kept.
     * @param key The resource key of the file, the source of the errors (never {@code null}).
     * @param format The format of the file, such as {@code lionengine.particles} (never {@code null}).
     * @return The document, at revision {@code 0}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws DefinitionException If the bytes are not a JSON document the reader accepts, the root is not an object,
     *             the format is missing or not the one given, or the version is missing or not an integer; located in
     *             the file as given.
     */
    public static EditDocument open(byte[] bytes, ResourceKey key, String format)
    {
        if (bytes == null || key == null || format == null)
        {
            throw new IllegalArgumentException("Bytes, key and format must not be null");
        }
        final JsonObject root = READER.read(bytes, key.path()).asObject();
        checkHeader(root, format);
        final EditDocument document = new EditDocument(key, format);
        document.commit(Node.of(root));
        return document;
    }

    /**
     * Checks the header of a root: its format and its version.
     *
     * @param root The root.
     * @param format The expected format.
     * @return The version.
     * @throws DefinitionException If the format is missing or not the expected one, or the version is missing or not
     *             an {@code int}.
     */
    private static int checkHeader(JsonObject root, String format)
    {
        final Configuration header = new Configuration(root);
        final String actual = header.getString(Configuration.FORMAT);
        if (!format.equals(actual))
        {
            throw header.createError(Configuration.FORMAT, ERROR_FORMAT + actual + EXPECTED + format);
        }
        return header.getInt(Configuration.VERSION);
    }

    /**
     * Computes the hash of canonical bytes.
     *
     * @param bytes The bytes.
     * @return {@value #HASH_PREFIX} followed by the 64 lower-case hexadecimal digits of their SHA-256 digest.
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
    /** Resource key of the file. */
    private final ResourceKey key;
    /** Format of the file. */
    private final String format;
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
     * Creates a document; its content is set by {@link #commit(Node)}.
     *
     * @param key The resource key of the file.
     * @param format The format of the file.
     */
    private EditDocument(ResourceKey key, String format)
    {
        this.key = key;
        this.format = format;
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
        return format;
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
     * @return The revision: {@code 0} at the opening, one more at each group applied.
     */
    public int getRevision()
    {
        return revision;
    }

    /**
     * Returns the hash of the content.
     *
     * @return {@value #HASH_PREFIX} followed by the 64 lower-case hexadecimal digits of the SHA-256 digest of the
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
     * Applies a group of operations; a refused group changes nothing.
     *
     * @param group The group (never {@code null}).
     * @return The group as recorded: the group applied.
     * @throws IllegalArgumentException If {@code group} is {@code null}.
     * @throws DefinitionException If an operation breaks a rule of RFC 6902 or of the subset (the source is the key,
     *             the path the JSON path of the pointer that failed, line and column
     *             {@link DefinitionException#UNKNOWN}, the message such as
     *             {@code Operation 2 (replace): no member maxSped}), the writer refuses the new content, or the new
     *             header is not valid (located in the new canonical bytes).
     */
    public OperationGroup apply(OperationGroup group)
    {
        if (group == null)
        {
            throw new IllegalArgumentException("Group must not be null");
        }
        final Node copy = tree.copy();
        final Patch patch = new Patch(copy, key.path());
        final int size = group.size();
        for (int i = 0; i < size; i++)
        {
            patch.apply(group.get(i), i);
        }
        commit(copy);
        revision++;
        return group;
    }

    /**
     * Takes a new content once it is written, read again and its header checked; changes nothing on an error.
     *
     * @param content The new tree.
     * @throws DefinitionException If the writer refuses the tree or the header is not valid.
     */
    private void commit(Node content)
    {
        final byte[] canonical;
        writer.reset();
        try
        {
            content.write(writer);
            canonical = writer.toBytes();
        }
        catch (final IllegalArgumentException | IllegalStateException exception)
        {
            throw new DefinitionException(ERROR_WRITE + exception.getMessage(),
                                          key.path(),
                                          DefinitionException.UNKNOWN,
                                          DefinitionException.UNKNOWN,
                                          null);
        }
        final JsonValue read = READER.read(canonical, key.path());
        final JsonObject object = read.asObject();
        final int newVersion = checkHeader(object, format);
        tree = content;
        bytes = canonical;
        root = object;
        hash = hash(canonical);
        version = newVersion;
    }
}
