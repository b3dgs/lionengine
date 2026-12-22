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
package com.b3dgs.lionengine.editor.swing;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.Timer;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.edit.session.SessionProtocol;
import com.b3dgs.lionengine.edit.session.SessionWay;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.session.AttachmentListener;
import com.b3dgs.lionengine.editor.session.GameAttachment;
import com.b3dgs.lionengine.network.Discovery;
import com.b3dgs.lionengine.network.NetAddress;
import com.b3dgs.lionengine.network.NetworkException;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.network.ServerInfo;
import com.b3dgs.lionengine.network.Transport;

/**
 * The window attached to a running game (editor-attachment.md decisions 10 and 11, ADR-0404): the attach dialog and the
 * search of the games of the local network, the {@link GameAttachment} of the workspace updated by a Swing timer, the
 * dialog of the different documents, the controls of the simulation, the state of the session in the status bar and the
 * groups skipped or refused in the problems panel. Swing event thread only.
 */
final class GameControls implements AttachmentListener
{
    /** The name the window gives to the game. */
    static final String EDITOR_NAME = "LionEngine Editor";
    /** The status while not attached. */
    static final String NOT_ATTACHED = "Game: not attached";
    /** The status while attaching, before the address. */
    static final String ATTACHING = "Game: attaching to ";
    /** The status while searching. */
    static final String SEARCHING = "Game: searching...";
    /** The status once attached, before the game id. */
    static final String ATTACHED = "Game: ";
    /** The status once ended, before the reason. */
    static final String ENDED = "Game: detached, ";
    /** The state of a running game. */
    static final String RUNNING = " - running";
    /** The state of a paused game. */
    static final String PAUSED = " - paused";
    /** Before the slowdown. */
    static final String SLOWDOWN = ", slowdown 1/";
    /** Before the message of a group of the window refused by the game. */
    static final String REFUSED = "Refused by the game: ";
    /** After the message of a refused group undone in the window. */
    static final String UNDONE = " (undone in the window)";
    /** Before the reason of a group of the game skipped by the window. */
    static final String SKIPPED = "Change of the game not applied: ";
    /** The slowdowns offered: normal, half, quarter. */
    static final int[] SLOWDOWNS =
    {
        1, 2, 4
    };
    /** The period of the timer, in milliseconds. */
    static final int PERIOD = 15;
    /** The margin of the status bar, in pixels. */
    private static final int MARGIN = 3;

    /** The shell. */
    private final EditorShell shell;
    /** The status bar. */
    private final JLabel status = new JLabel(NOT_ATTACHED);
    /** The timer of the attachment and the search. */
    private final Timer timer = new Timer(PERIOD, event -> poll());
    /** The groups skipped or refused. */
    private final List<Problem> problems = new ArrayList<>();
    /** The time of the network. */
    private NetworkTime time = System::nanoTime;
    /** The address offered by the attach dialog: the last one used. */
    private GameAddress address = GameAddress.DEFAULT;
    /** The attachment, {@code null} when detached. */
    private GameAttachment attachment;
    /** The search, {@code null} when not searching. */
    private Discovery discovery;
    /** {@code true} once the attachment told its end. */
    private boolean detached;
    /** {@code true} while the game is paused. */
    private boolean gamePaused;
    /** The slowdown of the game. */
    private int gameSlowdown = 1;

    /**
     * Creates the controls, detached.
     *
     * @param shell The shell.
     */
    GameControls(EditorShell shell)
    {
        super();
        this.shell = shell;
        status.setName("gameStatus");
        status.setBorder(BorderFactory.createEmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
    }

    /**
     * Sets the time of the network, for the tests.
     *
     * @param time The time.
     */
    void setTime(NetworkTime time)
    {
        this.time = time;
    }

    /**
     * Sets the period of the timer, for the tests, which update the controls themselves.
     *
     * @param period The period, in milliseconds.
     */
    void setPeriod(int period)
    {
        timer.setDelay(period);
        timer.setInitialDelay(period);
    }

    /**
     * Asks the address of a game and attaches to it.
     */
    void attach()
    {
        ask(List.of());
    }

    /**
     * Searches the games of the local network for {@link Discovery#DEFAULT_DURATION}, then asks the address among them.
     */
    void search()
    {
        if (canAttach() && discovery == null)
        {
            try
            {
                discovery = new Discovery(SessionWay.UDP.openEditor(), time);
                discovery.start(Discovery.DEFAULT_DURATION);
                discovery.broadcast(address.port());
                discovery.query(NetAddress.parse(SessionWay.LOOPBACK, address.port()));
                setStatus(SEARCHING);
                timer.start();
            }
            catch (final NetworkException exception)
            {
                closeDiscovery();
                shell.getDialogs().showError(exception);
            }
        }
    }

    /**
     * Attaches over a transport, for the tests and the search.
     *
     * @param transport The transport of the window.
     * @param game The address of the game.
     * @param code The pairing code.
     */
    void connect(Transport transport, NetAddress game, String code)
    {
        final Workspace workspace = shell.getWorkspace();
        if (workspace == null)
        {
            transport.close();
        }
        else
        {
            open(workspace);
            attachment.connect(transport, game, code, EDITOR_NAME);
            setStatus(ATTACHING + game);
        }
    }

    /**
     * Detaches from the game; the documents of the window and their changes are kept.
     */
    void detach()
    {
        if (attachment != null)
        {
            attachment.close();
            attachment = null;
            setStatus(NOT_ATTACHED);
        }
        closeDiscovery();
        stopTimer();
        shell.fireChanged();
    }

    /**
     * Pauses the game.
     */
    void pause()
    {
        if (isAttached())
        {
            attachment.pause();
        }
    }

    /**
     * Resumes the game.
     */
    void resume()
    {
        if (isAttached())
        {
            attachment.resume();
        }
    }

    /**
     * Runs one step of the paused game.
     */
    void step()
    {
        if (isAttached())
        {
            attachment.step();
        }
    }

    /**
     * Sets the slowdown of the game.
     *
     * @param value The slowdown, one of {@link #SLOWDOWNS}.
     */
    void setSlowdown(int value)
    {
        if (isAttached())
        {
            attachment.setSlowdown(value);
        }
    }

    /**
     * Sends the project's version of the document shown to the game.
     */
    void sendShown()
    {
        final File shown = shell.getTabs().getShown();
        if (isDifferent(shown))
        {
            attachment.sendProjectVersion(shown);
        }
    }

    /**
     * Updates the attachment and the search; called by the timer.
     */
    void poll()
    {
        if (discovery != null)
        {
            pollDiscovery();
        }
        if (attachment != null)
        {
            attachment.update();
            if (detached)
            {
                attachment.close();
                attachment = null;
                stopTimer();
                shell.fireChanged();
            }
        }
    }

    /**
     * Tells whether the window can attach: a project opened, not attached, not searching.
     *
     * @return {@code true} if it can.
     */
    boolean canAttach()
    {
        return shell.getWorkspace() != null && attachment == null && discovery == null;
    }

    /**
     * Tells whether the window is attached or attaching.
     *
     * @return {@code true} if a session is open.
     */
    boolean isActive()
    {
        return attachment != null || discovery != null;
    }

    /**
     * Tells whether the window is attached.
     *
     * @return {@code true} if attached.
     */
    boolean isAttached()
    {
        return attachment != null && attachment.isAttached();
    }

    /**
     * Tells whether a file is a document that differs from the game's.
     *
     * @param file The file, may be {@code null}.
     * @return {@code true} if attached and the file differs.
     */
    boolean isDifferent(File file)
    {
        return isAttached() && file != null && attachment.getDifferent().contains(file);
    }

    /**
     * Tells whether the game is paused.
     *
     * @return {@code true} if paused.
     */
    boolean isPaused()
    {
        return gamePaused;
    }

    /**
     * Returns the slowdown of the game.
     *
     * @return The slowdown.
     */
    int getSlowdown()
    {
        return gameSlowdown;
    }

    /**
     * Returns the attachment.
     *
     * @return The attachment, {@code null} when detached.
     */
    GameAttachment getAttachment()
    {
        return attachment;
    }

    /**
     * Returns the groups skipped or refused since the last attach.
     *
     * @return The problems.
     */
    List<Problem> getProblems()
    {
        return problems;
    }

    /**
     * Returns the status bar.
     *
     * @return The label.
     */
    JLabel getStatus()
    {
        return status;
    }

    /**
     * Tells whether the timer runs.
     *
     * @return {@code true} if it runs.
     */
    boolean isPolling()
    {
        return timer.isRunning();
    }

    /**
     * Asks the address of a game and attaches to it.
     *
     * @param found The games found by the search.
     */
    private void ask(List<ServerInfo> found)
    {
        final Workspace workspace = shell.getWorkspace();
        final GameAddress chosen = workspace != null && canAttach() ? shell.getDialogs().askAttach(address, found)
                                                                     : null;
        if (chosen != null)
        {
            address = chosen;
            try
            {
                open(workspace);
                final NetAddress game = NetAddress.parse(chosen.host(), chosen.port());
                attachment.connect(chosen.way(), game, chosen.code(), EDITOR_NAME);
                setStatus(ATTACHING + game);
            }
            catch (final IllegalArgumentException | NetworkException exception)
            {
                attachment = null;
                shell.getDialogs().showError(exception);
            }
        }
        shell.fireChanged();
    }

    /**
     * Creates the attachment and starts the timer.
     *
     * @param workspace The workspace of the window.
     */
    private void open(Workspace workspace)
    {
        problems.clear();
        shell.refreshProblems();
        detached = false;
        attachment = new GameAttachment(workspace, this, time);
        timer.start();
    }

    /**
     * Updates the search, and asks the address once it ended.
     */
    private void pollDiscovery()
    {
        discovery.update();
        if (!discovery.isSearching())
        {
            final List<ServerInfo> found = new ArrayList<>();
            for (final ServerInfo server : discovery.getServers())
            {
                if (SessionProtocol.GAME_ID.equals(server.getGameId()))
                {
                    found.add(server);
                }
            }
            closeDiscovery();
            stopTimer();
            setStatus(NOT_ATTACHED);
            ask(found);
        }
    }

    /**
     * Closes the search.
     */
    private void closeDiscovery()
    {
        if (discovery != null)
        {
            discovery.close();
            discovery = null;
        }
    }

    /**
     * Stops the timer when nothing is left to update.
     */
    private void stopTimer()
    {
        if (attachment == null && discovery == null)
        {
            timer.stop();
        }
    }

    /**
     * Sets the status.
     *
     * @param text The text.
     */
    private void setStatus(String text)
    {
        status.setText(text);
    }

    /**
     * Shows the state of the attached game.
     */
    private void showState()
    {
        final SessionHello hello = attachment.getHello();
        final String speed = gameSlowdown > 1 ? SLOWDOWN + gameSlowdown : "";
        setStatus(ATTACHED + hello.gameId() + " " + hello.gameVersion() + (gamePaused ? PAUSED : RUNNING) + speed);
        shell.fireChanged();
    }

    /**
     * Adds a problem and shows it.
     *
     * @param file The file.
     * @param message The message.
     */
    private void addProblem(File file, String message)
    {
        problems.add(new Problem(file,
                                 DefinitionException.UNKNOWN,
                                 DefinitionException.UNKNOWN,
                                 null,
                                 null,
                                 null,
                                 message));
        shell.refreshProblems();
    }

    /**
     * Returns the file linked to a key, else a file named by the key.
     *
     * @param key The key.
     * @return The file.
     */
    private File getFile(String key)
    {
        final String suffix = "/" + key;
        File found = new File(key);
        for (final File file : attachment.getLinked())
        {
            if (file.getPath().replace(File.separatorChar, '/').endsWith(suffix))
            {
                found = file;
            }
        }
        return found;
    }

    @Override
    public void onAttached(SessionHello hello)
    {
        gamePaused = hello.paused();
        gameSlowdown = hello.slowdown();
        showState();
    }

    @Override
    public void onLinked(List<File> different, List<String> leftOut)
    {
        if (!different.isEmpty() || !leftOut.isEmpty())
        {
            final List<File> sent = shell.getDialogs().chooseDifferent(different, leftOut);
            for (final File file : sent)
            {
                attachment.sendProjectVersion(file);
            }
        }
        shell.fireChanged();
    }

    @Override
    public void onSkipped(String key, String reason)
    {
        addProblem(getFile(key), SKIPPED + reason);
    }

    @Override
    public void onRefused(File file, String message, boolean undone)
    {
        addProblem(file, REFUSED + message + (undone ? UNDONE : ""));
    }

    @Override
    public void onState(boolean pausedNow, int slowdownNow)
    {
        gamePaused = pausedNow;
        gameSlowdown = slowdownNow;
        showState();
    }

    @Override
    public void onEnded(String reason)
    {
        detached = true;
        setStatus(ENDED + reason);
    }
}
