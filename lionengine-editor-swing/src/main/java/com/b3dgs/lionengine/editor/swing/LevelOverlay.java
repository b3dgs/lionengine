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

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;
import java.util.function.IntSupplier;

import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.plaf.LayerUI;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelItem;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.LevelTools;
import com.b3dgs.lionengine.editor.view.level.PlaceItem;
import com.b3dgs.lionengine.editor.view.level.PlaceTools;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;

/**
 * The overlay of the view of a level (level-format.md, "Level view" and "Level tab", ADR-0389, ADR-0391): drawn by
 * Swing over the frame of the engine, outside its render commands, through the conversions of the {@link LevelPreview}
 * as the last frame drew the level. It draws the bounds of the level, its grid of cells when the grid is shown
 * ({@link GridOverlay}), the
 * cells of the tile gesture in progress (the cells crossed by a paint or an erase, the rectangle of a fill, the cells
 * of a stroke of the brush, of the marks tool or of the heights tool, the cells the last fill of the brush reported and
 * the rectangle selected for a block, {@link LevelTools}, ADR-0437), the families of the debug drawing switched on
 * ({@link FamiliesOverlay}: sides, floors, marks, entries, checkpoints and exits, REQ-EDIT-015, ADR-0436), the area
 * being drawn and the selection of the {@link PlaceTools}, the object layers ({@link ObjectOverlay}: the shapes, the
 * markers, the selection and the gesture of the object tools), the drawings of the game while their toggle is on
 * ({@link GameDrawings}, ADR-0445), and the cell under the pointer. Thread: the Swing event thread.
 */
@SuppressWarnings("serial")
final class LevelOverlay extends LayerUI<ViewPanel>
{
    /** The color of the lines of the grid. */
    static final Color LINES = new Color(0xFF, 0xFF, 0xFF, 0x50);
    /** The color of the bounds of the level and of the cell under the pointer. */
    static final Color MARK = SheetOverlay.MARK;
    /** The color filling the cells of the gesture in progress. */
    static final Color PENDING = SheetOverlay.CURRENT;
    /** The color of the cells the last fill of the brush reported. */
    static final Color REPORTED = new Color(0xFF, 0x30, 0x30, 0x90);

    /** The view of the level. */
    private final transient LevelPreview preview;
    /** The tools, which hold the selections and the gestures in progress. */
    private final transient LevelTools tools;
    /** The assistant of the brush. */
    private final transient BrushAssistant assistant;
    /** The controls, which tell whether the grid is shown and the families switched on. */
    private final transient LevelControls controls;
    /** Gives the index of the selected layer. */
    private final transient IntSupplier layer;
    /** The overlay of the object layers. */
    private final transient ObjectOverlay objects;
    /** The families of the debug drawing. */
    private final transient FamiliesOverlay families;
    /** The drawings of the game. */
    private final transient GameDrawings game;
    /** The outlines of the cells. */
    private final transient CellShapes shapes;
    /** The grid of cells. */
    private final transient GridOverlay grid;
    /** The cell under the pointer, {@code null} if none. */
    private transient TileCell hover;

    /**
     * Creates the overlay of a view.
     *
     * @param preview The view of the level (never {@code null}).
     * @param sides The tools whose selections and gestures are drawn (never {@code null}).
     * @param controls The controls, which tell whether the grid is shown and the families switched on (never
     *            {@code null}).
     * @param layer Gives the index of the selected layer (never {@code null}).
     */
    LevelOverlay(LevelPreview preview, LevelSides sides, LevelControls controls, IntSupplier layer)
    {
        super();

        this.preview = preview;
        this.controls = controls;
        this.layer = layer;
        tools = sides.getTools();
        assistant = sides.getAssistant();
        objects = new ObjectOverlay(preview, tools.getObjects());
        shapes = new CellShapes(preview);
        grid = new GridOverlay(preview, shapes);
        families = new FamiliesOverlay(preview, shapes);
        game = new GameDrawings(preview, sides.getDrawings(), sides.getSource());
    }

    /**
     * Returns the families of the debug drawing drawn now: those switched on in the controls, the marks while the marks
     * tool is selected, the entries, checkpoints and exits while a place tool is selected or a place is selected.
     *
     * @return The families, bits of {@link FamiliesOverlay}.
     */
    int getFamilies()
    {
        int shown = controls.getFamilies();
        if (tools.getPlaces().getSelection() != null)
        {
            shown |= FamiliesOverlay.MARKERS;
        }
        return shown;
    }

    /**
     * Returns a view under this overlay.
     *
     * @param view The view of the level.
     * @return The layer of the view and the overlay.
     */
    JComponent over(ViewPanel view)
    {
        return new JLayer<>(view, this);
    }

    /**
     * Sets the cell under the pointer.
     *
     * @param cell The column and the row of the cell, {@code null} for none.
     */
    void setHover(TileCell cell)
    {
        hover = cell;
    }

    /**
     * Returns the cell under the pointer.
     *
     * @return The column and the row of the cell, {@code null} for none.
     */
    TileCell getHover()
    {
        return hover;
    }

    /**
     * Returns the bounds of a cell of the level in the component of a view, as the last frame drew the level.
     *
     * @param view The view of the level.
     * @param tx The column, from {@code 0} on the left.
     * @param ty The row, from {@code 0} at the bottom.
     * @return The bounds, in AWT units of the component; {@code null} without a level shown.
     */
    Rectangle getCellBounds(ViewPanel view, int tx, int ty)
    {
        final Shape cell = shapes.getCell(view, tx, ty);
        return cell == null ? null : cell.getBounds();
    }

    @Override
    public void paint(Graphics graphics, JComponent component)
    {
        super.paint(graphics, component);
        final ViewPanel view = (ViewPanel) ((JLayer<?>) component).getView();
        final Level level = preview.getLevel();
        final Rectangle bounds = shapes.getBounds(view);
        if (level != null && bounds != null)
        {
            final Graphics2D g = (Graphics2D) graphics.create();
            try
            {
                if (controls.isGrid())
                {
                    grid.paint(g, view, level, bounds);
                }
                g.setColor(MARK);
                g.drawRect(bounds.x, bounds.y, bounds.width - 1, bounds.height - 1);
                families.paint(g, view, level, layer.getAsInt(), getFamilies());
                paintGesture(g, view, level);
                paintPlaces(g, view);
                objects.paint(g, view, level);
                paintGame(g, view, level);
                final TileCell cell = hover;
                if (cell != null)
                {
                    g.setColor(MARK);
                    CellShapes.draw(g, shapes.getCell(view, cell.tx(), cell.ty()));
                }
            }
            finally
            {
                g.dispose();
            }
        }
    }

    /**
     * Returns the drawings of the game.
     *
     * @return The drawings.
     */
    GameDrawings getGame()
    {
        return game;
    }

    /**
     * Paints the drawings of the game while their toggle is on and its tool selected, with the selected object.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     */
    private void paintGame(Graphics2D g, ViewPanel view, Level level)
    {
        if (game.isShown(controls))
        {
            final LevelItem selection = tools.getObjects().getSelection();
            final Graphics2D drawing = (Graphics2D) g.create();
            try
            {
                game.paint(drawing, view, level, selection == null ? null : selection.getObject(level));
            }
            finally
            {
                drawing.dispose();
            }
        }
    }

    /**
     * Paints the cells of the gesture in progress filled, the cells reported by the brush and the rectangle selected
     * for a block.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     */
    private void paintGesture(Graphics2D g, ViewPanel view, Level level)
    {
        g.setColor(PENDING);
        shapes.fill(g, view, tools.getPainter().getFill());
        paintCells(g, view, tools.getPainter().getStroke());
        paintCells(g, view, tools.getCells().getStroke());
        paintCells(g, view, tools.getHeights().getStroke());
        paintCells(g, view, tools.getBrush().getStroke());
        g.setColor(REPORTED);
        paintCells(g, view, tools.getBrush().getReported());
        if (controls.getTool() == LevelTool.BRUSH)
        {
            grid.paintUnseen(g, view, assistant.getUnseen(level, layer.getAsInt()));
        }
        g.setColor(MARK);
        shapes.draw(g, view, tools.getBlocks().getSelection());
    }

    /**
     * Paints cells filled.
     *
     * @param g The graphics.
     * @param view The view.
     * @param stroke The cells.
     */
    private void paintCells(Graphics2D g, ViewPanel view, List<TileCell> stroke)
    {
        for (int i = 0; i < stroke.size(); i++)
        {
            final TileCell point = stroke.get(i);
            g.fill(shapes.getCell(view, point.tx(), point.ty()));
        }
    }

    /**
     * Paints the area being drawn by the place tools, and the selected place outlined.
     *
     * @param g The graphics.
     * @param view The view.
     */
    private void paintPlaces(Graphics2D g, ViewPanel view)
    {
        final LevelArea area = tools.getPlaces().getPendingArea();
        if (area != null)
        {
            g.setColor(PENDING);
            families.paintArea(g, view, area, null);
        }
        final PlaceItem selection = tools.getPlaces().getSelection();
        final LevelArea selected = selection == null ? null : selection.getArea(preview.getLevel());
        if (selected != null)
        {
            g.setColor(ObjectOverlay.SELECTED);
            families.paintArea(g, view, selected, null);
        }
    }
}
