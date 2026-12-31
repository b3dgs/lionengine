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

import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

import com.b3dgs.lionengine.edit.page.PageArrangement;
import com.b3dgs.lionengine.edit.page.PageWidgetKind;

/**
 * The controls of a page tab: the kinds to add, the widget selected removed or put earlier or later, the arrangement of
 * the page, the grid, the outlines and the background.
 */
final class PagesControls
{
    /** Name of the kinds. */
    static final String NAME_KIND = "kind";
    /** Name of the button that adds a widget. */
    static final String NAME_ADD = "addWidget";
    /** Name of the button that removes a widget. */
    static final String NAME_REMOVE = "removeWidget";
    /** Name of the button that puts a widget earlier. */
    static final String NAME_EARLIER = "earlier";
    /** Name of the button that puts a widget later. */
    static final String NAME_LATER = "later";
    /** Name of the arrangements. */
    static final String NAME_ARRANGEMENT = "arrangement";
    /** Name of the grid. */
    static final String NAME_GRID = "grid";
    /** Name of the outlines. */
    static final String NAME_OUTLINES = "outlines";
    /** The steps of the grid, in pixels. */
    private static final int[] GRIDS =
    {
        1, 2, 4, 8, 16
    };

    /**
     * Returns the title of an arrangement.
     *
     * @param arrangement The arrangement.
     * @return Its name, in lower case.
     */
    private static String getTitle(PageArrangement arrangement)
    {
        return "Placed: " + arrangement.name().toLowerCase(Locale.ROOT);
    }

    /** What the controls act on. */
    private final PageCanvas canvas;
    /** The bar. */
    private final JPanel bar = new JPanel(new WrapLayout());
    /** The kinds. */
    private final JComboBox<String> kind = new JComboBox<>();
    /** The arrangements. */
    private final JComboBox<String> arrangement = new JComboBox<>();
    /** The steps of the grid. */
    private final JComboBox<String> grid = new JComboBox<>();
    /** The outlines. */
    private final JToggleButton outlines = Widgets.toggle(NAME_OUTLINES, EditorIcon.GRID, "Outline the widgets", true);
    /** {@code true} while the controls show the page. */
    private boolean filling;

    /**
     * Creates the controls.
     *
     * @param canvas What they act on.
     */
    PagesControls(PageCanvas canvas)
    {
        super();

        this.canvas = canvas;
        kind.setName(NAME_KIND);
        arrangement.setName(NAME_ARRANGEMENT);
        arrangement.setToolTipText("How the widgets of the page are placed");
        grid.setName(NAME_GRID);
        grid.setToolTipText("The edges stop at each step of the grid");
        for (final PageWidgetKind value : PageWidgetKind.values())
        {
            kind.addItem(value.getTitle());
        }
        for (final PageArrangement value : PageArrangement.values())
        {
            arrangement.addItem(getTitle(value));
        }
        for (final int step : GRIDS)
        {
            grid.addItem("Grid " + step);
        }
    }

    /**
     * Binds the controls.
     *
     * @param overlay The outlines.
     * @param background Asks for the background.
     * @return These controls.
     */
    PagesControls bind(PagesOverlay overlay, Runnable background)
    {
        bar.add(kind);
        addButton(NAME_ADD,
                  EditorIcon.ADD,
                  "Add a widget of this kind",
                  () -> canvas.add(PageWidgetKind.values()[kind.getSelectedIndex()]));
        addButton(NAME_REMOVE, EditorIcon.REMOVE, "Remove the widget", canvas::remove);
        addButton(NAME_EARLIER, EditorIcon.UP, "Put the widget earlier", () -> canvas.reorder(-1));
        addButton(NAME_LATER, EditorIcon.DOWN, "Put the widget later", () -> canvas.reorder(1));
        bar.add(arrangement);
        bar.add(grid);
        bar.add(outlines);
        addButton(ViewControls.NAME_BACKGROUND, EditorIcon.BACKGROUND, "Background of the view", background);
        arrangement.addActionListener(event ->
        {
            if (!filling)
            {
                canvas.arrange(PageArrangement.values()[arrangement.getSelectedIndex()]);
            }
        });
        grid.addActionListener(event -> canvas.setGrid(GRIDS[grid.getSelectedIndex()]));
        outlines.addActionListener(event -> overlay.setOutlined(outlines.isSelected()));
        show();
        return this;
    }

    /**
     * Shows the arrangement of the page as it is.
     */
    void show()
    {
        filling = true;
        arrangement.setSelectedIndex(canvas.getArrangement().ordinal());
        filling = false;
    }

    /**
     * Returns the component.
     *
     * @return The bar.
     */
    JComponent getComponent()
    {
        return bar;
    }

    /**
     * Adds a button.
     *
     * @param name The name of the component.
     * @param icon Its icon.
     * @param text What it does, its tool tip.
     * @param task What it does.
     */
    private void addButton(String name, EditorIcon icon, String text, Runnable task)
    {
        final JButton button = Widgets.button(name, icon, text);
        button.addActionListener(event -> task.run());
        bar.add(button);
    }
}
