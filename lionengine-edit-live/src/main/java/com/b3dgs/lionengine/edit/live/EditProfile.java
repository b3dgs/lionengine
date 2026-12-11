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

/**
 * The profile of an in-game editor, chosen by the game that creates it (ADR-0335 decisions 1, 5 and 6, REQ-EDIT-005).
 *
 * @since 11.0.0
 */
public enum EditProfile
{
    /**
     * The profile of a developer, in a development build: any object the game exposes, any parameter, pause, one step,
     * slow time and undo; its changes are kept as a journal, never written to the project.
     */
    DEVELOPMENT,
    /**
     * The profile of a player, in a release build: only the parameters flagged {@code player-editable} and the level
     * operations the game declares, kept in the writable storage of the platform. Named only: built in phase E7, so
     * a {@link LiveEditor} refuses it until then.
     */
    PLAYER;
}
