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

import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.res.Configuration;

import com.b3dgs.lionengine.platform.HardwareKeyboard;

/**
 * Hardware keyboard of an Android device, the {@link HardwareKeyboard} capability of the Android platform
 * (REQ-PLATFORM-005, ADR-0020, ADR-0291, ADR-0293).
 *
 * <p>
 * Attached when the configuration reports a typing keyboard ({@code Configuration.keyboard} is
 * {@link Configuration#KEYBOARD_QWERTY}) that is not hidden ({@code Configuration.hardKeyboardHidden} is
 * {@link Configuration#HARDKEYBOARDHIDDEN_NO}); every other value, a phone keypad ({@code KEYBOARD_12KEY}), no keys
 * ({@code KEYBOARD_NOKEYS}), a hidden keyboard and the undefined values, is not one. The value is read from the
 * configuration of the activity when the platform is created, then from each configuration change the application
 * reports to this object, registered as {@link ComponentCallbacks} on the application context: the activities list
 * {@code keyboard|keyboardHidden} in their {@code configChanges}, so a keyboard plugged in does not make them again,
 * and the game's activity forwards nothing. {@link AndroidPlatform} registers it at its creation and unregisters it
 * when its activity is destroyed. Threads: written on the user interface thread, read on the runtime thread (a
 * {@code volatile} field, no allocation).
 * </p>
 */
final class AndroidKeyboard implements HardwareKeyboard, ComponentCallbacks
{
    /**
     * Tells whether configuration values report an attached keyboard.
     *
     * @param keyboard The value of {@code Configuration.keyboard}.
     * @param hardKeyboardHidden The value of {@code Configuration.hardKeyboardHidden}.
     * @return {@code true} for a typing keyboard that is not hidden.
     */
    static boolean isAttached(int keyboard, int hardKeyboardHidden)
    {
        final boolean typing = keyboard == Configuration.KEYBOARD_QWERTY;
        return typing && hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO;
    }

    /**
     * Creates the keyboard from the configuration of a context and registers it on the application context, so that
     * it follows each configuration change until {@link #release()}. Main thread.
     *
     * @param context The context of the game, its activity (never {@code null}).
     * @return The keyboard.
     */
    static AndroidKeyboard create(Context context)
    {
        final Configuration configuration = context.getResources().getConfiguration();
        final Context application = context.getApplicationContext();
        final AndroidKeyboard created = new AndroidKeyboard(application,
                                                            configuration.keyboard,
                                                            configuration.hardKeyboardHidden);
        application.registerComponentCallbacks(created);
        return created;
    }

    /** Application context the keyboard is registered on, {@code null} when created without one (JVM tests). */
    private final Context application;
    /** {@code true} while attached; written on the user interface thread, read on the runtime thread. */
    private volatile boolean attached;

    /**
     * Creates the keyboard, not registered.
     *
     * @param application The application context to register on, {@code null} for none.
     * @param keyboard The value of {@code Configuration.keyboard}.
     * @param hardKeyboardHidden The value of {@code Configuration.hardKeyboardHidden}.
     */
    AndroidKeyboard(Context application, int keyboard, int hardKeyboardHidden)
    {
        this.application = application;
        attached = isAttached(keyboard, hardKeyboardHidden);
    }

    /**
     * Reads the state of the keyboard from configuration values. Main thread.
     *
     * @param keyboard The value of {@code Configuration.keyboard}.
     * @param hardKeyboardHidden The value of {@code Configuration.hardKeyboardHidden}.
     */
    void update(int keyboard, int hardKeyboardHidden)
    {
        attached = isAttached(keyboard, hardKeyboardHidden);
    }

    /**
     * Unregisters the keyboard from the application context: its value no longer changes. Main thread.
     */
    void release()
    {
        if (application != null)
        {
            application.unregisterComponentCallbacks(this);
        }
    }

    @Override
    public boolean isAttached()
    {
        return attached;
    }

    @Override
    public void onConfigurationChanged(Configuration configuration)
    {
        update(configuration.keyboard, configuration.hardKeyboardHidden);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Required by {@link ComponentCallbacks} on API 26, deprecated from API 34: the keyboard holds nothing to release.
     * </p>
     */
    @SuppressWarnings("deprecation")
    @Override
    public void onLowMemory()
    {
        // Nothing to release.
    }
}
