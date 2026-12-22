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

import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.JournalGroup;
import com.b3dgs.lionengine.edit.session.LinkListener;
import com.b3dgs.lionengine.edit.session.SessionHello;
import com.b3dgs.lionengine.network.DisconnectReason;
import com.b3dgs.lionengine.network.RejectReason;

/**
 * Listens to the link of a {@link GameAttachment} and hands what the game sends to it. Thread of the window, during
 * {@link GameAttachment#update()}.
 */
final class GameEvents implements LinkListener
{
    /** The attachment. */
    private final GameAttachment attachment;

    /**
     * Creates the listener.
     *
     * @param attachment The attachment.
     */
    GameEvents(GameAttachment attachment)
    {
        this.attachment = attachment;
    }

    @Override
    public void onHello(SessionHello hello)
    {
        attachment.helloFromGame(hello);
    }

    @Override
    public void onJournal(Journal journal)
    {
        attachment.journalFromGame(journal);
    }

    @Override
    public void onGroup(JournalGroup group)
    {
        attachment.applyFromGame(group);
    }

    @Override
    public void onApplied(int number, String key, int revision, String hash)
    {
        attachment.appliedByGame(number, key, hash);
    }

    @Override
    public void onRefused(int number, String key, String message)
    {
        attachment.refusedByGame(number, message);
    }

    @Override
    public void onState(boolean paused, int slowdown)
    {
        attachment.getListener().onState(paused, slowdown);
    }

    @Override
    public void onInvalid(String message)
    {
        attachment.getListener().onSkipped("", message);
    }

    @Override
    public void onEnded(RejectReason rejection, DisconnectReason reason, String text)
    {
        attachment.endedByGame(rejection, reason, text);
    }
}
