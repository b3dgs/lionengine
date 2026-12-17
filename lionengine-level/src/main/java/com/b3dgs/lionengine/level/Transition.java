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
package com.b3dgs.lionengine.level;

/**
 * The kind of transition of an exit of a level, as the game or the streaming of the levels performs it (REQ-EDIT-014,
 * ADR-0428); its member in a level file is its name.
 *
 * @since 11.0.0
 */
public enum Transition
{
    /** The view changes at once. */
    CUT,
    /** The view fades out, then in: the default of a level file. */
    FADE,
    /** No interruption: the next level continues the current one. */
    SEAMLESS
}
