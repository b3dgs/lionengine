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
import java.util.function.Function;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The project of the desktop editor, without a window: its data files by format with their problems, the documents
 * opened, the journal of the session, save and save all, and the files changed on the disk (REQ-EDIT-012,
 * REQ-EDIT-007, REQ-EDIT-001, REQ-EDIT-003, REQ-EDIT-010, desktop-editor.md, "Documents and journal", "Saving" and
 * "Files and formats", ADR-0361).
 *
 * <p>
 * Project: one or more folders, read with the formats and the resource roots of an {@link EditorRegistry} filled by
 * the extensions of a launcher. Each folder is walked as the command {@code validate} walks it, in name order, for
 * its files named {@code *.json} and also {@code *.autotile} (the auto-tiling rules files a game names so), leaving
 * out the folders {@code target} and {@code node_modules} and the hidden folders; a file found under two folders is
 * listed once. Each file is checked when the project opens, by the code of {@code validate} ({@link Validator}), read
 * with the resources of its resource root, else of the folder of the project holding it: {@link #getFiles()} gives
 * each with its format and its problem, {@link #getProblems()} the problems. A file that cannot be read has a problem
 * without location. The list of the files is the one found at the opening, until {@link #refresh()} looks for the files
 * created and deleted since.
 * </p>
 *
 * <p>
 * Documents: {@link #open(File)} opens a data file as an {@link EditDocument} with the edit format of its format
 * ({@link EditorRegistry#getEditFormat(String)}), one document per file, its key its path below the folder read, as
 * the command {@code apply} finds it. A file the engine reader of its format refuses, or of a format the registry does
 * not know, cannot be opened: it is shown as text and fixed in a text editor. Every group, undo and redo
 * goes through the one {@link Journal} of the session ({@link #getJournal()}), kept in memory and written
 * to a file only by {@link #writeJournal(File)}; a group the document refuses changes nothing, adds nothing to the
 * journal, and its {@link com.b3dgs.lionengine.DefinitionException} names the field and the rule. Undo and redo are
 * those of each document, with its history limit. A group is checked with the other documents as edited, saved or not
 * (ADR-0491), as a view and a playtest read them; an opening reads the files.
 * </p>
 *
 * <p>
 * Saving: only when asked, {@link #save(File)} or {@link #saveAll()}. The canonical bytes of the
 * document ({@link EditDocument#toBytes()}) are opened again by the engine reader of the format, then written to a
 * temporary file of the folder of the file moved over it; a failure leaves the file unchanged. A document is changed
 * ({@link #isChanged(File)}) while the hash of its content differs from the one it had when opened or last saved, so
 * a group undone back to that content is no longer a change. The save checks a document with the other documents as
 * edited, and writes no other file (ADR-0491); the saved file is then checked again as {@code validate} does, from the
 * disk: saved before a file it needs, it has a problem until that file is saved too, which
 * {@link #findUnsavedCauses(File)} names (ADR-0495). The file on the disk of another changed document that the save
 * breaks is found by a {@link SaveCheck} (ADR-0496). A save never drops a change
 * made on the disk since the file was read: it is refused once ({@link SaveConflictException}). {@link #checkDisk()}
 * compares each opened file with the bytes last read or written: a file changed on the disk is checked again, and its
 * document opened again when it is not changed, or closed when the file can no longer be opened; when it is changed,
 * the user is asked ({@link WorkspaceChange#CONFLICT}), and answers with {@link #reload(File)} or by keeping it.
 * </p>
 *
 * <p>
 * The workspace writes nothing but the files saved and the journal written: the editor's own state is kept apart, in
 * a per-user folder. It holds no stream once a file is read or written. Not thread-safe: the thread that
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
    /** The progress nobody follows. */
    private static final WorkspaceProgress NO_PROGRESS = (done, total) ->
    {
        // Nothing to tell
    };

    /**
     * Returns a file as the workspace names it.
     *
     * @param file The file (never {@code null}).
     * @return The file, absolute and normalized.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    private static File normalize(File file)
    {
        Checks.notNull(file, "File");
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
        this(registry, folders, NO_PROGRESS);
    }

    /**
     * Opens a project as {@link #Workspace(EditorRegistry, List)}, telling how far it is.
     *
     * @param registry The registry of the formats and the resource roots, filled by the extensions (never
     *            {@code null}).
     * @param folders The folders of the project, at least one (never {@code null}, no {@code null} element).
     * @param progress Told after each file checked, by the calling thread (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, no folder is given, or a path is not an existing
     *             folder.
     * @since 11.0.0
     */
    public Workspace(EditorRegistry registry, List<File> folders, WorkspaceProgress progress)
    {
        if (registry == null || folders == null || folders.isEmpty())
        {
            throw new IllegalArgumentException("Registry and at least one folder are required");
        }
        if (progress == null)
        {
            throw new IllegalArgumentException("Progress is required");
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
        list(new HashMap<>(), new ArrayList<>(), progress);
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
     * Returns the resources a data file is read with (object-editors.md, "Data of the game", ADR-0370): those of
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
     * Returns the resources a data file is read with, in the state of the editor (playtest-bots.md, "The agent server",
     * ADR-0421; public for the blocks of the level tab, ADR-0437): those of {@link #getResources(File)}, the documents
     * opened from the same folder giving their edited bytes, as they are now: a change made later is not seen, so a
     * play on another thread reads one state.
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
        return new Resources(new EditedProvider(new FileProvider(folder), edited::get));
    }

    /**
     * Returns the resources a view of a data file reads through (ADR-0480): as {@link #getEditedResources(File)}, but
     * each reading gives a document opened from the same folder as it is then, so that a view that reads its files
     * again follows their changes. Thread: the one that changes the documents.
     *
     * @param file A data file of the project (never {@code null}).
     * @return New read-only resources; they hold no stream.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @since 11.0.0
     */
    public Resources getLiveResources(File file)
    {
        final File folder = getFolder(file);
        return new Resources(new EditedProvider(new FileProvider(folder), key -> getEdited(folder, key)));
    }

    /**
     * Returns the content of a document as edited.
     *
     * @param folder The folder of its resources.
     * @param key Its key in them.
     * @return The bytes, {@code null} if no such document is opened.
     */
    private byte[] getEdited(File folder, ResourceKey key)
    {
        byte[] bytes = null;
        for (final Map.Entry<File, OpenedFile> entry : opened.entrySet())
        {
            final EditDocument document = entry.getValue().getDocument();
            if (key.equals(document.getKey()) && folder.equals(getFolder(entry.getKey())))
            {
                bytes = document.toBytes();
            }
        }
        return bytes;
    }

    /**
     * Returns the resource key of a data file (the stage map, ADR-0438): its path in the folder of its resources.
     *
     * @param file A data file of the project.
     * @return The key.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     */
    public ResourceKey getKey(File file)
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
     * Finds the data file of a resource key (playtest-bots.md, "The agent server", ADR-0421): the first file of the
     * project, in the order of {@link #getFiles()}, whose key under the folder of its resources is the key given.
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
    File getFolder(File file)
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
     * Finds the changed documents the problem of a data file comes from (ADR-0495): a level saved before the tileset it
     * was painted from is refused until the changes of that tileset are saved too. The file is checked again as it is
     * on the disk, with the changed documents of the same resources in the place of their files: those without which it
     * is refused are the causes. Saving them removes the problem. Nothing is written nor notified.
     *
     * @param file A data file of the project (never {@code null}).
     * @return The files of the changed documents, the file itself never among them, absolute and normalized, in opening
     *         order; a new list, empty if the file has no problem or a problem that saving the other files would not
     *         remove.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @since 11.0.0
     */
    public List<File> findUnsavedCauses(File file)
    {
        final File path = normalize(file);
        final File resources = getFolder(path);
        final int index = indexes.get(path).intValue();
        final List<OpenedFile> changed = new ArrayList<>();
        if (fileList.get(index).hasProblem())
        {
            for (final OpenedFile other : opened.values())
            {
                final File named = other.getFile();
                if (other.isChanged() && !path.equals(named) && resources.equals(getFolder(named)))
                {
                    changed.add(other);
                }
            }
        }
        final File folder = fileFolders.get(index);
        return UnsavedCauses.find(changed, edited -> !read(path, folder, edited).hasProblem());
    }

    /**
     * Checks a data file with every file as edited, saved or not (ADR-0495), as a group is checked: its document when
     * it is opened, else its file, the documents opened from the same resources in the place of their files. The
     * problem {@link #getFile(File)} gives, found on the disk, stays as it is.
     *
     * @param file A data file of the project.
     * @return The file checked.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @throws IOException If the file cannot be read.
     */
    ProjectFile checkEdited(File file) throws IOException
    {
        final File path = normalize(file);
        final File resources = getFolder(path);
        final EditDocument document = getDocument(path);
        final byte[] bytes = document == null ? Files.readAllBytes(path.toPath()) : document.toBytes();
        return check(path, fileFolders.get(indexes.get(path).intValue()), bytes, key -> getEdited(resources, key));
    }

    /**
     * Tells whether a data file can be opened as a document.
     *
     * @param file The file (never {@code null}).
     * @return {@code true} if it is opened, or a data file of the project, of a format the registry knows, without
     *         problem.
     * @throws IllegalArgumentException If the file is {@code null}.
     */
    public boolean canOpen(File file)
    {
        final ProjectFile data = getFile(file);
        return data != null && (opened.containsKey(data.file()) || isOpenable(data));
    }

    /**
     * Opens a data file as a document, or returns its document when it is opened.
     *
     * @param file A data file of the project (never {@code null}).
     * @return The document of the file.
     * @throws IllegalArgumentException If the file is {@code null} or not a data file of the project.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not valid JSON, its format has no edit format, or
     *             the engine reader of its format refuses it; located in the file.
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
            final File resources = getFolder(path);
            document = OpenedFile.open(path,
                                       fileFolders.get(index.intValue()),
                                       registry,
                                       bytes,
                                       key -> getEdited(resources, key));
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
     * Applies a group made elsewhere (the game of an attached session) to the document of a file by the replay rule,
     * through the journal of the session, as a new undo step ({@link Journal#replay(EditDocument, JournalGroup)},
     * ADR-0468): applied when its base is the hash of the document, otherwise only if it holds a {@code test} and every
     * test passes. A group skipped or refused changes nothing.
     *
     * @param file An opened data file (never {@code null}).
     * @param group The group (never {@code null}); refused if it names another document.
     * @return The report of the group: applied, or why not.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     */
    public ReplayResult.Entry replay(File file, JournalGroup group)
    {
        final OpenedFile document = require(file);
        final ReplayResult.Entry entry = journal.replay(document.getDocument(), group);
        if (entry.status() == ReplayResult.Status.APPLIED)
        {
            fire(WorkspaceChange.CHANGED, document.getFile());
        }
        return entry;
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
     * Saves the document of a file: its canonical bytes opened again by the engine reader of its format, then written
     * over the file; the file is then checked again, with the files that have a problem, which may have missed its new
     * content. The reader has the other documents as edited, but no other file is written (ADR-0491): saved before a
     * file it needs, the file has a problem ({@link #getProblems()}) until that one is saved
     * ({@link #findUnsavedCauses(File)}). A file changed on the
     * disk since it was last read or written is not written over: the change is notified
     * ({@link WorkspaceChange#CONFLICT}) and the save refused, its content taken as seen so that it is asked once, and
     * the next save writes over it.
     *
     * @param file An opened data file (never {@code null}).
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IllegalStateException If the file is not opened.
     * @throws SaveConflictException If the file was changed on the disk and no conflict told it yet; the file is
     *             unchanged.
     * @throws IOException If the file cannot be written; the file is unchanged. A file that no longer exists is
     *             written again.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader refuses the bytes; the file is unchanged.
     * @throws ResourceException If the reader cannot read a resource it needs; the file is unchanged.
     */
    public void save(File file) throws IOException
    {
        final OpenedFile document = require(file);
        refuseConflict(document);
        final byte[] bytes = document.save();
        fire(WorkspaceChange.SAVED, document.getFile());
        update(check(document.getFile(), document.getFolder(), bytes, DataFiles.NONE_EDITED));
        checkProblems();
    }

    /**
     * Saves every changed document, in opening order, as {@link #save(File)}; stops at the first failure, the
     * documents saved before it staying saved.
     *
     * @return The number of documents saved.
     * @throws SaveConflictException If a file was changed on the disk and no conflict told it yet.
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
     * Looks for the data files created and deleted in the folders of the project since it was opened or last refreshed
     * (ADR-0469): a new file is checked and added, a file that no longer exists is dropped unless its document is
     * opened (its next save writes it again). The change is notified once ({@link WorkspaceChange#FILES}). When a file
     * was added, the files with a problem are checked again, since the file they miss may be there.
     * The content of the other files is not read again.
     *
     * @return The files added, in the order of the list; empty if none.
     */
    public List<File> refresh()
    {
        final List<ProjectFile> before = List.copyOf(fileList);
        final List<File> beforeFolders = List.copyOf(fileFolders);
        final Map<File, ProjectFile> known = new HashMap<>();
        for (final ProjectFile file : before)
        {
            known.put(file.file(), file);
        }
        final List<File> added = new ArrayList<>();
        list(known, added, NO_PROGRESS);
        final int count = before.size();
        for (int i = 0; i < count; i++)
        {
            final File file = before.get(i).file();
            if (!indexes.containsKey(file) && opened.containsKey(file))
            {
                add(before.get(i), beforeFolders.get(i));
            }
        }
        if (!added.isEmpty() || fileList.size() < count)
        {
            fire(WorkspaceChange.FILES, folders.get(0));
        }
        if (!added.isEmpty())
        {
            checkProblems();
        }
        return added;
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
        final ProjectFile checked = check(document.getFile(), document.getFolder(), bytes, DataFiles.NONE_EDITED);
        reopen(document, update(checked), bytes);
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
     * Writes the journal of the session to a file the user chose, which the command {@code apply} reads; an existing
     * file is replaced as a saved one, by a temporary file moved over it.
     *
     * @param file The file, created or replaced (never {@code null}).
     * @throws IllegalArgumentException If the file is {@code null}.
     * @throws IOException If the file cannot be written; an existing file is unchanged.
     */
    public void writeJournal(File file) throws IOException
    {
        DataFiles.write(normalize(file), journal.toBytes());
    }

    /**
     * Adds a listener of the changes.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If the listener is {@code null}.
     */
    public void addListener(WorkspaceListener listener)
    {
        Checks.notNull(listener, "Listener");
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
     * Lists the data files of the folders of the project, in the place of the files listed before. The new files are
     * checked first, so that an unexpected exception of the code of a game leaves the list as it was.
     *
     * @param known The files checked before, taken as they are, filled with the new ones.
     * @param added Receives the files checked by this call, in the order of the list.
     * @param progress Told after each file.
     */
    private void list(Map<File, ProjectFile> known, List<File> added, WorkspaceProgress progress)
    {
        final Map<File, File> found = new LinkedHashMap<>();
        for (final File folder : folders)
        {
            final List<File> children = new ArrayList<>();
            DataFiles.collectProject(folder, children);
            for (final File child : children)
            {
                found.putIfAbsent(normalize(child), folder);
            }
        }
        int done = 0;
        progress.advance(done, found.size());
        for (final Map.Entry<File, File> entry : found.entrySet())
        {
            if (!known.containsKey(entry.getKey()))
            {
                known.put(entry.getKey(), read(entry.getKey(), entry.getValue(), DataFiles.NONE_EDITED));
                added.add(entry.getKey());
            }
            done++;
            progress.advance(done, found.size());
        }
        fileList.clear();
        fileFolders.clear();
        indexes.clear();
        for (final Map.Entry<File, File> entry : found.entrySet())
        {
            add(known.get(entry.getKey()), entry.getValue());
        }
    }

    /**
     * Adds a data file to the list.
     *
     * @param checked The file checked, not listed yet.
     * @param folder The folder of the project holding it.
     */
    private void add(ProjectFile checked, File folder)
    {
        indexes.put(checked.file(), Integer.valueOf(fileList.size()));
        fileList.add(checked);
        fileFolders.add(folder);
    }

    /**
     * Checks again the files with a problem, from the disk: a file they name may be there now, or saved with what they
     * miss. The file of an opened document that no longer exists is left as is.
     */
    private void checkProblems()
    {
        final int count = fileList.size();
        for (int i = 0; i < count; i++)
        {
            final ProjectFile file = fileList.get(i);
            if (file.hasProblem() && (file.file().isFile() || !opened.containsKey(file.file())))
            {
                update(read(file.file(), fileFolders.get(i), DataFiles.NONE_EDITED));
            }
        }
    }

    /**
     * Reads and checks a data file.
     *
     * @param file The file, absolute and normalized.
     * @param folder The folder of the project holding it.
     * @param edited Gives the bytes of a file of the same resources as edited, {@code null} to read the file.
     * @return The file checked; a file that cannot be read has a problem without location.
     */
    ProjectFile read(File file, File folder, Function<ResourceKey, byte[]> edited)
    {
        ProjectFile checked;
        try
        {
            checked = check(file, folder, Files.readAllBytes(file.toPath()), edited);
        }
        catch (final IOException exception)
        {
            final String message = CANNOT_READ + Problem.describe(exception);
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
     * @param edited Gives the bytes of a file of the same resources as edited, {@code null} to read the file.
     * @return The file checked; a reader that cannot read a resource gives a problem without location.
     */
    ProjectFile check(File file, File folder, byte[] bytes, Function<ResourceKey, byte[]> edited)
    {
        ProjectFile checked;
        try
        {
            checked = validator.check(file, folder, bytes, edited);
        }
        catch (final ResourceException exception)
        {
            checked = new ProjectFile(file, null, Problem.unlocated(file, Problem.describe(exception)));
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
        final ProjectFile checked = update(check(document.getFile(),
                                                 document.getFolder(),
                                                 bytes,
                                                 DataFiles.NONE_EDITED));
        final boolean conflict = document.isChanged();
        if (conflict)
        {
            notifyConflict(document, bytes);
        }
        else
        {
            reopen(document, checked, bytes);
        }
        return conflict;
    }

    /**
     * Takes the content of the disk as seen, and notifies the conflict.
     *
     * @param document The opened file, changed on the disk.
     * @param bytes The content of the file on the disk.
     */
    private void notifyConflict(OpenedFile document, byte[] bytes)
    {
        document.seen(bytes);
        fire(WorkspaceChange.CONFLICT, document.getFile());
    }

    /**
     * Refuses to write over the file of a document changed on the disk since it was last read or written.
     *
     * @param document The opened file.
     * @throws SaveConflictException If the file changed on the disk: its content is seen from now on.
     * @throws IOException If the file cannot be read.
     */
    private void refuseConflict(OpenedFile document) throws IOException
    {
        final File file = document.getFile();
        if (file.isFile())
        {
            final byte[] bytes = Files.readAllBytes(file.toPath());
            if (document.isChangedOnDisk(bytes))
            {
                update(check(file, document.getFolder(), bytes, DataFiles.NONE_EDITED));
                notifyConflict(document, bytes);
                throw new SaveConflictException(file);
            }
        }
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
    OpenedFile require(File file)
    {
        final OpenedFile document = opened.get(normalize(file));
        if (document == null)
        {
            throw new IllegalStateException("File not opened: " + file);
        }
        return document;
    }

    /**
     * Notifies the listeners of a change: those of the moment of the change, so that a listener may add or remove one.
     *
     * @param change The change.
     * @param file The file concerned.
     */
    private void fire(WorkspaceChange change, File file)
    {
        for (final WorkspaceListener listener : List.copyOf(listeners))
        {
            listener.notifyWorkspaceChanged(change, file);
        }
    }
}
