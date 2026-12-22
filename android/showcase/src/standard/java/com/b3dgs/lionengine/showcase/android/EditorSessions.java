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
package com.b3dgs.lionengine.showcase.android;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.showcase.meadow.app.EditorAttach;

/**
 * The session of the desktop editor of an application built without the Gradle property {@code showcase.develop}
 * (editor-attachment.md decision 13, ADR-0407): none. The source folder of such a build, which links no class of
 * {@code edit-session}; the development folder holds a class of the same name that starts the session.
 */
final class EditorSessions
{
    /**
     * Returns no session.
     *
     * @param time The time of the network.
     * @param log The log of the game.
     * @return {@code null}.
     */
    static EditorAttach create(NetworkTime time, Log log)
    {
        return null;
    }

    /**
     * Private constructor.
     */
    private EditorSessions()
    {
        throw new UnsupportedOperationException();
    }
}
