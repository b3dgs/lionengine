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
 * Capability of a platform whose system has a clipboard, from which a player pastes a text and to which a text is
 * copied (REQ-PLATFORM-011, ADR-0020, ADR-0593).
 *
 * <p>
 * Looked up with {@code platform.getCapability(Clipboard.class)}: the desktop platforms ({@code platform-awt}, {@code
 * platform-lwjgl}), the Android platform ({@code platform-android}), the iOS platform ({@code platform-ios}) and the
 * web platform ({@code platform-web}) provide it. The headless platform returns {@code null}. The paste shortcut of a
 * keyboard needs no call: its text arrives as an edit of the input state of {@code input-api} while the
 * {@link TextEntry} is started.
 * </p>
 *
 * <p>
 * Another program may own the clipboard or change it at any time, and the system may refuse it: a copy that fails does
 * nothing. A web page may only copy while it answers an action of the player, and is never told what the clipboard
 * holds: {@link #getText()} returns {@code null} there.
 * </p>
 *
 * <p>
 * Threads: the runtime thread, once the platform is started; {@link #getText()} may wait for the program that owns the
 * text, so a game calls it when the player asks for a paste, never at each step. An input adapter also reads it on the
 * thread of its events.
 * </p>
 *
 * @since 11.0.0
 */
public interface Clipboard
{
    /**
     * Copies a text to the clipboard, in place of what it holds.
     *
     * @param text The text (never {@code null}).
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     */
    void setText(String text);

    /**
     * Returns the text of the clipboard.
     *
     * @return The text, {@code null} if the clipboard holds none or the platform cannot tell.
     */
    String getText();
}
