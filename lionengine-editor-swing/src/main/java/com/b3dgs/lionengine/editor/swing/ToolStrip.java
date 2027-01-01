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
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;

import com.b3dgs.lionengine.editor.view.level.LevelTool;

/**
 * The tools of the level tab as a column of icons at the left of the view (level-format.md, "Level tab", ADR-0630): one
 * toggle per {@link LevelTool}, the groups apart, the selected one pressed; the tool tip tells what the tool does and
 * its key, which selects it while the view has the focus ({@link #bindKeys(JComponent)}).
 */
final class ToolStrip
{
    /** The name of the strip, and the start of the name of the toggle of a tool, followed by the name of the tool. */
    static final String NAME_TOOL = "tool";
    /** The keys, by tool; none for the tools used least. */
    private static final Map<LevelTool, Integer> KEYS = Map.of(LevelTool.PAINT,
                                                               KeyEvent.VK_P,
                                                               LevelTool.ERASE,
                                                               KeyEvent.VK_E,
                                                               LevelTool.FILL,
                                                               KeyEvent.VK_F,
                                                               LevelTool.PICK,
                                                               KeyEvent.VK_I,
                                                               LevelTool.SELECT,
                                                               KeyEvent.VK_S,
                                                               LevelTool.BRUSH,
                                                               KeyEvent.VK_B,
                                                               LevelTool.BLOCK,
                                                               KeyEvent.VK_K,
                                                               LevelTool.PLACE,
                                                               KeyEvent.VK_O,
                                                               LevelTool.MARKS,
                                                               KeyEvent.VK_M,
                                                               LevelTool.HEIGHTS,
                                                               KeyEvent.VK_H);
    /** The groups of the tools that change tiles. */
    private static final Set<LevelTool.Group> TILE_GROUPS = EnumSet.of(LevelTool.Group.TILES,
                                                                       LevelTool.Group.BRUSH,
                                                                       LevelTool.Group.BLOCKS);
    /** What the tools do. */
    private static final Map<LevelTool, String> USES = Map.ofEntries(
        Map.entry(LevelTool.PAINT, "paint the selected tile"),
        Map.entry(LevelTool.ERASE, "empty the cells"),
        Map.entry(LevelTool.FILL, "fill a rectangle with the selected tile"),
        Map.entry(LevelTool.PICK, "take the tile of a cell"),
        Map.entry(LevelTool.SELECT, "select and move an object, or select cells to cut into a block"),
        Map.entry(LevelTool.BRUSH, "paint a ground, its borders chosen by themselves"),
        Map.entry(LevelTool.BLOCK, "put the selected block"),
        Map.entry(LevelTool.PLACE, "place the selected object"),
        Map.entry(LevelTool.POINT, "add a point"),
        Map.entry(LevelTool.RECTANGLE, "add a rectangle"),
        Map.entry(LevelTool.POLYGON, "add a polygon, a double click ends it"),
        Map.entry(LevelTool.POLYLINE, "add a line, a double click ends it"),
        Map.entry(LevelTool.MARKS, "add the selected mark, or remove it with the menu shortcut key"),
        Map.entry(LevelTool.HEIGHTS, "raise the ground, or lower it with the menu shortcut key"),
        Map.entry(LevelTool.ENTRY, "add an entry"),
        Map.entry(LevelTool.CHECKPOINT, "add a checkpoint: drag its area, then click its restart point"),
        Map.entry(LevelTool.EXIT, "add an exit"));

    /**
     * Returns the tool tip of a tool.
     *
     * @param tool The tool.
     * @return Its name, what it does, and its key.
     */
    static String getTip(LevelTool tool)
    {
        final Integer key = KEYS.get(tool);
        final String name = key == null ? tool.toString() : tool + " (" + KeyEvent.getKeyText(key.intValue()) + ')';
        return name + ": " + USES.get(tool);
    }

    /** The toggles, by tool. */
    private final Map<LevelTool, JToggleButton> toggles = new EnumMap<>(LevelTool.class);
    /** The strip. */
    private final JToolBar strip = new JToolBar(SwingConstants.VERTICAL);
    /** The component. */
    private final JComponent component;
    /** Told when the tool changes. */
    private Runnable changed = () ->
    {
        // Nothing to tell before the tab binds its controls
    };
    /** The tool selected. */
    private LevelTool selected = LevelTool.PAINT;
    /** The last tool that changes tiles, taken again with a tile layer. */
    private LevelTool painting = LevelTool.PAINT;
    /** {@code true} while the tool was selected with an object layer, not by the user. */
    private boolean followed;

    /**
     * Creates the strip, the first tool selected.
     */
    ToolStrip()
    {
        super();
        strip.setFloatable(false);
        strip.setName(NAME_TOOL);
        final ButtonGroup group = new ButtonGroup();
        LevelTool.Group last = LevelTool.PAINT.getGroup();
        for (final LevelTool tool : LevelTool.values())
        {
            if (tool.getGroup() != last && tool != LevelTool.BRUSH && tool != LevelTool.BLOCK)
            {
                strip.addSeparator();
            }
            last = tool.getGroup();
            final JToggleButton toggle = Widgets.toggle(NAME_TOOL + tool.name(),
                                                        EditorIcon.valueOf(tool.name()),
                                                        getTip(tool),
                                                        tool == selected);
            toggle.addActionListener(event -> select(tool));
            group.add(toggle);
            toggles.put(tool, toggle);
            strip.add(toggle);
        }
        component = Panes.scroll(strip);
    }

    /**
     * Sets what is told when the tool changes.
     *
     * @param changed The task.
     */
    void setChanged(Runnable changed)
    {
        this.changed = changed;
    }

    /**
     * Binds the keys of the tools to a view.
     *
     * @param view The view, whose focus they need.
     */
    void bindKeys(JComponent view)
    {
        KEYS.forEach((tool, key) -> Widgets.onKey(view, key.intValue(), () -> select(tool)));
    }

    /**
     * Selects a tool.
     *
     * @param tool The tool.
     */
    void select(LevelTool tool)
    {
        toggles.get(tool).setSelected(true);
        followed = false;
        if (tool != selected)
        {
            selected = tool;
            changed.run();
        }
    }

    /**
     * Selects a tool that works on the layer just selected, when the current one does not.
     *
     * @param tiles {@code true} for a tile layer, {@code false} for an object layer.
     */
    void follow(boolean tiles)
    {
        final boolean paints = TILE_GROUPS.contains(selected.getGroup());
        if (tiles && (selected.getGroup() == LevelTool.Group.OBJECTS || followed && selected == LevelTool.SELECT))
        {
            select(painting);
        }
        else if (!tiles && paints)
        {
            painting = selected;
            select(LevelTool.SELECT);
            followed = true;
        }
    }

    /**
     * Returns the tool selected.
     *
     * @return The tool.
     */
    LevelTool getSelected()
    {
        return selected;
    }

    /**
     * Returns the component.
     *
     * @return The strip, which scrolls in a window too low.
     */
    JComponent getComponent()
    {
        return component;
    }
}
