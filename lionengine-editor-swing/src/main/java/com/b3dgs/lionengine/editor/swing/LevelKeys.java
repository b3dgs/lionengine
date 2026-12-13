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
package com.b3dgs.lionengine.editor.swing;

import java.awt.event.KeyEvent;

import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * The keys of the view of the level tab (level-format.md "The level tab", decision 22, ADR-0391): {@code Delete}
 * removes the selected object or shape, {@code Escape} drops the gesture and the shape in progress, while the view has
 * the focus.
 */
final class LevelKeys
{
    /** The action removing the selection. */
    static final String REMOVE = "removeSelection";
    /** The action dropping the gesture. */
    static final String CANCEL = "cancelGesture";

    /**
     * Binds the keys of a view.
     *
     * @param view The view, focusable.
     * @param remove Removes the selection.
     * @param cancel Drops the gesture and the shape in progress.
     */
    static void bind(JComponent view, Runnable remove, Runnable cancel)
    {
        view.setFocusable(true);
        view.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), REMOVE);
        view.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), CANCEL);
        view.getActionMap().put(REMOVE, new SwingAction(remove));
        view.getActionMap().put(CANCEL, new SwingAction(cancel));
    }

    /**
     * Private constructor.
     */
    private LevelKeys()
    {
        throw new UnsupportedOperationException();
    }
}
