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

import android.app.Activity;
import android.os.Build;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

/**
 * Back callback of the activity, from API 33, where a game that opts in for the back callbacks (or targets API 36 or
 * higher) no longer receives the back key (ADR-0114): the platform gives it to its input listeners as the back key,
 * then posts its close request (ADR-0122). Below API 33 nothing is registered: the back key reaches the surface.
 */
final class AndroidBack
{
    /**
     * Registers a back callback that gives the back key to the input listeners and requests the close of the platform.
     *
     * @param activity The activity.
     * @param platform The platform.
     * @return The callback, to unregister, {@code null} below API 33.
     */
    static Object register(Activity activity, AndroidPlatform platform)
    {
        Object registered = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        {
            final OnBackInvokedCallback callback = platform::back;
            activity.getOnBackInvokedDispatcher()
                    .registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
            registered = callback;
        }
        return registered;
    }

    /**
     * Unregisters a back callback.
     *
     * @param activity The activity.
     * @param callback The callback returned by {@link #register(Activity, AndroidPlatform)}, {@code null} for none.
     */
    static void unregister(Activity activity, Object callback)
    {
        if (callback != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        {
            activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback) callback);
        }
    }

    /**
     * Private constructor.
     */
    private AndroidBack()
    {
        throw new AssertionError();
    }
}
