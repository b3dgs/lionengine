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
package com.b3dgs.lionengine.showcase.demos.physics;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A runner on slopes, planks crossed from below, lifts and crates.
 *
 * @since 11.0.0
 */
public final class PlatformsDemo implements Demo
{
    /** The ground, rows from the top. */
    private static final String GROUND = """
        ....................
        ....................
        ....................
        ...............====.
        ....====............
        ...................#
        ==..................
        .....lh##HL........#
        ####################
        """;
    /** Width of the map, in tiles. */
    private static final int WIDTH = 20;
    /** Height of the map, in tiles. */
    private static final int HEIGHT = 9;
    /** Size of a tile, in pixels: one meter. */
    private static final int TILE = 32;
    /** Names of the tiles, in the order of the image. */
    private static final String NAMES = "#mlh=";
    /** Names of the tiles drawn in a mirror. */
    private static final String MIRRORED = "  LH ";
    /** Tile of a slope that starts from the ground. */
    private static final int LOW = 2;
    /** Tile of a slope that ends at the top. */
    private static final int HIGH = 3;
    /** Tile of a plank. */
    private static final int PLANK = 4;
    /** Width of the image of the runner, in pixels. */
    private static final int RUNNER_WIDTH = 10;
    /** Height of the image of the runner, in pixels. */
    private static final int RUNNER_HEIGHT = 14;
    /** Images of a run. */
    private static final int FRAMES = 4;
    /** Images of a run for each meter. */
    private static final double PACE = 2.5;
    /** Seconds without a move of the player before the runner plays alone. */
    private static final double WAIT = 3.0;
    /** Seconds of a walk alone. */
    private static final double WALK = 9.0;
    /** Seconds between two jumps alone. */
    private static final double JUMPS = 1.3;
    /** Seconds the jump is held alone. */
    private static final double HOLD = 0.4;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The background. */
    private final Image sky;
    /** The ground. */
    private final TileMap map;
    /** The images of the runner. */
    private final SpriteSheet runner;
    /** The image of a crate. */
    private final Image crate;
    /** The image of a lift. */
    private final Image lift;
    /** What moves. */
    private final Course course;
    /** Seconds since the last move of the player. */
    private double idle = WAIT;
    /** Time of the runner alone, in seconds. */
    private double alone;
    /** Whether the runner looks to the left. */
    private boolean left;
    /** Seconds the jump is still held after a press. */
    private double held;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public PlatformsDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        sky = kit.loadImage("platforms-sky");
        runner = kit.loadSheet("crowd-walkers", RUNNER_WIDTH, RUNNER_HEIGHT);
        crate = kit.loadImage("platforms-crate");
        lift = kit.loadImage("platforms-lift");
        map = new TileMap(kit.getSheets(), kit.loadSheet("platforms-tiles", TILE, TILE).getId(), WIDTH, HEIGHT);
        kit.own(map::close);
        map.getTileset().setCollision(0, TileCollision.SOLID);
        map.getTileset().setSlope(LOW, 0.0, 1.0 / 2.0);
        map.getTileset().setSlope(HIGH, 1.0 / 2.0, 1.0);
        map.getTileset().setCollision(PLANK, TileCollision.ONE_WAY);
        map.setPlacement(0.0, 0.0, 1.0);
        for (int cell = 0; cell < WIDTH * HEIGHT; cell++)
        {
            draw(cell % WIDTH, cell / WIDTH);
        }
        course = new Course(map);
    }

    /**
     * Draws a tile of the ground.
     *
     * @param tx The column.
     * @param ty The row.
     */
    private void draw(int tx, int ty)
    {
        final char name = GROUND.charAt((HEIGHT - 1 - ty) * (WIDTH + 1) + tx);
        if (NAMES.indexOf(name) >= 0)
        {
            map.set(tx, ty, NAMES.indexOf(name));
        }
        else if (MIRRORED.indexOf(name) >= 0)
        {
            map.set(tx, ty, MIRRORED.indexOf(name), TileOrientation.FLIP_HORIZONTAL);
        }
    }

    /**
     * Returns what moves.
     *
     * @return The course.
     */
    Course getCourse()
    {
        return course;
    }

    /**
     * Returns whether the jump is held, by the player or by the runner alone.
     *
     * @param pressed Whether the player pressed the jump in this step.
     * @param seconds The time of the step, in seconds.
     * @return {@code true} if it is.
     */
    private boolean isJumping(boolean pressed, double seconds)
    {
        held = pressed ? HOLD : held - seconds;
        return held > 0.0 || idle >= WAIT && alone % JUMPS < HOLD;
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        final boolean jump = controls.wasPressed(DemoControls.FIRST);
        final double steer = controls.getSteerX();
        idle = jump || Math.abs(steer) > 0.0 ? 0.0 : Math.min(WAIT, idle + seconds);
        double run = steer;
        if (idle >= WAIT)
        {
            alone += seconds;
            run = (int) (alone / WALK) % 2 == 0 ? 1.0 : -1.0;
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            course.changeGravity();
        }
        course.update(seconds, run, isJumping(jump, seconds));
        if (Math.abs(run) > 0.0)
        {
            left = run < 0.0;
        }
        final Report report = kit.getReport();
        report.set(0, "stands", course.isGrounded() ? "yes" : "no");
        report.set(1, "gravity", course.isMoon() ? "moon" : "earth");
    }

    /**
     * Draws an image on its center.
     *
     * @param commands The commands of the frame.
     * @param image The image.
     * @param place The place of the center.
     * @param alpha The part of the step.
     */
    private static void render(CommandBuffer commands, Image image, Transformable place, double alpha)
    {
        image.draw(commands)
             .position((float) (place.getX(alpha) * TILE - image.getWidth() / 2.0),
                       (float) (DemoKit.BOTTOM - place.getY(alpha) * TILE - image.getHeight() / 2.0))
             .layer(1);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        sky.draw(commands);
        map.render(commands, 0, DemoKit.BOTTOM - DemoKit.HEIGHT, DemoKit.WIDTH, DemoKit.HEIGHT);
        render(commands, lift, course.getLift(), alpha);
        render(commands, lift, course.getPlank(), alpha);
        for (int i = 0; i < Course.CRATE_COUNT; i++)
        {
            render(commands, crate, course.getCrate(i), alpha);
        }
        final Transformable place = course.getRunner();
        final double x = place.getX(alpha);
        final double foot = place.getY(alpha) - Course.HEIGHT / 2.0;
        final boolean walks = course.isGrounded() && Math.abs(course.getSpeed().getVelocityX()) > 0.0;
        final int frame = walks ? (int) (x * PACE) % FRAMES : 0;
        runner.draw(commands, frame + (left ? FRAMES : 0))
              .scale(2.0F, 2.0F)
              .position((float) (x * TILE - RUNNER_WIDTH),
                        (float) (DemoKit.BOTTOM - foot * TILE - 2.0 * RUNNER_HEIGHT))
              .layer(2);
    }
}
