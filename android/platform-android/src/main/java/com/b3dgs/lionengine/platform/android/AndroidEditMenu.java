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

import android.graphics.Rect;
import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Menu of the system to cut, copy, paste and select by touch, in the language of the player (REQ-PLATFORM-011,
 * REQ-UI-009). It shows while the text entry is started, where a finger held or dragged is lifted. The actions reach the
 * game as the keys of a keyboard: a field needs no other code. Main thread.
 */
final class AndroidEditMenu extends ActionMode.Callback2
{
    /** Half of the side of the square the menu leaves visible around the finger, in density-independent pixels. */
    private static final int MARGIN = 24;

    /**
     * Returns the key that asks for an action with the control key.
     *
     * @param action The identifier of the action in the Android resources.
     * @return The code of the key, {@link KeyEvent#KEYCODE_UNKNOWN} if the action is another one.
     */
    static int getKey(int action)
    {
        final int key;
        if (action == android.R.id.copy)
        {
            key = KeyEvent.KEYCODE_C;
        }
        else if (action == android.R.id.cut)
        {
            key = KeyEvent.KEYCODE_X;
        }
        else if (action == android.R.id.paste || action == android.R.id.pasteAsPlainText)
        {
            key = KeyEvent.KEYCODE_V;
        }
        else if (action == android.R.id.selectAll)
        {
            key = KeyEvent.KEYCODE_A;
        }
        else
        {
            key = KeyEvent.KEYCODE_UNKNOWN;
        }
        return key;
    }

    /**
     * Tells whether a gesture asks for the menu.
     *
     * @param moved Whether the finger moved further than a tap.
     * @param held The time the finger was down, in milliseconds.
     * @param longPress The time of a long press, in milliseconds.
     * @return {@code true} after a drag, which selects, or a long press.
     */
    static boolean isAsked(boolean moved, long held, long longPress)
    {
        return moved || held >= longPress;
    }

    /** View of the surface. */
    private final View view;
    /** Platform told the keys. */
    private final AndroidPlatform platform;
    /** Menu shown, {@code null} if none. */
    private ActionMode mode;
    /** Horizontal position of the finger when it was put down, then lifted. */
    private float x;
    /** Vertical position of the finger. */
    private float y;
    /** Whether the finger moved further than a tap. */
    private boolean moved;
    /** The time of the press, in milliseconds since the start of the device. */
    private long pressed;

    /**
     * Creates the menu, not shown.
     *
     * @param view The view of the surface.
     * @param platform The platform told the keys.
     */
    AndroidEditMenu(View view, AndroidPlatform platform)
    {
        super();
        this.view = view;
        this.platform = platform;
    }

    /**
     * Follows the first finger while a text is typed: closes the menu when it is put down, shows it when it is lifted
     * after a drag or a long press.
     *
     * @param event The touch event.
     */
    void touch(MotionEvent event)
    {
        switch (event.getActionMasked())
        {
            case MotionEvent.ACTION_DOWN:
                close();
                moved = false;
                pressed = event.getEventTime();
                x = event.getX();
                y = event.getY();
                break;
            case MotionEvent.ACTION_MOVE:
                moved |= Math.hypot(event.getX() - x, event.getY() - y) > ViewConfiguration.get(view.getContext())
                                                                                            .getScaledTouchSlop();
                break;
            case MotionEvent.ACTION_UP:
                if (isAsked(moved, event.getEventTime() - pressed, ViewConfiguration.getLongPressTimeout()))
                {
                    x = event.getX();
                    y = event.getY();
                    mode = view.startActionMode(this, ActionMode.TYPE_FLOATING);
                }
                break;
            default:
                break;
        }
    }

    /**
     * Closes the menu if it is shown.
     */
    void close()
    {
        if (mode != null)
        {
            mode.finish();
        }
    }

    /**
     * Gives an action to the game, as its key with the control key.
     *
     * @param action The identifier of the action in the Android resources.
     * @return {@code true} if the action is one of a text.
     */
    boolean perform(int action)
    {
        final int key = getKey(action);
        final boolean known = key != KeyEvent.KEYCODE_UNKNOWN;
        if (known)
        {
            key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.META_CTRL_ON);
            key(KeyEvent.ACTION_DOWN, key, KeyEvent.META_CTRL_ON);
            key(KeyEvent.ACTION_UP, key, KeyEvent.META_CTRL_ON);
            key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_CTRL_LEFT, 0);
        }
        return known;
    }

    /**
     * Gives a key to the platform.
     *
     * @param action The action of the key.
     * @param code The code of the key.
     * @param meta The state of the modifiers.
     */
    private void key(int action, int code, int meta)
    {
        platform.key(new KeyEvent(0L, 0L, action, code, 0, meta));
    }

    @Override
    public boolean onCreateActionMode(ActionMode created, Menu menu)
    {
        menu.add(Menu.NONE, android.R.id.cut, 0, android.R.string.cut);
        menu.add(Menu.NONE, android.R.id.copy, 1, android.R.string.copy);
        menu.add(Menu.NONE, android.R.id.paste, 2, android.R.string.paste);
        menu.add(Menu.NONE, android.R.id.selectAll, 3, android.R.string.selectAll);
        return true;
    }

    @Override
    public boolean onPrepareActionMode(ActionMode prepared, Menu menu)
    {
        return false;
    }

    @Override
    public boolean onActionItemClicked(ActionMode clicked, MenuItem item)
    {
        final boolean known = perform(item.getItemId());
        // After "select all" the menu stays: what is selected is still to be copied or replaced.
        if (known && item.getItemId() != android.R.id.selectAll)
        {
            clicked.finish();
        }
        return known;
    }

    @Override
    public void onDestroyActionMode(ActionMode destroyed)
    {
        mode = null;
    }

    @Override
    public void onGetContentRect(ActionMode shown, View origin, Rect area)
    {
        final int margin = Math.round(MARGIN * view.getResources().getDisplayMetrics().density);
        area.set(Math.round(x) - margin, Math.round(y) - margin, Math.round(x) + margin, Math.round(y) + margin);
    }
}
