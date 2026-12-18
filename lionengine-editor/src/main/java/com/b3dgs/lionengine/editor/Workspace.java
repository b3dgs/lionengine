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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;

/**
 * The project of the desktop editor, without a window: its data files by format with their problems, the documents
 * opened, the journal of the session, save and save all, and the files changed on the disk (REQ-EDIT-012,
 * REQ-EDIT-007, REQ-EDIT-001, REQ-EDIT-003, REQ-EDIT-010, desktop-editor.md decisions 8 to 11, ADR-0361).
 *
 * <p>
 * Project: one or more folders, read with the formats and the resource roots of an {@link EditorRegistry} filled by
 * the extensions of a launcher. Each folder is walked as the command {@code validate} walks it, in name order, for
 * its files named {@code *.json} and also {@code *.autotile} (the auto-tiling rules files a game names so), leaving
 * out the folders {@code target} and {@code node_modules} and the hidden folders; a file found under two folders is
 * listed once. Each file is checked when the project opens, by the code of {@code validate} ({@link Validator}), read
 * with the resources of its resource root, else of the folder of the project holding it: {@link #getFiles()} gives
 * each with its format and its problem, {@link #getProblems()} the problems. A file that cannot be read has a problem
 * without location. The list of the files is the one found at the opening.
 * </p>
 *
 * <p>
 * Documents: {@link #open(File)} opens a data file as an {@link EditDocument} with the edit format of its format
 * ({@link EditorRegistry#getEditFormat(String)}), one document per file, its key its path below the folder read, as
 * the command {@code apply} finds it. A file the engine reader of its format refuses, or of a format the registry does
 * not know, cannot be opened (decision 8): it is shown as text and fixed in a text editor. Every group, undo and redo
 * goes through the one {@link Journal} of the session ({@link #getJournal()}, decision 9), kept in memory and written
 * to a file only by {@link #writeJournal(File)}; a group the document refuses changes nothing, adds nothing to the
 * journal, and its {@link com.b3dgs.lionengine.DefinitionException} names the field and the rule. Undo and redo are
 * those of each document, with its history limit.
 * </p>
 *
 * <p>
 * Saving (decision 10): only when asked, {@link #save(File)} or {@link #saveAll()}. The canonical bytes of the
 * document ({@link EditDocument#toBytes()}) are opened again by the engine reader of the format, then written to a
 * temporary file of the folder of the file moved over it; a failure leaves the file unchanged. A document is changed
 * ({@link #isChanged(File)}) while the hash of its content differs from the one it had when opened or last saved, so
 * a group undone back to that content is no longer a change. A saved file is checked again. {@link #checkDisk()}
 * compares each opened file with the bytes last read or written: a file changed on the disk is checked again, and its
 * document opened again when it is not changed, or closed when the file can no longer be opened; when it is changed,
 * the user is asked ({@link WorkspaceChange#CONFLICT}), and answers with {@link #reload(File)} or by keeping it.
 * </p>
 *
 * <p>
 * The workspace writes nothing but the files saved and the journal written: the editor's own state is kept apart, in
 * a per-user folder (decision 11). It holds no stream once a file is read or written. Not thread-safe: the thread that
 * drives it, the Swing event thread of the desktop editor, makes every call; the listeners are called on it.
 * </p>
 *
 * @since 11.0.0
 */
public final class Workspace
{
    /** Prefix of the problem of a file that cannot be read. */
    static final String CANNOT_READ = "Cannot read the file: ";
    /** Error of a file that is not a data file of the project. */
    private static final String NOT_DATA = "Not a data file of the project: ";

    /**
     * Returns a file as the workspace names it.
     *
     * @param file The file (never {@code null}).
     * @return The file, absolute and normalized.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    private static File normalize(File file)
    {
        if (file == null)
        {
            throw new IllegalArgumentException("File must not be null");
        }
        return file.getAbsoluteFile().toPath().normalize().toFile();
    }

    /** The registry. */
    private final EditorRegistry registry;
    /** The check of the files. */
    private final Validator validator;
    /** The folders of the project. */
    private final List<File> folders;
    /** The data files, in the order found. */
    private final List<ProjectFile> fileList = new ArrayList<>();
    /** The view of the data files. */
    private final List<ProjectFile> files = Collections.unmodifiableList(fileList);
    /** The folder of the project holding each data file, by index. */
    private final List<File> fileFolders = new ArrayList<>();
    /** The index of each data file. */
    private final Map<File, Integer> indexes = new HashMap<>();
    /** The documents opened, by file, in opening order. */
    private final Map<File, OpenedFile> opened = new LinkedHashMap<>();
    /** The journal of the session. */
    private final Journal journal = new Journal();
    /** The listeners. */
    private final List<WorkspaceListener> listeners = new ArrayList<>();

    /**
     * Opens a project: finds its data files and checks each.
     *
     * @param registry The registry of the formats and the resource roots, filled by the extensions (never
     *            {@code null}).
     * @param folders The folders of the project, at least one (never {@code null}, no {@code null} element).
     * @throws IllegalArgumentException If an argument is {@code null}, no folder is given, or a path is not an existing
     *             folder.
     */
    public Workspace(EditorRegistry registry, List<File> folders)
    {
        if (registry == null || folders == null || folders.isEmpty())
        {
            throw new IllegalArgumentException("Registry and at least one folder are required");
        }
        this.registry = registry;
        validator = new Validator(registry);
        final List<File> list = new ArrayList<>(folders.size());
        for (final File folder : folders)
        {
            final File path = normalize(folder);
            if (!path.isDirectory())
            {
                throw new IllegalArgumentException("Not a folder: " + folder);
            }
            list.add(path);
        }
        this.folders = Collections.unmodifiableList(list);
        for (final File folder : this.folders)
        {
            scan(folder);
        }
    }

    /**
     * Returns the registry the project is read with.
     *
     * @return The registry given at the opening: its formats, its trait factories and the inspectors its extensions
     *         register (ADR-0362).
     * @since 11.0.0
     */
    public EditorRegistry getRegistry()
    {
        return registry;
    }

    /**
     * Returns the folders of the project.
     *
     * @return The folders, absolute and normalized, in the order given; unmodifiable.
     */
    public List<File> getFolders()
    {
        return folders;
    }

    /**
     * Returns the data files of the project.
     *
     * @return The files with their format and problem, folder by folder in name order; an unmodifiable view that
     *         follows the checks.
     */
    public List<ProjectFile> getFiles()
    {
        return files;
    }

    /**
     * Returns a data file of the project.
     *
     * @param file The file (never {@code null}).
     * @return The file with its format and problem, {@code null} if it is not a data file of the project.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    public ProjectFile getFile(File file)
    {
        final Integer index = indexes.get(normalize(file));
        return index == null ? null : fileList.get(index.intValue());
    }

    /**
     * Returns the resources a data file is read with (object-editors.md, "Resources of a file", ADR-0370): those of
     * the nearest folder holding it whose path ends with a resource root of the registry, else of the folder of the
     * project holding it, as {@code validate} checks it and its document is opened (ADR-0342 decision 2). A preview
     * loads through them what the file names, the image of a sheet or the sheet of an object, by the keys the game
     * uses.
     *
     * @param file A data file of the project (never {@code null}).
     * @return New resources over that folder; they hold no stream.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @since 11.0.0
     */
    public Resources getResources(File file)
    {
        return new Resources(new FileProvider(getFolder(file)));
    }

    /**
     * Returns the resources a data file is read with, in the state of the editor (playtest-bots.md batch 2,
     * ADR-0421; public for the blocks of the level tab, ADR-0437): those of {@link #getResources(File)}, the documents
     * opened from the same folder giving their edited bytes.
     *
     * @param file A data file of the project (never {@code null}).
     * @return New read-only resources; they hold no stream.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @since 11.0.0
     */
    public Resources getEditedResources(File file)
    {
        final File folder = getFolder(file);
        final Map<ResourceKey, byte[]> edited = new HashMap<>();
        for (final Map.Entry<File, OpenedFile> entry : opened.entrySet())
        {
            if (folder.equals(getFolder(entry.getKey())))
            {
                final EditDocument document = entry.getValue().getDocument();
                edited.put(document.getKey(), document.toBytes());
            }
        }
        return new Resources(new EditedProvider(new FileProvider(folder), edited));
    }

    /**
     * Returns the resource key of a data file (the stage map, ADR-0438): its path in the folder of its resources.
     *
     * @param file A data file of the project.
     * @return The key.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     */
    ResourceKey getKey(File file)
    {
        final File path = normalize(file);
        final Integer index = indexes.get(path);
        if (index == null)
        {
            throw new IllegalArgumentException(NOT_DATA + file);
        }
        return DataFiles.key(path, fileFolders.get(index.intValue()), registry.getRoots());
    }

    /**
     * Finds the data file of a resource key (playtest-bots.md batch 2, ADR-0421): the first file of the project, in the
     * order of {@link #getFiles()}, whose key under the folder of its resources is the key given.
     *
     * @param key The resource key, as a file names another (never {@code null}).
     * @return The file, absolute and normalized, {@code null} if none.
     */
    File findData(String key)
    {
        File found = null;
        final int count = fileList.size();
        for (int i = 0; found == null && i < count; i++)
        {
            final File file = fileList.get(i).file();
            if (key.equals(DataFiles.locate(file, fileFolders.get(i), registry.getRoots()).key()))
            {
                found = file;
            }
        }
        return found;
    }

    /**
     * Returns the folder of the resources of a data file.
     *
     * @param file A data file of the project.
     * @return The folder.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     */
    private File getFolder(File file)
    {
        final File path = normalize(file);
        final Integer index = indexes.get(path);
        if (index == null)
        {
            throw new IllegalArgumentException(NOT_DATA + file);
        }
        return DataFiles.locate(path, fileFolders.get(index.intValue()), registry.getRoots()).folder();
    }

    /**
     * Returns the problems of the project.
     *
     * @return The problems of the data files, in the order of the files; a new list.
     */
    public List<Problem> getProblems()
    {
        final List<Problem> problems = new ArrayList<>();
        final int count = fileList.size();
        for (int i = 0; i < count; i++)
        {
            final ProjectFile file = fileList.get(i);
            if (file.hasProblem())
            {
                problems.add(file.problem());
            }
        }
        return problems;
    }

    /**
     * Tells whether a data file can be opened as a document.
     *
     * @param file The file (never {@code null}).
     * @return {@code true} if it is a data file of the project, of a format the registry knows, without problem.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    public boolean canOpen(File file)
    {
        final ProjectFile data = getFile(file);
        return data != null && isOpenable(data);
    }

    /**
     * Opens a data file as a document, or returns its document when it is opened.
     *
     * @param file A data file of the project (never {@code null}).
     * @return The document of the file.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not valid JSON, its format has no edit format, or
     *             the engine reader of its format refuses it (decision 8); located in the file.
     * @throws ResourceException If the reader of its format cannot read a resource it needs.
     */
    public EditDocument open(File file) throws IOException
    {
        final File path = normalize(file);
        OpenedFile document = opened.get(path);
        if (document == null)
        {
            final Integer index = indexes.get(path);
            if (index == null)
            {
                throw new IllegalArgumentException(NOT_DATA + file);
            }
            final byte[] bytes = Files.readAllBytes(path.toPath());
            document = OpenedFile.open(path, fileFolders.get(index.intValue()), registry, bytes);
            opened.put(path, document);
            fire(WorkspaceChange.OPENED, path);
        }
        return document.getDocument();
    }

    /**
     * Returns the document of a data file.
     *
     * @param file The file (never {@code null}).
     * @return The document, {@code null} if the file is not opened.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    public EditDocument getDocument(File file)
    {
        final OpenedFile document = opened.get(normalize(file));
        return document == null ? null : document.getDocument();
    }

    /**
     * Returns the data files opened as documents.
     *
     * @return The files, absolute and normalized, in opening order; a new list.
     */
    public List<File> getOpened()
    {
        return new ArrayList<>(opened.keySet());
    }

    /**
     * Applies a group to the document of a file, through the journal of the session, as a new undo step.
     *
     * @param file An opened data file (never {@code null}).
     * @param group The group (never {@code null}).
     * @return The group as recorded, the one the journal keeps.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, naming the field and the
     *             rule; nothing changes.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing changes.
     */
    public OperationGroup apply(File file, OperationGroup group)
    {
        return apply(file, group, false);
    }

    /**
     * Applies a group to the document of a file, through the journal of the session, joining the last undo step when
     * {@code merge} is set and the group continues it ({@link EditDocument#apply(OperationGroup, boolean)}).
     *
     * @param file An opened data file (never {@code null}).
     * @param group The group (never {@code null}).
     * @param merge {@code true} for the second and later changes of one gesture.
     * @return The group as recorded, the one the journal keeps.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the group, naming the field and the
     *             rule; nothing changes.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing changes.
     */
    public OperationGroup apply(File file, OperationGroup group, boolean merge)
    {
        final OpenedFile document = require(file);
        final OperationGroup recorded = journal.apply(document.getDocument(), group, merge);
        fire(WorkspaceChange.CHANGED, document.getFile());
        return recorded;
    }

    /**
     * Undoes the last group of the document of a file, through the journal of the session.
     *
     * @param file An opened data file (never {@code null}).
     * @return The group applied, as recorded.
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened or its document has nothing to undo.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the undo; nothing changes.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing changes.
     */
    public OperationGroup undo(File file)
    {
        final OpenedFile document = require(file);
        final OperationGroup recorded = journal.undo(document.getDocument());
        fire(WorkspaceChange.CHANGED, document.getFile());
        return recorded;
    }

    /**
     * Redoes the last group undone of the document of a file, through the journal of the session.
     *
     * @param file An opened data file (never {@code null}).
     * @return The group applied, as recorded.
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened or its document has nothing to redo.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the redo; nothing changes.
     * @throws ResourceException If the check of the format cannot read a resource it needs; nothing changes.
     */
    public OperationGroup redo(File file)
    {
        final OpenedFile document = require(file);
        final OperationGroup recorded = journal.redo(document.getDocument());
        fire(WorkspaceChange.CHANGED, document.getFile());
        return recorded;
    }

    /**
     * Tells whether the document of a file changed since it was opened or last saved.
     *
     * @param file An opened data file (never {@code null}).
     * @return {@code true} if the hash of its content differs from the one it had then.
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     */
    public boolean isChanged(File file)
    {
        return require(file).isChanged();
    }

    /**
     * Tells whether a document of the workspace is changed: the question asked when the window closes.
     *
     * @return {@code true} if an opened document is changed.
     */
    public boolean hasChanges()
    {
        boolean changed = false;
        for (final OpenedFile document : opened.values())
        {
            changed = changed || document.isChanged();
        }
        return changed;
    }

    /**
     * Saves the document of a file: its canonical bytes opened again by the engine reader of its format, then
     * written over the file; the file is then checked again.
     *
     * @param file An opened data file (never {@code null}).
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     * @throws IOException If the file cannot be written; the file is unchanged. A file that no longer exists is
     *             written again.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader refuses the bytes; the file is unchanged.
     * @throws ResourceException If the reader cannot read a resource it needs; the file is unchanged.
     */
    public void save(File file) throws IOException
    {
        final OpenedFile document = require(file);
        final byte[] bytes = document.save();
        fire(WorkspaceChange.SAVED, document.getFile());
        update(check(document.getFile(), document.getFolder(), bytes));
    }

    /**
     * Saves every changed document, in opening order, as {@link #save(File)}; stops at the first failure, the
     * documents saved before it staying saved.
     *
     * @return The number of documents saved.
     * @throws IOException If a file cannot be written.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader of a format refuses the bytes of a document.
     * @throws ResourceException If a reader cannot read a resource it needs.
     */
    public int saveAll() throws IOException
    {
        int saved = 0;
        for (final File file : getOpened())
        {
            if (opened.get(file).isChanged())
            {
                save(file);
                saved++;
            }
        }
        return saved;
    }

    /**
     * Closes the document of a file, changed or not: the user was asked before.
     *
     * @param file An opened data file (never {@code null}).
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     */
    public void close(File file)
    {
        final OpenedFile document = require(file);
        opened.remove(document.getFile());
        fire(WorkspaceChange.CLOSED, document.getFile());
    }

    /**
     * Checks the files of the opened documents against the bytes last read or written: a file changed on the disk is
     * checked again; its document is opened again when it is not changed ({@link WorkspaceChange#RELOADED}), or
     * closed when the file can no longer be opened ({@link WorkspaceChange#CLOSED}); when it is changed, the file is
     * returned and notified ({@link WorkspaceChange#CONFLICT}), its new content taken as seen so that it is asked once.
     * A file that no longer exists is left as is: the next save of its document writes it again.
     *
     * @return The changed documents whose files changed on the disk: the questions to ask, in opening order.
     * @throws IOException If a file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If a document refuses the content its reader accepted.
     * @throws ResourceException If a reader cannot read a resource it needs.
     */
    public List<File> checkDisk() throws IOException
    {
        final List<File> conflicts = new ArrayList<>();
        for (final File file : getOpened())
        {
            if (file.isFile())
            {
                final OpenedFile document = opened.get(file);
                final byte[] bytes = Files.readAllBytes(file.toPath());
                if (document.isChangedOnDisk(bytes) && isConflict(document, bytes))
                {
                    conflicts.add(file);
                }
            }
        }
        return conflicts;
    }

    /**
     * Opens the document of a file again from the disk, its changes dropped: the answer to a
     * {@link WorkspaceChange#CONFLICT}. The file is checked again; when it can no longer be opened, its document is
     * closed.
     *
     * @param file An opened data file (never {@code null}).
     * @return The new document, {@code null} if the file can no longer be opened (its document closed, its problem
     *         given by {@link #getProblems()}).
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the document refuses the content its reader accepted.
     * @throws ResourceException If the reader cannot read a resource it needs.
     */
    public EditDocument reload(File file) throws IOException
    {
        final OpenedFile document = require(file);
        final byte[] bytes = Files.readAllBytes(document.getFile().toPath());
        reopen(document, update(check(document.getFile(), document.getFolder(), bytes)), bytes);
        return getDocument(document.getFile());
    }

    /**
     * Returns the journal of the session: every group, undo and redo applied through the workspace, in order.
     *
     * @return The journal, kept in memory.
     */
    public Journal getJournal()
    {
        return journal;
    }

    /**
     * Writes the journal of the session to a file the user chose, which the command {@code apply} reads.
     *
     * @param file The file, created or replaced (never {@code null}).
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IOException If the file cannot be written.
     */
    public void writeJournal(File file) throws IOException
    {
        Files.write(normalize(file).toPath(), journal.toBytes());
    }

    /**
     * Adds a listener of the changes.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If the listener is {@code null}.
     */
    public void addListener(WorkspaceListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Listener must not be null");
        }
        listeners.add(listener);
    }

    /**
     * Removes a listener of the changes.
     *
     * @param listener The listener, nothing done if it was not added.
     */
    public void removeListener(WorkspaceListener listener)
    {
        final int count = listeners.size();
        int index = -1;
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (listeners.get(i) == listener)
            {
                index = i;
            }
        }
        if (index >= 0)
        {
            listeners.remove(index);
        }
    }

    /**
     * Adds the data files of a folder of the project not listed yet, each checked.
     *
     * @param folder The folder, absolute and normalized.
     */
    private void scan(File folder)
    {
        final List<File> found = new ArrayList<>();
        DataFiles.collectProject(folder, found);
        for (final File child : found)
        {
            final File file = normalize(child);
            if (indexes.putIfAbsent(file, Integer.valueOf(fileList.size())) == null)
            {
                fileList.add(read(file, folder));
                fileFolders.add(folder);
            }
        }
    }

    /**
     * Reads and checks a data file.
     *
     * @param file The file, absolute and normalized.
     * @param folder The folder of the project holding it.
     * @return The file checked; a file that cannot be read has a problem without location.
     */
    private ProjectFile read(File file, File folder)
    {
        ProjectFile checked;
        try
        {
            checked = check(file, folder, Files.readAllBytes(file.toPath()));
        }
        catch (final IOException exception)
        {
            final String message = CANNOT_READ + ValidateCommand.describe(exception);
            checked = new ProjectFile(file, null, Problem.unlocated(file, message));
        }
        return checked;
    }

    /**
     * Checks the content of a data file with the code of {@code validate}.
     *
     * @param file The file, absolute and normalized.
     * @param folder The folder of the project holding it.
     * @param bytes The content of the file.
     * @return The file checked; a reader that cannot read a resource gives a problem without location.
     */
    private ProjectFile check(File file, File folder, byte[] bytes)
    {
        ProjectFile checked;
        try
        {
            checked = validator.check(file, folder, bytes);
        }
        catch (final ResourceException exception)
        {
            checked = new ProjectFile(file, null, Problem.unlocated(file, ValidateCommand.describe(exception)));
        }
        return checked;
    }

    /**
     * Replaces a data file checked again, notifying {@link WorkspaceChange#PROBLEM} when its format or its problem
     * changed.
     *
     * @param checked The file checked again.
     * @return The file checked.
     */
    private ProjectFile update(ProjectFile checked)
    {
        final int index = indexes.get(checked.file()).intValue();
        final ProjectFile old = fileList.set(index, checked);
        if (!old.equals(checked))
        {
            fire(WorkspaceChange.PROBLEM, checked.file());
        }
        return checked;
    }

    /**
     * Takes the new content of the file of a document: the file checked again, then the document opened again or
     * closed when it is not changed, the conflict notified when it is.
     *
     * @param document The opened file, changed on the disk.
     * @param bytes The content of the file on the disk.
     * @return {@code true} if the document is changed: the user is asked.
     */
    private boolean isConflict(OpenedFile document, byte[] bytes)
    {
        final ProjectFile checked = update(check(document.getFile(), document.getFolder(), bytes));
        final boolean conflict = document.isChanged();
        if (conflict)
        {
            document.seen(bytes);
            fire(WorkspaceChange.CONFLICT, document.getFile());
        }
        else
        {
            reopen(document, checked, bytes);
        }
        return conflict;
    }

    /**
     * Opens a document again from the content of its file, or closes it when the file can no longer be opened.
     *
     * @param document The opened file.
     * @param checked The file checked with that content.
     * @param bytes The content of the file.
     */
    private void reopen(OpenedFile document, ProjectFile checked, byte[] bytes)
    {
        if (isOpenable(checked))
        {
            document.reload(bytes);
            fire(WorkspaceChange.RELOADED, document.getFile());
        }
        else
        {
            opened.remove(document.getFile());
            fire(WorkspaceChange.CLOSED, document.getFile());
        }
    }

    /**
     * Tells whether a data file checked can be opened as a document.
     *
     * @param file The file checked.
     * @return {@code true} if it has a format the registry knows and no problem.
     */
    private boolean isOpenable(ProjectFile file)
    {
        final boolean known = file.hasFormat() && registry.getReader(file.format()) != null;
        return known && !file.hasProblem();
    }

    /**
     * Returns the opened file of a data file.
     *
     * @param file The file.
     * @return The opened file.
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     */
    private OpenedFile require(File file)
    {
        final OpenedFile document = opened.get(normalize(file));
        if (document == null)
        {
            throw new IllegalStateException("File not opened: " + file);
        }
        return document;
    }

    /**
     * Notifies the listeners of a change.
     *
     * @param change The change.
     * @param file The file concerned.
     */
    private void fire(WorkspaceChange change, File file)
    {
        final int count = listeners.size();
        for (int i = 0; i < count; i++)
        {
            listeners.get(i).notifyWorkspaceChanged(change, file);
        }
    }
}
