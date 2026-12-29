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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraFraming;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Crate;
import com.b3dgs.lionengine.showcase.ridge.Flying;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.Phase;
import com.b3dgs.lionengine.showcase.ridge.Tuning;

/**
 * The camera of a match. It frames the cart that plays and the way it faces, then the crops in flight, then what they
 * hit, the crates that fall and at last the carts of the winner; the whole map when the player asks for it. It zooms
 * from the closest view, {@value #VIEW} m wide, to the whole map, and never shows anything out of the map.
 */
final class StageCamera
{
    /** Width of the frame, in pixels. */
    static final int WIDTH = 640;
    /** Height of the frame, in pixels. */
    static final int HEIGHT = 360;
    /** Width of the closest view, in meters. */
    static final double VIEW = 20.0;

    /** Zoom of the whole map. */
    private static final double WIDEST = VIEW / Tuning.WIDTH;
    /** Meters kept between what is framed and the left or the right side of the frame. */
    private static final double MARGIN_X = 4.0;
    /** Meters kept between what is framed and the top or the bottom of the frame. */
    private static final double MARGIN_Y = 2.6;
    /** Meters framed before the cart that plays, the way it faces. */
    private static final double AHEAD = 10.0;
    /** Meters framed over the cart that plays. */
    private static final double ABOVE = 3.0;
    /** Time a crop is framed ahead, in seconds. */
    private static final double LEAD = 0.3;
    /** Meters framed at most under a crop in flight. */
    private static final double DEPTH = 9.0;
    /** Time constant of the center, in seconds. */
    private static final double CENTER_TIME = 0.35;
    /** Time constant of the center while a crop flies, in seconds. */
    private static final double FLIGHT_TIME = 0.12;
    /** Time constant of the zoom, in seconds. */
    private static final double ZOOM_TIME = 0.4;
    /** Reach of the shake for a meter of the radius of a blast, in meters. */
    private static final double SHAKE = 0.07;
    /** Changes of direction of a shake in a second. */
    private static final double SHAKE_RATE = 18.0;
    /** Time of the shortest shake, in seconds. */
    private static final double SHAKE_TIME = 0.2;
    /** Time a shake gains for a meter of the radius of a blast, in seconds. */
    private static final double SHAKE_LONGER = 0.12;

    /** The engine camera. */
    private final Camera camera = new Camera(WIDTH, HEIGHT, VIEW);
    /** Where the last thing was hit, horizontally, in meters. */
    private double hitX;
    /** Where the last thing was hit, vertically, in meters. */
    private double hitY;
    /** {@code true} once something was hit in the turn. */
    private boolean hit;
    /** {@code true} while the whole map is asked for. */
    private boolean overview;

    /**
     * Creates the camera on the whole map.
     */
    StageCamera()
    {
        super();

        camera.getBounds().set(0.0, 0.0, Tuning.WIDTH, Tuning.HEIGHT);
        final CameraFraming framing = camera.getFraming();
        framing.setMargin(MARGIN_X, MARGIN_Y);
        framing.setZoomRange(WIDEST, 1.0);
        framing.setCenterTimeConstant(CENTER_TIME);
        framing.setZoomTimeConstant(ZOOM_TIME);
        framing.start();
        start();
    }

    /**
     * Cuts to the whole map.
     */
    void start()
    {
        hit = false;
        overview = false;
        camera.getFraming().clear();
        addMap();
        camera.snap();
    }

    /**
     * Shows the whole map or not.
     *
     * @param whole {@code true} while the whole map is asked for.
     */
    void setOverview(boolean whole)
    {
        overview = whole;
    }

    /**
     * Tells where something was hit, to look at it once nothing flies.
     *
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     */
    void look(double x, double y)
    {
        hitX = x;
        hitY = y;
        hit = true;
    }

    /**
     * Forgets what was hit: another turn starts.
     */
    void turn()
    {
        hit = false;
    }

    /**
     * Shakes the view for a blast.
     *
     * @param radius The radius of the blast, in meters.
     */
    void shake(double radius)
    {
        camera.getShake().start(SHAKE * radius, SHAKE_RATE, SHAKE_TIME + SHAKE_LONGER * radius);
    }

    /**
     * Moves the camera by a step.
     *
     * @param match The match.
     * @param stepSeconds The step, in seconds.
     */
    void update(Match match, double stepSeconds)
    {
        camera.capture();
        final CameraFraming framing = camera.getFraming();
        framing.clear();
        if (overview)
        {
            addMap();
        }
        else
        {
            frame(match);
        }
        framing.setCenterTimeConstant(match.getFlyingCount() > 0 ? FLIGHT_TIME : CENTER_TIME);
        camera.update(stepSeconds);
    }

    /**
     * Frames what matters in the phase of the match.
     *
     * @param match The match.
     */
    private void frame(Match match)
    {
        final Phase phase = match.getPhase();
        if (match.getFlyingCount() > 0)
        {
            addShots(match);
        }
        else if (phase == Phase.SUPPLY)
        {
            addCrates(match);
        }
        else if (phase == Phase.OVER)
        {
            addWinners(match);
        }
        else if (hit)
        {
            camera.getFraming().add(hitX, hitY);
        }
        else
        {
            addPlayer(match.getCart(match.getPlayer()));
        }
        if (camera.getFraming().isEmpty())
        {
            addPlayer(match.getCart(match.getPlayer()));
        }
    }

    /**
     * Frames the cart that plays and what is before it.
     *
     * @param cart The cart.
     */
    private void addPlayer(Cart cart)
    {
        final double x = cart.getX(1.0);
        final double y = cart.getY(1.0);
        final CameraFraming framing = camera.getFraming();
        framing.add(x, y);
        framing.add(Math.clamp(x + (cart.isFacingLeft() ? -AHEAD : AHEAD), 0.0, Tuning.WIDTH), y + ABOVE);
    }

    /**
     * Frames the crops in flight, as far as the map goes, and the ground they fly over.
     *
     * @param match The match.
     */
    private void addShots(Match match)
    {
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final Flying flying = match.getFlying(i);
            final double x = Math.clamp(flying.getX(1.0), 0.0, Tuning.WIDTH);
            final double y = Math.clamp(flying.getY(1.0), 0.0, Tuning.HEIGHT);
            final double lead = Math.clamp(x + flying.getVelocityX() * LEAD, 0.0, Tuning.WIDTH);
            camera.getFraming().add(x, y);
            camera.getFraming().add(lead, Math.clamp(match.getFloor(x, y), y - DEPTH, y));
        }
    }

    /**
     * Frames the crates that fall.
     *
     * @param match The match.
     */
    private void addCrates(Match match)
    {
        for (int i = 0; i < match.getCrateCount(); i++)
        {
            final Crate crate = match.getCrate(i);
            if (crate.isFalling())
            {
                camera.getFraming().add(crate.getX(1.0), Math.min(crate.getY(1.0), Tuning.HEIGHT));
            }
        }
    }

    /**
     * Frames the carts of the winner.
     *
     * @param match The match.
     */
    private void addWinners(Match match)
    {
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            if (cart.isAlive() && cart.getCrew() == match.getWinner())
            {
                camera.getFraming().add(cart.getX(1.0), cart.getY(1.0));
            }
        }
    }

    /**
     * Frames the whole map.
     */
    private void addMap()
    {
        camera.getFraming().add(0.0, 0.0);
        camera.getFraming().add(Tuning.WIDTH, Tuning.HEIGHT);
    }

    /**
     * Returns the engine camera, to draw what it sees.
     *
     * @return The camera.
     */
    Camera getCamera()
    {
        return camera;
    }
}
