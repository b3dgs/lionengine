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
package com.b3dgs.lionengine.platform.android;

import android.content.res.Configuration;

import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.HardwareKeyboardContract;

/**
 * Binds {@link HardwareKeyboardContract} to the hardware keyboard of the Android platform on the JVM, over the
 * configuration values the system gives for a typing keyboard shown and for no keys (REQ-PLATFORM-005, ADR-0045,
 * ADR-0293). The keyboard is created without an application context, so it is not registered; the registration on the
 * application is checked by {@code AndroidPlatformTest} on the emulator, the mapping of every value by
 * {@code AndroidKeyboardTest}.
 */
final class AndroidKeyboardContractTest extends HardwareKeyboardContract
{
    /**
     * Returns the value of {@code Configuration.keyboard} of a state.
     *
     * @param attached {@code true} for a typing keyboard shown, {@code false} for no keys.
     * @return The value.
     */
    private static int keyboard(boolean attached)
    {
        return attached ? Configuration.KEYBOARD_QWERTY : Configuration.KEYBOARD_NOKEYS;
    }

    /**
     * Returns the value of {@code Configuration.hardKeyboardHidden} of a state.
     *
     * @param attached {@code true} for a typing keyboard shown, {@code false} for no keys.
     * @return The value.
     */
    private static int hidden(boolean attached)
    {
        return attached ? Configuration.HARDKEYBOARDHIDDEN_NO : Configuration.HARDKEYBOARDHIDDEN_YES;
    }

    /**
     * Creates the test.
     */
    AndroidKeyboardContractTest()
    {
        super();
    }

    @Override
    protected HardwareKeyboard createKeyboard(boolean attached)
    {
        return new AndroidKeyboard(null, keyboard(attached), hidden(attached));
    }

    @Override
    protected void setAttached(HardwareKeyboard keyboard, boolean attached)
    {
        ((AndroidKeyboard) keyboard).update(keyboard(attached), hidden(attached));
    }
}
