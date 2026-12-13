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

import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.level.Level;

/**
 * The controls of the level tab (level-format.md "The level tab", decision 22, ADR-0389), above the view: those of
 * every view ({@link ViewControls}: play and pause, one step, the time scale, the zoom; no background, the level
 * drawing its own), then the tool of the left button, the toggle of the grid and the button resizing the level. The
 * tool and the grid are the editor's own state for the life of the tab. Thread: the Swing event thread.
 */
final class LevelControls
{
    /** The name of the tool combo box. */
    static final String NAME_TOOL = "tool";
    /** The name of the toggle of the grid. */
    static final String NAME_GRID = "grid";
    /** The name of the button resizing the level. */
    static final String NAME_RESIZE = "resize";
    /** The question of the size of the level. */
    static final String SIZE = "Size of the level in tiles, width x height";
    /** The separator of the width and the height of a size. */
    static final String BY = " x ";
    /** The error start of a size that is not two numbers. */
    static final String ERROR_SIZE = "Invalid size, width x height expected: ";
    /** A size without its leading and trailing white space: two whole numbers separated by {@code x}. */
    private static final Pattern SIZE_TEXT = Pattern.compile("(\\d{1,9}) *[xX] *(\\d{1,9})",
                                                            Pattern.UNICODE_CHARACTER_CLASS);

    /**
     * Returns the edit resizing a level to a size typed.
     *
     * @param text The size, width then height in tiles separated by {@code x}.
     * @return The edit, which refuses a text that is not a size.
     */
    static LevelEdit resize(String text)
    {
        final Matcher matcher = SIZE_TEXT.matcher(text.strip());
        final boolean size = matcher.matches();
        final int width = size ? Integer.parseInt(matcher.group(1)) : 0;
        final int height = size ? Integer.parseInt(matcher.group(2)) : 0;
        return edits ->
        {
            if (!size)
            {
                throw new IllegalArgumentException(ERROR_SIZE + text);
            }
            return edits.resize(width, height);
        };
    }

    /** The controls of the view. */
    private final ViewControls controls;
    /** The questions. */
    private final InspectorDialogs dialogs;
    /** The tool of the left button. */
    private final JComboBox<LevelTool> tools = new JComboBox<>(LevelTool.values());
    /** The toggle of the grid. */
    private final JCheckBox grid = new JCheckBox("Grid", true);
    /** The button resizing the level. */
    private final JButton resize = ViewControls.button(NAME_RESIZE, "Resize");

    /**
     * Creates the controls; {@link #bind(Runnable, Runnable)} binds their actions.
     *
     * @param view The loop of the view (never {@code null}).
     * @param dialogs The questions (never {@code null}).
     * @param zoom Sets the zoom of the view (never {@code null}).
     */
    LevelControls(EngineView view, InspectorDialogs dialogs, IntConsumer zoom)
    {
        super();

        this.dialogs = dialogs;
        controls = new ViewControls(view, dialogs, zoom, null, null);
        controls.getComponent().setName(ParticleTab.NAME_CONTROLS);
        tools.setName(NAME_TOOL);
        tools.setToolTipText("Tool of the left button");
        grid.setName(NAME_GRID);
        grid.setToolTipText("Show the cells of the level");
        resize.setToolTipText("Resize the level, anchored at its bottom-left corner");
        controls.add(tools);
        controls.add(grid);
        controls.add(resize);
    }

    /**
     * Binds the actions of the controls.
     *
     * @param resizer Resizes the level (never {@code null}).
     * @param repaint Repaints the view (never {@code null}).
     * @return The controls.
     */
    LevelControls bind(Runnable resizer, Runnable repaint)
    {
        controls.bind();
        grid.addActionListener(event -> repaint.run());
        resize.addActionListener(event -> resizer.run());
        return this;
    }

    /**
     * Asks the new size of a level.
     *
     * @param level The level shown, whose size is offered.
     * @return The edit resizing the level to the size typed, {@code null} if cancelled.
     */
    LevelEdit askSize(Level level)
    {
        final String text = dialogs.askText(SIZE, level.width() + BY + level.height());
        return text == null ? null : resize(text);
    }

    /**
     * Returns the selected tool.
     *
     * @return The tool of the left button.
     */
    LevelTool getTool()
    {
        return (LevelTool) tools.getSelectedItem();
    }

    /**
     * Selects a tool.
     *
     * @param tool The tool of the left button.
     */
    void setTool(LevelTool tool)
    {
        tools.setSelectedItem(tool);
    }

    /**
     * Tells whether the grid is shown.
     *
     * @return {@code true} if the toggle of the grid is on.
     */
    boolean isGrid()
    {
        return grid.isSelected();
    }

    /**
     * Returns the bar of the controls.
     *
     * @return The bar.
     */
    JComponent getComponent()
    {
        return controls.getComponent();
    }
}
