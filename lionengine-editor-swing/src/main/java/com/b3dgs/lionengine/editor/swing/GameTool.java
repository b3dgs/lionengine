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

import javax.swing.Icon;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;

/**
 * A tool of the game in the level tab (level-format.md, "Tools of a game", ADR-0631): its toggle stands before the
 * tools of the engine, and while it is selected it takes the left button over the view, the keys Delete and Escape, its
 * palette in the tab "Palette" and its properties in the tab "Properties".
 *
 * <p>
 * It is created with the tab ({@link GameToolFactory}) and used on the Swing event thread. It changes files through its
 * {@link GameToolContext} only. An exception of a gesture or of a drawing is shown below the view.
 * </p>
 *
 * @since 11.0.0
 */
public interface GameTool
{
    /**
     * Returns the name.
     *
     * @return The name, a word or two, unique among the tools of the game.
     */
    String getName();

    /**
     * Returns the icon of the toggle.
     *
     * @return The icon, such as an {@link EditorIcon}.
     */
    Icon getIcon();

    /**
     * Returns what the tool does, for the tool tip.
     *
     * @return The text, after the name and the key.
     */
    String getUse();

    /**
     * Returns the key that selects the tool while the view has the focus; it takes the place of the same key of a tool
     * of the engine.
     *
     * @return The code of {@link KeyEvent}, {@link KeyEvent#VK_UNDEFINED} for none.
     */
    default int getKey()
    {
        return KeyEvent.VK_UNDEFINED;
    }

    /**
     * Returns the palette.
     *
     * @return The component, the same at each call.
     */
    JComponent getPalette();

    /**
     * Returns the properties of what the tool selects.
     *
     * @return The component, the same at each call; {@code null} to keep the inspector of the level.
     */
    default JComponent getProperties()
    {
        return null;
    }

    /**
     * Starts a gesture with the left button.
     *
     * @param press The pointer.
     */
    void press(GameToolPress press);

    /**
     * Continues the gesture, the left button held.
     *
     * @param press The pointer.
     */
    void drag(GameToolPress press);

    /**
     * Ends the gesture.
     *
     * @param press The pointer.
     */
    void release(GameToolPress press);

    /**
     * Follows the pointer, no button held.
     *
     * @param press The pointer.
     */
    default void move(GameToolPress press)
    {
        // Nothing to follow by default
    }

    /**
     * Drops the gesture in progress: the key Escape, another tool selected.
     */
    default void cancel()
    {
        // Nothing to drop by default
    }

    /**
     * Removes the selection: the key Delete.
     */
    default void remove()
    {
        // Nothing to remove by default
    }

    /**
     * Follows a change: the level, a file it reads or a file the tool changed, after the change; also called when the
     * tool is selected.
     */
    default void update()
    {
        // Nothing to follow by default
    }

    /**
     * Draws over the level while the tool is selected, after the drawings of the game and whatever their toggle.
     *
     * @param shown The level shown.
     * @param pen The pen, in meters, used during the call only.
     */
    default void draw(LevelShown shown, LevelPen pen)
    {
        // Nothing to draw by default
    }
}
