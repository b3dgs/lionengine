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
package com.b3dgs.lionengine.editor.session;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.session.EditorLink;
import com.b3dgs.lionengine.edit.session.SessionDocument;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceChange;
import com.b3dgs.lionengine.editor.WorkspaceListener;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.RejectReason;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * A {@link Workspace} attached to a running game through an {@link EditorLink} (ADR-0335 decision 4, ADR-0403,
 * REQ-EDIT-005, REQ-EDIT-012).
 *
 * <p>
 * <b>Linking.</b> Once the game is attached, each document of its hello is linked to the data file of the project
 * whose document has the same resource key, opened in the workspace; a key with no file is left out. The journal of
 * the run of the game is then replayed on the linked documents by the replay rule of the journal (a group applied when
 * its base is the hash of the document, otherwise only if it holds a {@code test} and every test passes; skipped
 * otherwise and told). The replayed changes are unsaved changes of the workspace, undone like any other. A linked
 * document whose hash then differs from the game's is listed as different: {@link #sendProjectVersion(File)} sends the
 * project's version of it (an {@code add} of each member of its root but {@code format}), or the developer leaves it,
 * its groups then applied by the game by the replay rule or refused.
 * </p>
 *
 * <p>
 * <b>Groups.</b> Each group the workspace applies to a linked document (an edit, an undo, a redo) is sent to the game
 * with the hash of the document before it; refused by the game, it is undone in the workspace when it is still the
 * last change of its document, and told. Each group the game applies is applied to the workspace by the replay rule,
 * opening the file of its key first; neither side sends back a group of the other. Nothing is saved: the developer
 * saves the changed files.
 * </p>
 *
 * <p>
 * <b>Thread.</b> The thread of the workspace, the Swing event thread: {@link #update()} every few milliseconds; nothing
 * blocks, no thread is started.
 * </p>
 *
 * @since 11.0.0
 */
public final class GameAttachment implements AutoCloseable
{
    /** Reason of a group skipped by the replay rule. */
    public static final String SKIPPED = "The base differs and the group has no test";
    /** Reason of a group of a key with no file. */
    public static final String NO_FILE = "No file of the project has this key";
    /** Base of a group for a document whose content in the game is not known: it matches none, the game refuses it. */
    private static final String UNKNOWN_BASE = "unknown";

    /** The workspace. */
    private final Workspace workspace;
    /** The listener. */
    private final AttachmentListener listener;
    /** The link to the game. */
    private final EditorLink link;
    /** The documents linked. */
    private final DocumentLinks links;
    /** The groups sent and not answered: file and revision of its document after it, by number. */
    private final Map<Integer, Sent> sent = new HashMap<>();
    /** The listener of the workspace. */
    private final WorkspaceListener changes = this::changed;
    /** {@code true} while the attachment changes the workspace itself. */
    private boolean applying;
    /** {@code true} while the workspace is listened to. */
    private boolean listening;

    /**
     * Creates an attachment, not connected.
     *
     * @param workspace The workspace (never {@code null}).
     * @param listener The listener (never {@code null}).
     * @param time The time of the network (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public GameAttachment(Workspace workspace, AttachmentListener listener, NetworkTime time)
    {
        if (workspace == null || listener == null)
        {
            throw new IllegalArgumentException("Workspace and listener must not be null");
        }
        this.workspace = workspace;
        this.listener = listener;
        link = new EditorLink(new GameEvents(this), time);
        links = new DocumentLinks(workspace);
    }

    /**
     * Connects to a game on a way.
     *
     * @param way The way (never {@code null}).
     * @param game The address of the game's session (never {@code null}).
     * @param code The pairing code the game shows (never {@code null}).
     * @param editorName The name the game shows, a valid player name of {@code network}.
     * @throws IllegalArgumentException If a value is invalid.
     * @throws IllegalStateException If connecting or connected.
     * @throws com.b3dgs.lionengine.network.NetworkException If the transport cannot be opened.
     */
    public void connect(SessionWay way, NetAddress game, String code, String editorName)
    {
        link.connect(way, game, code, editorName);
    }

    /**
     * Connects to a game through a transport.
     *
     * @param transport The transport, open (never {@code null}).
     * @param game The address of the game's session (never {@code null}).
     * @param code The pairing code the game shows (never {@code null}).
     * @param editorName The name the game shows, a valid player name of {@code network}.
     * @throws IllegalArgumentException If a value is invalid.
     * @throws IllegalStateException If connecting or connected.
     */
    public void connect(Transport transport, NetAddress game, String code, String editorName)
    {
        link.connect(transport, game, code, editorName);
    }

    /**
     * Polls the link, applies what the game sent, sends what is due.
     */
    public void update()
    {
        link.update();
    }

    /**
     * Tells whether the game is attached.
     *
     * @return {@code true} if attached.
     */
    public boolean isAttached()
    {
        return link.isAttached();
    }

    /**
     * Returns the hello of the game.
     *
     * @return The hello, {@code null} while not attached.
     */
    public SessionHello getHello()
    {
        return link.getHello();
    }

    /**
     * Returns the files linked to documents of the game.
     *
     * @return The files, in linking order; a copy.
     */
    public List<File> getLinked()
    {
        return links.getFiles();
    }

    /**
     * Returns the linked files whose document differs from the game's, as far as the window knows.
     *
     * @return The files, in linking order.
     */
    public List<File> getDifferent()
    {
        return links.getDifferent();
    }

    /**
     * Returns the keys of the documents of the game with no file in the project.
     *
     * @return The keys, in order; a copy.
     */
    public List<String> getLeftOut()
    {
        return links.getLeftOut();
    }

    /**
     * Sends the project's version of a linked document to the game. The game takes it only over the content the window
     * knows it has: for a document it has not opened, or whose last group it refused, it answers with a refusal
     * ({@link AttachmentListener#refused(File, String, boolean)}), and the document must first be opened in the game,
     * then the game attached again.
     *
     * @param file A linked file (never {@code null}).
     * @return The number of the group sent.
     * @throws IllegalArgumentException If the file is not linked.
     * @throws IllegalStateException If the game is not attached or the document cannot be opened.
     */
    public int sendProjectVersion(File file)
    {
        final String key = file == null ? null : links.getKey(file);
        if (key == null)
        {
            throw new IllegalArgumentException("Not a linked file: " + file);
        }
        final EditDocument document = links.document(file);
        if (document == null)
        {
            throw new IllegalStateException("Cannot open: " + file);
        }
        final String base = links.getGameHash(key);
        final int number = link.send(new JournalGroup(key,
                                                      0,
                                                      base == null ? UNKNOWN_BASE : base,
                                                      ProjectVersion.of(document.getRoot())));
        sent.put(Integer.valueOf(number), new Sent(file, -1));
        return number;
    }

    /**
     * Pauses the world of the game.
     *
     * @throws IllegalStateException If the game is not attached.
     */
    public void pause()
    {
        link.pause();
    }

    /**
     * Resumes the world of the game.
     *
     * @throws IllegalStateException If the game is not attached.
     */
    public void resume()
    {
        link.resume();
    }

    /**
     * Runs one step of the paused world of the game.
     *
     * @throws IllegalStateException If the game is not attached.
     */
    public void step()
    {
        link.step();
    }

    /**
     * Sets the slowdown of the world of the game.
     *
     * @param slowdown 1, 2 or 4.
     * @throws IllegalArgumentException If another value.
     * @throws IllegalStateException If the game is not attached.
     */
    public void setSlowdown(int slowdown)
    {
        link.setSlowdown(slowdown);
    }

    /**
     * Detaches from the game; the workspace keeps its documents and their changes. Idempotent.
     */
    @Override
    public void close()
    {
        link.close();
        stopListening();
    }

    /**
     * Stops listening to the workspace and forgets the links.
     */
    private void stopListening()
    {
        if (listening)
        {
            workspace.removeListener(changes);
            listening = false;
        }
        links.clear();
        sent.clear();
    }

    /**
     * Sends a group the workspace applied to a linked document, or to a document of a format the game follows, which
     * gets linked then.
     *
     * @param change The change.
     * @param file The file.
     */
    private void changed(WorkspaceChange change, File file)
    {
        final boolean send = !applying && change == WorkspaceChange.CHANGED && link.isAttached();
        final String key = send ? getKey(file) : null;
        if (key != null)
        {
            final Journal journal = workspace.getJournal();
            final JournalGroup group = journal.get(journal.size() - 1);
            final EditDocument document = workspace.getDocument(file);
            final int number = link.send(group);
            sent.put(Integer.valueOf(number), new Sent(file, document.getRevision()));
        }
    }

    /**
     * Returns the key of a linked file, linking first a file whose format the game follows (decision 2 of ADR-0403).
     *
     * @param file The file.
     * @return The key, {@code null} for a file not linked and of a format the game does not follow.
     */
    private String getKey(File file)
    {
        String key = links.getKey(file);
        final EditDocument document = workspace.getDocument(file);
        if (key == null && document != null && link.getHello().formats().contains(document.getFormat()))
        {
            final File linked = links.link(document.getKey().path());
            key = file.equals(linked) ? document.getKey().path() : null;
        }
        return key;
    }

    /**
     * Links the documents of the hello of the game and starts following the workspace.
     *
     * @param hello The hello.
     */
    void helloFromGame(SessionHello hello)
    {
        stopListening();
        for (final SessionDocument document : hello.documents())
        {
            links.setGameHash(document.key(), document.hash());
            links.link(document.key());
        }
        workspace.addListener(changes);
        listening = true;
        listener.attached(hello);
    }

    /**
     * Replays the journal of the run of the game, then tells the documents linked.
     *
     * @param journal The journal.
     */
    void journalFromGame(Journal journal)
    {
        final List<JournalGroup> groups = journal.getGroups();
        for (final JournalGroup group : groups)
        {
            replay(group);
        }
        listener.linked(links.getDifferent(), links.getLeftOut());
    }

    /**
     * Replays a group of the journal of the game, keeping the hash the hello gave.
     *
     * @param group The group.
     */
    private void replay(JournalGroup group)
    {
        final String key = group.getDocument();
        final String hash = links.getGameHash(key);
        applyFromGame(group);
        links.setGameHash(key, hash);
    }

    /**
     * Keeps the hash of the game's document after a group of the window it applied.
     *
     * @param number The number of the group.
     * @param key The key of its document.
     * @param hash The hash of the game's document after it.
     */
    void appliedByGame(int number, String key, String hash)
    {
        sent.remove(Integer.valueOf(number));
        links.setGameHash(key, hash);
    }

    /**
     * Ends the attachment and tells why.
     *
     * @param rejection Why the game refused the window, {@code null} if it did not.
     * @param reason Why the link ended.
     * @param text The text of the game, {@code null} or empty if none.
     */
    void endedByGame(RejectReason rejection, DisconnectReason reason, String text)
    {
        stopListening();
        final Object why = rejection == null ? reason : rejection;
        listener.ended(text == null || text.isEmpty() ? String.valueOf(why) : why + ": " + text);
    }

    /**
     * Returns the listener of the attachment.
     *
     * @return The listener.
     */
    AttachmentListener getListener()
    {
        return listener;
    }

    /**
     * Applies a group of the game to the workspace by the replay rule.
     *
     * @param group The group.
     */
    void applyFromGame(JournalGroup group)
    {
        final String key = group.getDocument();
        final File file = links.link(key);
        final EditDocument document = file == null ? null : links.document(file);
        if (document == null)
        {
            listener.skipped(key, links.getProblem(NO_FILE));
        }
        else if (document.getHash().equals(group.getBase()) || hasTest(group))
        {
            final boolean same = document.getHash().equals(links.getGameHash(key));
            applying = true;
            try
            {
                workspace.apply(file, group.getGroup());
                if (same)
                {
                    links.setGameHash(key, workspace.getDocument(file).getHash());
                }
            }
            catch (final DefinitionException | ResourceException | IllegalStateException exception)
            {
                listener.skipped(key, DocumentLinks.describe(exception));
            }
            finally
            {
                applying = false;
            }
        }
        else
        {
            listener.skipped(key, SKIPPED);
        }
    }

    /**
     * Tells whether a group holds a test.
     *
     * @param group The group.
     * @return {@code true} if one of its operations is a {@code test}.
     */
    private static boolean hasTest(JournalGroup group)
    {
        boolean test = false;
        for (int i = 0; i < group.getGroup().size(); i++)
        {
            test |= group.getGroup().get(i).getKind() == Operation.Kind.TEST;
        }
        return test;
    }

    /**
     * Handles the refusal of a group of the window: undoes it when it is still the last change of its document.
     *
     * @param number The number of the group.
     * @param message The message of the refusal.
     */
    void refusedByGame(int number, String message)
    {
        final Sent group = sent.remove(Integer.valueOf(number));
        if (group != null)
        {
            final File file = group.file();
            final EditDocument document = workspace.getDocument(file);
            final boolean last = document != null && document.getRevision() == group.revision();
            if (last)
            {
                applying = true;
                try
                {
                    workspace.undo(file);
                }
                finally
                {
                    applying = false;
                }
            }
            listener.refused(file, message, last);
        }
    }

    /**
     * A group of the window sent to the game.
     *
     * @param file The file of its document.
     * @param revision The revision of its document after it, {@code -1} for the project version, never undone.
     */
    private record Sent(File file, int revision)
    {
        // Value of the attachment.
    }
}
