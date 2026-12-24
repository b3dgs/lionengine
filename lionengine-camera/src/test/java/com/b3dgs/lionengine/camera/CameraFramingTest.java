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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.camera.CameraSamples.Area;

/**
 * Test the framing of several points by {@link Camera}: the desired center and zoom, the margin, the offset and the
 * range, the smoothing at several step rates, the bounds, the snap, the last start winning over the follow, the zoom
 * requests while it runs, and every refusal (REQ-CAM-011, ADR-0502).
 */
final class CameraFramingTest
{
    /** Exact comparison of {@code double} values. */
    private static final double EXACT = 0.0;
    /** Tolerance of the values compared with their closed form. */
    private static final double TOLERANCE = 1.0E-9;
    /** Step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /** Camera of 320 by 240 pixels for 20 m by 15 m, at 16 pixels per meter. */
    private Camera camera;
    /** Its framing. */
    private CameraFraming framing;

    /**
     * Creates the test.
     */
    CameraFramingTest()
    {
        super();
    }

    /**
     * Creates the camera.
     */
    @BeforeEach
    void create()
    {
        camera = new Camera(320, 240, 20.0);
        framing = camera.getFraming();
    }

    /**
     * Replaces the points by two ones.
     *
     * @param x1 The horizontal coordinate of the first point.
     * @param y1 The vertical coordinate of the first point.
     * @param x2 The horizontal coordinate of the second point.
     * @param y2 The vertical coordinate of the second point.
     */
    private void place(double x1, double y1, double x2, double y2)
    {
        framing.clear();
        framing.add(x1, y1);
        framing.add(x2, y2);
    }

    /**
     * Runs update steps, each after a capture.
     *
     * @param steps The number of steps.
     * @param stepSeconds The step, in seconds.
     */
    private void run(int steps, double stepSeconds)
    {
        for (int i = 0; i < steps; i++)
        {
            camera.capture();
            camera.update(stepSeconds);
        }
    }

    /**
     * Asserts the center and the zoom.
     *
     * @param x The expected horizontal coordinate of the center.
     * @param y The expected vertical coordinate of the center.
     * @param zoom The expected zoom.
     */
    private void assertView(double x, double y, double zoom)
    {
        assertEquals(x, camera.getX(), TOLERANCE);
        assertEquals(y, camera.getY(), TOLERANCE);
        assertEquals(zoom, camera.getZoom().getValue(), TOLERANCE);
    }

    /**
     * Asserts that a call is refused with a message.
     *
     * @param call The call.
     * @param message The expected message.
     */
    private static void assertRefused(Runnable call, String message)
    {
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, call::run);

        assertEquals(message, error.getMessage());
    }

    /**
     * A new camera frames nothing; the defaults are no margin, no offset, a zoom from the lowest of the camera to 1,
     * and a rigid move. The framing is the same instance for the life of the camera.
     */
    @Test
    void testDefaults()
    {
        assertSame(framing, camera.getFraming());
        assertFalse(framing.isActive());
        assertTrue(framing.isEmpty());
        assertEquals(0.0, framing.getMarginX(), EXACT);
        assertEquals(0.0, framing.getMarginY(), EXACT);
        assertEquals(0.0, framing.getOffsetX(), EXACT);
        assertEquals(0.0, framing.getOffsetY(), EXACT);
        assertEquals(0.25, framing.getMinZoom(), EXACT);
        assertEquals(1.0, framing.getMaxZoom(), EXACT);
        assertEquals(0.0, framing.getCenterTimeConstant(), EXACT);
        assertEquals(0.0, framing.getZoomTimeConstant(), EXACT);
    }

    /**
     * The setters give their values back.
     */
    @Test
    void testSettings()
    {
        framing.setMargin(1.0, 2.0);
        framing.setOffset(-3.0, 4.0);
        framing.setZoomRange(0.5, 1.5);
        framing.setCenterTimeConstant(0.25);
        framing.setZoomTimeConstant(0.75);

        assertEquals(1.0, framing.getMarginX(), EXACT);
        assertEquals(2.0, framing.getMarginY(), EXACT);
        assertEquals(-3.0, framing.getOffsetX(), EXACT);
        assertEquals(4.0, framing.getOffsetY(), EXACT);
        assertEquals(0.5, framing.getMinZoom(), EXACT);
        assertEquals(1.5, framing.getMaxZoom(), EXACT);
        assertEquals(0.25, framing.getCenterTimeConstant(), EXACT);
        assertEquals(0.75, framing.getZoomTimeConstant(), EXACT);
    }

    /**
     * Two points farther apart than the view: the center on the middle of their box, the zoom that shows them with the
     * margin exactly on both sides. Close together, the zoom is the highest one, and stays so.
     */
    @Test
    void testApartThenClose()
    {
        framing.setMargin(2.0, 1.0);
        place(-10.0, 1.0, 26.0, 3.0);
        framing.start();

        assertView(0.0, 0.0, 1.0);

        run(1, STEP);

        assertView(8.0, 2.0, 0.5);
        final Area area = CameraSamples.area(camera, 1.0);
        assertEquals(-12.0, area.x(), TOLERANCE);
        assertEquals(40.0, area.width(), TOLERANCE);
        assertTrue(area.y() <= 0.0 && area.y() + area.height() >= 4.0);

        place(7.0, 0.0, 9.0, 0.0);
        run(1, STEP);

        assertView(8.0, 0.0, 1.0);

        place(8.0, 0.0, 8.5, 0.0);
        run(10, STEP);

        assertView(8.25, 0.0, 1.0);
    }

    /**
     * The axis that needs the lowest zoom decides: here the height, 15 m at zoom 1.
     */
    @Test
    void testVerticalAxisDecides()
    {
        framing.setMargin(1.0, 3.0);
        place(0.0, 0.0, 10.0, 24.0);
        framing.start();
        run(1, STEP);

        assertView(5.0, 12.0, 0.5);
    }

    /**
     * The box holds every point added until the next clear, whatever the order, added before the start too.
     */
    @Test
    void testSeveralPoints()
    {
        framing.add(4.0, 0.0);
        framing.add(-16.0, 2.0);
        framing.add(0.0, -6.0);
        framing.add(24.0, 1.0);

        assertFalse(framing.isEmpty());

        framing.start();
        run(1, STEP);

        assertView(4.0, -2.0, 0.5);

        framing.clear();

        assertTrue(framing.isEmpty());

        framing.add(1.0, 1.0);
        run(1, STEP);

        assertView(1.0, 1.0, 1.0);
    }

    /**
     * One point alone, without margin, is centered at the highest zoom; its margin counts as the size of an object.
     */
    @Test
    void testOnePoint()
    {
        framing.setZoomRange(0.5, 3.0);
        framing.add(5.0, -2.0);
        framing.start();
        run(1, STEP);

        assertView(5.0, -2.0, 3.0);

        framing.setMargin(5.0, 0.0);
        run(1, STEP);

        assertView(5.0, -2.0, 2.0);
    }

    /**
     * Without point the framing runs and the camera keeps its place, in a step as in a snap, until a point comes.
     */
    @Test
    void testNoPoint()
    {
        camera.setPosition(3.0, 4.0);
        camera.getZoom().set(0.75);
        framing.start();
        run(3, STEP);
        camera.snap();

        assertTrue(framing.isActive());
        assertView(3.0, 4.0, 0.75);

        framing.add(1.0, 0.0);
        run(1, STEP);

        assertView(1.0, 0.0, 1.0);
    }

    /**
     * The zoom stays in the range of the framing, then in the one of the camera, which wins: the points too far apart
     * leave the view, centered.
     *
     * @param lowest The lowest zoom of the camera.
     * @param highest The highest zoom of the camera.
     * @param apart The expected zoom of points far apart.
     * @param close The expected zoom of points close together.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.25, 4.0, 0.5, 2.0", "0.8, 1.25, 0.8, 1.25", "3.0, 4.0, 3.0, 3.0", "0.1, 0.4, 0.4, 0.4"
    })
    void testRange(double lowest, double highest, double apart, double close)
    {
        camera.getZoom().setRange(lowest, highest);
        framing.setZoomRange(0.5, 2.0);
        framing.start();
        place(-100.0, 0.0, 300.0, 0.0);
        run(1, STEP);

        assertView(100.0, 0.0, apart);

        place(-0.5, 0.0, 0.5, 0.0);
        run(1, STEP);

        assertView(0.0, 0.0, close);
    }

    /**
     * The offset moves the center, and the zoom still shows the box and its margin on the side it leaves.
     */
    @Test
    void testOffset()
    {
        framing.setMargin(1.0, 0.0);
        framing.setOffset(-4.0, 2.0);
        place(-15.0, 0.0, 15.0, 0.0);
        framing.start();
        run(1, STEP);

        assertView(-4.0, 2.0, 0.5);
        final Area area = CameraSamples.area(camera, 1.0);
        assertEquals(16.0, area.x() + area.width(), TOLERANCE);
    }

    /**
     * The view width and the frame size of the camera are read at each step.
     */
    @Test
    void testViewSize()
    {
        place(0.0, 0.0, 40.0, 0.0);
        framing.start();
        camera.setViewWidth(30.0);
        run(1, STEP);

        assertView(20.0, 0.0, 0.75);

        place(0.0, 0.0, 0.0, 15.0);
        camera.setFrameSize(320, 80);
        run(1, STEP);

        assertView(0.0, 7.5, 0.5);
    }

    /**
     * Points still for half a second, then close together: at 30, 60 and 120 steps per second, the center and the zoom
     * at each sixth of a second are the closed form {@code desired + (start - desired) * exp(-t / timeConstant)}, each
     * with its own time constant.
     *
     * @param rate The number of steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testSmoothingIndependentOfRate(int rate)
    {
        final double slow = 0.5;
        final double fast = 0.2;
        framing.setCenterTimeConstant(slow);
        framing.setZoomTimeConstant(fast);
        place(-10.0, -4.0, 30.0, -4.0);
        framing.start();
        final double switchX = 10.0 * -StrictMath.expm1(-0.5 / slow);
        final double switchZoom = 0.5 + 0.5 * StrictMath.exp(-0.5 / fast);
        for (int sixth = 1; sixth <= 6; sixth++)
        {
            if (sixth == 4)
            {
                place(-3.0, -4.0, -1.0, -4.0);
            }
            run(rate / 6, 1.0 / rate);
            final double t = sixth / 6.0;
            final double y = -4.0 * -StrictMath.expm1(-t / slow);
            if (sixth <= 3)
            {
                assertView(10.0 * -StrictMath.expm1(-t / slow), y, 0.5 + 0.5 * StrictMath.exp(-t / fast));
            }
            else
            {
                assertView(-2.0 + (switchX + 2.0) * StrictMath.exp(-(t - 0.5) / slow),
                           y,
                           1.0 + (switchZoom - 1.0) * StrictMath.exp(-(t - 0.5) / fast));
            }
        }
    }

    /**
     * The frames between two steps interpolate the zoom of the framing; a rigid center and a smoothed zoom live
     * together, and the zoom reaches the highest one in the end.
     */
    @Test
    void testInterpolated()
    {
        framing.setZoomTimeConstant(0.1);
        place(-20.0, 0.0, 20.0, 0.0);
        framing.start();
        run(1, STEP);
        final double zoom = 1.0 - 0.5 * -StrictMath.expm1(-STEP / 0.1);

        assertView(0.0, 0.0, zoom);
        assertEquals(16.0, camera.getFrameScale(0.0), EXACT);
        assertEquals(8.0 * (1.0 + zoom), camera.getFrameScale(0.5), TOLERANCE);

        place(0.0, 0.0, 1.0, 0.0);
        run(300, STEP);

        assertView(0.5, 0.0, 1.0);
    }

    /**
     * Inside bounds, the center is clamped after the framing and the points inside the bounds stay in the view; the
     * framing asks for no zoom at which the view is larger than the bounds.
     */
    @Test
    void testBounds()
    {
        camera.getBounds().set(-13.0, 0.0, 13.0, 100.0);
        framing.setMargin(1.0, 1.0);
        framing.start();
        place(8.0, 1.0, 12.0, 1.0);
        run(1, STEP);

        assertView(3.0, 7.5, 1.0);

        place(-13.0, 1.0, 13.0, 1.0);
        run(1, STEP);

        assertView(0.0, 7.5 * 1.3, 20.0 / 26.0);

        camera.getBounds().set(-50.0, 0.0, 50.0, 18.0);
        place(-40.0, 1.0, 40.0, 1.0);
        run(1, STEP);

        assertView(0.0, 9.0, 15.0 / 18.0);
    }

    /**
     * Bounds smaller than the view at the highest zoom, or without size: the highest zoom is kept and the view is
     * centered on the bounds.
     */
    @Test
    void testBoundsSmallerThanView()
    {
        framing.start();
        place(-30.0, 0.0, 30.0, 0.0);
        camera.getBounds().set(0.0, 0.0, 10.0, 10.0);
        run(1, STEP);

        assertView(5.0, 5.0, 1.0);

        camera.getBounds().set(2.0, 3.0, 2.0, 3.0);
        run(1, STEP);

        assertView(2.0, 3.0, 1.0);

        camera.getBounds().clear();
        run(1, STEP);

        assertView(0.0, 0.0, 1.0 / 3.0);
    }

    /**
     * The snap puts the center and the zoom on the desired ones at once, without sweep, clamped to the bounds, and the
     * smoothing has nothing left to do; it works on the points of the call.
     */
    @Test
    void testSnap()
    {
        framing.setCenterTimeConstant(1.0);
        framing.setZoomTimeConstant(1.0);
        camera.getBounds().set(0.0, 0.0, 100.0, 100.0);
        place(5.0, 1.0, 45.0, 1.0);
        camera.snap();

        assertView(0.0, 0.0, 1.0);

        framing.start();
        camera.snap();

        assertView(25.0, 15.0, 0.5);
        assertEquals(CameraSamples.transform(camera, 1.0), CameraSamples.transform(camera, 0.0));

        place(5.0, 20.0, 45.0, 20.0);
        camera.snap();
        run(1, STEP);

        assertView(25.0, 20.0, 0.5);
    }

    /**
     * The last start wins: the framing stops the follow, a follow of a point or of an object stops the framing, and
     * stopping one does not start the other again.
     */
    @Test
    void testFollowAndFraming()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(1L, 9.0, 9.0);
        final CameraFollow follow = camera.getFollow();
        follow.setLookup(lookup);
        framing.add(4.0, 5.0);
        follow.start(1L);
        framing.start();

        assertFalse(follow.isActive());
        assertTrue(framing.isActive());

        run(1, STEP);

        assertView(4.0, 5.0, 1.0);

        follow.start(1L);

        assertFalse(framing.isActive());

        run(1, STEP);

        assertView(9.0, 9.0, 1.0);

        framing.start();
        follow.setTarget(-1.0, -2.0);

        assertFalse(framing.isActive());

        run(1, STEP);

        assertView(-1.0, -2.0, 1.0);

        follow.stop();
        run(1, STEP);

        assertFalse(framing.isActive());
        assertView(-1.0, -2.0, 1.0);

        framing.start();
        follow.stop();

        assertTrue(framing.isActive());

        framing.stop();
        camera.setPosition(0.0, 0.0);
        run(1, STEP);

        assertFalse(framing.isActive());
        assertView(0.0, 0.0, 1.0);
    }

    /**
     * A refused follow leaves the framing running.
     */
    @Test
    void testRefusedFollowKeepsFraming()
    {
        final CameraFollow follow = camera.getFollow();
        framing.start();

        assertRefused(() -> follow.start(CameraFollow.NO_TARGET), "Follow key invalid: 0");
        assertRefused(() -> follow.setTarget(Double.NaN, 0.0), "Follow target must be finite: NaN, 0.0");
        assertThrows(IllegalStateException.class, () -> follow.start(1L));
        assertTrue(framing.isActive());
    }

    /**
     * A follow that snapped on its last step leaves no cut to the framing: its frames are interpolated.
     */
    @Test
    void testInterpolatedAfterFollowCut()
    {
        camera.getFollow().setSnapDistance(1.0);
        camera.getFollow().setTarget(8.0, 0.0);
        run(1, STEP);
        framing.add(0.0, 0.0);
        framing.start();
        run(1, STEP);

        assertEquals(4.0, camera.getFrameCenterX(0.5), EXACT);
    }

    /**
     * The start stops a running zoom animation. One asked while the framing runs plays to its end, exactly, while the
     * framing moves the center and ignores the anchor; then the framing takes the zoom back. A start of a running
     * framing leaves the animation.
     */
    @Test
    void testZoomAnimation()
    {
        final CameraZoom zoom = camera.getZoom();
        framing.setZoomTimeConstant(0.5);
        place(1.0, 0.0, 3.0, 0.0);
        zoom.animate(3.0, 1.0);
        framing.start();

        assertFalse(zoom.isRunning());

        zoom.animate(2.0, 0.5, Easing.LINEAR, 50.0, 50.0);
        framing.start();
        run(15, STEP);

        assertView(2.0, 0.0, 1.5);

        camera.snap();

        assertView(2.0, 0.0, 1.5);

        run(15, STEP);

        assertFalse(zoom.isRunning());
        assertEquals(2.0, zoom.getValue(), EXACT);

        run(30, STEP);

        assertView(2.0, 0.0, 1.0 + StrictMath.exp(-1.0));
    }

    /**
     * An immediate zoom is where the framing goes on from, its anchor ignored.
     */
    @Test
    void testImmediateZoom()
    {
        framing.setZoomTimeConstant(0.5);
        framing.add(2.0, 1.0);
        framing.start();
        run(1, STEP);
        camera.getZoom().animate(3.0, 0.0, Easing.LINEAR, 10.0, 10.0);

        assertView(2.0, 1.0, 3.0);

        run(30, STEP);

        assertView(2.0, 1.0, 1.0 + 2.0 * StrictMath.exp(-1.0));
    }

    /**
     * The shake is added to the frames and never moves the framed center.
     */
    @Test
    void testShake()
    {
        framing.add(2.0, 1.0);
        framing.start();
        camera.getShake().start(1.0, 10.0, 1.0);
        run(3, STEP);

        assertView(2.0, 1.0, 1.0);
        assertTrue(Math.abs(CameraSamples.area(camera, 1.0).x() + 8.0) > TOLERANCE);
    }

    /**
     * Every refusal has its message and leaves the framing unchanged.
     */
    @Test
    void testRefusals()
    {
        final double nan = Double.NaN;
        final double infinite = Double.POSITIVE_INFINITY;
        framing.setMargin(1.0, 2.0);

        assertRefused(() -> framing.add(nan, 0.0), "Framing point must be finite: NaN, 0.0");
        assertRefused(() -> framing.add(0.0, infinite), "Framing point must be finite: 0.0, Infinity");
        assertRefused(() -> framing.setMargin(-1.0, 0.0),
                      "Framing horizontal margin must be finite and not negative: -1.0");
        assertRefused(() -> framing.setMargin(0.0, infinite),
                      "Framing vertical margin must be finite and not negative: Infinity");
        assertRefused(() -> framing.setOffset(0.0, nan), "Framing offset must be finite: 0.0, NaN");
        assertRefused(() -> framing.setZoomRange(2.0, 1.0),
                      "Framing zoom range not positive, finite and ordered: 2.0, 1.0");
        assertRefused(() -> framing.setZoomRange(0.0, 1.0),
                      "Framing zoom range not positive, finite and ordered: 0.0, 1.0");
        assertRefused(() -> framing.setZoomRange(1.0, infinite),
                      "Framing zoom range not positive, finite and ordered: 1.0, Infinity");
        assertRefused(() -> framing.setCenterTimeConstant(-0.5),
                      "Framing center time constant must be finite and not negative: -0.5");
        assertRefused(() -> framing.setZoomTimeConstant(nan),
                      "Framing zoom time constant must be finite and not negative: NaN");

        assertTrue(framing.isEmpty());
        assertEquals(1.0, framing.getMarginX(), EXACT);
        assertEquals(2.0, framing.getMarginY(), EXACT);
        assertEquals(0.0, framing.getOffsetY(), EXACT);
        assertEquals(0.25, framing.getMinZoom(), EXACT);
        assertEquals(1.0, framing.getMaxZoom(), EXACT);
        assertEquals(0.0, framing.getCenterTimeConstant(), EXACT);
        assertEquals(0.0, framing.getZoomTimeConstant(), EXACT);
    }

    /**
     * Points at the ends of the {@code double} range give the lowest zoom; a center that overflows is refused and
     * leaves the center and the zoom unchanged, in a step as in a snap.
     */
    @Test
    void testOverflow()
    {
        final double max = Double.MAX_VALUE;
        framing.start();
        place(-max, 0.0, max, 0.0);
        run(1, STEP);

        assertView(0.0, 0.0, 0.25);

        place(max, 0.0, max, 0.0);
        framing.setOffset(max, 0.0);

        assertRefused(() -> camera.update(STEP), "Camera position must be finite: Infinity, 0.0");
        assertRefused(camera::snap, "Camera position must be finite: Infinity, 0.0");
        assertView(0.0, 0.0, 0.25);
    }
}
