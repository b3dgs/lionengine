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
 * Fake hardware keyboard for the tests of a game on the JVM: set on the headless platform with
 * {@code setCapability(HardwareKeyboard.class, keyboard)}, it tells what the test set, so that a test checks what the
 * game offers with a keyboard and without one, and when one is plugged in or out (ADR-0045, ADR-0293). Published in
 * the {@code platform-api} test JAR. The value may be set on any thread and is seen by the next read on any other.
 *
 * @since 11.0.0
 */
public final class FakeHardwareKeyboard implements HardwareKeyboard
{
    /** {@code true} while attached; written by the test, read by the game. */
    private volatile boolean attached;

    /**
     * Creates the keyboard in a state.
     *
     * @param attached {@code true} for a keyboard attached, {@code false} for none.
     */
    public FakeHardwareKeyboard(boolean attached)
    {
        super();
        this.attached = attached;
    }

    /**
     * Plugs the keyboard in or out.
     *
     * @param attached {@code true} for a keyboard attached, {@code false} for none.
     */
    public void setAttached(boolean attached)
    {
        this.attached = attached;
    }

    @Override
    public boolean isAttached()
    {
        return attached;
    }
}
