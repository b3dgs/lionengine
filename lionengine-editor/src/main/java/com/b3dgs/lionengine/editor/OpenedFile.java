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
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;

/**
 * A data file of a {@link Workspace} opened as a document: its document, the resources its check reads through, the
 * hash of its content when last saved or opened, and the bytes last read from or written to the disk (ADR-0359).
 *
 * <p>
 * The document is opened with the edit format of its format ({@link EditorRegistry#getEditFormat(String)}), its key
 * its path below the nearest folder holding it whose path ends with a resource root of the registry, else below the
 * folder of the project, as the command {@code apply} finds it ({@link DataFiles#locate}), and the resources of that
 * folder: a journal of the workspace applies to the same files with {@code apply}.
 * </p>
 */
final class OpenedFile
{
    /**
     * Opens the document of a data file.
     *
     * @param file The file, absolute and normalized.
     * @param folder The folder of the project holding it.
     * @param registry The registry of the formats and the resource roots.
     * @param bytes The content of the file.
     * @return The file opened.
     * @throws DefinitionException If the file is not valid JSON, its format has no edit format, or the document refuses
     *             it.
     * @throws ResourceException If the check of its format cannot read a resource it needs.
     */
    static OpenedFile open(File file, File folder, EditorRegistry registry, byte[] bytes)
    {
        final DataFiles.Location location = DataFiles.locate(file, folder, registry.getRoots());
        final JsonValue root = new JsonReader().read(bytes, location.key());
        final String format = ValidateCommand.formatOf(root);
        final EditFormat edit = format == null ? null : registry.getEditFormat(format);
        if (edit == null)
        {
            throw new DefinitionException("No edit format for the format " + format, root, null, null);
        }
        final Resources resources = new Resources(new FileProvider(location.folder()));
        final EditDocument document = EditDocument.open(bytes, new ResourceKey(location.key()), edit, resources);
        return new OpenedFile(file, folder, edit, resources, document, bytes);
    }

    /** The file, absolute and normalized. */
    private final File file;
    /** The folder of the project holding the file. */
    private final File folder;
    /** The edit format of the document. */
    private final EditFormat format;
    /** The resources the check of the document reads through. */
    private final Resources resources;
    /** The document. */
    private EditDocument document;
    /** The hash of the document when last opened or saved. */
    private String saved;
    /** The bytes last read from or written to the file. */
    private byte[] disk;

    /**
     * Creates an opened file.
     *
     * @param file The file, absolute and normalized.
     * @param folder The folder of the project holding the file.
     * @param format The edit format of the document.
     * @param resources The resources the check of the document reads through.
     * @param document The document, just opened.
     * @param disk The bytes read from the file.
     */
    private OpenedFile(File file,
                       File folder,
                       EditFormat format,
                       Resources resources,
                       EditDocument document,
                       byte[] disk)
    {
        this.file = file;
        this.folder = folder;
        this.format = format;
        this.resources = resources;
        this.document = document;
        this.disk = disk;
        saved = document.getHash();
    }

    /**
     * Returns the file.
     *
     * @return The file, absolute and normalized.
     */
    File getFile()
    {
        return file;
    }

    /**
     * Returns the folder of the project holding the file.
     *
     * @return The folder.
     */
    File getFolder()
    {
        return folder;
    }

    /**
     * Returns the document.
     *
     * @return The document, the one opened last.
     */
    EditDocument getDocument()
    {
        return document;
    }

    /**
     * Tells whether the document changed since it was last opened or saved.
     *
     * @return {@code true} if the hash of its content differs from the one it had then.
     */
    boolean isChanged()
    {
        return !saved.equals(document.getHash());
    }

    /**
     * Tells whether the file changed on the disk since it was last read or written.
     *
     * @param bytes The content of the file now.
     * @return {@code true} if it differs from the bytes last read or written.
     */
    boolean isChangedOnDisk(byte[] bytes)
    {
        return !Arrays.equals(disk, bytes);
    }

    /**
     * Takes the content of the file on the disk as seen, the document being kept.
     *
     * @param bytes The content of the file now.
     */
    void seen(byte[] bytes)
    {
        disk = bytes;
    }

    /**
     * Opens the document again from the content of the file, its changes dropped.
     *
     * @param bytes The content of the file.
     * @throws DefinitionException If the document refuses the content.
     * @throws ResourceException If the check of its format cannot read a resource it needs.
     */
    void reload(byte[] bytes)
    {
        document = EditDocument.open(bytes, document.getKey(), format, resources);
        disk = bytes;
        saved = document.getHash();
    }

    /**
     * Saves the document: its canonical bytes opened again with the engine reader of its format (the round trip),
     * then written to a temporary file of the folder of the file moved over it, or written as a new file when the file
     * no longer exists.
     *
     * @return The bytes written.
     * @throws DefinitionException If the reader refuses the bytes; the file is unchanged.
     * @throws ResourceException If the check of its format cannot read a resource it needs; the file is unchanged.
     * @throws IOException If the file cannot be written; the file is unchanged.
     */
    byte[] save() throws IOException
    {
        final byte[] bytes = document.toBytes();
        EditDocument.open(bytes, document.getKey(), format, resources);
        if (file.isFile())
        {
            ApplyCommand.replace(file, bytes);
        }
        else
        {
            Files.write(file.toPath(), bytes);
        }
        disk = bytes;
        saved = document.getHash();
        return bytes;
    }
}
