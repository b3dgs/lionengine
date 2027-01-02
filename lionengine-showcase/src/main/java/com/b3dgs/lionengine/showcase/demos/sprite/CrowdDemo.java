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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.showcase.demos.Turn;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Up to two thousand walkers which cross without overlapping, and a stone they walk around.
 *
 * @since 11.0.0
 */
public final class CrowdDemo implements Demo
{
    /** Numbers of walkers. */
    private static final int[] COUNTS =
    {
        1000, Crowd.MOST, 250, 500
    };
    /** Pixels of a meter. */
    private static final double SCALE = 16.0;
    /** Left edge of the square, in pixels. */
    private static final double LEFT = (DemoKit.WIDTH - Crowd.WIDTH * SCALE) / 2.0;
    /** Width of a walker, in pixels. */
    private static final int WALKER_WIDTH = 10;
    /** Height of a walker, in pixels. */
    private static final int WALKER_HEIGHT = 14;
    /** Steps of a walk. */
    private static final int FRAMES = 4;
    /** Steps of a walk, in images per second. */
    private static final double WALK_PACE = 7.0;
    /** Lines of the frame on one layer. */
    private static final double DEPTH = 2.0;
    /** Layer of the contacts. */
    private static final int LAYER_MARKS = 150;
    /** Color of the contacts. */
    private static final int MARK = 0xFFFFFF40;
    /** Size of a contact, in pixels. */
    private static final double MARK_SIZE = 3.0;
    /** Speed of the stone, in meters per second. */
    private static final double SPEED = 12.0;
    /** Speed of the stone alone, in radians per second. */
    private static final double TURN = 0.35;
    /** Part of the square the stone crosses alone. */
    private static final double REACH = 0.38;
    /** Turns up and down for one turn across. */
    private static final double TURNS = 3.0;
    /** Seconds without a move of the player before the stone moves alone. */
    private static final double WAIT = 3.0;

    /** What the demo uses. */
    private final DemoKit kit;
    /** The walkers. */
    private final Crowd crowd = new Crowd();
    /** The images of the walkers. */
    private final SpriteSheet walkers;
    /** The image of the stone. */
    private final Image stone;
    /** The square. */
    private final Image ground;
    /** The index of the number of walkers. */
    private int size;
    /** Whether the contacts are marked. */
    private boolean marked;
    /** Place of the stone, in meters. */
    private double x = Crowd.WIDTH / 2.0;
    /** Place of the stone, in meters, up. */
    private double y = Crowd.HEIGHT / 2.0;
    /** Angle of the stone alone, in radians. */
    private double angle;
    /** Seconds since the last move of the player. */
    private double idle = WAIT;
    /** Time of the walk, in images. */
    private double pace;

    /**
     * Creates the demo.
     *
     * @param kit What the demo uses.
     */
    public CrowdDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        walkers = kit.loadSheet("crowd-walkers", WALKER_WIDTH, WALKER_HEIGHT);
        stone = kit.loadImage("crowd-stone");
        ground = kit.loadImage("crowd-ground");
        crowd.setCount(COUNTS[0]);
    }

    /**
     * Returns the walkers.
     *
     * @return The walkers.
     */
    Crowd getCrowd()
    {
        return crowd;
    }

    /**
     * Converts a horizontal place.
     *
     * @param meters The place, in meters.
     * @return The place, in pixels of the frame.
     */
    private static double toX(double meters)
    {
        return LEFT + meters * SCALE;
    }

    /**
     * Converts a vertical place.
     *
     * @param meters The place, in meters, up.
     * @return The place, in pixels of the frame, down.
     */
    private static double toY(double meters)
    {
        return DemoKit.BOTTOM - meters * SCALE;
    }

    /**
     * Returns the layer of what stands on a line of the frame, the lowest in front.
     *
     * @param line The line, in pixels of the frame.
     * @return The layer.
     */
    private static int toLayer(double line)
    {
        return 1 + (int) (Math.max(0.0, line - DemoKit.TOP) / DEPTH);
    }

    /**
     * Moves the stone.
     *
     * @param controls What the player does.
     * @param seconds The time of the step, in seconds.
     */
    private void move(DemoControls controls, double seconds)
    {
        final boolean asked = controls.isPointing() || controls.isMoving();
        idle = asked ? 0.0 : idle + seconds;
        double goalX = x + controls.getMoveX() * SPEED * seconds;
        double goalY = y + controls.getMoveY() * SPEED * seconds;
        if (controls.isPointing())
        {
            goalX = (controls.getPointerX() - LEFT) / SCALE;
            goalY = (DemoKit.BOTTOM - controls.getPointerY()) / SCALE;
        }
        else if (idle >= WAIT)
        {
            angle = (angle + TURN * seconds) % Math.TAU;
            goalX = Crowd.WIDTH * (1.0 / 2.0 + REACH * Turn.sin(angle));
            goalY = Crowd.HEIGHT * (1.0 / 2.0 + REACH * Turn.sin(TURNS * angle));
        }
        final double far = Math.hypot(goalX - x, goalY - y);
        final double part = far > SPEED * seconds ? SPEED * seconds / far : 1.0;
        x = Math.clamp(x + (goalX - x) * part, Crowd.STONE, Crowd.WIDTH - Crowd.STONE);
        y = Math.clamp(y + (goalY - y) * part, 1.0, Crowd.HEIGHT - 1.0);
        crowd.setStone(x, y);
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            size = (size + 1) % COUNTS.length;
            crowd.setCount(COUNTS[size]);
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            marked = !marked;
        }
        move(controls, seconds);
        crowd.update(seconds);
        pace = (pace + WALK_PACE * seconds) % FRAMES;
        final Report report = kit.getReport();
        report.set(0, "walkers", crowd.getCount());
        report.set(1, "contacts", crowd.getContacts());
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        ground.draw(commands);
        for (int i = 0; i < crowd.getCount(); i++)
        {
            final Transformable place = crowd.getPlace(i);
            final double line = toY(place.getY(alpha));
            final int frame = ((int) pace + i) % FRAMES + (crowd.isRight(i) ? 0 : FRAMES);
            walkers.draw(commands, frame)
                   .position((float) (toX(place.getX(alpha)) - WALKER_WIDTH / 2.0), (float) (line - WALKER_HEIGHT))
                   .layer(toLayer(line));
        }
        final double foot = toY(y) + stone.getHeight() / 2.0;
        stone.draw(commands)
             .position((float) (toX(x) - stone.getWidth() / 2.0), (float) (foot - stone.getHeight()))
             .layer(toLayer(foot));
        if (marked)
        {
            renderMarks(commands);
        }
    }

    /**
     * Draws the contacts.
     *
     * @param commands The commands of the frame.
     */
    private void renderMarks(CommandBuffer commands)
    {
        for (int i = 0; i < crowd.getContacts(); i++)
        {
            kit.fill(commands,
                     LAYER_MARKS,
                     MARK,
                     toX(crowd.getContactX(i)) - 1.0,
                     toY(crowd.getContactY(i)) - MARK_SIZE,
                     MARK_SIZE,
                     MARK_SIZE);
        }
    }
}
