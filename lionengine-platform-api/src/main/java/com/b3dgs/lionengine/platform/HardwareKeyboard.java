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
 * Capability of a platform whose keyboard may come and go: whether a hardware keyboard the player can type on is
 * attached now (REQ-PLATFORM-005, ADR-0020, ADR-0291, ADR-0293).
 *
 * <p>
 * Looked up with {@code platform.getCapability(HardwareKeyboard.class)}: the Android platform
 * ({@code platform-android}) provides it, attached while the configuration of the device reports a typing keyboard
 * ({@code Configuration.keyboard} is {@code KEYBOARD_QWERTY}) that is not hidden
 * ({@code Configuration.hardKeyboardHidden} is {@code HARDKEYBOARDHIDDEN_NO}); a phone keypad or no keys is not one.
 * The iOS platform ({@code platform-ios}) provides it too, attached while iOS reports a keyboard (ADR-0543).
 * The desktop platforms ({@code platform-awt}, {@code platform-lwjgl}) and the headless platform return {@code null}: a
 * desktop always has a keyboard. A game takes an absent capability as a
 * keyboard being there. On Android the typed text of {@code InputState.getTypedText()} comes from a hardware keyboard
 * only (ADR-0205 decision 7), so a game offers a line the player types (a name, an address, a chat) only while one is
 * attached.
 * </p>
 *
 * <p>
 * The value follows the device: a keyboard plugged in, unplugged, opened or closed changes it, without an event in the
 * inbox. A game asks it when it opens a page, or at each step. It shows no on-screen keyboard and reads none (ADR-0205
 * decision 7). Threads: read on the runtime thread, at any time after the platform is created; the platform writes it
 * on its own thread (the user interface thread on Android), and a read sees the latest value written. A read allocates
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public interface HardwareKeyboard
{
    /**
     * Tells whether a hardware keyboard the player can type on is attached now.
     *
     * @return {@code true} if one is attached and not hidden, {@code false} otherwise.
     */
    boolean isAttached();
}
