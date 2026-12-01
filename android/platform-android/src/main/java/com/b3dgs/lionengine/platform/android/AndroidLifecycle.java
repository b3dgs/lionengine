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
import android.app.Application;
import android.os.Bundle;

/**
 * Observer of the lifecycle of the activity of {@link AndroidPlatform}, so that the game forwards nothing (ADR-0114):
 * resumed, paused and destroyed are passed to the platform; the callbacks of other activities are ignored. Main
 * thread.
 */
final class AndroidLifecycle implements Application.ActivityLifecycleCallbacks
{
    /** Activity of the platform. */
    private final Activity activity;
    /** Platform receiving the lifecycle. */
    private final AndroidPlatform platform;

    /**
     * Creates the observer.
     *
     * @param activity The activity of the platform.
     * @param platform The platform.
     */
    AndroidLifecycle(Activity activity, AndroidPlatform platform)
    {
        this.activity = activity;
        this.platform = platform;
    }

    @Override
    public void onActivityCreated(Activity created, Bundle state)
    {
        // Created before the platform started.
    }

    @Override
    public void onActivityStarted(Activity started)
    {
        // The resume follows.
    }

    @Override
    public void onActivityResumed(Activity resumed)
    {
        if (resumed == activity)
        {
            platform.resumed();
        }
    }

    @Override
    public void onActivityPaused(Activity paused)
    {
        if (paused == activity)
        {
            platform.paused();
        }
    }

    @Override
    public void onActivityStopped(Activity stopped)
    {
        // The pause came first.
    }

    @Override
    public void onActivitySaveInstanceState(Activity saved, Bundle state)
    {
        // The game saves its own state.
    }

    @Override
    public void onActivityDestroyed(Activity destroyed)
    {
        if (destroyed == activity)
        {
            platform.destroyed();
        }
    }
}
