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
package com.b3dgs.lionengine.showcase.demos.world;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;

/**
 * A camera that follows a car, zooms, turns and shakes.
 *
 * @since 11.0.0
 */
public final class CameraDemo implements Demo
{
    /** Width of the view without zoom, in meters. */
    private static final double VIEW_WIDTH = (double) DemoKit.WIDTH / Circuit.TILE;
    /** Smallest zoom. */
    private static final double FAR = 1.0;
    /** Largest zoom. */
    private static final double NEAR = 3.0;
    /** Zoom at first. */
    private static final double FIRST = 2.0;
    /** Change of the zoom, per second. */
    private static final double ZOOM_SPEED = 1.2;
    /** Turn asked by the player, in degrees per second. */
    private static final double TURN_SPEED = 90.0;
    /** Part of the turn done in a second. */
    private static final double TURN = 4.0;
    /** Seconds behind the car. */
    private static final double DELAY = 0.12;
    /** Strength of a shake, in meters. */
    private static final double SHAKE = 0.5;
    /** Speed of a shake, in hertz. */
    private static final double FREQUENCY = 14.0;
    /** Length of a shake, in seconds. */
    private static final double LENGTH = 0.7;
    /** Direction of the top of the view, in degrees. */
    private static final double UP = 90.0;
    /** Color around the map. */
    private static final int BACK = 0xFF468A3C;
    /** One hundred percent. */
    private static final double PERCENT = 100.0;
    /** Degrees of a turn. */
    private static final int FULL = 360;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The land and the cars. */
    private final Circuit circuit;
    /** The camera. */
    private final Camera camera = new Camera(DemoKit.WIDTH, DemoKit.HEIGHT, VIEW_WIDTH);
    /** What the camera sees now. */
    private final CameraView view = new CameraView();
    /** The frame with its zoom. */
    private Viewport viewport = new Viewport(0, 0, DemoKit.WIDTH, DemoKit.HEIGHT, (float) FIRST);
    /** Turn of the view, in degrees. */
    private double angle;
    /** Turn asked by the player, in degrees. */
    private double asked;
    /** Whether the view turns with the car. */
    private boolean turning;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public CameraDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        circuit = new Circuit(kit);
        camera.getZoom().setRange(FAR, NEAR);
        camera.getZoom().set(FIRST);
        camera.getFollow().setTimeConstant(DELAY);
        camera.getFollow().setTarget(circuit.getX(0), circuit.getY(0));
        camera.snap();
    }

    /**
     * Returns the camera.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        camera.capture();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            turning = !turning;
            asked = 0.0;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            camera.getShake().start(SHAKE, FREQUENCY, LENGTH);
        }
        circuit.update(seconds, 1.0);
        final double change = controls.getSteerY() * ZOOM_SPEED * seconds;
        camera.getZoom().set(camera.getZoom().getValue() * (1.0 + change));
        asked = Angles.normalize(asked + controls.getSteerX() * TURN_SPEED * seconds);
        final double goal = (turning ? circuit.getHeading(0) - UP : 0.0) + asked;
        angle = Angles.normalize(angle + Circuit.getTurn(angle, goal) * Math.min(1.0, TURN * seconds));
        camera.getRotation().turnTo(angle);
        camera.getFollow().setTarget(circuit.getX(0), circuit.getY(0));
        camera.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "zoom", Math.round(camera.getZoom().getValue() * PERCENT));
        report.set(1, "angle", Math.floorMod(Math.round(angle), FULL));
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        view.sample(camera, alpha);
        final float zoom = (float) (view.getScale() / Circuit.TILE);
        if (Float.compare(zoom, viewport.zoom()) != 0)
        {
            viewport = new Viewport(0, 0, DemoKit.WIDTH, DemoKit.HEIGHT, zoom);
        }
        commands.setViewport(viewport, view.getRotation());
        final int left = (int) Math.floor(view.getLeft() * Circuit.TILE);
        final int top = (int) Math.floor((view.getBottom() + view.getHeight()) * Circuit.TILE);
        final int width = (int) Math.ceil((double) DemoKit.WIDTH / zoom);
        final int height = (int) Math.ceil((double) DemoKit.HEIGHT / zoom);
        final int marginX = (int) Math.ceil(view.getMarginX() / (double) zoom);
        final int marginY = (int) Math.ceil(view.getMarginY() / (double) zoom);
        circuit.getMap().render(commands, left, top - height, width, height, marginX, marginY);
        circuit.renderCars(commands, left, top, alpha);
        commands.resetViewport();
    }
}
