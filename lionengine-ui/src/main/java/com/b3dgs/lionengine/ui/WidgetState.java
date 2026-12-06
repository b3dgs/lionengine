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
package com.b3dgs.lionengine.ui;

/**
 * The look of a widget at a frame, which selects its text and fill colors in a {@link UiTheme} (REQ-UI-006, ADR-0198
 * decision 9).
 *
 * <p>
 * A disabled widget is drawn {@link #DISABLED} whatever else holds; an enabled one is {@link #PRESSED} while a primary
 * press holds it and the pointer stays over it, else {@link #FOCUSED} when it is the focus of its page and the focus
 * is shown (not after a touch), else {@link #NORMAL}. A hidden widget is not drawn.
 * </p>
 *
 * @since 11.0.0
 */
public enum WidgetState
{
    /** Enabled, neither focused nor pressed. */
    NORMAL,
    /** Enabled and the focus of its page. */
    FOCUSED,
    /** Enabled and held by a primary press with the pointer over it. */
    PRESSED,
    /** Disabled: skipped by the focus, drawn dimmed. */
    DISABLED
}
