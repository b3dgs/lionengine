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
package com.b3dgs.lionengine.edit.live;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The in-game editor of a running game: edit documents changed between two steps, live reloaders, the simulation
 * paused, stepped or slowed, and the journal of the run (ADR-0335 decisions 1, 2 and 6, ADR-0349, REQ-EDIT-004,
 * REQ-EDIT-005, REQ-EDIT-007).
 *
 * <p>
 * <b>The game decides.</b> The editor is off unless the game creates it, on the runtime thread, in the profile it
 * chooses ({@link EditProfile#DEVELOPMENT} in a development build; {@link EditProfile#PLAYER} is refused until phase
 * E7), with the inbox of its loop, its resources, the edit formats of the formats it lets the editor open and the save
 * store of the journal. It registers a {@link LiveReloader} per format it wants followed, and closes the editor with
 * the scene that created it.
 * </p>
 *
 * <p>
 * <b>Documents.</b> A document is opened the first time it is needed ({@link #getDocument(ResourceKey)}, or the first
 * change of its file delivered), from the bytes of the game's resources, in the edit format whose name is the
 * {@code format} member of the file, and kept until the editor is closed. The development profile writes nothing in
 * the project nor in the resources: the game keeps reading its files as they are, and the changes reach what it built
 * from them through the reloaders.
 * </p>
 *
 * <p>
 * <b>Changes between two steps.</b> {@link #post(ResourceKey, OperationGroup, boolean)}, {@link #postUndo(ResourceKey)}
 * and {@link #postRedo(ResourceKey)} post an event to the inbox, from any thread; the loop delivers it on the runtime
 * thread at the start of its next iteration, before any step, paused or not, so a change is never applied during a
 * step. At the delivery the editor opens the document if needed, applies the group (or the undo, or the redo) through
 * the journal of the run, then calls the reloaders of the format of the document, in the order they were registered.
 * A refused change (the document refuses the group, its file cannot be opened, nothing to undo or redo) changes
 * nothing and enters no journal; a reloader that fails leaves the document and the journal changed, the objects it did
 * not update as they were. Either is reported: kept as {@link #getLastRefusal()}, counted by
 * {@link #getRefusalCount()} and logged as a warning with its exception; the loop goes on. Undo and redo name the
 * document whose last change they take back or apply again: each document has its own history
 * ({@link EditDocument#undo()}).
 * </p>
 *
 * <p>
 * <b>Simulation.</b> The editor controls the simulation of the game, not the loop: the loop keeps its fixed steps, and
 * the game asks {@link #stepsWorld()} once per step whether to step its world, which then always steps by the fixed
 * step of the loop. Running: always; paused ({@link #pause()}): never; after {@link #step()}: once, then paused; slowed
 * ({@link #setSlowdown(int)} 2 or 4): every second or fourth step. A new editor runs; its interface (batch 5 of the
 * in-game editor) pauses when it opens.
 * </p>
 *
 * <p>
 * <b>Journal.</b> Every change applied, undo and redo included, is added in order to the journal of the run, which
 * starts empty. {@link #save()} writes it to the save store under {@link #JOURNAL} ({@value #JOURNAL_PATH}), replacing
 * the journal of the previous save; {@link #close()} saves it too. The command {@code apply} of the editor writes it to
 * the project files.
 * </p>
 *
 * <p>
 * Threads: the posts from any thread; everything else on the runtime thread, with the loop. No allocation per step
 * while nothing is posted; a change allocates (an event, a group, the document written and read again) at the rate of
 * the gestures.
 * </p>
 *
 * @since 11.0.0
 */
public final class LiveEditor
{
    /** Path of the journal in the save store. */
    public static final String JOURNAL_PATH = "edit/journal.json";
    /** Key of the journal in the save store. */
    public static final ResourceKey JOURNAL = new ResourceKey(JOURNAL_PATH);

    /** Slowdown of a running world: every step. */
    public static final int NORMAL = Simulation.NORMAL;
    /** Slowdown of half the speed: every second step. */
    public static final int HALF = Simulation.HALF;
    /** Slowdown of a quarter of the speed: every fourth step. */
    public static final int QUARTER = Simulation.QUARTER;

    /** Message of a refused change, followed by the key. */
    private static final String REFUSED = "Edit refused: ";
    /** Message of a closed editor. */
    private static final String CLOSED = "Editor closed";

    /**
     * Checks a key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If {@code null}.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException("Key must not be null");
        }
    }

    /** The profile. */
    private final EditProfile profile;
    /** The inbox of the loop. */
    private final Inbox inbox;
    /** The resources of the game. */
    private final Resources resources;
    /** The store of the journal. */
    private final SaveStore store;
    /** The log of the refusals. */
    private final Log log;
    /** The edit formats, by name. */
    private final Map<String, EditFormat> formats = new HashMap<>();
    /** The reloaders, by the name of their format. */
    private final Map<String, List<LiveReloader>> reloaders = new HashMap<>();
    /** The documents opened, by key. */
    private final Map<ResourceKey, EditDocument> documents = new HashMap<>();
    /** The journal of the run. */
    private final Journal journal = new Journal();
    /** The simulation of the game. */
    private final Simulation simulation = new Simulation();
    /** The reader of the format of a file. */
    private final JsonReader reader = new JsonReader();
    /** {@code true} once closed; read by the posts of any thread. */
    private volatile boolean closed;
    /** The last refusal, {@code null} if none. */
    private RuntimeException lastRefusal;
    /** The number of refusals. */
    private int refusals;

    /**
     * Creates an editor, running, with an empty journal.
     *
     * @param profile The profile; only {@link EditProfile#DEVELOPMENT} until phase E7 (never {@code null}).
     * @param inbox The inbox of the game loop (never {@code null}).
     * @param resources The resources of the game, which the documents are opened from and checked through (never
     *            {@code null}).
     * @param formats The edit formats of the files the editor may open, one per name (never {@code null}, no
     *            {@code null} element); copied.
     * @param store The store of the journal, over the writable storage of the game (never {@code null}).
     * @param log The log of the refusals (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, a format is {@code null} or named twice, or the
     *             profile is {@link EditProfile#PLAYER}.
     */
    public LiveEditor(EditProfile profile,
                      Inbox inbox,
                      Resources resources,
                      List<EditFormat> formats,
                      SaveStore store,
                      Log log)
    {
        if (profile == null || inbox == null || resources == null || formats == null)
        {
            throw new IllegalArgumentException("Profile, inbox, resources and formats must not be null");
        }
        if (store == null || log == null)
        {
            throw new IllegalArgumentException("Store and log must not be null");
        }
        if (profile == EditProfile.PLAYER)
        {
            throw new IllegalArgumentException("The player profile comes with phase E7");
        }
        this.profile = profile;
        this.inbox = inbox;
        this.resources = resources;
        this.store = store;
        this.log = log;
        for (int i = 0; i < formats.size(); i++)
        {
            addFormat(formats.get(i));
        }
    }

    /**
     * Returns the profile.
     *
     * @return The profile given at creation.
     */
    public EditProfile getProfile()
    {
        return profile;
    }

    /**
     * Registers the reloader of a format, called after the reloaders registered before it for that format.
     *
     * @param format The name of the format, such as {@code lionengine.particles} (never {@code null}).
     * @param reloader The reloader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the editor is closed.
     */
    public void register(String format, LiveReloader reloader)
    {
        if (format == null || reloader == null)
        {
            throw new IllegalArgumentException("Format and reloader must not be null");
        }
        checkOpen();
        List<LiveReloader> list = reloaders.get(format);
        if (list == null)
        {
            list = new ArrayList<>();
            reloaders.put(format, list);
        }
        list.add(reloader);
    }

    /**
     * Returns the document of a file, opened the first time it is needed. Runtime thread only.
     *
     * @param key The key of the file in the resources of the game (never {@code null}).
     * @return The document, kept until the editor is closed.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If the editor is closed.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format of the editor, or its
     *             edit format refuses it ({@link EditDocument#open}).
     * @throws ResourceException If the file cannot be read.
     */
    public EditDocument getDocument(ResourceKey key)
    {
        checkKey(key);
        checkOpen();
        EditDocument document = documents.get(key);
        if (document == null)
        {
            document = open(key);
            documents.put(key, document);
        }
        return document;
    }

    /**
     * Tells whether the document of a file is opened.
     *
     * @param key The key of the file.
     * @return {@code true} if it is opened and the editor not closed.
     */
    public boolean isOpened(ResourceKey key)
    {
        return documents.containsKey(key);
    }

    /**
     * Posts a group of operations on the document of a file, as a new undo step. Any thread.
     *
     * @param key The key of the file (never {@code null}).
     * @param group The group (never {@code null}).
     * @return {@code true} if the inbox accepted it, {@code false} if it is full or the editor closed.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean post(ResourceKey key, OperationGroup group)
    {
        return post(key, group, false);
    }

    /**
     * Posts a group of operations on the document of a file. Any thread.
     *
     * @param key The key of the file (never {@code null}).
     * @param group The group (never {@code null}).
     * @param merge {@code true} to join the last undo step of the document when the group continues it (a slider
     *            held, {@link EditDocument#apply(OperationGroup, boolean)}).
     * @return {@code true} if the inbox accepted it, {@code false} if it is full or the editor closed.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean post(ResourceKey key, OperationGroup group, boolean merge)
    {
        checkKey(key);
        if (group == null)
        {
            throw new IllegalArgumentException("Group must not be null");
        }
        return !closed && inbox.post(() -> deliverApply(key, group, merge));
    }

    /**
     * Posts the undo of the last change of the document of a file. Any thread.
     *
     * @param key The key of the file (never {@code null}).
     * @return {@code true} if the inbox accepted it, {@code false} if it is full or the editor closed.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public boolean postUndo(ResourceKey key)
    {
        checkKey(key);
        return !closed && inbox.post(() -> deliverHistory(key, true));
    }

    /**
     * Posts the redo of the last change undone of the document of a file. Any thread.
     *
     * @param key The key of the file (never {@code null}).
     * @return {@code true} if the inbox accepted it, {@code false} if it is full or the editor closed.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public boolean postRedo(ResourceKey key)
    {
        checkKey(key);
        return !closed && inbox.post(() -> deliverHistory(key, false));
    }

    /**
     * Returns the last refusal.
     *
     * @return The exception of the last change refused or reloader failed: a {@link DefinitionException} (with its
     *         source, path, registry id and parameter), a {@link ResourceException}, an {@link IllegalStateException}
     *         (nothing to undo or redo) or an {@link IllegalArgumentException} (an object of the game could not take
     *         the new content); {@code null} if none.
     */
    public RuntimeException getLastRefusal()
    {
        return lastRefusal;
    }

    /**
     * Returns the number of refusals.
     *
     * @return The number of changes refused and reloaders failed since the creation.
     */
    public int getRefusalCount()
    {
        return refusals;
    }

    /**
     * Returns the number of groups of the journal of the run.
     *
     * @return The changes applied, undo and redo included.
     */
    public int getJournalSize()
    {
        return journal.size();
    }

    /**
     * Pauses the world: {@link #stepsWorld()} answers {@code false} until a step or a resume.
     */
    public void pause()
    {
        simulation.pause();
    }

    /**
     * Resumes the world at its slowdown.
     */
    public void resume()
    {
        simulation.resume();
    }

    /**
     * Pauses the world if it runs and lets it make one step: {@link #stepsWorld()} answers {@code true} once.
     */
    public void step()
    {
        simulation.step();
    }

    /**
     * Tells whether the world is paused.
     *
     * @return {@code true} after {@link #pause()} or {@link #step()}, until {@link #resume()}.
     */
    public boolean isPaused()
    {
        return simulation.isPaused();
    }

    /**
     * Slows the running world: it steps every {@code slowdown} steps of the loop, by the fixed step, so a slowed game
     * stays deterministic. The count starts again from this step.
     *
     * @param slowdown {@link #NORMAL}, {@link #HALF} or {@link #QUARTER}.
     * @throws IllegalArgumentException If the value is another one.
     */
    public void setSlowdown(int slowdown)
    {
        simulation.setSlowdown(slowdown);
    }

    /**
     * Returns the slowdown.
     *
     * @return {@link #NORMAL} unless set.
     */
    public int getSlowdown()
    {
        return simulation.getSlowdown();
    }

    /**
     * Tells whether the game steps its world at this step of the loop. The game calls it once per step, from its update
     * callback, and steps its world only when it answers {@code true}. No allocation.
     *
     * @return {@code true} if the world steps now.
     */
    public boolean stepsWorld()
    {
        return simulation.stepsWorld();
    }

    /**
     * Writes the journal of the run to the save store under {@link #JOURNAL}, replacing the journal saved before.
     *
     * @throws IllegalStateException If the editor is closed.
     * @throws ResourceException If the store cannot write it.
     */
    public void save()
    {
        checkOpen();
        store.write(JOURNAL, journal.toBytes());
    }

    /**
     * Closes the editor: saves the journal, then drops its documents and reloaders; the changes still in the inbox are
     * ignored when delivered. A second call does nothing.
     *
     * @throws ResourceException If the store cannot write the journal; the editor is closed all the same.
     */
    public void close()
    {
        if (!closed)
        {
            try
            {
                save();
            }
            finally
            {
                closed = true;
                documents.clear();
                reloaders.clear();
            }
        }
    }

    /**
     * Tells whether the editor is closed.
     *
     * @return {@code true} after {@link #close()}.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Applies a group delivered by the inbox, then calls the reloaders.
     *
     * @param key The key of the file.
     * @param group The group.
     * @param merge {@code true} to join the last undo step.
     */
    private void deliverApply(ResourceKey key, OperationGroup group, boolean merge)
    {
        if (!closed)
        {
            try
            {
                final EditDocument document = getDocument(key);
                journal.apply(document, group, merge);
                reload(document);
            }
            catch (final DefinitionException | ResourceException exception)
            {
                refuse(key, exception);
            }
        }
    }

    /**
     * Undoes or redoes the last change of a document, delivered by the inbox, then calls the reloaders.
     *
     * @param key The key of the file.
     * @param undo {@code true} to undo, {@code false} to redo.
     */
    private void deliverHistory(ResourceKey key, boolean undo)
    {
        if (!closed)
        {
            try
            {
                final EditDocument document = getDocument(key);
                if (undo ? document.canUndo() : document.canRedo())
                {
                    takeBack(document, undo);
                    reload(document);
                }
                else
                {
                    refuse(key, new IllegalStateException((undo ? "Nothing to undo: " : "Nothing to redo: ") + key));
                }
            }
            catch (final DefinitionException | ResourceException exception)
            {
                refuse(key, exception);
            }
        }
    }

    /**
     * Undoes or redoes the last change of a document through the journal.
     *
     * @param document The document, which can undo or redo.
     * @param undo {@code true} to undo, {@code false} to redo.
     */
    private void takeBack(EditDocument document, boolean undo)
    {
        if (undo)
        {
            journal.undo(document);
        }
        else
        {
            journal.redo(document);
        }
    }

    /**
     * Calls the reloaders of the format of a changed document; a failure is reported.
     *
     * @param document The document.
     */
    private void reload(EditDocument document)
    {
        final List<LiveReloader> list = reloaders.get(document.getFormat());
        for (int i = 0; list != null && i < list.size(); i++)
        {
            try
            {
                list.get(i).reload(document);
            }
            catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
            {
                refuse(document.getKey(), exception);
            }
        }
    }

    /**
     * Reports a refusal.
     *
     * @param key The key of the file.
     * @param exception The refusal.
     */
    private void refuse(ResourceKey key, RuntimeException exception)
    {
        lastRefusal = exception;
        refusals++;
        log.log(LogLevel.WARNING, REFUSED + key.path(), exception);
    }

    /**
     * Opens the document of a file in the edit format named by its {@code format} member.
     *
     * @param key The key of the file.
     * @return The document.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format, or the edit format
     *             refuses it.
     * @throws ResourceException If the file cannot be read.
     */
    private EditDocument open(ResourceKey key)
    {
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        final JsonObject root = reader.read(bytes, key.path()).asObject();
        final String name = root.has(Configuration.FORMAT) ? root.get(Configuration.FORMAT).asString() : null;
        final EditFormat format = formats.get(name);
        if (format == null)
        {
            throw new DefinitionException("No edit format for the format " + name,
                                          key.path(),
                                          root.getLine(),
                                          root.getColumn(),
                                          root.getPath());
        }
        return EditDocument.open(bytes, key, format, resources);
    }

    /**
     * Adds an edit format.
     *
     * @param format The format.
     * @throws IllegalArgumentException If it is {@code null} or its name is already given.
     */
    private void addFormat(EditFormat format)
    {
        if (format == null || formats.put(format.name(), format) != null)
        {
            throw new IllegalArgumentException("A format is null or named twice");
        }
    }

    /**
     * Checks that the editor is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(CLOSED);
        }
    }
}
