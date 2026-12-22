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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.showcase.bog.Level;

/**
 * Tests of the camera and its scroll (ADR-0272, "Presentation and camera"): {@value Scroll#SPEED} m/s by the keys and
 * at the edges of the frame, the direction of an edge, the bounds of the map, a point centered; the lens that turns
 * the frame into the world.
 */
final class CameraTest
{
    /** A step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Half of the height of the view, in meters. */
    private static final double HALF_HEIGHT = Lens.HEIGHT / 2.0 / Lens.SCALE;

    /**
     * Runs steps of the scroll.
     *
     * @param scroll The scroll.
     * @param keyX The horizontal scroll of the keys.
     * @param keyY The vertical scroll of the keys.
     * @param x The horizontal position of the pointer, in pixels.
     * @param y The vertical position of the pointer, in pixels.
     * @param steps The steps.
     */
    private static void run(Scroll scroll, double keyX, double keyY, double x, double y, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            scroll.getCamera().capture();
            scroll.update(keyX, keyY, x, y, true, STEP);
            scroll.getCamera().update(STEP);
        }
    }

    /**
     * The camera shows the world rectangle of the frame at 16 pixels a meter, a view of 32 m.
     */
    @Test
    void testCamera()
    {
        final Camera camera = new Scroll().getCamera();
        assertEquals(Lens.WIDTH, camera.getFrameWidth());
        assertEquals(Lens.HEIGHT, camera.getFrameHeight());
        assertEquals(Lens.SCALE, camera.getPixelsPerMeter(), 1E-9);
    }

    /**
     * The keys scroll at 20 m/s, bounded by the map.
     */
    @Test
    void testKeys()
    {
        final Scroll scroll = new Scroll();
        scroll.center(Level.SIZE / 2.0, Level.SIZE / 2.0);
        run(scroll, 1.0, 0.0, Lens.X + 100.0, Lens.Y + 100.0, 15);
        assertEquals(Level.SIZE / 2.0 + Scroll.SPEED * 0.25, scroll.getCamera().getX(), 1E-9);
        run(scroll, 0.0, -1.0, Lens.X + 100.0, Lens.Y + 100.0, 15);
        assertEquals(Level.SIZE / 2.0 - Scroll.SPEED * 0.25, scroll.getCamera().getY(), 1E-9);
        run(scroll, 1.0, 1.0, Lens.X + 100.0, Lens.Y + 100.0, 120);
        assertEquals(Level.SIZE - Lens.VIEW / 2.0, scroll.getCamera().getX(), 1E-9);
        assertEquals(Level.SIZE - HALF_HEIGHT, scroll.getCamera().getY(), 1E-9);
        assertEquals(Scroll.NONE, scroll.getDirection());
    }

    /**
     * The pointer within 3 pixels of an edge of the frame scrolls toward it; the direction names the edge; a pointer
     * out of the frame scrolls nothing.
     */
    @Test
    void testEdges()
    {
        final Scroll scroll = new Scroll();
        scroll.center(Level.SIZE / 2.0, Level.SIZE / 2.0);
        run(scroll, 0.0, 0.0, Game.WIDTH - 1.0, Game.HEIGHT / 2.0, 6);
        assertEquals(2, scroll.getDirection());
        assertTrue(scroll.getCamera().getX() > Level.SIZE / 2.0);
        run(scroll, 0.0, 0.0, 0.0, 0.0, 1);
        assertEquals(7, scroll.getDirection());
        run(scroll, 0.0, 0.0, Game.WIDTH / 2.0, 2.0, 1);
        assertEquals(0, scroll.getDirection());
        run(scroll, 0.0, 0.0, 2.0, Game.HEIGHT - 1.0, 1);
        assertEquals(5, scroll.getDirection());
        final double x = scroll.getCamera().getX();
        final double y = scroll.getCamera().getY();
        scroll.getCamera().capture();
        scroll.update(0.0, 0.0, 0.0, 0.0, false, STEP);
        assertEquals(Scroll.NONE, scroll.getDirection());
        assertEquals(x, scroll.getCamera().getX());
        assertEquals(y, scroll.getCamera().getY());
    }

    /**
     * A point centered is bounded by the map at the next update; the lens turns the frame into the world and back.
     */
    @Test
    void testCenterAndLens()
    {
        final Scroll scroll = new Scroll();
        scroll.center(2.0, 2.0);
        scroll.getCamera().snap();
        assertEquals(Lens.VIEW / 2.0, scroll.getCamera().getX(), 1E-9);
        assertEquals(HALF_HEIGHT, scroll.getCamera().getY(), 1E-9);
        final Lens lens = new Lens();
        lens.aim(scroll.getCamera(), 1.0);
        assertEquals(0, lens.getPixelX());
        assertEquals(0.0, lens.toWorldX(Lens.X), 1E-9);
        assertEquals(Lens.HEIGHT / (double) Lens.SCALE, lens.toWorldY(Lens.Y), 1E-9);
        assertEquals(Lens.SCALE * 3, lens.toViewX(3.0));
        assertEquals(Lens.HEIGHT - Lens.SCALE, lens.toViewY(1.0));
        assertTrue(lens.isInView(1.0, 1.0));
        assertTrue(Lens.isInside(Lens.X, Lens.Y));
        assertTrue(!Lens.isInside(Lens.X - 1.0, Lens.Y) && !Lens.isInside(Lens.X, Lens.Y - 1.0));
    }
}
