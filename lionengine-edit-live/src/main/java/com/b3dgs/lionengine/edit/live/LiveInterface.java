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
package com.b3dgs.lionengine.edit.live;

import java.util.List;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The interface of the in-game editor while it is open: the screen of the controls bar, the screen of the inspector,
 * the selection and its outline (ADR-0335 decision 3, ADR-0354).
 *
 * <p>
 * The bar and the page of the inspector shown are drawn over a background filled in the tooltip color of the theme
 * ({@link UiTheme#getTooltipColor()}, none for {@link UiTheme#NO_FILL}), so that their texts stay readable over the
 * game: a rectangle from the left edge of the frame around the widgets of the top page of each screen, {@value
 * LiveEditor#SPACING} pixels wider and taller on each side but the left and the top edge of the frame. The
 * backgrounds are drawn on the layer of the outline, before it, so that the outline of a selection under the panel
 * stays visible.
 * </p>
 *
 * <p>
 * Only the top page of a screen is updated and drawn, so the bar and the inspector have a screen each. The bar reads
 * the pointer only, copied into an input of its own; the inspector reads the whole input. A press that neither takes
 * selects the entry under the pointer, then goes to the level mode ({@link LevelMode}, ADR-0385), which drags an
 * object of the level or sets the point of placing. The widgets of the page the game shows come before all of them
 * ({@link PageMode}, ADR-0595). Runtime thread only; allocates nothing per update and frame while
 * nothing changes.
 * </p>
 */
final class LiveInterface implements AutoCloseable
{
    /** The directions of the input. */
    static final List<Direction> DIRECTIONS = List.of(Direction.UP, Direction.DOWN, Direction.LEFT, Direction.RIGHT);

    /** The alpha bits of a color: fully opaque. */
    private static final int OPAQUE = 0xFF000000;

    /** The screen of the controls bar. */
    private final UiScreen controls;
    /** The screen of the inspector. */
    private final UiScreen panel;
    /** The shapes of the outline. */
    private final Shapes shapes;
    /** The selection. */
    private final ObjectPicker picker;
    /** The level mode. */
    private final LevelMode level;
    /** The inspector. */
    private final Inspector inspector;
    /** The controls bar. */
    private final Bar bar;
    /** The color of the backgrounds, {@link UiTheme#NO_FILL} for none. */
    private final int back;
    /** The width of the frame, in pixels: the one of the background of the bar. */
    private final int width;
    /** The input of the bar: the pointer only. */
    private final UiInput pointer = new UiInput();
    /** The viewport of the outline under a turned camera, the whole frame, {@code null} until the first one. */
    private Viewport frame;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the interface.
     *
     * @param editor The editor.
     * @param theme The theme of the widgets.
     * @param cache The image cache of the game.
     * @param textures The texture store of the render backend.
     * @param objects What the game exposes to the selection.
     * @param layout The places of the interface.
     * @throws ResourceException If an image of the theme cannot be read.
     */
    LiveInterface(LiveEditor editor,
                  UiTheme theme,
                  ImageCache cache,
                  TextureStore textures,
                  LiveObjects objects,
                  LiveLayout layout)
    {
        width = layout.getWidth();
        controls = new UiScreen(theme, cache, textures);
        panel = new UiScreen(theme, cache, textures);
        shapes = new Shapes(textures);
        picker = new ObjectPicker(objects);
        level = new LevelMode(editor, objects, picker, panel);
        back = theme.getTooltipColor();
        inspector = new Inspector(editor, panel, objects, layout, level);
        bar = PlayerBar.create(editor, inspector, controls, layout);
        controls.setListener(bar);
        panel.setListener(inspector);
    }

    /**
     * Updates the bar, the inspector, then the selection.
     *
     * @param input The input of the step.
     * @param view The view of the camera.
     * @param seconds The duration of the step, in seconds.
     * @return {@code true} if a screen took the pointer, or the pointer is pressed, held or released inside the frame.
     */
    boolean update(UiInput input, CameraView view, double seconds)
    {
        pointer.setPointer(input.getPointerX(), input.getPointerY(), input.isPointerInside(), input.isPointerHover());
        pointer.setPrimary(input.isPrimaryPressed(), input.isPrimaryHeld(), input.isPrimaryReleased());
        boolean taken = controls.update(pointer, seconds);
        if (!closed)
        {
            final boolean free = inspector.getShown() == null;
            taken = inspector.update(input, seconds) || taken;
            inspector.getPageMode().update(input, free);
            select(input, view, taken);
            level.refresh();
            bar.refresh();
        }
        final boolean pointed = input.isPrimaryPressed() || input.isPrimaryHeld() || input.isPrimaryReleased();
        return taken || pointed && isRead(input);
    }

    /**
     * Tells whether the position of the pointer counts in a step: inside the frame, or at a release, since a finger
     * lifted is outside the frame at that step, its position being the last one it touched (ADR-0467).
     *
     * @param input The input of the step.
     * @return {@code true} if the position is read.
     */
    private static boolean isRead(UiInput input)
    {
        return input.isPointerInside() || input.isPrimaryReleased();
    }

    /**
     * Selects the entry under a press that no screen took, and shows its file, or the level in the level mode; the
     * selection follows the file shown.
     *
     * @param input The input of the step.
     * @param view The view of the camera.
     * @param taken {@code true} if a screen took the pointer.
     */
    private void select(UiInput input, CameraView view, boolean taken)
    {
        if (!taken && input.isPrimaryPressed() && isRead(input))
        {
            press(view, input.getPointerX(), input.getPointerY());
        }
        level.drag(input, view);
        if (inspector.getShown() == null)
        {
            picker.clear();
            level.clear();
        }
    }

    /**
     * Gives a press to the page mode, then to the selection of the objects and the level mode.
     *
     * @param view The view of the camera.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame, Y down.
     */
    private void press(CameraView view, double x, double y)
    {
        if (inspector.getPageMode().press(x, y))
        {
            inspector.show(null);
        }
        else
        {
            picker.select(view, x, y);
            inspector.show(level.press(view, x, y));
        }
    }

    /**
     * Sets the whole frame, turned as the camera, as the viewport of the next commands.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     */
    private void setTurnedViewport(CommandBuffer commands, CameraView view)
    {
        final int frameWidth = commands.getLogicalWidth();
        final int frameHeight = commands.getLogicalHeight();
        if (frame == null || frame.width() != frameWidth || frame.height() != frameHeight)
        {
            frame = new Viewport(0, 0, frameWidth, frameHeight);
        }
        commands.setViewport(frame, view.getRotation());
    }

    /**
     * Draws the backgrounds of the bar and of the inspector, the outline of the selection, then the inspector and the
     * bar. The outline turns with a camera that is turned. Allocates nothing.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     * @param layer The layer of the backgrounds and the outline; the widgets from the layer above.
     */
    void render(CommandBuffer commands, CameraView view, int layer)
    {
        shapes.layer(layer);
        if (back != UiTheme.NO_FILL)
        {
            background(commands, controls, width);
            background(commands, panel, 0);
        }
        final boolean turned = Double.compare(view.getRotation(), 0.0) != 0;
        if (turned)
        {
            setTurnedViewport(commands, view);
        }
        picker.draw(commands, shapes, view);
        level.draw(commands, shapes, view);
        if (turned)
        {
            commands.resetViewport();
        }
        inspector.getPageMode().draw(commands, shapes);
        panel.render(commands, layer + 1);
        controls.render(commands, layer + 1);
    }

    /**
     * Fills the background of the top page of a screen: from the left edge of the frame around its visible widgets,
     * nothing for a page without one.
     *
     * @param commands The command buffer of the frame.
     * @param screen The screen.
     * @param minWidth The least width of the background, in pixels, {@code 0} for none: the frame for the bar, whose
     *            background is then opaque, so that no text of the game shows through it.
     */
    private void background(CommandBuffer commands, UiScreen screen, int minWidth)
    {
        final Page page = screen.getPage();
        final List<Widget> widgets = page == null ? List.of() : page.getWidgets();
        int right = 0;
        int top = Integer.MAX_VALUE;
        int bottom = 0;
        for (int i = 0; i < widgets.size(); i++)
        {
            final Widget widget = widgets.get(i);
            if (widget.isVisible())
            {
                right = Math.max(right, widget.getX() + widget.getWidth());
                top = Math.min(top, widget.getY());
                bottom = Math.max(bottom, widget.getY() + widget.getHeight());
            }
        }
        if (right > 0)
        {
            final int y = Math.max(0, top - LiveEditor.SPACING);
            shapes.color(minWidth > 0 ? back | OPAQUE : back);
            final int across = Math.max(minWidth, right + LiveEditor.SPACING);
            final int height = bottom + LiveEditor.SPACING - y;
            shapes.fillRectangle(commands, 0.0F, (float) y, (float) across, (float) height);
        }
    }

    /**
     * Returns the file shown by the inspector, or the file of the interface page whose widget is selected.
     *
     * @return The key, {@code null} if none.
     */
    ResourceKey getShownFile()
    {
        return inspector.getEdited();
    }

    /**
     * Returns the screen of the controls bar.
     *
     * @return The screen.
     */
    UiScreen getControls()
    {
        return controls;
    }

    /**
     * Returns the screen of the inspector.
     *
     * @return The screen.
     */
    UiScreen getPanel()
    {
        return panel;
    }

    /**
     * Returns the selection.
     *
     * @return The selection.
     */
    ObjectPicker getPicker()
    {
        return picker;
    }

    /**
     * Returns the level mode.
     *
     * @return The level mode.
     */
    LevelMode getLevel()
    {
        return level;
    }

    @Override
    public void close()
    {
        if (!closed)
        {
            closed = true;
            controls.close();
            panel.close();
            shapes.close();
        }
    }
}
