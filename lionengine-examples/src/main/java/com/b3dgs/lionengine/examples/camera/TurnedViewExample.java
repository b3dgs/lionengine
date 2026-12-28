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

import java.util.List;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.composition.view.SplitLayout;
import com.b3dgs.lionengine.composition.view.ViewFrame;
import com.b3dgs.lionengine.composition.view.Views;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ParallaxLayer;

/**
 * A view from above that turns with the car it follows, beside one that stays upright: two cameras in a split screen,
 * one of them turned by the heading of the car, with the tile map, the parallax background and the sprites of the
 * world, a marker drawn over the turned view and a pointer converted back to the world (REQ-CAM-012, REQ-SPRITE-019,
 * REQ-MP-001, ADR-0557).
 *
 * <p>
 * The car drives in a circle at a constant speed. At each step the left camera turns to its heading by the shorter way
 * ({@link com.b3dgs.lionengine.camera.CameraRotation#turnTo(double)}), so the car always points to the top of its view
 * and the world turns around it; the right camera follows without turning. The renderer of both views is the same
 * ({@link #draw(CommandBuffer, ViewFrame)}): it places every entry as for a camera that is not turned, and the
 * {@link Views} give the angle of the camera to the viewport. The map and the background take the margins of the view
 * ({@link CameraView#getMarginX()}, {@link CameraView#getMarginY()}), or the corners of the turned view would be empty.
 * </p>
 *
 * <p>
 * The marker over the beacon is drawn after the views, upright, where the turned view shows the beacon
 * ({@link CameraView#toScreenX(double, double)}). Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class TurnedViewExample
{
    /** Key of the image of the tiles and of the background, in the game data: 16 by 16 pixels. */
    public static final ResourceKey TILES_IMAGE = CameraExample.TILES_IMAGE;
    /** Width of the logical frame, in pixels: two views of 160. */
    public static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 180;
    /** Width of each view, in meters: 16 pixels per meter. */
    public static final double VIEW_WIDTH = 10.0;
    /** Side of the map, in tiles of one meter. */
    public static final int MAP_SIZE = 40;
    /** Horizontal position of the beacon, in meters. */
    public static final double BEACON_X = 20.0;
    /** Vertical position of the beacon, in meters. */
    public static final double BEACON_Y = 20.0;
    /** Distance of the car to the beacon, in meters. */
    public static final double RADIUS = 3.0;
    /** Speed of the car around the beacon, in degrees per second, counter-clockwise. */
    public static final double TURN_SPEED = 90.0;
    /** Length of the car, in pixels. */
    public static final int SPRITE = 16;

    /** Width of the car, in pixels. */
    private static final float CAR_WIDTH = SPRITE / 2.0F;
    /** Pivot of the car, its center, in texels. */
    private static final float PIVOT = 0.5F;
    /** Part of the scroll the background follows. */
    private static final double SKY_FACTOR = 0.5;
    /** Layer of the background. */
    private static final int SKY_LAYER = -1;
    /** Layer of the sprites, over the map. */
    private static final int SPRITE_LAYER = 1;
    /** Side of the marker, in pixels. */
    private static final int MARKER = 4;
    /** Color of the car. */
    private static final int CAR_COLOR = 0xFFE04040;
    /** Color of the marker. */
    private static final int MARKER_COLOR = 0xFFF0F040;

    /** The tile map. */
    private final GroundMap ground;
    /** Image of the background. */
    private final Image sky;
    /** The background. */
    private final ParallaxLayer background;
    /** Texture of the car. */
    private final int car;
    /** Texture of the marker. */
    private final int marker;
    /** The camera turned with the car. */
    private final Camera turning = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
    /** The camera that stays upright. */
    private final Camera upright = new Camera(FRAME_WIDTH, FRAME_HEIGHT, VIEW_WIDTH);
    /** The views, the turning one on the left. */
    private final Views views = Views.split(SplitLayout.SIDE_BY_SIDE,
                                            FRAME_WIDTH,
                                            FRAME_HEIGHT,
                                            List.of(turning, upright));
    /** Reader of the turning camera, for the marker and the pointer. */
    private final CameraView reader = new CameraView();
    /** Angle of the car around the beacon, in degrees. */
    private double angle;
    /** Angle of the car at the step start, in degrees. */
    private double previousAngle;

    /**
     * Creates the scene.
     *
     * @param resources The resources holding {@link #TILES_IMAGE}.
     * @param textures The texture store of the render backend.
     */
    public TurnedViewExample(Resources resources, TextureStore textures)
    {
        ground = new GroundMap(resources, textures, TILES_IMAGE, MAP_SIZE, MAP_SIZE);
        for (int tile = 0; tile < MAP_SIZE * MAP_SIZE; tile++)
        {
            ground.getMap().set(tile % MAP_SIZE, tile / MAP_SIZE, 0);
        }
        sky = new ImageCache(resources, textures).load(TILES_IMAGE);
        background = new ParallaxLayer(sky);
        background.setFactor(SKY_FACTOR, SKY_FACTOR);
        background.setRepeat(true, true);
        background.setLayer(SKY_LAYER);
        car = textures.create(1, 1, new int[]
        {
            CAR_COLOR
        });
        marker = textures.create(1, 1, new int[]
        {
            MARKER_COLOR
        });
        turning.getRotation().set(getHeading());
        follow();
        turning.snap();
        upright.snap();
    }

    // #region turned-view
    /**
     * Applies one update step: the cameras are captured, the car moves, then the cameras follow it, the left one turned
     * to its heading.
     *
     * @param stepSeconds The duration of the step, in seconds.
     */
    public void update(double stepSeconds)
    {
        turning.capture();
        upright.capture();
        previousAngle = angle;
        angle = Angles.normalize(angle + TURN_SPEED * stepSeconds);
        follow();
        turning.getRotation().turnTo(getHeading());
        turning.update(stepSeconds);
        upright.update(stepSeconds);
    }

    /**
     * Renders a frame: both views, then the marker over the turned one, upright.
     *
     * @param commands The command buffer of the frame.
     * @param alpha The presentation factor of the loop, in [0, 1].
     */
    public void render(CommandBuffer commands, double alpha)
    {
        commands.clear();
        views.render(commands, alpha, this::draw);
        reader.sample(turning, alpha);
        commands.add(marker, 0, 0, 1, 1)
                .position((float) reader.toScreenX(BEACON_X, BEACON_Y), (float) reader.toScreenY(BEACON_X, BEACON_Y))
                .scale(MARKER, MARKER)
                .layer(SPRITE_LAYER + 1);
    }

    /**
     * Draws the world in a view, turned or not.
     *
     * @param commands The commands, the viewport set to the one of the view.
     * @param frame The values of the view.
     */
    private void draw(CommandBuffer commands, ViewFrame frame)
    {
        final CameraView view = frame.getCameraView();
        final int marginX = view.getMarginX();
        final int marginY = view.getMarginY();
        final int x = frame.getPixelX();
        final int y = frame.getPixelY();
        background.render(commands, x, y, frame.getWidth(), frame.getHeight(), marginX, marginY);
        ground.getMap().render(commands, x, y, frame.getWidth(), frame.getHeight(), marginX, marginY);
        final double place = getAngle(frame.getAlpha());
        commands.add(car, 0, 0, 1, 1)
                .pivot(PIVOT, PIVOT)
                .position((float) view.toScreenX(BEACON_X + RADIUS * Angles.cos(place)),
                          (float) view.toScreenY(BEACON_Y + RADIUS * Angles.sin(place)))
                .scale(CAR_WIDTH, SPRITE)
                .rotation((float) place)
                .layer(SPRITE_LAYER);
    }
    // #endregion turned-view

    /**
     * Gives the cameras the position of the car to follow.
     */
    private void follow()
    {
        final double x = BEACON_X + RADIUS * Angles.cos(angle);
        final double y = BEACON_Y + RADIUS * Angles.sin(angle);
        turning.getFollow().setTarget(x, y);
        upright.getFollow().setTarget(x, y);
    }

    /**
     * Returns the angle of the car around the beacon in a frame, by the shorter way from the one of the step start.
     *
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @return The angle, in degrees.
     */
    private double getAngle(double alpha)
    {
        return previousAngle + Angles.normalize(angle - previousAngle) * alpha;
    }

    /**
     * Returns the heading of the car: where the car points, from the top of the screen, counter-clockwise. On a circle
     * driven counter-clockwise, it is the angle of the car around the center.
     *
     * @return The heading, in degrees.
     */
    public double getHeading()
    {
        return angle;
    }

    /**
     * Converts a pointer position over the turned view, in the last frame rendered, to the world.
     *
     * @param frameX The horizontal position, in logical-frame pixels.
     * @param frameY The vertical position, in logical-frame pixels from the top.
     * @return The world position, in meters: horizontal, then vertical, Y up.
     */
    public double[] toWorld(double frameX, double frameY)
    {
        final Viewport viewport = views.get(0).getViewport();
        final double x = frameX - viewport.x();
        final double y = frameY - viewport.y();
        return new double[]
        {
            reader.toPickingX(x, y), reader.toPickingY(x, y)
        };
    }

    /**
     * Returns the camera turned with the car.
     *
     * @return The camera of the left view.
     */
    public Camera getTurning()
    {
        return turning;
    }

    /**
     * Releases the map and the background.
     */
    public void close()
    {
        ground.close();
        sky.release();
    }
}
