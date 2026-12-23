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
package com.b3dgs.lionengine.examples.camera;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * A zoomed world view under a heads-up display at its own size: the zoom of the camera drawn with a zoomed
 * {@link Viewport}, the tile map drawn for the area the zoom shows, the hero placed in the same map pixels, a pointer
 * converted back to the world, and the zoom changed by the player (REQ-SPRITE-018, REQ-IN-009, REQ-IN-010, REQ-CAM-002,
 * ADR-0087, ADR-0351).
 *
 * <p>
 * The logical frame is 320 by 240 pixels and the view {@link #VIEW_WIDTH} meters wide at zoom 1: 16 pixels per meter,
 * the tile size, so the map is drawn in its own pixels, one map pixel per frame pixel at zoom 1. The map, at the world
 * origin, is 40 by 15 tiles with a ground row at {@code y = 0}; the camera is centered on {@code (10, 5)} and the hero
 * stands at {@link #HERO_X}, {@link #HERO_Y}.
 * </p>
 *
 * <p>
 * Each frame, the render zoom is the scale of the camera over the scale at zoom 1, and the world is drawn under a
 * viewport of the whole frame with that zoom: the map draws the area the zoom shows, the frame size divided by the zoom
 * ({@code ceil(320 / zoom)} by {@code ceil(240 / zoom)} map pixels), from the whole map pixel at the top-left corner of
 * the view, and the hero is placed in map pixels from that corner, so the backend scales tiles and hero alike and they
 * never move apart. Then {@link CommandBuffer#resetViewport()} and the heads-up display is drawn at its own size. The
 * viewport is created again only when the zoom changes, so a frame at a steady zoom allocates nothing. A pointer at a
 * frame pixel {@code (fx, fy)} is at {@code (fx / zoom, fy / zoom)} in the viewport before the zoom, then at that
 * offset from the corner of the view in map pixels ({@link #toWorldX(double)}, {@link #toWorldY(double)}); the scroll
 * of the view is the whole map pixel, so it moves by steps of {@code zoom} frame pixels.
 * </p>
 *
 * <p>
 * The zoom commands are the choice of this example, not of the engine: {@link #ZOOM_IN} is bound to a notch of the
 * wheel turned up, the equals key and the add key of the numeric keypad, {@link #ZOOM_OUT} to a notch turned down, the
 * minus key and the subtract key of the keypad, each press multiplying or dividing the zoom of the camera by
 * {@link #ZOOM_STEP} in its range. A game offers its own bindings, which a player can change like any other
 * (ADR-0351). Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class ZoomedViewExample
{
    /** Zoom in: the choice of this example. */
    public static final Action ZOOM_IN = new Action(0, "zoomIn", ActionKind.DIGITAL);
    /** Zoom out: the choice of this example. */
    public static final Action ZOOM_OUT = new Action(1, "zoomOut", ActionKind.DIGITAL);
    /** Key of the tileset image, in the game data: 16 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = CameraExample.TILES_IMAGE;
    /** Width of the logical frame, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 240;
    /** Width of the view at zoom 1, in meters: 20 tiles. */
    public static final double VIEW_WIDTH = 20.0;
    /** Pixels of the map per meter: the frame width over the view width at zoom 1, the tile size. */
    public static final double MAP_PIXELS_PER_METER = FRAME_WIDTH / VIEW_WIDTH;
    /** Factor of a zoom press. */
    public static final double ZOOM_STEP = 1.25;
    /** Horizontal position of the hero center, in meters. */
    public static final double HERO_X = 12.0;
    /** Vertical position of the hero center, in meters: on the ground row. */
    public static final double HERO_Y = 1.5;
    /** Side of the hero, in map pixels: one tile. */
    public static final int HERO_SIZE = 16;
    /** Left edge of the heads-up display bar, in frame pixels. */
    public static final int HUD_X = 4;
    /** Top edge of the heads-up display bar, in frame pixels. */
    public static final int HUD_Y = 4;
    /** Width of the heads-up display bar, in frame pixels. */
    public static final int HUD_WIDTH = 64;
    /** Height of the heads-up display bar, in frame pixels. */
    public static final int HUD_HEIGHT = 8;

    /** Width of the map, in tiles. */
    private static final int MAP_WIDTH = 40;
    /** Height of the map, in tiles. */
    private static final int MAP_HEIGHT = 15;
    /** Horizontal position of the camera center, in meters. */
    private static final double CENTER_X = 10.0;
    /** Vertical position of the camera center, in meters. */
    private static final double CENTER_Y = 5.0;
    /** Color of the hero. */
    private static final int HERO_COLOR = 0xFFE0C040;
    /** Color of the heads-up display bar. */
    private static final int HUD_COLOR = 0xFF20A040;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Builds the bindings of the example.
     *
     * @return The bindings: the wheel, the equals and minus keys and the add and subtract keys of the keypad.
     */
    private static Bindings bindings()
    {
        return new BindingsBuilder().bind(ZOOM_IN, PointerButton.WHEEL_UP)
                                    .bind(ZOOM_IN, Key.EQUAL)
                                    .bind(ZOOM_IN, Key.NUMPAD_ADD)
                                    .bind(ZOOM_OUT, PointerButton.WHEEL_DOWN)
                                    .bind(ZOOM_OUT, Key.MINUS)
                                    .bind(ZOOM_OUT, Key.NUMPAD_SUBTRACT)
                                    .build();
    }

    /** The input of the player. */
    private final InputState input = new InputState(bindings());
    /** The camera. */
    private final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
    /** The reader of the camera, sampled once per frame. */
    private final CameraView view = new CameraView();
    /** The tile map. */
    private final GroundMap ground;
    /** Texture of the hero. */
    private final int hero;
    /** Texture of the heads-up display bar. */
    private final int hud;
    /** Viewport of the world, replaced when the zoom changes. */
    private Viewport world = new Viewport(0, 0, FRAME_WIDTH, FRAME_HEIGHT);
    /** Left edge of the view in map pixels, in the last frame rendered. */
    private int mapLeft;
    /** Top edge of the view in map pixels, Y up, in the last frame rendered. */
    private int mapTop;

    /**
     * Creates the scene.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     */
    public ZoomedViewExample(Resources resources, TextureStore textures)
    {
        ground = new GroundMap(resources, textures, TILES_IMAGE, MAP_WIDTH, MAP_HEIGHT);
        hero = textures.create(1, 1, new int[]
        {
            HERO_COLOR
        });
        hud = textures.create(1, 1, new int[]
        {
            HUD_COLOR
        });
        camera.setPosition(CENTER_X, CENTER_Y);
        camera.capture();
    }

    /**
     * Applies one update step, after {@link InputState#advance()}: captures the camera, then applies the zoom presses
     * of the step.
     */
    public void update()
    {
        camera.capture();
        if (input.wasPressed(ZOOM_IN))
        {
            camera.getZoom().set(camera.getZoom().getValue() * ZOOM_STEP);
        }
        if (input.wasPressed(ZOOM_OUT))
        {
            camera.getZoom().set(camera.getZoom().getValue() / ZOOM_STEP);
        }
    }

    /**
     * Renders a frame: the world under the zoomed viewport, then the heads-up display at its own size.
     *
     * @param commands The command buffer of the frame.
     * @param alpha The presentation factor of the loop, in [0, 1].
     */
    public void render(CommandBuffer commands, double alpha)
    {
        commands.clear();
        view.sample(camera, alpha);
        final float zoom = (float) (view.getScale() / MAP_PIXELS_PER_METER);
        if (Float.compare(zoom, world.zoom()) != 0)
        {
            world = new Viewport(0, 0, FRAME_WIDTH, FRAME_HEIGHT, zoom);
        }
        commands.setViewport(world);
        mapLeft = (int) Math.floor(view.getLeft() * MAP_PIXELS_PER_METER);
        mapTop = (int) Math.floor((view.getBottom() + view.getHeight()) * MAP_PIXELS_PER_METER);
        final int width = (int) Math.ceil(FRAME_WIDTH / (double) zoom);
        final int height = (int) Math.ceil(FRAME_HEIGHT / (double) zoom);
        ground.getMap().render(commands, mapLeft, mapTop - height, width, height);
        final double heroLeft = (HERO_X - HALF) * MAP_PIXELS_PER_METER - mapLeft;
        final double heroTop = mapTop - (HERO_Y + HALF) * MAP_PIXELS_PER_METER;
        commands.add(hero, 0, 0, 1, 1).position((float) heroLeft, (float) heroTop).scale(HERO_SIZE, HERO_SIZE);

        commands.resetViewport();
        commands.add(hud, 0, 0, 1, 1).position(HUD_X, HUD_Y).scale(HUD_WIDTH, HUD_HEIGHT);
    }

    /**
     * Converts a horizontal pointer position of the last frame rendered to the world.
     *
     * @param frameX The horizontal position, in logical-frame pixels.
     * @return The horizontal world position, in meters.
     */
    public double toWorldX(double frameX)
    {
        return ((frameX - world.x()) / world.zoom() + mapLeft) / MAP_PIXELS_PER_METER;
    }

    /**
     * Converts a vertical pointer position of the last frame rendered to the world.
     *
     * @param frameY The vertical position, in logical-frame pixels from the top.
     * @return The vertical world position, in meters, Y up.
     */
    public double toWorldY(double frameY)
    {
        return (mapTop - (frameY - world.y()) / world.zoom()) / MAP_PIXELS_PER_METER;
    }

    /**
     * Returns the input state, to attach the devices to.
     *
     * @return The input of the player.
     */
    public InputState getInput()
    {
        return input;
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera;
    }

    /**
     * Releases the map.
     */
    public void close()
    {
        ground.close();
    }
}
