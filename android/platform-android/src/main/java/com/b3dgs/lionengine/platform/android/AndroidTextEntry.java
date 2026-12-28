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
import android.content.Context;
import android.graphics.Rect;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;

import com.b3dgs.lionengine.platform.AbstractTextEntry;

/**
 * Text entry of the Android platform (REQ-PLATFORM-010, ADR-0550): shows and hides the on-screen keyboard, and measures
 * what it covers. The keyboard slides over the surface, which keeps its size. The system hides it when the window loses
 * the focus: it shows again with the focus while the entry is started. What the game asks runs on the main thread.
 */
final class AndroidTextEntry extends AbstractTextEntry implements ViewTreeObserver.OnGlobalLayoutListener
{
    /**
     * Computes the height the keyboard covers.
     *
     * @param started Whether the entry is started: nothing is counted otherwise.
     * @param surfaceBottom The bottom of the surface on the screen.
     * @param visibleBottom The bottom of the part of the window the keyboard and the bars leave visible.
     * @return The height in pixels ({@code 0} or more).
     */
    static int getCovered(boolean started, int surfaceBottom, int visibleBottom)
    {
        return started ? Math.max(0, surfaceBottom - visibleBottom) : 0;
    }

    /** Activity. */
    private final Activity activity;
    /** View of the surface. */
    private final AndroidView view;

    /**
     * Creates the entry, not started.
     *
     * @param activity The activity.
     * @param view The view of the surface.
     */
    AndroidTextEntry(Activity activity, AndroidView view)
    {
        super();
        this.activity = activity;
        this.view = view;
    }

    /**
     * Follows the window from now on: the keyboard moves nothing in it, unless the game chose otherwise. Main thread.
     */
    void open()
    {
        final Window window = activity.getWindow();
        final int mode = window.getAttributes().softInputMode;
        if ((mode & WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST) == 0)
        {
            // The view fills the window, so that the system has nothing to move; it tells the visible part.
            window.setSoftInputMode(mode | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        }
        view.getViewTreeObserver().addOnGlobalLayoutListener(this);
    }

    /**
     * Stops following the window. Main thread.
     */
    void close()
    {
        view.getViewTreeObserver().removeOnGlobalLayoutListener(this);
    }

    /**
     * Shows the keyboard if the entry is started. Main thread.
     */
    void show()
    {
        final InputMethodManager manager = getManager();
        if (isStarted() && manager != null)
        {
            if (view.setTextEditor(true))
            {
                manager.restartInput(view);
            }
            view.requestFocus();
            manager.showSoftInput(view, 0);
        }
    }

    /**
     * Hides the keyboard if the entry is stopped. Main thread.
     */
    private void hide()
    {
        final InputMethodManager manager = getManager();
        if (!isStarted() && manager != null && view.setTextEditor(false))
        {
            manager.hideSoftInputFromWindow(view.getWindowToken(), 0);
            manager.restartInput(view);
        }
    }

    /**
     * Returns the input methods of the system.
     *
     * @return The input methods, {@code null} on a device without any.
     */
    private InputMethodManager getManager()
    {
        return (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    @Override
    protected void onStarted()
    {
        activity.runOnUiThread(this::show);
    }

    @Override
    protected void onStopped()
    {
        setCoveredHeight(0);
        activity.runOnUiThread(this::hide);
    }

    @Override
    protected void onCaretMoved()
    {
        // The choices of the input method are part of the on-screen keyboard.
    }

    @Override
    public void onGlobalLayout()
    {
        final Rect visible = new Rect();
        view.getWindowVisibleDisplayFrame(visible);
        final int[] position = new int[2];
        view.getLocationOnScreen(position);
        setCoveredHeight(getCovered(isStarted(), position[1] + view.getHeight(), visible.bottom));
    }
}
