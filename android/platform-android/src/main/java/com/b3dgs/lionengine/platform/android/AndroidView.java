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
import android.text.InputType;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/**
 * Surface of {@link AndroidPlatform}: a {@link GLSurfaceView} with an OpenGL ES 2.0 context kept while the activity is
 * paused when the device can, focusable so that it receives the keys (ADR-0114).
 *
 * <p>
 * It offers its key, touch and generic motion events to the input listeners of the platform before its own handling
 * (ADR-0122), reports the focus of its window, and turns the back key into a close request of the platform (below API
 * 33, or when the game did not opt in for the back callbacks), after the input listeners saw it. Main thread.
 * </p>
 */
final class AndroidView extends GLSurfaceView
{
    /** Version of the OpenGL ES context. */
    private static final int GLES_VERSION = 2;

    /** Platform receiving the focus and the back key, set at its start. */
    private AndroidPlatform platform;
    /** Whether the input method may type a text. */
    private boolean textEditor;
    /** Menu to cut, copy, paste and select by touch, {@code null} until the start of the platform. */
    private AndroidEditMenu menu;
    /** Link to the input method, {@code null} if none. */
    private AndroidConnection connection;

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
        menu = new AndroidEditMenu(this, owner);
    }

    /**
     * Lets the input method type a text in the view, or not.
     *
     * @param accepted {@code true} to accept a text.
     * @return {@code true} if this changed: the input method is then to be told.
     */
    boolean setTextEditor(boolean accepted)
    {
        final boolean changed = accepted != textEditor;
        textEditor = accepted;
        if (menu != null && !accepted)
        {
            menu.close();
        }
        if (connection != null && !accepted)
        {
            connection.cancel();
            connection = null;
        }
        return changed;
    }

    @Override
    public boolean onCheckIsTextEditor()
    {
        return textEditor;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo attributes)
    {
        InputConnection created = null;
        if (textEditor && platform != null)
        {
            attributes.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
            attributes.imeOptions = EditorInfo.IME_ACTION_DONE
                                    | EditorInfo.IME_FLAG_NO_FULLSCREEN
                                    | EditorInfo.IME_FLAG_NO_EXTRACT_UI;
            attributes.initialSelStart = 0;
            attributes.initialSelEnd = 0;
            if (connection != null)
            {
                // The input method starts again: what it composed is accepted, and the former link is not heard any more.
                connection.finishComposingText();
                connection.cancel();
            }
            connection = new AndroidConnection(this, platform, menu);
            created = connection;
        }
        return created;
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
        boolean handled = false;
        if (platform != null)
        {
            handled = platform.key(event);
            if (keyCode == KeyEvent.KEYCODE_BACK)
            {
                if (event.getRepeatCount() == 0)
                {
                    platform.requestClose();
                }
                handled = true;
            }
        }
        return handled || super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event)
    {
        boolean handled = false;
        if (platform != null)
        {
            handled = platform.key(event) || keyCode == KeyEvent.KEYCODE_BACK;
        }
        return handled || super.onKeyUp(keyCode, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event)
    {
        final boolean handled = platform != null && platform.touch(event);
        if (handled && event.getActionMasked() == MotionEvent.ACTION_UP)
        {
            // The end of a gesture an input listener consumed is a click for the accessibility services.
            performClick();
        }
        if (textEditor && menu != null)
        {
            menu.touch(event);
        }
        return handled || super.onTouchEvent(event);
    }

    @Override
    public boolean performClick()
    {
        return super.performClick();
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event)
    {
        final boolean handled = platform != null && platform.genericMotion(event);
        return handled || super.onGenericMotionEvent(event);
    }
}
