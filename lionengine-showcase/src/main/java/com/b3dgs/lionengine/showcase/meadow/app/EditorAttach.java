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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.edit.live.LiveEditor;

/**
 * The session of the desktop editor attached to Fox Hop in a development build (REQ-EDIT-005, editor-attachment.md, "In
 * the game" and "Release builds", ADR-0406), seen by the shared code of the game without any type of
 * {@code edit-session}: the in-game editor starts it once created, updates it once per step and closes it before
 * itself. Its implementations hold the session and are compiled only where {@code edit-session} is linked: on the
 * desktop {@code DesktopAttach}, created by the launcher of a development build only; on Android the class of the
 * development source folder. Runtime thread only.
 *
 * @since 11.0.0
 */
public interface EditorAttach
{
    /** The game id the session gives in its hello. */
    String GAME_ID = "showcase:fox-hop";
    /** The version of the game the session gives in its hello. */
    int GAME_VERSION = 1;
    /** The name of the game, the server name a search of the editor shows. */
    String NAME = "Fox Hop";

    /**
     * Starts the session over the in-game editor, just created; a session that cannot start (a port in use) is logged
     * and the game goes on without it.
     *
     * @param editor The in-game editor (never {@code null}).
     */
    void start(LiveEditor editor);

    /**
     * Updates the session, once per update step, before the editor runs.
     */
    void update();

    /**
     * Closes the session, before the in-game editor is closed.
     */
    void close();
}
