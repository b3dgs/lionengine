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
import java.io.PrintStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.ReplayResult;

/**
 * The command {@code apply <journal> <folder>...}: applies the groups of an operation journal to the data files under
 * the folders (REQ-EDIT-010, REQ-EDIT-001, ADR-0337 decision 1, edit-documents.md, "Command apply").
 *
 * <p>
 * The journal is read and checked against its schema. Each group names its document by its resource key, found under
 * the folders by {@link ApplyDocuments}; the documents are opened with the edit format of their format, the groups
 * replayed in order ({@link Journal#replay(java.util.Collection)}), and each document where at least one group applied
 * is written back whole, to a temporary file of its folder then moved over the old file. A group skipped or refused is
 * reported on the standard output, one line each, as {@code journal:group N: skipped (document D, reason)} with the
 * journal as given and N the index of the group counted from {@code 0}, then a summary line
 * {@code Applied A of N groups to F files.}. Exit code {@link CommandLine#SUCCESS} when every group applied,
 * {@link CommandLine#INVALID} when a group was skipped or refused (the files whose groups applied are written),
 * {@link CommandLine#USAGE} when the journal is not valid, a folder is missing, or a file cannot be read or written.
 * </p>
 */
final class ApplyCommand
{
    /** Separator of a report and its reason. */
    private static final String SEPARATOR = ": ";

    /** The registry. */
    private final EditorRegistry registry;
    /** The standard output. */
    private final PrintStream out;
    /** The standard error. */
    private final PrintStream err;
    /** What writes a file. */
    private final FileSink sink;
    /** Whether a file could not be written. */
    private boolean failed;

    /**
     * Creates the command, writing the files to the disk.
     *
     * @param registry The registry of the formats and the resource roots.
     * @param out The standard output.
     * @param err The standard error.
     */
    ApplyCommand(EditorRegistry registry, PrintStream out, PrintStream err)
    {
        this(registry, out, err, ApplyCommand::replace);
    }

    /**
     * Creates the command.
     *
     * @param registry The registry of the formats and the resource roots.
     * @param out The standard output.
     * @param err The standard error.
     * @param sink What writes a file.
     */
    ApplyCommand(EditorRegistry registry, PrintStream out, PrintStream err, FileSink sink)
    {
        this.registry = registry;
        this.out = out;
        this.err = err;
        this.sink = sink;
    }

    /**
     * Runs the command.
     *
     * @param journalPath The journal file.
     * @param folderPaths The folders holding the data files, at least one.
     * @return The exit code.
     */
    int run(String journalPath, List<String> folderPaths)
    {
        final Journal journal = readJournal(journalPath);
        final List<File> folders = folders(folderPaths);
        final int code;
        if (journal == null || folders == null)
        {
            code = CommandLine.USAGE;
        }
        else
        {
            code = apply(journalPath, journal, folders);
        }
        return code;
    }

    /**
     * Replaces a file with bytes: written to a temporary file of its folder, then moved over the file.
     *
     * @param file The file, existing.
     * @param bytes The new content.
     * @throws IOException If the temporary file cannot be written or moved.
     */
    static void replace(File file, byte[] bytes) throws IOException
    {
        final Path target = file.toPath().toAbsolutePath();
        final Path temporary = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
        try
        {
            if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix"))
            {
                Files.setPosixFilePermissions(temporary, Files.getPosixFilePermissions(target));
            }
            Files.write(temporary, bytes);
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Reads the journal, reporting its error.
     *
     * @param path The file.
     * @return The journal, {@code null} if it cannot be read or is not valid.
     */
    private Journal readJournal(String path)
    {
        Journal journal = null;
        try
        {
            journal = Journal.read(Files.readAllBytes(new File(path).toPath()), path);
        }
        catch (final IOException exception)
        {
            err.println("Cannot read " + path + SEPARATOR + ValidateCommand.describe(exception));
        }
        catch (final DefinitionException exception)
        {
            err.println(Diagnostics.line(path, exception));
        }
        return journal;
    }

    /**
     * Checks the folders, reporting the missing ones.
     *
     * @param paths The folders given.
     * @return The folders, {@code null} if one is missing or is not a folder.
     */
    private List<File> folders(List<String> paths)
    {
        final List<File> folders = new ArrayList<>();
        boolean missing = false;
        for (final String path : paths)
        {
            final File folder = new File(path);
            if (folder.isDirectory())
            {
                folders.add(folder);
            }
            else
            {
                err.println("No such folder: " + path);
                missing = true;
            }
        }
        return missing ? null : folders;
    }

    /**
     * Replays the journal on the documents under the folders, writes them back and reports.
     *
     * @param path The journal, as given.
     * @param journal The journal.
     * @param folders The folders.
     * @return The exit code.
     */
    private int apply(String path, Journal journal, List<File> folders)
    {
        final Set<String> keys = new LinkedHashSet<>();
        for (int i = 0; i < journal.size(); i++)
        {
            keys.add(journal.get(i).getDocument());
        }
        final ApplyDocuments documents = new ApplyDocuments(registry, err);
        documents.open(keys, folders);
        final List<ApplyDocuments.Opened> opened = documents.getOpened();
        final List<EditDocument> list = new ArrayList<>(opened.size());
        for (final ApplyDocuments.Opened document : opened)
        {
            list.add(document.document());
        }
        final ReplayResult result = journal.replay(list);
        final Set<String> applied = report(path, result, documents);
        final int files = write(opened, applied);
        out.println("Applied " + result.getApplied() + " of " + result.getEntries().size() + " groups to " + files
                    + " files.");
        final int code;
        if (failed || documents.isUnreadable())
        {
            code = CommandLine.USAGE;
        }
        else if (result.isComplete())
        {
            code = CommandLine.SUCCESS;
        }
        else
        {
            code = CommandLine.INVALID;
        }
        return code;
    }

    /**
     * Reports the groups not applied.
     *
     * @param path The journal, as given.
     * @param result The result of the replay.
     * @param documents The documents, for the reason a key could not be opened.
     * @return The keys of the documents where a group applied.
     */
    private Set<String> report(String path, ReplayResult result, ApplyDocuments documents)
    {
        final Set<String> applied = new LinkedHashSet<>();
        for (final ReplayResult.Entry entry : result.getEntries())
        {
            if (entry.status() == ReplayResult.Status.APPLIED)
            {
                applied.add(entry.document());
            }
            else
            {
                final String failure = documents.getFailure(entry.document());
                out.println(path + ":group "
                            + entry.index()
                            + SEPARATOR
                            + entry.status().name().toLowerCase(Locale.ROOT)
                            + " (document "
                            + entry.document()
                            + ", "
                            + (failure == null ? entry.reason() : failure)
                            + ")");
            }
        }
        return applied;
    }

    /**
     * Writes back the documents where a group applied.
     *
     * @param documents The documents opened.
     * @param applied The keys of those where a group applied.
     * @return The number of files written.
     */
    private int write(List<ApplyDocuments.Opened> documents, Set<String> applied)
    {
        int written = 0;
        for (final ApplyDocuments.Opened opened : documents)
        {
            if (applied.contains(opened.document().getKey().path()))
            {
                try
                {
                    sink.write(opened.file(), opened.document().toBytes());
                    written++;
                }
                catch (final IOException exception)
                {
                    final String file = opened.file().getPath();
                    err.println("Cannot write " + file + SEPARATOR + ValidateCommand.describe(exception));
                    failed = true;
                }
            }
        }
        return written;
    }

    /**
     * What writes a file.
     */
    @FunctionalInterface
    interface FileSink
    {
        /**
         * Writes the new content of a file.
         *
         * @param file The file, existing.
         * @param bytes The new content.
         * @throws IOException If the file cannot be written.
         */
        void write(File file, byte[] bytes) throws IOException;
    }
}
