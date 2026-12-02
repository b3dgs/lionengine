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
package com.b3dgs.lionengine.composition;

import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The views of a scene, rendered in order, each with its own camera: split screen, or any set of viewports such as a
 * picture in picture (REQ-MP-001, ADR-0031 section 3, ADR-0146 decision 5, ADR-0149).
 *
 * <p>
 * {@link #render(CommandBuffer, double, ViewRenderer)} renders each view in the order given, rank {@code 0} first:
 * its viewport, its camera's frame values, its layers by the renderer; then it resets the viewport to the whole
 * logical frame once, after the last view, so that the commands added next (a heads-up display over the whole frame)
 * are not clipped. A scene renders the same world in each view; the renderer tells the views apart by the rank of the
 * {@link ViewFrame}. {@link #split(SplitLayout, int, int, List)} creates the views of a {@link SplitLayout}.
 * </p>
 *
 * <p>
 * The group is fixed: its views are given at creation; a view's viewport may still change
 * ({@link View#setViewport(com.b3dgs.lionengine.render.Viewport)}). Runtime thread only (REQ-RT-001); a frame
 * allocates nothing but the one view transform per view the cameras create (ADR-0091 decision 2, REQ-RT-006).
 * </p>
 *
 * @since 11.0.0
 */
public final class Views
{
    /**
     * Creates the views of a split layout, one per camera: the camera at index {@code i} shows in the viewport
     * {@code i} of the layout ({@link SplitLayout#getViewport(int, int, int)}), its frame size set to it.
     *
     * @param layout The layout (never {@code null}).
     * @param frameWidth The width of the logical frame in pixels.
     * @param frameHeight The height of the logical frame in pixels.
     * @param cameras The cameras, as many as the views of the layout, all different (never {@code null}), owned by the
     *            game; the list is not kept.
     * @return The views, in the order of the layout.
     * @throws IllegalArgumentException If an argument is {@code null}, the number of cameras is not the number of views
     *             of the layout, a camera is {@code null} or given twice, or the frame is too small for the layout;
     *             no camera is changed.
     */
    public static Views split(SplitLayout layout, int frameWidth, int frameHeight, List<Camera> cameras)
    {
        if (layout == null || cameras == null)
        {
            throw new IllegalArgumentException("Layout and cameras must not be null");
        }
        if (cameras.size() != layout.getViewCount())
        {
            throw new IllegalArgumentException("Expected " + layout.getViewCount() + " cameras: " + cameras.size());
        }
        final Camera[] checked = new Camera[cameras.size()];
        for (int i = 0; i < checked.length; i++)
        {
            checked[i] = checkCamera(cameras.get(i), checked, i);
        }
        final View[] views = new View[checked.length];
        for (int i = 0; i < views.length; i++)
        {
            // A frame too small is refused at the first viewport, before any camera changes.
            views[i] = new View(checked[i], layout.getViewport(i, frameWidth, frameHeight));
        }
        return new Views(views);
    }

    /**
     * Checks that a camera is set and not given before.
     *
     * @param camera The camera.
     * @param cameras The cameras checked before, at indexes below {@code count}.
     * @param count The number of cameras checked before.
     * @return The camera.
     * @throws IllegalArgumentException If the camera is {@code null} or given before.
     */
    private static Camera checkCamera(Camera camera, Camera[] cameras, int count)
    {
        if (camera == null)
        {
            throw new IllegalArgumentException("Camera must not be null: " + count);
        }
        for (int i = 0; i < count; i++)
        {
            if (cameras[i] == camera)
            {
                throw new IllegalArgumentException("Camera shared by views " + i + " and " + count);
            }
        }
        return camera;
    }

    /** Views, in render order. */
    private final View[] members;

    /**
     * Creates the group of views.
     *
     * @param views The views in render order, at least one, each with its own camera (never {@code null}); the list
     *            is copied.
     * @throws IllegalArgumentException If {@code views} is {@code null} or empty, or a view is {@code null}, given
     *             twice, or shares the camera of another view.
     */
    public Views(List<View> views)
    {
        if (views == null || views.isEmpty())
        {
            throw new IllegalArgumentException("Views must not be null or empty");
        }
        final View[] copy = new View[views.size()];
        final Camera[] cameras = new Camera[copy.length];
        for (int i = 0; i < copy.length; i++)
        {
            final View view = views.get(i);
            if (view == null)
            {
                throw new IllegalArgumentException("View must not be null: " + i);
            }
            cameras[i] = checkCamera(view.getCamera(), cameras, i);
            copy[i] = view;
        }
        members = copy;
    }

    /**
     * Creates the group from views already checked.
     *
     * @param views The views, kept.
     */
    private Views(View[] views)
    {
        members = views;
    }

    /**
     * Returns the number of views.
     *
     * @return The number of views, at least {@code 1}.
     */
    public int getCount()
    {
        return members.length;
    }

    /**
     * Returns a view.
     *
     * @param index The rank of the view, in {@code [0, }{@link #getCount()}{@code )}.
     * @return The view.
     * @throws IllegalArgumentException If the index is outside the group.
     */
    public View get(int index)
    {
        if (index < 0 || index >= members.length)
        {
            throw new IllegalArgumentException("View index outside the group: " + index);
        }
        return members[index];
    }

    /**
     * Renders every view in order, each with its viewport and its camera, then resets the viewport to the whole
     * logical frame.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @param renderer The render code of the layers, called once per view (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or {@code alpha} is outside [0, 1]; nothing is
     *             added.
     */
    public void render(CommandBuffer commands, double alpha, ViewRenderer renderer)
    {
        View.checkRender(commands, renderer);
        // An alpha outside [0, 1] is refused by the first camera, before anything is added.
        for (int i = 0; i < members.length; i++)
        {
            members[i].render(i, commands, alpha, renderer);
        }
        commands.resetViewport();
    }
}
