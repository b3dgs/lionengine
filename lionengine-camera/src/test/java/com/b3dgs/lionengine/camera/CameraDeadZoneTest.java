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
package com.b3dgs.lionengine.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test the dead zone and the follow offset of {@link CameraFollow}: no dead zone is the rigid follow, the camera moving
 * just enough to bring the point back to the zone edge at several fractions, the zone with smoothing and with the
 * zoom, the offset added before the zone, the snap and the snap distance on the offset point, and every refusal
 * (REQ-CAM-010, ADR-0034, ADR-0095).
 */
final class CameraDeadZoneTest
{
    /** Exact comparison of {@code double} values. */
    private static final double EXACT = 0.0;
    /** Tolerance of the smoothing compared with its limit, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** Key of the followed object. */
    private static final long HERO = 7L;
    /** Step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Creates the test.
     */
    CameraDeadZoneTest()
    {
        super();
    }

    /**
     * Creates a camera, 320 by 240 pixels for 20 m (a view of 20 by 15 m), following {@link #HERO}.
     *
     * @param lookup The lookup.
     * @return The camera.
     */
    private static Camera create(FollowLookup lookup)
    {
        final Camera camera = new Camera(320, 240, 20.0);
        camera.getFollow().setLookup(lookup);
        camera.getFollow().start(HERO);
        return camera;
    }

    /**
     * Plays one step: capture at the step start, then the update at its end.
     *
     * @param camera The camera.
     */
    private static void step(Camera camera)
    {
        camera.capture();
        camera.update(STEP);
    }

    /**
     * Asserts the camera center.
     *
     * @param x The expected horizontal coordinate.
     * @param y The expected vertical coordinate.
     * @param camera The camera.
     */
    private static void assertCenter(double x, double y, Camera camera)
    {
        assertEquals(x, camera.getX(), EXACT);
        assertEquals(y, camera.getY(), EXACT);
    }

    /**
     * A new follow has no dead zone and no offset.
     */
    @Test
    void testDefaults()
    {
        final CameraFollow follow = new Camera(320, 240, 20.0).getFollow();

        assertEquals(CameraFollow.DEFAULT_DEAD_ZONE, follow.getDeadZoneWidth(), EXACT);
        assertEquals(0.0, follow.getDeadZoneHeight(), EXACT);
        assertEquals(CameraFollow.DEFAULT_OFFSET, follow.getOffsetX(), EXACT);
        assertEquals(0.0, follow.getOffsetY(), EXACT);
    }

    /**
     * A dead zone of {@code 0} is the rigid follow: the center is the target at each step.
     */
    @Test
    void testNoDeadZone()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setDeadZone(0.0, 0.0);

        lookup.place(HERO, 0.1, -0.1);
        step(camera);
        assertCenter(0.1, -0.1, camera);

        lookup.place(HERO, -3.3, 7.7);
        step(camera);
        assertCenter(-3.3, 7.7, camera);
    }

    /**
     * Inside the dead zone the target moves without moving the camera; leaving it, the camera moves just enough to put
     * the target on the zone edge, on each side and each axis.
     *
     * @param fraction The size of the zone, as a fraction of the view on both axes.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.25, 0.5, 1.0
    })
    void testDeadZoneFraction(double fraction)
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setDeadZone(fraction, fraction);
        final double halfX = 20.0 * fraction * 0.5;
        final double halfY = 15.0 * fraction * 0.5;

        lookup.place(HERO, halfX * 0.5, -halfY * 0.5);
        step(camera);
        assertCenter(0.0, 0.0, camera);

        lookup.place(HERO, halfX, -halfY);
        step(camera);
        assertCenter(0.0, 0.0, camera);

        lookup.place(HERO, halfX + 3.0, -halfY - 2.0);
        step(camera);
        assertCenter(halfX + 3.0 - halfX, -halfY - 2.0 + halfY, camera);

        final double x = camera.getX();
        final double y = camera.getY();
        lookup.place(HERO, x - halfX - 1.0, y + halfY + 4.0);
        step(camera);
        assertCenter(x - halfX - 1.0 + halfX, y + halfY + 4.0 - halfY, camera);
    }

    /**
     * The width and the height of the zone are independent: a zone on one axis only follows the other axis rigidly.
     */
    @Test
    void testDeadZoneOneAxis()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setDeadZone(0.5, 0.0);

        assertEquals(0.5, camera.getFollow().getDeadZoneWidth(), EXACT);
        assertEquals(0.0, camera.getFollow().getDeadZoneHeight(), EXACT);

        lookup.place(HERO, 4.0, 4.0);
        step(camera);
        assertCenter(0.0, 4.0, camera);
    }

    /**
     * The zone is a fraction of the view at the zoom of the step: zooming in shrinks it in meters.
     */
    @Test
    void testDeadZoneFollowsZoom()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setDeadZone(0.5, 0.5);

        lookup.place(HERO, 4.0, 3.0);
        step(camera);
        assertCenter(0.0, 0.0, camera);

        camera.getZoom().set(2.0);
        step(camera);
        assertCenter(1.5, 3.0 - 1.875, camera);
    }

    /**
     * With smoothing, the camera moves towards the center the zone desires, at the frame-rate independent rate, and
     * settles with the target on the zone edge, not centered.
     */
    @Test
    void testDeadZoneWithSmoothing()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setDeadZone(0.5, 0.0);
        camera.getFollow().setTimeConstant(0.25);
        final double factor = -StrictMath.expm1(-STEP / 0.25);

        lookup.place(HERO, 10.0, 0.0);
        step(camera);
        final double first = 5.0 * factor;
        assertCenter(first, 0.0, camera);

        step(camera);
        assertCenter(first + (5.0 - first) * factor, 0.0, camera);

        for (int i = 0; i < 600; i++)
        {
            step(camera);
        }
        assertEquals(5.0, camera.getX(), TOLERANCE);
    }

    /**
     * The offset is added to the target before the dead zone: rigidly the center is the target plus the offset, and
     * with a zone the offset point is what the zone keeps.
     */
    @Test
    void testOffset()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setOffset(2.0, -1.0);

        assertEquals(2.0, camera.getFollow().getOffsetX(), EXACT);
        assertEquals(-1.0, camera.getFollow().getOffsetY(), EXACT);

        lookup.place(HERO, 3.0, 4.0);
        step(camera);
        assertCenter(5.0, 3.0, camera);

        camera.getFollow().setDeadZone(0.5, 0.5);
        lookup.place(HERO, 3.0 + 4.0, 4.0 - 3.0);
        step(camera);
        assertCenter(5.0, 3.0, camera);

        lookup.place(HERO, 3.0 + 6.0, 4.0);
        step(camera);
        assertCenter(11.0 - 5.0, 3.0, camera);

        camera.getFollow().setOffset(0.0, 0.0);
        step(camera);
        assertCenter(6.0, 3.0, camera);
        lookup.place(HERO, 0.0, -2.0);
        step(camera);
        assertCenter(5.0, 1.75, camera);
    }

    /**
     * A snap centers on the offset point and ignores the dead zone; the snap distance is measured to the offset point.
     */
    @Test
    void testSnapWithOffsetAndDeadZone()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        camera.getFollow().setDeadZone(1.0, 1.0);
        camera.getFollow().setOffset(3.0, 1.0);
        lookup.place(HERO, 1.0, 1.0);

        camera.snap();
        assertCenter(4.0, 2.0, camera);

        camera.getFollow().setSnapDistance(5.0);
        camera.getFollow().setOffset(10.0, 2.0);
        step(camera);
        assertCenter(11.0, 3.0, camera);
        assertEquals(CameraSamples.area(camera, 0.0), CameraSamples.area(camera, 1.0));
    }

    /**
     * Every refusal of the dead zone and of the offset; the follow is left unchanged.
     */
    @Test
    void testRefusals()
    {
        final CameraFollow follow = new Camera(320, 240, 20.0).getFollow();
        follow.setDeadZone(0.25, 0.75);
        follow.setOffset(1.0, 2.0);

        assertThrows(IllegalArgumentException.class, () -> follow.setDeadZone(-0.1, 0.5));
        assertThrows(IllegalArgumentException.class, () -> follow.setDeadZone(0.5, 1.1));
        assertThrows(IllegalArgumentException.class, () -> follow.setDeadZone(Double.NaN, 0.5));
        assertThrows(IllegalArgumentException.class, () -> follow.setDeadZone(0.5, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> follow.setOffset(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> follow.setOffset(0.0, Double.NEGATIVE_INFINITY));

        assertEquals(0.25, follow.getDeadZoneWidth(), EXACT);
        assertEquals(0.75, follow.getDeadZoneHeight(), EXACT);
        assertEquals(1.0, follow.getOffsetX(), EXACT);
        assertEquals(2.0, follow.getOffsetY(), EXACT);
    }

    /**
     * An offset overflowing the target position is refused at the update and at the snap; the camera is left unchanged
     * and still follows.
     */
    @Test
    void testOffsetOverflow()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        final Camera camera = create(lookup);
        lookup.place(HERO, Double.MAX_VALUE, 0.0);
        camera.getFollow().setOffset(Double.MAX_VALUE, 0.0);

        assertThrows(IllegalArgumentException.class, () -> camera.update(STEP));
        assertThrows(IllegalArgumentException.class, camera::snap);

        assertCenter(0.0, 0.0, camera);
        assertTrue(camera.getFollow().isActive());
        camera.getFollow().stop();
        assertFalse(camera.getFollow().isActive());
    }
}
