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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.network.ConditionedTransport;
import com.b3dgs.lionengine.network.LoopbackNetwork;
import com.b3dgs.lionengine.network.NetworkConditions;
import com.b3dgs.lionengine.network.Transport;
import com.b3dgs.lionengine.network.UdpTransport;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Report;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The demo of the network: two computers in one program, a real session between them over a link that is late and loses
 * messages, and the boats of the first one shown on the second one.
 *
 * @since 11.0.0
 */
public final class NetworkDemo implements Demo
{
    /** The links: their delay, its changes, in seconds, and the part lost. */
    private static final double[][] LINKS =
    {
        {
            0.0, 0.0, 0.0
        },
        {
            0.05, 0.02, 0.05
        },
        {
            0.15, 0.06, 0.15
        }
    };
    /** The seed of what a link loses. */
    private static final long SEED = 5L;
    /** The nanoseconds of a second. */
    private static final double NANOS = 1e9;
    /** The parts of a second, or of a whole, in the report. */
    private static final double MILLIS = 1000.0;
    /** The parts of a whole, in the report. */
    private static final double PERCENT = 100.0;
    /** The size of a meter, in pixels. */
    private static final double SCALE = 10.0;
    /** The top of the lakes, in pixels. */
    private static final double TOP = 86.0;
    /** The lefts of the lakes, in pixels. */
    private static final double[] LEFTS =
    {
        12.0, 328.0
    };
    /** The place of the titles, in pixels. */
    private static final double TITLE = 72.0;
    /** The distance of the pointer where the boat goes at full speed, in pixels. */
    private static final double REACH = 40.0;
    /** The color of the background. */
    private static final int BACK = 0xFF0C1020;
    /** The color of a lake. */
    private static final int LAKE = 0xFF1E4468;
    /** The color of the place where a boat really is. */
    private static final int REAL = 0x60FFFFFF;
    /** The color of the texts. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The color of the mark of the boat of the player. */
    private static final int WHITE = 0xFFFFFFFF;
    /** The colors of the boats. */
    private static final int[] COLORS =
    {
        0xFFFFC83C, 0xFFF06A5A, 0xFF70D890, 0xFF70B4FF, 0xFFD088F0, 0xFFF0A0B8
    };
    /** The radius of the mark of the boat of the player, in pixels. */
    private static final float MARK = 4.0F;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The simulated time, in nanoseconds. */
    private long now;
    /** The first computer. */
    private Fleet fleet;
    /** The second computer. */
    private Lookout lookout;
    /** The link. */
    private int link = 1;
    /** {@code true} to show the boats smoothly. */
    private boolean smooth = true;

    /**
     * Creates the demo.
     *
     * @param kit What the demo is given.
     */
    public NetworkDemo(DemoKit kit)
    {
        super();

        this.kit = kit;
        open();
        kit.own(this::close);
    }

    /**
     * Opens the session over the link.
     */
    private void open()
    {
        final double[] values = LINKS[link];
        final NetworkConditions conditions = new NetworkConditions(values[0], values[1], values[2], 0.0, 0.0, SEED);
        final LoopbackNetwork network = new LoopbackNetwork();
        final Transport first =
            new ConditionedTransport(network.open(UdpTransport.DEFAULT_PORT), conditions, this::getTime);
        final Transport second = new ConditionedTransport(network.open(UdpTransport.EPHEMERAL_PORT),
                                                          conditions.withSeed(SEED + 1),
                                                          this::getTime);
        fleet = new Fleet(first, this::getTime);
        lookout = new Lookout(first.getLocalAddress(), second, this::getTime);
        lookout.setSmooth(smooth);
    }

    /**
     * Closes the session.
     */
    private void close()
    {
        lookout.close();
        fleet.close();
    }

    /**
     * Returns the time of both computers.
     *
     * @return The time, in nanoseconds.
     */
    private long getTime()
    {
        return now;
    }

    /**
     * Returns the first computer.
     *
     * @return The one that moves the boats.
     */
    Fleet getFleet()
    {
        return fleet;
    }

    /**
     * Returns the second computer.
     *
     * @return The one that receives the boats.
     */
    Lookout getLookout()
    {
        return lookout;
    }

    /**
     * Steers the boat of the player, which goes alone until then.
     */
    private void steer()
    {
        final DemoControls controls = kit.getControls();
        double x = controls.getMoveX();
        double y = controls.getMoveY();
        if (controls.isPointing())
        {
            final Transformable place = fleet.getPlace(0);
            x = Math.clamp((controls.getPointerX() - LEFTS[0] - place.getX() * SCALE) / REACH, -1.0, 1.0);
            y = Math.clamp((toY(place.getY()) - controls.getPointerY()) / REACH, -1.0, 1.0);
        }
        if (Math.abs(x) + Math.abs(y) > 0.0)
        {
            fleet.steer(x, y);
        }
    }

    @Override
    public void update(double seconds)
    {
        final DemoControls controls = kit.getControls();
        if (controls.wasPressed(DemoControls.FIRST))
        {
            link = (link + 1) % LINKS.length;
            close();
            open();
        }
        if (controls.wasPressed(DemoControls.SECOND))
        {
            smooth = !smooth;
            lookout.setSmooth(smooth);
        }
        steer();
        now += Math.round(seconds * NANOS);
        fleet.update(seconds);
        lookout.update(seconds);
        final Report report = kit.getReport();
        report.set(0, "delay", Math.round(LINKS[link][0] * MILLIS));
        report.set(1, "lost", Math.round(LINKS[link][2] * PERCENT));
        report.set(2, "smooth", smooth ? "yes" : "no");
    }

    /**
     * Returns the place of a height on the screen.
     *
     * @param meters The height, in meters.
     * @return The place, in pixels.
     */
    private static double toY(double meters)
    {
        return TOP + (Fleet.HEIGHT - meters) * SCALE;
    }

    /**
     * Draws a boat.
     *
     * @param commands The commands of the frame.
     * @param side The lake.
     * @param place The place of the boat.
     * @param alpha The part of the step, from 0 to 1.
     */
    private void renderBoat(CommandBuffer commands, int side, Transformable place, double alpha)
    {
        final float radius = (float) (Fleet.RADIUS * SCALE);
        final double x = LEFTS[side] + place.getX(alpha) * SCALE;
        kit.getShapes().fillCircle(commands, (float) x, (float) toY(place.getY(alpha)), radius);
    }

    @Override
    public void render(CommandBuffer commands, double alpha)
    {
        kit.fill(commands, 0, BACK, 0.0, 0.0, DemoKit.WIDTH, DemoKit.HEIGHT);
        final GameStrings strings = kit.getGame().getStrings();
        for (int side = 0; side < LEFTS.length; side++)
        {
            kit.fill(commands, 1, LAKE, LEFTS[side], TOP, Fleet.WIDTH * SCALE, Fleet.HEIGHT * SCALE);
            final String title = strings.get(side == 0 ? "network.first" : "network.second");
            kit.getGame().getText().draw(title, LEFTS[side], TITLE, 1, TEXT);
        }
        final Shapes pen = kit.getShapes();
        for (int i = 0; i < Fleet.BOAT_COUNT; i++)
        {
            final Transformable real = fleet.getPlace(i);
            pen.layer(2).color(REAL);
            renderBoat(commands, 1, real, alpha);
            pen.layer(2 + 1).color(COLORS[i]);
            renderBoat(commands, 0, real, alpha);
            final Transformable seen = lookout.getPlace(fleet.getNumber(i));
            if (seen != null)
            {
                renderBoat(commands, 1, seen, alpha);
            }
        }
        final Transformable own = fleet.getPlace(0);
        pen.layer(2 + 2).color(WHITE);
        pen.fillCircle(commands,
                       (float) (LEFTS[0] + own.getX(alpha) * SCALE),
                       (float) toY(own.getY(alpha)),
                       MARK);
    }
}
