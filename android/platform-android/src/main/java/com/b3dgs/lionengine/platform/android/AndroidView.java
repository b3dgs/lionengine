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

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.view.KeyEvent;

/**
 * Surface of {@link AndroidPlatform}: a {@link GLSurfaceView} with an OpenGL ES 2.0 context kept while the activity is
 * paused when the device can, focusable so that it receives the keys (ADR-0114).
 *
 * <p>
 * It reports the focus of its window and turns the back key into a close request of the platform (below API 33, or
 * when the game did not opt in for the back callbacks). Main thread.
 * </p>
 */
final class AndroidView extends GLSurfaceView
{
    /** Version of the OpenGL ES context. */
    private static final int GLES_VERSION = 2;

    /** Platform receiving the focus and the back key, set at its start. */
    private AndroidPlatform platform;

    /**
     * Creates the surface.
     *
     * @param context The activity.
     */
    AndroidView(Context context)
    {
        super(context);
        setEGLContextClientVersion(GLES_VERSION);
        setPreserveEGLContextOnPause(true);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    /**
     * Sets the platform receiving the focus and the back key.
     *
     * @param owner The platform.
     */
    void setPlatform(AndroidPlatform owner)
    {
        platform = owner;
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus)
    {
        super.onWindowFocusChanged(hasWindowFocus);
        if (platform != null)
        {
            platform.focusChanged(hasWindowFocus);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event)
    {
        if (keyCode == KeyEvent.KEYCODE_BACK && platform != null)
        {
            if (event.getRepeatCount() == 0)
            {
                platform.requestClose();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event)
    {
        if (keyCode == KeyEvent.KEYCODE_BACK && platform != null)
        {
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }
}
