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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * A camera scrolling over a tile map: translation in the update step, the view of the frame interpolated with
 * {@code alpha}, the pixel rectangle given to the map, a world position converted to the screen and back, and the zoom
 * clamp (REQ-CAM-001, REQ-CAM-003, REQ-CAM-007, REQ-CAM-009, REQ-MAP-005, ADR-0014, ADR-0029, ADR-0087, ADR-0091,
 * ADR-0484).
 *
 * <p>
 * The logical frame is 320 by 240 pixels and the view {@link #VIEW_WIDTH} meters wide: 16 pixels per meter, the tile
 * size, so 1 tile = 1 m (ADR-0014). The map, at the world origin, is 40 by 15 tiles with a ground row at
 * {@code y = 0}. The camera starts centered on {@code (10, 7.5)}, showing the first 20 by 15 tiles.
 * </p>
 *
 * <p>
 * One update step captures the camera position, then translates it by {@link #SCROLL} meters to the right. The frame
 * that follows comes half-way to the next step ({@code alpha = 0.5}), so it shows the camera 0.75 m to the right: the
 * render code clears the buffer, samples the camera with a {@link CameraView}, passes its whole-pixel rectangle to
 * {@link TileMap#render}, and converts the hero position, standing on the ground at {@code (12, 1.5)}, to the screen. A
 * tap on the hero converts back to the same world point with the picking conversions of the same view. Then a zoom of 8
 * is requested: the camera clamps it to 4, the end of its default range, and the view becomes four times as small.
 * </p>
 *
 * @since 11.0.0
 */
public final class CameraExample
{
    /** Key of the tileset image, in the game data: 16 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/ground.png");
    /** Width of the logical frame, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 240;
    /** Width of the view at zoom 1, in meters: 20 tiles. */
    public static final double VIEW_WIDTH = 20.0;
    /** Translation of the camera during the step, in meters. */
    public static final double SCROLL = 1.5;
    /** Presentation factor of the frame. */
    public static final double ALPHA = 0.5;
    /** Horizontal position of the hero, in meters. */
    public static final double HERO_X = 12.0;
    /** Vertical position of the hero center, in meters: on the ground row. */
    public static final double HERO_Y = 1.5;
    /** Requested zoom, above the default range. */
    public static final double ZOOM = 8.0;

    /** Width of the map, in tiles. */
    private static final int MAP_WIDTH = 40;
    /** Height of the map, in tiles. */
    private static final int MAP_HEIGHT = 15;
    /** Initial horizontal position of the camera center, in meters. */
    private static final double START_X = 10.0;
    /** Initial vertical position of the camera center, in meters. */
    private static final double START_Y = 7.5;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 64;

    /**
     * Private constructor.
     */
    private CameraExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Runs one step and one frame of the scene, then the zoom request, and releases the map.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     * @return The values of the frame.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        final GroundMap ground = new GroundMap(resources, textures, TILES_IMAGE, MAP_WIDTH, MAP_HEIGHT);
        final Camera camera = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
        camera.setPosition(START_X, START_Y);

        // Update step: capture the step start, then move.
        camera.capture();
        camera.translate(SCROLL, 0.0);

        // Frame: the camera is sampled once, then only the values of its view reach the render code.
        final CameraView frame = new CameraView();
        frame.sample(camera, ALPHA);
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
        commands.clear();
        ground.getMap().render(commands,
                               frame.getPixelX(),
                               frame.getPixelY(),
                               camera.getFrameWidth(),
                               camera.getFrameHeight());
        // Drawing: the conversions of the view allocate nothing (screen Y goes down).
        final double heroScreenX = frame.toScreenX(HERO_X);
        final double heroScreenY = frame.toScreenY(HERO_Y);
        // Picking: back to the world, the shake of the camera ignored.
        final double pickedX = frame.toPickingX(heroScreenX);
        final double pickedY = frame.toPickingY(heroScreenY);

        // Next update step: the zoom request is clamped to the range.
        camera.capture();
        camera.getZoom().set(ZOOM);
        final CameraView zoomed = new CameraView();
        zoomed.sample(camera, 0.0);

        final RenderCommand first = new RenderCommand();
        commands.readEntry(0, first);
        final Result result = new Result(commands.size(),
                                         first.getX(),
                                         heroScreenX,
                                         heroScreenY,
                                         pickedX,
                                         pickedY,
                                         zoomed);
        ground.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param commands The number of render commands of the frame: the visible ground tiles and the margin.
     * @param firstX The horizontal position of the first tile command, relative to the view.
     * @param heroScreenX The horizontal screen position of the hero, in pixels.
     * @param heroScreenY The vertical screen position of the hero, in pixels from the top.
     * @param pickedX The horizontal world position of a tap on the hero, in meters.
     * @param pickedY The vertical world position of a tap on the hero, in meters.
     * @param zoomedView The view after the clamped zoom, the area it shows in meters.
     * @since 11.0.0
     */
    public record Result(int commands,
                         float firstX,
                         double heroScreenX,
                         double heroScreenY,
                         double pickedX,
                         double pickedY,
                         CameraView zoomedView)
    {
        // Value type of the example.
    }
}
