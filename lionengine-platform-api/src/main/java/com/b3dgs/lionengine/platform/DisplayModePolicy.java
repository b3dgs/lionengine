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
 * Who changes the display mode of the monitor for a {@link DisplayState}, chosen by the platform at the creation of its
 * state (ADR-0061, ADR-0144, ADR-0459, REQ-DISPLAY-003): it decides which mode the platform must realize outside
 * {@link ScreenMode#FULL_SCREEN}, and the reason given when the mode in effect is not the one requested.
 *
 * @since 11.0.0
 */
public enum DisplayModePolicy
{
    /**
     * The platform sets the mode in {@link ScreenMode#FULL_SCREEN} and sets the desktop mode back in the other screen
     * modes, the desktop mode being the one in effect when the state is created. A request the mode in effect does not
     * match is explained by the need of {@code FULL_SCREEN}, or by the refusal of the system once the platform realized
     * the request.
     */
    DESKTOP,
    /**
     * The platform asks the system for the mode in {@link ScreenMode#FULL_SCREEN}, asks for none in the other screen
     * modes, and the system decides, at once or later: while the mode in effect is not the one asked for, the reason
     * tells both.
     */
    SYSTEM,
    /**
     * The monitor is imaginary, as in a test or in a view of an editor: the offered mode nearest to a request is in
     * effect as soon as the request is applied, in every screen mode, and nothing is left to realize.
     */
    VIRTUAL
}
