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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;

/**
 * The content of a document in its canonical form: its tree, the bytes the {@link JsonWriter} writes for it, the root
 * read again from them and its version (ADR-0332 decisions 1 and 6, ADR-0343 decision 6).
 */
final class Content
{
    /** Error start: the format is not the expected one. */
    private static final String ERROR_FORMAT = "Unknown format ";
    /** End of the format error. */
    private static final String EXPECTED = ", expected ";
    /** Error start: the writer refused the tree. */
    private static final String ERROR_WRITE = "Cannot write the document: ";
    /** Reader of the documents; immutable and thread-safe. */
    private static final JsonReader READER = new JsonReader();

    /**
     * Reads the root object of a document.
     *
     * @param bytes The bytes, in UTF-8.
     * @param source The source of the errors: the resource key of the document.
     * @return The root object.
     * @throws DefinitionException If the bytes are not a JSON document the reader accepts, or the root is not an
     *             object.
     */
    static JsonObject read(byte[] bytes, String source)
    {
        return READER.read(bytes, source).asObject();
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
    static int checkHeader(JsonObject root, String format)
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
     * Writes a tree, reads it again and checks its header.
     *
     * @param tree The tree.
     * @param writer The writer, reused.
     * @param source The source of the errors: the resource key of the document.
     * @param format The expected format.
     * @return The content in its canonical form.
     * @throws DefinitionException If the writer refuses the tree or the header is not valid.
     */
    static Content of(Node tree, JsonWriter writer, String source, String format)
    {
        final byte[] canonical;
        writer.reset();
        try
        {
            tree.write(writer);
            canonical = writer.toBytes();
        }
        catch (final IllegalArgumentException | IllegalStateException exception)
        {
            final DefinitionException error = new DefinitionException(ERROR_WRITE + exception.getMessage(),
                                                                      source,
                                                                      DefinitionException.UNKNOWN,
                                                                      DefinitionException.UNKNOWN,
                                                                      null);
            error.initCause(exception);
            throw error;
        }
        final JsonObject object = read(canonical, source);
        return new Content(tree, canonical, object, checkHeader(object, format));
    }

    /** The tree. */
    private final Node tree;
    /** Its canonical bytes. */
    private final byte[] bytes;
    /** The root read from them. */
    private final JsonObject root;
    /** Its version. */
    private final int version;

    /**
     * Creates a content.
     *
     * @param tree The tree.
     * @param bytes Its canonical bytes.
     * @param root The root read from them.
     * @param version Its version.
     */
    private Content(Node tree, byte[] bytes, JsonObject root, int version)
    {
        this.tree = tree;
        this.bytes = bytes;
        this.root = root;
        this.version = version;
    }

    /**
     * Returns the tree.
     *
     * @return The tree.
     */
    Node getTree()
    {
        return tree;
    }

    /**
     * Returns the canonical bytes.
     *
     * @return The bytes, shared: never changed.
     */
    byte[] getBytes()
    {
        return bytes;
    }

    /**
     * Returns the root read from the canonical bytes.
     *
     * @return The root.
     */
    JsonObject getRoot()
    {
        return root;
    }

    /**
     * Returns the version.
     *
     * @return The {@value Configuration#VERSION} member of the root.
     */
    int getVersion()
    {
        return version;
    }
}
