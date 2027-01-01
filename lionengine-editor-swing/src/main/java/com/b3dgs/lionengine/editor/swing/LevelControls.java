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
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;

import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.level.Level;

/**
 * The controls of the level tab (level-format.md, "Level tab", ADR-0389), above the view: those of
 * every view ({@link ViewControls}: play and pause, one step, the time scale, the zoom; no background, the level
 * drawing its own), then the tool of the left button, the toggle of the grid, the toggles of the families of the debug
 * drawing ({@link FamiliesOverlay}: sides, floors, marks, markers and their names, all off at first, REQ-EDIT-015,
 * ADR-0436), the toggle of the drawings of the game (on at first, ADR-0445) and the button resizing the level. The
 * tool, the grid, the families and the toggle of the game are the editor's own state for the life of the tab.
 * Thread: the Swing event thread.
 */
final class LevelControls
{
    /** The name of the toggle of the grid. */
    static final String NAME_GRID = "grid";
    /** The prefix of the name of the toggle of a family: followed by its bit in {@link FamiliesOverlay}. */
    static final String NAME_FAMILY = "family";
    /** The name of the toggle of the drawings of the game. */
    static final String NAME_GAME = "game";
    /** The width of the seed, in characters. */
    private static final int SEED_COLUMNS = 6;
    /** The name of the seed of the brush. */
    static final String NAME_SEED = "seed";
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
    private final ToolStrip tools = new ToolStrip();
    /** The toggle of the grid. */
    private final JToggleButton grid = Widgets.toggle(NAME_GRID, EditorIcon.GRID, "Show the cells of the level", true);
    /** The toggle of the drawings of the game. */
    private final JToggleButton game = Widgets.toggle(NAME_GAME,
                                                       EditorIcon.GAME,
                                                       "Show what the game draws over the level",
                                                       true);
    /** The toggles of the families, in the order of their bits. */
    private final JToggleButton[] families = {
        family(FamiliesOverlay.SIDES, EditorIcon.SIDES, "Show the solid sides of the cells of the selected tile layer"),
        family(FamiliesOverlay.FLOORS, EditorIcon.FLOORS, "Show the floors of the cells of the selected tile layer"),
        family(FamiliesOverlay.MARKS, EditorIcon.MARKS, "Show the marks of the cells of the selected tile layer"),
        family(FamiliesOverlay.MARKERS, EditorIcon.MARKERS, "Show the entries, the checkpoints and the exits"),
        family(FamiliesOverlay.NAMES, EditorIcon.NAMES, "Show the names of the entries, the checkpoints and the exits")
    };
    /** The seed of the brush: the same seed gives the same tiles (ADR-0437). */
    private final JSpinner seed = new JSpinner(new SpinnerNumberModel(1, 0, Integer.MAX_VALUE, 1));
    /** The button resizing the level. */
    private final JButton resize = Widgets.button(NAME_RESIZE,
                                                  EditorIcon.RESIZE,
                                                  "Resize the level, anchored at its bottom-left corner");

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
        controls.add(grid);
        for (final JToggleButton family : families)
        {
            controls.add(family);
        }
        controls.add(game);
        seed.setName(NAME_SEED);
        ((JSpinner.DefaultEditor) seed.getEditor()).getTextField().setColumns(SEED_COLUMNS);
        seed.setToolTipText("Seed of the brush: the same seed paints the same tiles");
        controls.add(new JLabel("Seed"));
        controls.add(seed);
        controls.add(resize);
    }

    /**
     * Creates the toggle of a family, off.
     *
     * @param bit The bit of the family.
     * @param icon The icon of the toggle.
     * @param tip The tool tip of the toggle.
     * @return The toggle, named {@link #NAME_FAMILY} followed by the bit.
     */
    private static JToggleButton family(int bit, EditorIcon icon, String tip)
    {
        return Widgets.toggle(NAME_FAMILY + bit, icon, tip, false);
    }

    /**
     * Binds the actions of the controls.
     *
     * @param resizer Resizes the level (never {@code null}).
     * @param repaint Repaints the view (never {@code null}).
     * @param toolChanged Told when the tool changes (never {@code null}).
     * @return The controls.
     */
    LevelControls bind(Runnable resizer, Runnable repaint, Runnable toolChanged)
    {
        controls.bind();
        grid.addActionListener(event -> repaint.run());
        game.addActionListener(event -> repaint.run());
        for (final JToggleButton family : families)
        {
            family.addActionListener(event -> repaint.run());
        }
        tools.setChanged(toolChanged);
        resize.addActionListener(event -> resizer.run());
        return this;
    }

    /**
     * Returns the families of the debug drawing to draw: those switched on, the marks while the marks tool is
     * selected, the entries, checkpoints and exits while a place tool is selected.
     *
     * @return The families, bits of {@link FamiliesOverlay}.
     */
    int getFamilies()
    {
        int shown = 0;
        for (int i = 0; i < families.length; i++)
        {
            if (families[i].isSelected())
            {
                shown |= 1 << i;
            }
        }
        final LevelTool tool = getTool();
        if (tool == LevelTool.MARKS)
        {
            shown |= FamiliesOverlay.MARKS;
        }
        if (tool.getGroup() == LevelTool.Group.PLACES)
        {
            shown |= FamiliesOverlay.MARKERS;
        }
        return shown;
    }

    /**
     * Tells whether the drawings of the game are shown.
     *
     * @return {@code true} while the toggle {@code Game} is on.
     */
    boolean isGame()
    {
        return game.isSelected();
    }

    /**
     * Shows or hides the drawings of the game.
     *
     * @param shown {@code true} to show them.
     */
    void setGame(boolean shown)
    {
        game.setSelected(shown);
    }

    /**
     * Switches a family of the debug drawing.
     *
     * @param bit The bit of the family in {@link FamiliesOverlay}.
     * @param shown {@code true} to show it.
     */
    void setFamily(int bit, boolean shown)
    {
        families[Integer.numberOfTrailingZeros(bit)].setSelected(shown);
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
        return tools.getSelected();
    }

    /**
     * Selects a tool.
     *
     * @param tool The tool of the left button.
     */
    void setTool(LevelTool tool)
    {
        tools.select(tool);
    }

    /**
     * Returns the strip of the tools.
     *
     * @return The strip, at the left of the view.
     */
    ToolStrip getTools()
    {
        return tools;
    }

    /**
     * Changes the zoom.
     *
     * @param delta What is added to the zoom.
     */
    void zoom(int delta)
    {
        controls.zoom(delta);
    }

    /**
     * Returns the seed of the brush.
     *
     * @return The seed, positive.
     */
    long getSeed()
    {
        return ((Number) seed.getValue()).longValue();
    }

    /**
     * Keeps the seed of the brush where it changes.
     *
     * @param kept Told the seed each time it changes.
     */
    void bindSeed(IntConsumer kept)
    {
        seed.addChangeListener(event -> kept.accept(((Number) seed.getValue()).intValue()));
    }

    /**
     * Sets the seed of the brush.
     *
     * @param value The seed, positive.
     */
    void setSeed(int value)
    {
        seed.setValue(Integer.valueOf(value));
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
