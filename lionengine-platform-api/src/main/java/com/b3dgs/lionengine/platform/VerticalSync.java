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
package com.b3dgs.lionengine.platform;

/**
 * Vertical synchronization of a display request: whether the platform waits for a refresh of the screen before it shows
 * a frame (ADR-0525, REQ-DISPLAY-013).
 *
 * @since 11.0.0
 */
public enum VerticalSync
{
    /** The choice of the platform, supported everywhere: {@link #ON} where it is supported, {@link #OFF} elsewhere. */
    DEFAULT,
    /** Each frame waits for a refresh of the screen: no tearing. */
    ON,
    /** No frame waits for the screen: less delay between an input and its image, and possible tearing. */
    OFF
}
