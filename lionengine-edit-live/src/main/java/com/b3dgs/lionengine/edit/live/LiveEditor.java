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

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.StringTable;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The in-game editor of a running game: edit documents changed between two steps, live reloaders, the simulation
 * paused, stepped or slowed, and the journal of the run (ADR-0335 decisions 1, 2 and 6, ADR-0349, REQ-EDIT-004,
 * REQ-EDIT-005, REQ-EDIT-007).
 *
 * <p>
 * <b>The game decides.</b> The editor is off unless the game creates it, on the runtime thread, in the profile it
 * chooses ({@link EditProfile#DEVELOPMENT} in a development build, with the save store of the journal;
 * {@link EditProfile#PLAYER} in any build, with the patches of the player, see below), with the inbox of its loop, its
 * resources and the edit formats of the formats it lets the editor open. It registers a {@link LiveReloader} per format
 * it wants followed, and closes the editor with the scene that created it.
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
 * ({@link #setSlowdown(int)} 2 or 4): every second or fourth step. A new editor runs; its interface pauses when it
 * opens.
 * </p>
 *
 * <p>
 * <b>Interface</b> (ADR-0335 decision 3, ADR-0354). {@link #openInterface(UiTheme, ImageCache, TextureStore,
 * LiveObjects, LiveFrontEnd)} opens it over the game, drawn with the {@code ui} module, and pauses the world; the game
 * then calls {@link #update(UiInput, ViewTransform, double)} once per step with the input it fills and the view of its
 * camera, and {@link #render(CommandBuffer, ViewTransform, int)} once per frame. It holds three parts:
 * </p>
 * <ul>
 * <li>the <b>selection</b>: a press of the pointer on no widget selects the last listed entry of the
 * {@link LiveObjects} under it, through the view of the camera (zoom included), or clears the selection; the selected
 * entry is outlined through the view;</li>
 * <li>the <b>inspector</b>, a panel at {@code (0, 2 * (row + }{@value #SPACING}{@code ))}, {@value #PANEL_WIDTH}
 * pixels wide, showing the page of the file of the selection: for an object definition, one button per trait (its
 * registry id) opening the page of its parameters, read through the schema of its trait in the registry of the
 * {@link LiveObjects}; for another file, the page of the parameters of the schema of its format, its {@code format}
 * and {@code version} left out. Each parameter is a widget by its type (a slider, a stepper, a toggle, a choice, or a
 * label showing a value not changed: a bounded integer or real a slider, a number without both bounds a stepper, a
 * boolean a toggle, a choice its values, any other type a label), every parameter with a {@link LiveFrontEnd#MOUSE
 * mouse} and the {@code basic} ones only on {@link LiveFrontEnd#TOUCH touch}; a group shows one row per member
 * ({@code size.start}), a range two ({@code speed.min}, {@code speed.max}), a list of fixed count of numbers, booleans
 * or choices one per item ({@code gravity.0}), each written at its own pointer; a page longer than the frame ends
 * with a {@code MORE} button opening the next rows; each change of a widget posts a group at
 * once, and the changes of one widget while the pointer stays held or a direction repeats merge into one undo step
 * ({@link #post(ResourceKey, OperationGroup, boolean)}); the widgets follow the document at each change of its
 * revision, undo and redo included. A back button, or {@code back}, closes the page of a trait, then the page of the
 * file and the selection;</li>
 * <li>the <b>controls bar</b>, a row at {@code (0, 0)} of buttons {@value #BUTTON_WIDTH} pixels wide: pause and
 * resume, step, the slowdowns 1, 1/2 and 1/4, undo and redo of the file shown, save and close, and below it a line
 * showing the message of the last refusal. It reads the pointer only, the keys going to the inspector.</li>
 * </ul>
 *
 * <p>
 * <b>Level mode</b> (ADR-0385). When the game set its level on its {@link LiveObjects}
 * ({@link LiveObjects#setLevel(ResourceKey, List)}) before opening the interface, listing each object of the
 * level with the key of the level and its index in the order of the level, the selection of such an object shows the
 * page of the level instead of the page of its file: a press held and moved more than
 * {@value com.b3dgs.lionengine.ui.ListBox#DRAG_DISTANCE} pixels drags the object and its release posts one move; a
 * press on no entry sets a point where a button of the page places one of the definitions the game offers, in the last
 * object layer; a button removes the selected object. Each gesture is one group of the document of the level
 * ({@link LevelEdits}), followed in the game by its {@link LevelReloader}.
 * </p>
 *
 * <p>
 * The bar and the page of the inspector are drawn over a background filled in the tooltip color of the theme
 * ({@link UiTheme#getTooltipColor()}), which covers the game under them.
 * </p>
 *
 * <p>
 * Rows are {@value #MOUSE_ROW} pixels high with a mouse and {@value #TOUCH_ROW} on touch, spaced by {@value #SPACING}.
 * The labels are English constants and the member names of the files. {@link #closeInterface()} (or its button) saves
 * the journal, resumes the world and closes the interface, releasing what its screens acquired.
 * </p>
 *
 * <p>
 * <b>Session</b> (ADR-0335 decision 4, ADR-0401). The session through which the desktop editor follows the game posts
 * the groups of the window with {@link #postRemote(JournalGroup)}: delivered as the other changes, applied by the
 * replay rule of the journal (as any group when its base is the hash of the document, otherwise only if all its
 * {@code test} operations pass), and refused for a format with no reloader. Each {@link LiveListener} is told of every
 * group applied and of every remote group refused; {@link #getDocuments()}, {@link #getJournalGroups()} and
 * {@link #isReloaded(String)} describe the documents to the session, and {@link #setNotice(String)} shows a line of
 * the session (the pairing code) where the controls bar shows a refusal.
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
 * <b>Player profile</b> (ADR-0335 decisions 1, 3, 5 and 6, REQ-EDIT-005, ADR-0411). Created with
 * {@link #LiveEditor(Inbox, Resources, List, PlayerPatches, StringTable, Log)}: the documents are opened through the
 * {@link PlayerPatches} (the shipped data with the patch of the player replayed), every change is checked by the
 * {@link PlayerScope} of the patches when it is delivered (a change out of scope is refused and reported as any refused
 * change), and {@link #save()} and {@link #close()} write the patch of each document changed (the groups of the patch
 * kept when it was opened, then the changes made since, an undone change left out), never the journal of the run; a
 * remote group is never posted ({@link #postRemote(JournalGroup)} answers {@code false}). The interface shows, for the
 * file of a selection, only its {@code player-editable} parameters, labeled by the texts of their label keys in the
 * strings of the game; a file with none, an object definition among them, shows nothing. The level mode offers only the
 * operations the scope declares on the level and the definitions it lists, its texts read under
 * {@value #STRING_REMOVE}, {@value #STRING_PLACE} and {@value #STRING_OBJECT} followed by the name of a definition, or
 * else the name of its file without folder and extension, or else its registry id. The controls bar holds undo, redo
 * and close ({@value #STRING_UNDO}, {@value #STRING_REDO}, {@value #STRING_CLOSE}), and its line shows
 * {@value #STRING_REFUSED} after a refusal; undo and redo name the file shown, or else the last file changed. The
 * world stays paused while the interface is open.
 * </p>
 *
 * <p>
 * Threads: the posts from any thread; everything else on the runtime thread, with the loop. No allocation per step
 * and frame while nothing changes, the interface open included; a change allocates (an event, a group, the document
 * written and read again, the value texts) at the rate of the gestures, and a selection builds the pages of its file
 * the first time.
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
    public static final int NORMAL = ControlsState.NORMAL;
    /** Slowdown of half the speed: every second step. */
    public static final int HALF = ControlsState.HALF;
    /** Slowdown of a quarter of the speed: every fourth step. */
    public static final int QUARTER = ControlsState.QUARTER;

    /** Height of a row of the interface with a mouse, in pixels of the frame. */
    public static final int MOUSE_ROW = 16;
    /** Height of a row of the interface on touch, in pixels of the frame. */
    public static final int TOUCH_ROW = 32;
    /** Space between two rows or two buttons of the interface, in pixels of the frame. */
    public static final int SPACING = 2;
    /** Width of a button of the controls bar, in pixels of the frame. */
    public static final int BUTTON_WIDTH = 64;
    /** Width of the inspector panel, in pixels of the frame. */
    public static final int PANEL_WIDTH = 256;

    /** Key of the text of the undo button of a player. */
    public static final String STRING_UNDO = "edit.undo";
    /** Key of the text of the redo button of a player. */
    public static final String STRING_REDO = "edit.redo";
    /** Key of the text of the close button of a player. */
    public static final String STRING_CLOSE = "edit.close";
    /** Key of the text shown to a player after a refused change. */
    public static final String STRING_REFUSED = "edit.refused";
    /** Key of the text of the remove button of the level mode of a player. */
    public static final String STRING_REMOVE = "edit.remove";
    /** Key of the text above the place buttons of the level mode of a player. */
    public static final String STRING_PLACE = "edit.place";
    /** Prefix of the key of the text of a definition in the level mode of a player. */
    public static final String STRING_OBJECT = "edit.object.";

    /** Message of a missing group. */
    private static final String ERROR_GROUP = "Group must not be null";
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
    /** The store of the journal, {@code null} for a player. */
    private final SaveStore store;
    /** The simulation, the refusals and the notice. */
    private final ControlsState state;
    /** The reloaders, by the name of their format. */
    private final Map<String, List<LiveReloader>> reloaders = new HashMap<>();
    /** The documents opened. */
    private final Documents documents;
    /** The listeners of the groups applied. */
    private final List<LiveListener> listeners = new ArrayList<>();
    /** {@code true} once closed; read by the posts of any thread. */
    private volatile boolean editorClosed;
    /** The interface, {@code null} while closed. */
    private LiveInterface ui;

    /**
     * Creates an editor of the development profile, running, with an empty journal.
     *
     * @param profile The profile: {@link EditProfile#DEVELOPMENT} (never {@code null}); the player profile has a
     *            constructor of its own.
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
        this(profile, inbox, resources, formats, store, null, null, log);
        if (store == null)
        {
            throw new IllegalArgumentException("Store must not be null");
        }
        if (profile == EditProfile.PLAYER)
        {
            throw new IllegalArgumentException("The player profile is created with the patches of the player");
        }
    }

    /**
     * Creates an editor of the player profile, running: the documents opened through the patches of the player,
     * every change checked by their scope, the patches written at each save.
     *
     * @param inbox The inbox of the game loop (never {@code null}).
     * @param resources The resources of the game, the provider of the patches first, which the documents are checked
     *            through (never {@code null}).
     * @param formats The edit formats of the files the editor may open, one per name (never {@code null}, no
     *            {@code null} element); copied.
     * @param patches The patches of the player (never {@code null}).
     * @param strings The strings of the game, in the language of the player, holding the label keys of the
     *            {@code player-editable} parameters and the keys {@value #STRING_UNDO}, {@value #STRING_REDO},
     *            {@value #STRING_CLOSE}, {@value #STRING_REFUSED}, {@value #STRING_REMOVE}, {@value #STRING_PLACE} and
     *            those of the definitions (never {@code null}).
     * @param log The log of the refusals (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or a format is {@code null} or named twice.
     */
    public LiveEditor(Inbox inbox,
                      Resources resources,
                      List<EditFormat> formats,
                      PlayerPatches patches,
                      StringTable strings,
                      Log log)
    {
        this(EditProfile.PLAYER, inbox, resources, formats, null, patches, strings, log);
        if (patches == null || strings == null)
        {
            throw new IllegalArgumentException("Patches and strings must not be null");
        }
    }

    /**
     * Creates an editor.
     *
     * @param profile The profile.
     * @param inbox The inbox of the game loop.
     * @param resources The resources of the game.
     * @param formats The edit formats.
     * @param store The store of the journal, {@code null} for a player.
     * @param patches The patches of the player, {@code null} for the development profile.
     * @param strings The strings of the game, {@code null} for the development profile.
     * @param log The log of the refusals.
     * @throws IllegalArgumentException If the profile, the inbox, the resources, the formats or the log is
     *             {@code null}, or a format is {@code null} or named twice.
     */
    private LiveEditor(EditProfile profile,
                       Inbox inbox,
                       Resources resources,
                       List<EditFormat> formats,
                       SaveStore store,
                       PlayerPatches patches,
                       StringTable strings,
                       Log log)
    {
        if (profile == null || inbox == null || resources == null)
        {
            throw new IllegalArgumentException("Profile, inbox and resources must not be null");
        }
        if (formats == null || log == null)
        {
            throw new IllegalArgumentException("Formats and log must not be null");
        }
        this.profile = profile;
        this.inbox = inbox;
        this.store = store;
        state = new ControlsState(log);
        documents = new Documents(resources, patches, strings);
        for (int i = 0; i < formats.size(); i++)
        {
            documents.addFormat(formats.get(i));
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
        reloaders.computeIfAbsent(format, name -> new ArrayList<>()).add(reloader);
    }

    /**
     * Returns the document of a file, opened the first time it is needed. Runtime thread only.
     *
     * @param key The key of the file in the resources of the game (never {@code null}).
     * @return The document, kept until the editor is closed.
     * @throws IllegalArgumentException If {@code key} is {@code null}, or the scope of a player does not allow it.
     * @throws IllegalStateException If the editor is closed.
     * @throws DefinitionException If the file is not a JSON object, its format has no edit format of the editor, or its
     *             edit format refuses it ({@link EditDocument#open}).
     * @throws ResourceException If the file cannot be read.
     */
    public EditDocument getDocument(ResourceKey key)
    {
        checkKey(key);
        checkOpen();
        return documents.get(key);
    }

    /**
     * Tells whether the document of a file is opened.
     *
     * @param key The key of the file.
     * @return {@code true} if it is opened and the editor not closed.
     */
    public boolean isOpened(ResourceKey key)
    {
        return documents.isOpened(key);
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
            throw new IllegalArgumentException(ERROR_GROUP);
        }
        return !editorClosed && inbox.post(() -> deliverApply(key, group, merge));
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
        return !editorClosed && inbox.post(() -> deliverHistory(key, true));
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
        return !editorClosed && inbox.post(() -> deliverHistory(key, false));
    }

    /**
     * Posts a group made outside the game, by the desktop editor attached to it: delivered as {@link #post}, applied by
     * the replay rule of the journal, refused for a format with no reloader, and told to the listeners as remote. Any
     * thread.
     *
     * @param group The group, with the key of its document and the hash it was made on (never {@code null}).
     * @return {@code true} if the inbox accepted it, {@code false} if it is full, the editor closed or of the player
     *         profile.
     * @throws IllegalArgumentException If {@code group} is {@code null} or its key is not a resource key.
     */
    public boolean postRemote(JournalGroup group)
    {
        if (group == null)
        {
            throw new IllegalArgumentException(ERROR_GROUP);
        }
        final ResourceKey key = new ResourceKey(group.getDocument());
        return !editorClosed && documents.getPlayer() == null && inbox.post(() -> deliverRemote(key, group));
    }

    /**
     * Adds a listener of the groups applied, called after those added before it. Runtime thread.
     *
     * @param listener The listener (never {@code null}).
     * @throws IllegalArgumentException If {@code null}.
     */
    public void addListener(LiveListener listener)
    {
        if (listener == null)
        {
            throw new IllegalArgumentException("Listener must not be null");
        }
        listeners.add(listener);
    }

    /**
     * Removes a listener; nothing happens if it was not added. Runtime thread.
     *
     * @param listener The listener.
     */
    public void removeListener(LiveListener listener)
    {
        listeners.removeIf(added -> added == listener);
    }

    /**
     * Returns the documents opened. Runtime thread.
     *
     * @return The documents, in no particular order; a copy (never {@code null}).
     */
    public List<EditDocument> getDocuments()
    {
        return documents.list();
    }

    /**
     * Returns the groups of the journal of the run. Runtime thread.
     *
     * @return The groups, in the order they were applied; an unmodifiable copy (never {@code null}).
     */
    public List<JournalGroup> getJournalGroups()
    {
        return documents.getJournalGroups();
    }

    /**
     * Tells whether a format has a reloader, so that the game follows its files.
     *
     * @param format The name of the format.
     * @return {@code true} if a reloader was registered for it and the editor is not closed.
     */
    public boolean isReloaded(String format)
    {
        return reloaders.containsKey(format);
    }

    /**
     * Returns the formats that have a reloader, the formats whose files the game follows. Runtime thread.
     *
     * @return The names of the formats, sorted; a copy (never {@code null}, empty once closed).
     */
    public List<String> getReloadedFormats()
    {
        final List<String> formats = new ArrayList<>(reloaders.keySet());
        formats.sort(null);
        return formats;
    }

    /**
     * Shows a notice in the line of the controls bar that shows the refusals, such as the pairing code of the
     * session; a later refusal replaces it, a later notice replaces the refusal. Runtime thread.
     *
     * @param text The notice, empty to clear it (never {@code null}).
     * @throws IllegalArgumentException If {@code null}.
     */
    public void setNotice(String text)
    {
        if (text == null)
        {
            throw new IllegalArgumentException("Notice must not be null");
        }
        state.setNotice(text);
    }

    /**
     * Returns the notice.
     *
     * @return The last notice set, empty if none.
     */
    public String getNotice()
    {
        return state.getNotice();
    }

    /**
     * Returns the number of notices set, so that the controls bar shows a new one.
     *
     * @return The number of calls of {@link #setNotice(String)}.
     */
    int getNoticeCount()
    {
        return state.getNoticeCount();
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
        return state.getLastRefusal();
    }

    /**
     * Returns the number of refusals.
     *
     * @return The number of changes refused and reloaders failed since the creation.
     */
    public int getRefusalCount()
    {
        return state.getRefusalCount();
    }

    /**
     * Returns the number of groups of the journal of the run.
     *
     * @return The changes applied, undo and redo included.
     */
    public int getJournalSize()
    {
        return documents.getJournalSize();
    }

    /**
     * Pauses the world: {@link #stepsWorld()} answers {@code false} until a step or a resume.
     */
    public void pause()
    {
        state.getSimulation().pause();
    }

    /**
     * Resumes the world at its slowdown.
     */
    public void resume()
    {
        state.getSimulation().resume();
    }

    /**
     * Pauses the world if it runs and lets it make one step: {@link #stepsWorld()} answers {@code true} once.
     */
    public void step()
    {
        state.getSimulation().step();
    }

    /**
     * Tells whether the world is paused.
     *
     * @return {@code true} after {@link #pause()} or {@link #step()}, until {@link #resume()}.
     */
    public boolean isPaused()
    {
        return state.getSimulation().isPaused();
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
        state.getSimulation().setSlowdown(slowdown);
    }

    /**
     * Returns the slowdown.
     *
     * @return {@link #NORMAL} unless set.
     */
    public int getSlowdown()
    {
        return state.getSimulation().getSlowdown();
    }

    /**
     * Tells whether the game steps its world at this step of the loop. The game calls it once per step, from its update
     * callback, and steps its world only when it answers {@code true}. No allocation.
     *
     * @return {@code true} if the world steps now.
     */
    public boolean stepsWorld()
    {
        return state.getSimulation().stepsWorld();
    }

    /**
     * Writes the journal of the run to the save store under {@link #JOURNAL}, replacing the journal saved before; for
     * a player, writes the patch of each document changed since the last save instead.
     *
     * @throws IllegalStateException If the editor is closed.
     * @throws ResourceException If the store cannot write it.
     */
    public void save()
    {
        checkOpen();
        if (store == null)
        {
            documents.getPlayer().save();
        }
        else
        {
            store.write(JOURNAL, documents.getJournalBytes());
        }
    }

    /**
     * Opens the interface over the game and pauses the world, as described in the class documentation. Its screens
     * acquire the images of the theme; {@link #closeInterface()} and {@link #close()} release them.
     *
     * @param theme The theme of the widgets, whose font stays the game's (never {@code null}).
     * @param cache The image cache of the game (never {@code null}).
     * @param textures The texture store of the render backend (never {@code null}).
     * @param objects What the game exposes to the selection, kept current by the game while the interface is open
     *            (never {@code null}).
     * @param frontEnd The front-end of the device (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the editor is closed or the interface already open.
     * @throws ResourceException If an image of the theme cannot be read.
     */
    public void openInterface(UiTheme theme,
                              ImageCache cache,
                              TextureStore textures,
                              LiveObjects objects,
                              LiveFrontEnd frontEnd)
    {
        if (theme == null || cache == null || textures == null)
        {
            throw new IllegalArgumentException("Theme, cache and textures must not be null");
        }
        if (objects == null || frontEnd == null)
        {
            throw new IllegalArgumentException("Objects and front-end must not be null");
        }
        checkOpen();
        if (ui != null)
        {
            throw new IllegalStateException("Interface already open");
        }
        ui = new LiveInterface(this, theme, cache, textures, objects, frontEnd);
        pause();
    }

    /**
     * Tells whether the interface is open.
     *
     * @return {@code true} between {@link #openInterface} and {@link #closeInterface()}.
     */
    public boolean isInterfaceOpen()
    {
        return ui != null;
    }

    /**
     * Closes the interface: saves the journal (a failure is reported as a refusal), resumes the world at its slowdown
     * and closes the screens of the interface, releasing what they acquired. Its selection and pages are dropped; the
     * documents and the journal are kept. Nothing happens while it is closed.
     */
    public void closeInterface()
    {
        if (ui != null)
        {
            ui.close();
            ui = null;
            resume();
            try
            {
                save();
            }
            catch (final ResourceException exception)
            {
                report(JOURNAL, exception);
            }
        }
    }

    /**
     * Updates the interface with the input of a step: the controls bar, the inspector, then the selection. The game
     * calls it once per step, before {@link #stepsWorld()}. Nothing happens while the interface is closed. Allocates
     * nothing while nothing changes.
     *
     * @param input The input of the step, filled by the game (never {@code null}); read, not kept.
     * @param view The view of the camera of the frame, from meters to pixels of the frame (never {@code null}).
     * @param seconds The duration of the step, in seconds (finite, at least {@code 0}).
     * @return {@code true} if the interface is open and the pointer pressed, held or released inside the frame, or over
     *         a widget: the game ignores the pointer for its world then.
     * @throws IllegalArgumentException If an argument is {@code null} or the duration invalid.
     */
    public boolean update(UiInput input, ViewTransform view, double seconds)
    {
        if (input == null || view == null)
        {
            throw new IllegalArgumentException("Input and view must not be null");
        }
        return ui != null && ui.update(input, view, seconds);
    }

    /**
     * Draws the interface: the backgrounds of the bar and of the panel (filled in the tooltip color of the theme), then
     * the outline of the selection, on {@code layer}; the widgets from {@code layer + 1} (their texts on
     * {@code layer + 2}, their tooltips up to {@code layer + 4}). Nothing is drawn while the interface is closed.
     * Allocates nothing.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param view The view of the camera of the frame (never {@code null}).
     * @param layer The layer of the backgrounds and of the outline.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void render(CommandBuffer commands, ViewTransform view, int layer)
    {
        if (commands == null || view == null)
        {
            throw new IllegalArgumentException("Commands and view must not be null");
        }
        if (ui != null)
        {
            ui.render(commands, view, layer);
        }
    }

    /**
     * Returns the file whose page the inspector shows.
     *
     * @return The key of the file of the selection, {@code null} if nothing is selected or the interface is closed.
     */
    public ResourceKey getShownFile()
    {
        ResourceKey shown = null;
        if (ui != null)
        {
            shown = ui.getShownFile();
        }
        return shown;
    }

    /**
     * Returns the interface.
     *
     * @return The interface, {@code null} while closed.
     */
    LiveInterface getInterface()
    {
        return ui;
    }

    /**
     * Closes the editor: closes its interface, saves the journal, then drops its documents and reloaders; the changes
     * still in the inbox are ignored when delivered. A second call does nothing.
     *
     * @throws ResourceException If the store cannot write the journal; the editor is closed all the same.
     */
    public void close()
    {
        if (!editorClosed)
        {
            if (ui != null)
            {
                ui.close();
                ui = null;
            }
            try
            {
                save();
            }
            finally
            {
                editorClosed = true;
                documents.clear();
                reloaders.clear();
                listeners.clear();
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
        return editorClosed;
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
        if (!editorClosed)
        {
            final RuntimeException refusal = Documents.attempt(() ->
            {
                final EditDocument document = getDocument(key);
                documents.apply(document, group, merge);
                reload(document);
                notifyApplied(document, false);
                return null;
            });
            if (refusal != null)
            {
                report(key, refusal);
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
        if (!editorClosed)
        {
            final RuntimeException refusal = Documents.attempt(() ->
            {
                final EditDocument document = getDocument(key);
                if (!(undo ? document.canUndo() : document.canRedo()))
                {
                    return new IllegalStateException((undo ? "Nothing to undo: " : "Nothing to redo: ") + key);
                }
                documents.takeBack(document, undo);
                reload(document);
                notifyApplied(document, false);
                return null;
            });
            if (refusal != null)
            {
                report(key, refusal);
            }
        }
    }

    /**
     * Applies a remote group delivered by the inbox by the replay rule, then calls the reloaders and the listeners.
     *
     * @param key The key of its document.
     * @param group The group.
     */
    private void deliverRemote(ResourceKey key, JournalGroup group)
    {
        if (!editorClosed)
        {
            final RuntimeException refusal = Documents.attempt(() -> applyRemote(getDocument(key), group));
            if (refusal != null)
            {
                report(key, refusal);
                for (int i = 0; i < listeners.size(); i++)
                {
                    listeners.get(i).refused(key, group, refusal);
                }
            }
        }
    }

    /**
     * Applies a remote group to its document by the replay rule; once applied, adds it to the journal of the run, calls
     * the reloaders and the listeners.
     *
     * @param document The document of the group.
     * @param group The group.
     * @return {@code null} if applied, otherwise the refusal (a format with no reloader among them).
     */
    private RuntimeException applyRemote(EditDocument document, JournalGroup group)
    {
        final RuntimeException refusal = documents.applyRemote(document,
                                                               group,
                                                               reloaders.containsKey(document.getFormat()));
        if (refusal == null)
        {
            reload(document);
            notifyApplied(document, true);
        }
        return refusal;
    }

    /**
     * Tells the listeners of the last group of the journal of the run, just applied to a document.
     *
     * @param document The document.
     * @param remote {@code true} for a remote group.
     */
    private void notifyApplied(EditDocument document, boolean remote)
    {
        final JournalGroup group = documents.getLast();
        for (int i = 0; i < listeners.size(); i++)
        {
            listeners.get(i).applied(document, group, remote);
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
            final LiveReloader reloader = list.get(i);
            final RuntimeException failure = Documents.attempt(() ->
            {
                reloader.reload(document);
                return null;
            });
            if (failure != null)
            {
                report(document.getKey(), failure);
            }
        }
    }

    /**
     * Returns the documents of the editor, with the edits of a player.
     *
     * @return The documents.
     */
    Documents getDocumentSet()
    {
        return documents;
    }

    /**
     * Reports a refusal: kept as the last one, counted and logged.
     *
     * @param key The key of the file.
     * @param exception The refusal.
     */
    void report(ResourceKey key, RuntimeException exception)
    {
        state.report(key, exception);
    }

    /**
     * Checks that the editor is not closed.
     *
     * @throws IllegalStateException If it is closed.
     */
    private void checkOpen()
    {
        if (editorClosed)
        {
            throw new IllegalStateException(CLOSED);
        }
    }
}
