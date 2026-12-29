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

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.PagesPreview;
import com.b3dgs.lionengine.editor.view.page.PageArea;
import com.b3dgs.lionengine.editor.view.page.PageArrangement;
import com.b3dgs.lionengine.editor.view.page.PageEdits;
import com.b3dgs.lionengine.editor.view.page.PageHandle;
import com.b3dgs.lionengine.editor.view.page.PageWidgetKind;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The selection of a page tab and the changes it makes to the file, in pixels of the logical frame (ADR-0594). A drag
 * is seen while it is made, each step replacing the last one, and is undone in one step; so are the moves by the keys
 * that follow one another.
 */
final class PageCanvas
{
    /** The view. */
    private final PagesPreview preview;
    /** The workspace the document is opened in. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** Told why a change is refused, {@code null} once one is applied. */
    private final Consumer<String> refused;
    /** Told when the selection changed. */
    private final Runnable selected;
    /** The index of the widget selected. */
    private int selection = PagesPreview.NO_WIDGET;
    /** The step of the grid. */
    private int grid = 1;
    /** The drag in progress, {@code null} for none. */
    private Drag drag;
    /** {@code true} if the last change was a move by the keys of the widget selected. */
    private boolean nudged;

    /**
     * Creates the canvas.
     *
     * @param preview The view.
     * @param workspace The workspace the document is opened in.
     * @param file The file of the document.
     * @param refused Told why a change is refused, {@code null} once one is applied.
     * @param selected Told when the selection changed.
     */
    PageCanvas(PagesPreview preview, Workspace workspace, File file, Consumer<String> refused, Runnable selected)
    {
        super();

        this.preview = preview;
        this.workspace = workspace;
        this.file = file;
        this.refused = refused;
        this.selected = selected;
    }

    /**
     * Returns the widget selected.
     *
     * @return Its index in the page, {@link PagesPreview#NO_WIDGET} for none.
     */
    int getSelection()
    {
        return selection;
    }

    /**
     * Returns the pointer of the widget selected.
     *
     * @return Its pointer in the document, {@code null} for none.
     */
    JsonPointer getPointer()
    {
        return selection == PagesPreview.NO_WIDGET ? null : getEdits().getPointer(selection);
    }

    /**
     * Selects a widget.
     *
     * @param widget Its index in the page, {@link PagesPreview#NO_WIDGET} for none.
     */
    void select(int widget)
    {
        nudged = false;
        selection = widget;
        selected.run();
    }

    /**
     * Shows a page, without selection.
     *
     * @param page The index of the page.
     */
    void selectPage(int page)
    {
        preview.selectPage(page);
        select(PagesPreview.NO_WIDGET);
    }

    /**
     * Keeps the selection in the page after a change of the document.
     */
    void follow()
    {
        if (selection >= preview.getWidgets().size())
        {
            selection = PagesPreview.NO_WIDGET;
        }
    }

    /**
     * Sets the step the edges stop at.
     *
     * @param pixels The step, in pixels, {@code 1} for each pixel.
     */
    void setGrid(int pixels)
    {
        grid = pixels;
    }

    /**
     * Returns what a press would hold.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param reach How far from an edge it is still held.
     * @return The handle of the widget selected, else the body of the one under the point, else {@code null}.
     */
    PageHandle getHandle(double x, double y, double reach)
    {
        PageHandle handle = null;
        if (selection != PagesPreview.NO_WIDGET)
        {
            handle = PageHandle.find(getArea(selection), x, y, reach);
        }
        if (handle == null && preview.getWidgetAt(x, y) != PagesPreview.NO_WIDGET)
        {
            handle = PageHandle.BODY;
        }
        return handle;
    }

    /**
     * Presses the pointer: the widget selected is held by its handles, another one under the point is selected and held
     * by its body, and none ends the selection.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param reach How far from an edge it is still held.
     */
    void press(double x, double y, double reach)
    {
        final PageHandle handle;
        final int under = preview.getWidgetAt(x, y);
        final PageHandle held = selection == PagesPreview.NO_WIDGET ? null : getHandle(x, y, reach);
        if (held == null || held == PageHandle.BODY)
        {
            select(under);
            handle = PageHandle.BODY;
        }
        else
        {
            handle = held;
        }
        nudged = false;
        drag = selection == PagesPreview.NO_WIDGET ? null : new Drag(getEdits(), handle, getArea(selection), x, y);
    }

    /**
     * Moves the pointer pressed.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    void drag(double x, double y)
    {
        final Drag current = drag;
        if (current != null)
        {
            final PageArea area = current.start.drag(current.handle, x - current.x, y - current.y, grid);
            if (!area.equals(current.last)
                && apply(current.edits.place(selection, current.start, area), current.changed))
            {
                current.last = area;
                current.changed = true;
            }
        }
    }

    /**
     * Releases the pointer.
     */
    void release()
    {
        drag = null;
    }

    /**
     * Gives up the drag in progress, the widget back where it was, or the selection when there is none.
     */
    void cancel()
    {
        final Drag current = drag;
        drag = null;
        if (current == null)
        {
            select(PagesPreview.NO_WIDGET);
        }
        else if (current.changed)
        {
            workspace.undo(file);
        }
    }

    /**
     * Moves the widget selected by one step of the grid.
     *
     * @param stepsX The steps to the right, negative to the left.
     * @param stepsY The steps down, negative up.
     */
    void nudge(int stepsX, int stepsY)
    {
        if (selection != PagesPreview.NO_WIDGET && drag == null)
        {
            final PageArea start = getArea(selection);
            final PageArea area = start.drag(PageHandle.BODY, (double) stepsX * grid, (double) stepsY * grid, grid);
            nudged = apply(getEdits().place(selection, start, area), nudged);
        }
    }

    /**
     * Adds a widget to the page and selects it.
     *
     * @param kind The kind.
     */
    void add(PageWidgetKind kind)
    {
        final int added = preview.getWidgets().size();
        final PageArea area = PageArea.after(getAreas(), preview.getLogicalWidth(), preview.getLogicalHeight());
        if (apply(getEdits().add(kind, area), false) && added < preview.getWidgets().size())
        {
            select(added);
        }
    }

    /**
     * Removes the widget selected.
     */
    void remove()
    {
        if (selection != PagesPreview.NO_WIDGET && drag == null && apply(getEdits().remove(selection), false))
        {
            select(PagesPreview.NO_WIDGET);
        }
    }

    /**
     * Puts the widget selected earlier or later in the page.
     *
     * @param places The places, negative for earlier.
     */
    void reorder(int places)
    {
        final int index = selection + places;
        if (selection != PagesPreview.NO_WIDGET
            && index >= 0
            && index < preview.getWidgets().size()
            && apply(getEdits().reorder(selection, index), false))
        {
            select(index);
        }
    }

    /**
     * Returns how the widgets of the page are placed.
     *
     * @return The arrangement.
     */
    PageArrangement getArrangement()
    {
        return getEdits().getArrangement();
    }

    /**
     * Changes how the widgets of the page are placed.
     *
     * @param arrangement The arrangement.
     */
    void arrange(PageArrangement arrangement)
    {
        final OperationGroup group = getEdits().arrange(arrangement, getAreas());
        if (group != null)
        {
            apply(group, false);
        }
    }

    /**
     * Adds a page and shows it.
     */
    void addPage()
    {
        if (apply(PageEdits.addPage(workspace.getDocument(file)), false))
        {
            selectPage(preview.getPageIds().size() - 1);
        }
    }

    /**
     * Removes the page shown.
     */
    void removePage()
    {
        if (apply(getEdits().removePage(), false))
        {
            select(PagesPreview.NO_WIDGET);
        }
    }

    /**
     * Returns the rectangle of a widget.
     *
     * @param widget The index of the widget.
     * @return Its rectangle.
     */
    PageArea getArea(int widget)
    {
        return PageArea.of(preview.getWidgets().get(widget));
    }

    /**
     * Returns the rectangles of the widgets.
     *
     * @return The rectangles, in the order of the page.
     */
    private List<PageArea> getAreas()
    {
        final List<PageArea> areas = new ArrayList<>();
        for (final Widget widget : preview.getWidgets())
        {
            areas.add(PageArea.of(widget));
        }
        return areas;
    }

    /**
     * Returns the changes of the page shown, from the document as it is.
     *
     * @return The changes.
     */
    private PageEdits getEdits()
    {
        return PageEdits.of(workspace.getDocument(file), preview.getPageIndex());
    }

    /**
     * Applies a change to the document.
     *
     * @param group The change.
     * @param merge {@code true} to join the last step.
     * @return {@code true} if it is applied, {@code false} if it is refused.
     */
    // The message of the refusal is shown under the view: its trace says nothing more
    @SuppressWarnings("java:S1166")
    private boolean apply(OperationGroup group, boolean merge)
    {
        nudged = false;
        boolean applied = false;
        try
        {
            workspace.apply(file, group, merge);
            applied = true;
        }
        catch (final DefinitionException | ResourceException exception)
        {
            refused.accept(exception.getMessage());
        }
        return applied;
    }

    /**
     * A drag in progress.
     */
    private static final class Drag
    {
        /** The changes of the page when it started. */
        private final PageEdits edits;
        /** What it holds. */
        private final PageHandle handle;
        /** The rectangle when it started. */
        private final PageArea start;
        /** The horizontal position of the press. */
        private final double x;
        /** The vertical position of the press. */
        private final double y;
        /** The last rectangle. */
        private PageArea last;
        /** {@code true} once the document changed. */
        private boolean changed;

        /**
         * Creates the drag.
         *
         * @param edits The changes of the page when it starts.
         * @param handle What it holds.
         * @param start The rectangle when it starts.
         * @param x The horizontal position of the press.
         * @param y The vertical position of the press.
         */
        Drag(PageEdits edits, PageHandle handle, PageArea start, double x, double y)
        {
            super();

            this.edits = edits;
            this.handle = handle;
            this.start = start;
            this.x = x;
            this.y = y;
            last = start;
        }
    }
}
