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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraBounds;
import com.b3dgs.lionengine.camera.CameraFollow;
import com.b3dgs.lionengine.camera.CameraFraming;
import com.b3dgs.lionengine.camera.CameraShake;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.camera.CameraZoom;

/**
 * Runs {@code camera} on Android API 26 (ADR-0044): the scale, the offsets and the area of a frame at the zoom
 * range ends and between, the interpolation with {@code alpha}, absolute and relative translation, the zoom clamp and
 * its range, the whole-pixel rectangle rounded down with its saturation, the round trip of the conversions and the
 * refused values; the follow through a lookup, its frame-rate independent smoothing with {@code StrictMath.expm1}, the
 * snap distance and the stop on an absent target; the zoom curves, the animated zoom reaching its target on the same
 * step at 30, 60 and 120 steps per second, the zoom interpolated with {@code alpha}, the anchor keeping its pixel,
 * the anchor ignored while following and the replacement of a running animation; the shake offsets of the default
 * seed bit for bit (the fixed-point noise of ADR-0034), its end on the step that reaches its duration, the strongest
 * shake winning, the reseed at the next shake and picking without the shake; the bounds clamp on the edges, centered
 * on smaller bounds and with the zoom of each step, the shake shown outside the bounds, the dead zone with its
 * smoothing, the follow offset and the snap ignoring the zone; the framing of two points, its zoom range, its
 * smoothing at 30, 60 and 120 steps per second, its bounds and the follow that stops it. Expected values are the ones
 * of the JVM tests of {@code lionengine-camera} (CameraTest, CameraFollowTest, CameraZoomTest, EasingTest,
 * CameraShakeTest, CameraBoundsTest, CameraDeadZoneTest, CameraFramingTest, CameraViewTest).
 */
@RunWith(AndroidJUnit4.class)
public final class CameraTest
{
    /** Exact comparison of {@code double} values. */
    private static final double EXACT = 0.0;
    /** Tolerance of the smoothing compared with its closed form, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** Key of the followed object. */
    private static final long HERO = 7L;
    /** Horizontal offsets of the reference shake after steps 1 to 29, in meters, default seed (bit-exact). */
    private static final double[] SHAKE_X =
    {
        0.2167543907960256, 0.27646026611328123, 0.3439028084278107, 0.39354724884033204, 0.403569241364797,
        0.3875776290893555, 0.37177402973175044, 0.3560043811798096, 0.3401377916336059, 0.3240667978922526,
        0.25619390805562336, 0.125969660282135, -0.012618025143941242, -0.11564499537150065, -0.14922085404396057,
        -0.1189990520477295, -0.06560215950012208, -0.01109309196472168, 0.02782108982404073, 0.03977739810943604,
        0.033173972368240365, 0.02392180760701498, 0.015118753910064701, 0.008784306049346921, 0.00586112340291341,
        0.010420314470926919, 0.01806683540344238, 0.02020142873128255, 0.013517912228902178
    };
    /** Vertical offsets of the reference shake after steps 1 to 29, in meters, default seed (bit-exact). */
    private static final double[] SHAKE_Y =
    {
        0.386230880022049, 0.39650034109751386, 0.409486198425293, 0.4162229696909587, 0.409047802289327,
        0.336522912979126, 0.19413973689079284, 0.03916011651357015, -0.07981941699981689, -0.12283468246459962,
        -0.09852368434270223, -0.05228712558746338, -0.003109618028004964, 0.03356316884358724, 0.04581388831138611,
        0.02713018258412679, -0.00941969354947408, -0.04682693481445313, -0.07221177220344543, -0.07681421438852946,
        -0.05882456302642823, -0.030436054865519212, -0.003810709714889527, 0.013122999668121336, 0.016664326190948483,
        0.014179857571919755, 0.012152397632598875, 0.00930902560551961, 0.005160347620646158
    };

    /**
     * Creates the test.
     */
    public CameraTest()
    {
        super();
    }

    /**
     * Creates the camera of the tests, 320 by 240 pixels for 20 m, at 16 pixels per meter.
     *
     * @return The camera.
     */
    private static Camera create()
    {
        return new Camera(320, 240, 20.0);
    }

    /**
     * Samples a camera with a new reader.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @return The reader.
     */
    private static CameraView view(Camera camera, double alpha)
    {
        final CameraView view = new CameraView();
        view.sample(camera, alpha);
        return view;
    }

    /**
     * Asserts the scale and the offsets of a frame, shake included.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @param scale The expected scale, in pixels per meter.
     * @param offsetX The expected horizontal offset, in pixels.
     * @param offsetY The expected vertical offset, in pixels.
     */
    private static void assertOffsets(Camera camera, double alpha, double scale, double offsetX, double offsetY)
    {
        final CameraView view = view(camera, alpha);

        assertEquals(scale, view.getScale(), EXACT);
        assertEquals(offsetX, view.getOffsetX(), EXACT);
        assertEquals(offsetY, view.getOffsetY(), EXACT);
    }

    /**
     * Asserts the scale and the offsets of a frame for picking, shake ignored.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @param scale The expected scale, in pixels per meter.
     * @param offsetX The expected horizontal offset, in pixels.
     * @param offsetY The expected vertical offset, in pixels.
     */
    private static void assertPicking(Camera camera, double alpha, double scale, double offsetX, double offsetY)
    {
        final CameraView view = view(camera, alpha);

        assertEquals(scale, view.getScale(), EXACT);
        assertEquals(offsetX, view.getPickingOffsetX(), EXACT);
        assertEquals(offsetY, view.getPickingOffsetY(), EXACT);
    }

    /**
     * Asserts the area a frame shows.
     *
     * @param camera The camera.
     * @param alpha The presentation factor.
     * @param left The expected left edge, in meters.
     * @param bottom The expected bottom edge, in meters.
     * @param width The expected width, in meters.
     * @param height The expected height, in meters.
     */
    private static void assertArea(Camera camera, double alpha, double left, double bottom, double width, double height)
    {
        final CameraView view = view(camera, alpha);

        assertEquals(left, view.getLeft(), EXACT);
        assertEquals(bottom, view.getBottom(), EXACT);
        assertEquals(width, view.getWidth(), EXACT);
        assertEquals(height, view.getHeight(), EXACT);
    }

    /**
     * The offsets and the area shown at the zoom range ends and between, centered on {@code (10, 5)}.
     */
    @Test
    public void testViewAtZoom()
    {
        final double[][] cases =
        {
            {
                1.0, 16.0, 0.0, 200.0, 0.0, -2.5, 20.0, 15.0
            },
            {
                2.0, 32.0, -160.0, 280.0, 5.0, 1.25, 10.0, 7.5
            },
            {
                0.5, 8.0, 80.0, 160.0, -10.0, -10.0, 40.0, 30.0
            },
            {
                4.0, 64.0, -480.0, 440.0, 7.5, 3.125, 5.0, 3.75
            },
            {
                0.25, 4.0, 120.0, 140.0, -30.0, -25.0, 80.0, 60.0
            }
        };
        for (final double[] c : cases)
        {
            final Camera camera = create();
            camera.setPosition(10.0, 5.0);
            camera.capture();
            camera.getZoom().set(c[0]);

            assertEquals(c[1], camera.getPixelsPerMeter(), EXACT);
            assertOffsets(camera, 0.5, c[1], c[2], c[3]);
            assertArea(camera, 0.5, c[4], c[5], c[6], c[7]);
        }
    }

    /**
     * Between a capture at the origin and a move to {@code (4, -2)}, the view shows
     * {@code previous + (current - previous) * alpha}; the zoom is not interpolated.
     */
    @Test
    public void testInterpolation()
    {
        final double[][] cases =
        {
            {
                0.0, 160.0, 120.0, -10.0, -7.5
            },
            {
                0.25, 144.0, 112.0, -9.0, -8.0
            },
            {
                0.5, 128.0, 104.0, -8.0, -8.5
            },
            {
                0.75, 112.0, 96.0, -7.0, -9.0
            },
            {
                1.0, 96.0, 88.0, -6.0, -9.5
            }
        };
        final Camera camera = create();
        camera.capture();
        camera.setPosition(4.0, -2.0);
        for (final double[] c : cases)
        {
            assertOffsets(camera, c[0], 16.0, c[1], c[2]);
            assertArea(camera, c[0], c[3], c[4], 20.0, 15.0);
        }

        camera.capture();
        camera.getZoom().set(2.0);

        assertOffsets(camera, 0.0, 32.0, 160.0 - 128.0, 120.0 - 64.0);
    }

    /**
     * Relative translations add up, an absolute one replaces the position, and a position that is not finite is
     * refused with the camera unchanged.
     */
    @Test
    public void testTranslation()
    {
        final Camera camera = create();
        camera.translate(1.5, -2.0);
        camera.translate(-0.5, 0.25);

        assertEquals(1.0, camera.getX(), EXACT);
        assertEquals(-1.75, camera.getY(), EXACT);

        camera.setPosition(3.0, 4.0);

        assertEquals(3.0, camera.getX(), EXACT);
        assertEquals(4.0, camera.getY(), EXACT);

        final IllegalArgumentException nan = assertThrows(IllegalArgumentException.class,
                                                          () -> camera.setPosition(Double.NaN, 0.0));
        final IllegalArgumentException infinite = assertThrows(IllegalArgumentException.class,
                                                               () -> camera.translate(Double.POSITIVE_INFINITY, 1.0));

        assertEquals("Camera position must be finite: NaN, 0.0", nan.getMessage());
        assertEquals("Camera position must be finite: Infinity, 5.0", infinite.getMessage());
        assertEquals(3.0, camera.getX(), EXACT);
        assertEquals(4.0, camera.getY(), EXACT);
    }

    /**
     * The zoom is clamped to the default range, then to a configured one; values that are not positive and finite and
     * unordered ranges are refused.
     */
    @Test
    public void testZoomClamp()
    {
        final Camera camera = create();
        camera.getZoom().set(8.0);

        assertEquals(CameraZoom.DEFAULT_MAX, camera.getZoom().getValue(), EXACT);

        camera.getZoom().set(0.1);

        assertEquals(CameraZoom.DEFAULT_MIN, camera.getZoom().getValue(), EXACT);

        camera.getZoom().set(4.0);
        camera.getZoom().setRange(0.5, 2.0);

        assertEquals(2.0, camera.getZoom().getValue(), EXACT);

        final CameraZoom zoom = camera.getZoom();
        final IllegalArgumentException zero = assertThrows(IllegalArgumentException.class, () -> zoom.set(0.0));
        final IllegalArgumentException range = assertThrows(IllegalArgumentException.class,
                                                            () -> zoom.setRange(2.0, 1.0));

        assertEquals("Zoom must be finite and positive: 0.0", zero.getMessage());
        assertEquals("Zoom range not positive, finite and ordered: 2.0, 1.0", range.getMessage());
        assertEquals(2.0, camera.getZoom().getValue(), EXACT);
        assertEquals(0.5, camera.getZoom().getMin(), EXACT);
        assertEquals(2.0, camera.getZoom().getMax(), EXACT);
    }

    /**
     * The pixel rectangle is rounded down, also for negative values, and saturates far outside the {@code int}
     * range; an {@code alpha} outside [0, 1] is refused.
     */
    @Test
    public void testPixelRectangle()
    {
        final Camera camera = create();
        camera.setPosition(9.97, 7.47);
        camera.capture();

        assertEquals(-1, view(camera, 0.0).getPixelX());
        assertEquals(-1, view(camera, 0.0).getPixelY());

        camera.setPosition(10.0, 7.5);
        camera.capture();
        camera.getZoom().set(2.0);

        assertEquals(160, view(camera, 0.0).getPixelX());
        assertEquals(120, view(camera, 0.0).getPixelY());

        camera.setPosition(1.0E300, -1.0E300);
        camera.capture();

        assertEquals(Integer.MAX_VALUE, view(camera, 0.0).getPixelX());
        assertEquals(Integer.MIN_VALUE, view(camera, 0.0).getPixelY());

        final IllegalArgumentException alpha = assertThrows(IllegalArgumentException.class,
                                                            () -> view(camera, Double.NaN));

        assertEquals("Alpha must be in [0, 1]: NaN", alpha.getMessage());
    }

    /**
     * World to screen flips Y, screen to world is the inverse, and the round trip is exact for dyadic values.
     */
    @Test
    public void testConversions()
    {
        final Camera camera = create();
        camera.setPosition(9.5, 5.0);
        final CameraView view = new CameraView();
        final IllegalStateException early = assertThrows(IllegalStateException.class, view::getScale);
        assertEquals("Camera view not sampled", early.getMessage());
        view.sample(camera, 1.0);

        assertEquals(48.0, view.toScreenX(2.5), EXACT);
        assertEquals(160.0, view.toScreenY(2.5), EXACT);
        assertEquals(-0.5, view.toWorldX(0.0), EXACT);
        assertEquals(12.5, view.toWorldY(0.0), EXACT);

        camera.setPosition(10.0, 5.0);
        camera.getZoom().set(2.0);
        view.sample(camera, 1.0);

        assertEquals(10.75, view.toWorldX(view.toScreenX(10.75)), EXACT);
        assertEquals(-3.125, view.toWorldY(view.toScreenY(-3.125)), EXACT);

        camera.setPosition(1.7E308, 0.0);
        final IllegalArgumentException far = assertThrows(IllegalArgumentException.class,
                                                          () -> view.sample(camera, 1.0));

        assertEquals("View offset must be finite: Infinity, 0.0", far.getMessage());
        assertEquals(32.0, view.getScale(), EXACT);
    }

    /**
     * A rigid follow puts the center on the target at the end of the step; a removed target stops the follow and the
     * camera keeps its position.
     */
    @Test
    public void testFollow()
    {
        final double[] hero =
        {
            3.0, 4.0, 1.0
        };
        final Camera camera = create();
        camera.getFollow().setLookup((key, position) -> locate(hero, key, position));
        camera.getFollow().start(HERO);
        camera.capture();
        camera.update(1.0 / 60.0);

        assertEquals(3.0, camera.getX(), EXACT);
        assertEquals(4.0, camera.getY(), EXACT);
        assertTrue(camera.getFollow().isActive());

        hero[2] = 0.0;
        camera.update(1.0 / 60.0);

        assertFalse(camera.getFollow().isActive());
        assertEquals(CameraFollow.NO_TARGET, camera.getFollow().getKey());
        assertEquals(3.0, camera.getX(), EXACT);
        assertEquals("Follow key invalid: 0",
                     assertThrows(IllegalArgumentException.class, () -> camera.getFollow().start(0L)).getMessage());
    }

    /**
     * A time constant of 0.5 s and a still target at {@code (10, -4)}: at 30, 60 and 120 steps per second the center
     * after one second is {@code target * (1 - exp(-2))}; a snap distance of 5 m snaps to a target 30 m away.
     */
    @Test
    public void testSmoothing()
    {
        final double[] hero =
        {
            10.0, -4.0, 1.0
        };
        for (final int rate : new int[]
        {
            30, 60, 120
        })
        {
            final Camera camera = create();
            camera.getFollow().setLookup((key, position) -> locate(hero, key, position));
            camera.getFollow().setTimeConstant(0.5);
            camera.getFollow().start(HERO);
            for (int i = 0; i < rate; i++)
            {
                camera.capture();
                camera.update(1.0 / rate);
            }
            final double reached = -StrictMath.expm1(-2.0);

            assertEquals(10.0 * reached, camera.getX(), TOLERANCE);
            assertEquals(-4.0 * reached, camera.getY(), TOLERANCE);
        }

        final Camera camera = create();
        camera.getFollow().setLookup((key, position) -> locate(hero, key, position));
        camera.getFollow().setTimeConstant(1.0);
        camera.getFollow().setSnapDistance(5.0);
        camera.getFollow().start(HERO);
        hero[0] = 30.0;
        camera.update(1.0 / 60.0);

        assertEquals(30.0, camera.getX(), EXACT);
        final CameraView view = view(camera, 1.0);
        assertOffsets(camera, 0.0, view.getScale(), view.getOffsetX(), view.getOffsetY());
    }

    /**
     * The curves at 0.25, 0.5 and 0.75; a zoom from 1 to 3 over one second at 30, 60 and 120 steps per second is
     * still running one step before the end and exactly 3 on the last step, with the same zoom at half time.
     */
    @Test
    public void testZoomAnimation()
    {
        assertEquals(0.15625, Easing.SMOOTHSTEP.apply(0.25), EXACT);
        assertEquals(0.5, Easing.SMOOTHSTEP.apply(0.5), EXACT);
        assertEquals(0.5625, Easing.QUAD_IN.apply(0.75), EXACT);
        assertEquals(0.4375, Easing.QUAD_OUT.apply(0.25), EXACT);
        assertEquals(0.75, Easing.LINEAR.apply(0.75), EXACT);
        for (final Easing curve : Easing.values())
        {
            if (!curve.isMonotone())
            {
                continue;
            }
            for (final int rate : new int[]
            {
                30, 60, 120
            })
            {
                final Camera camera = create();
                camera.getZoom().animate(3.0, 1.0, curve);
                step(camera, rate / 2, 1.0 / rate);

                assertEquals(1.0 + 2.0 * curve.apply(0.5), camera.getZoom().getValue(), TOLERANCE);

                step(camera, rate / 2 - 1, 1.0 / rate);

                assertTrue(camera.getZoom().isRunning());

                step(camera, 1, 1.0 / rate);

                assertEquals(3.0, camera.getZoom().getValue(), EXACT);
                assertFalse(camera.getZoom().isRunning());
            }
        }

        final Camera camera = create();
        camera.setPosition(2.0, 3.0);
        camera.capture();
        camera.getZoom().animate(2.0, 1.0, Easing.LINEAR);
        camera.update(0.5);

        assertOffsets(camera, 0.5, 20.0, 120.0, 180.0);
    }

    /**
     * A zoom to 4 towards the anchor {@code (5, 2)} keeps it on the pixel {@code (240, 88)} in the frames of every
     * step and ends with the center at {@code (3.75, 1.5)}; while following, the anchor is ignored; a new request
     * replaces the running one from the current zoom.
     */
    @Test
    public void testZoomAnchor()
    {
        final Camera camera = create();
        camera.getZoom().animate(4.0, 0.5, Easing.SMOOTHSTEP, 5.0, 2.0);
        for (int i = 0; i < 30; i++)
        {
            step(camera, 1, 1.0 / 60.0);
            for (final double alpha : new double[]
            {
                0.0, 0.5, 1.0
            })
            {
                assertEquals(240.0, view(camera, alpha).toScreenX(5.0), TOLERANCE);
                assertEquals(88.0, view(camera, alpha).toScreenY(2.0), TOLERANCE);
            }
        }
        assertEquals(3.75, camera.getX(), TOLERANCE);
        assertEquals(1.5, camera.getY(), TOLERANCE);

        final double[] hero =
        {
            1.0, 1.0, 1.0
        };
        final Camera following = create();
        following.getFollow().setLookup((key, position) -> locate(hero, key, position));
        following.getFollow().start(HERO);
        following.getZoom().animate(4.0, 1.0, Easing.LINEAR, 10.0, 10.0);
        step(following, 30, 1.0 / 60.0);

        assertEquals(1.0, following.getX(), EXACT);
        assertEquals(1.0, following.getY(), EXACT);
        assertEquals(2.5, following.getZoom().getValue(), TOLERANCE);

        following.getZoom().animate(1.0, 0.5, Easing.LINEAR);
        step(following, 15, 1.0 / 60.0);

        assertEquals(1.75, following.getZoom().getValue(), TOLERANCE);
        final CameraZoom zoom = following.getZoom();
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> zoom.animate(2.0, 1.0, null));

        assertEquals("Zoom curve must not be null", error.getMessage());
    }

    /**
     * The reference shake, 0.5 m at 12 Hz for 0.5 s at 60 steps per second, gives the offsets of the JVM bit for bit
     * through the view of a camera on the origin, decays linearly and ends on step 30; a weaker shake is
     * ignored, a new seed applies at the next shake, picking ignores the shake, the position never changes.
     */
    @Test
    public void testShake()
    {
        final Camera camera = create();
        camera.getShake().start(0.5, 12.0, 0.5);
        for (int i = 0; i < SHAKE_X.length; i++)
        {
            // Without capture the frame at alpha 1 is the offset of the step.
            camera.update(1.0 / 60.0);
            final CameraView transform = view(camera, 1.0);

            assertEquals(160.0 - SHAKE_X[i] * 16.0, transform.getOffsetX(), EXACT);
            assertEquals(120.0 + SHAKE_Y[i] * 16.0, transform.getOffsetY(), EXACT);
            assertPicking(camera, 1.0, 16.0, 160.0, 120.0);
            assertEquals(0.0, camera.getX(), EXACT);
        }
        camera.getShake().start(0.01, 12.0, 0.5);

        assertEquals(0.5 / 30.0, camera.getShake().getAmplitude(), TOLERANCE);

        camera.update(1.0 / 60.0);

        assertFalse(camera.getShake().isRunning());
        assertOffsets(camera, 1.0, 16.0, 160.0, 120.0);

        camera.getShake().reseed(7);
        camera.getShake().start(1.0, 3.0, 1.0);
        for (int i = 0; i < 10; i++)
        {
            camera.update(1.0 / 60.0);
        }
        final CameraView seven = view(camera, 1.0);

        assertEquals(160.0 - 0.19490957260131836 * 16.0, seven.getOffsetX(), EXACT);
        assertEquals(120.0 + -0.6471805771191915 * 16.0, seven.getOffsetY(), EXACT);
        assertTrue(camera.getShake().isRunning());
        assertEquals(7, camera.getShake().getSeed());
        final CameraShake shake = camera.getShake();
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> shake.start(1.0, 0.0, 1.0));

        assertEquals("Shake frequency must be finite and positive: 0.0", error.getMessage());
    }

    /**
     * Runs update steps, each after a capture.
     *
     * @param camera The camera.
     * @param steps The number of steps.
     * @param stepSeconds The step, in seconds.
     */
    private static void step(Camera camera, int steps, double stepSeconds)
    {
        for (int i = 0; i < steps; i++)
        {
            camera.capture();
            camera.update(stepSeconds);
        }
    }

    /**
     * Bounds {@code (0, 0)} to {@code (100, 50)}: the clamp on the edges at zoom 2, the centering on bounds smaller
     * than the view, the clamp with the zoom of each step during an animation, the shake shown outside the bounds while
     * the position stays inside, and the refusal of unordered edges.
     */
    @Test
    public void testBounds()
    {
        final Camera camera = create();
        camera.getBounds().set(0.0, 0.0, 100.0, 50.0);
        camera.getZoom().set(2.0);
        camera.setPosition(-1000.0, 1000.0);
        camera.capture();
        camera.update(1.0 / 60.0);

        assertTrue(camera.getBounds().isSet());
        assertEquals(5.0, camera.getX(), EXACT);
        assertEquals(46.25, camera.getY(), EXACT);

        camera.getZoom().set(1.0);
        camera.getBounds().set(0.0, 0.0, 10.0, 5.0);
        camera.update(1.0 / 60.0);
        assertEquals(5.0, camera.getX(), EXACT);
        assertEquals(2.5, camera.getY(), EXACT);

        camera.getBounds().set(0.0, 0.0, 40.0, 30.0);
        camera.setPosition(0.0, 0.0);
        camera.update(1.0 / 60.0);
        camera.getZoom().animate(0.5, 0.5, Easing.LINEAR);
        while (camera.getZoom().isRunning())
        {
            camera.capture();
            camera.update(1.0 / 60.0);
            assertEquals(20.0 / camera.getZoom().getValue() * 0.5, camera.getX(), EXACT);
        }
        assertEquals(20.0, camera.getX(), EXACT);
        assertEquals(15.0, camera.getY(), EXACT);

        camera.getZoom().set(1.0);
        camera.setPosition(0.0, 0.0);
        camera.getShake().start(1.0, 10.0, 0.5);
        boolean outside = false;
        while (camera.getShake().isRunning())
        {
            camera.capture();
            camera.update(1.0 / 60.0);
            assertEquals(10.0, camera.getX(), EXACT);
            final CameraView shaken = view(camera, 1.0);
            outside |= shaken.getLeft() < 0.0 || shaken.getBottom() < 0.0;
        }
        assertTrue(outside);
        final CameraBounds bounds = camera.getBounds();
        assertEquals("Camera bounds not finite and ordered: 2.0, 0.0, 1.0, 1.0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> bounds.set(2.0, 0.0, 1.0, 1.0)).getMessage());
        camera.getBounds().clear();
        assertFalse(camera.getBounds().isSet());
    }

    /**
     * A dead zone of half the view width with a time constant of 0.25 s: the camera moves towards the zone edge at the
     * frame-rate independent rate; a follow offset is added before the zone; a snap ignores the zone.
     */
    @Test
    public void testDeadZoneAndOffset()
    {
        final double[] hero =
        {
            10.0, 0.0, 1.0
        };
        final Camera camera = create();
        final CameraFollow follow = camera.getFollow();
        follow.setLookup((key, position) -> locate(hero, key, position));
        follow.setDeadZone(0.5, 0.0);
        follow.setTimeConstant(0.25);
        follow.start(HERO);
        final double factor = -StrictMath.expm1(-1.0 / 60.0 / 0.25);

        camera.capture();
        camera.update(1.0 / 60.0);
        assertEquals(5.0 * factor, camera.getX(), EXACT);

        follow.setTimeConstant(0.0);
        follow.setOffset(2.0, -1.0);
        camera.update(1.0 / 60.0);
        assertEquals(7.0, camera.getX(), EXACT);
        assertEquals(-1.0, camera.getY(), EXACT);

        hero[0] = 8.0;
        camera.update(1.0 / 60.0);
        assertEquals(7.0, camera.getX(), EXACT);

        camera.snap();
        assertEquals(10.0, camera.getX(), EXACT);
        assertEquals("Dead zone outside [0, 1]: 1.5, 0.0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> follow.setDeadZone(1.5, 0.0)).getMessage());
    }

    /**
     * The framing centers on the box of two points at the zoom that shows it with its margin, from the lowest zoom to
     * the highest one, inside the bounds; the smoothing is its closed form at 30, 60 and 120 steps per second; a follow
     * stops it; a refused point has its message.
     */
    @Test
    public void testFraming()
    {
        final Camera camera = create();
        final CameraFraming framing = camera.getFraming();
        framing.setMargin(2.0, 1.0);
        framing.add(-10.0, 1.0);
        framing.add(26.0, 3.0);
        framing.start();
        camera.update(1.0 / 60.0);
        assertEquals(8.0, camera.getX(), TOLERANCE);
        assertEquals(2.0, camera.getY(), TOLERANCE);
        assertEquals(0.5, camera.getZoom().getValue(), TOLERANCE);

        framing.clear();
        framing.add(7.0, 0.0);
        framing.add(9.0, 0.0);
        camera.getBounds().set(0.0, -7.5, 100.0, 50.0);
        camera.update(1.0 / 60.0);
        assertEquals(10.0, camera.getX(), TOLERANCE);
        assertEquals(1.0, camera.getZoom().getValue(), TOLERANCE);

        for (final int rate : new int[]
        {
            30, 60, 120
        })
        {
            final Camera smooth = create();
            smooth.getFraming().setCenterTimeConstant(0.5);
            smooth.getFraming().setZoomTimeConstant(0.25);
            smooth.getFraming().add(-10.0, 0.0);
            smooth.getFraming().add(30.0, 0.0);
            smooth.getFraming().start();
            for (int i = 0; i < rate / 2; i++)
            {
                smooth.capture();
                smooth.update(1.0 / rate);
            }
            assertEquals(10.0 * -StrictMath.expm1(-1.0), smooth.getX(), TOLERANCE);
            assertEquals(0.5 + 0.5 * StrictMath.exp(-2.0), smooth.getZoom().getValue(), TOLERANCE);
        }

        camera.getFollow().setTarget(20.0, 0.0);
        assertFalse(framing.isActive());
        assertEquals("Framing point must be finite: NaN, 0.0",
                     assertThrows(IllegalArgumentException.class,
                                  () -> framing.add(Double.NaN, 0.0)).getMessage());
    }

    /**
     * The lookup of the follow tests: the object {@link #HERO} at {@code (hero[0], hero[1])} while {@code hero[2]} is
     * not {@code 0}.
     *
     * @param hero The position and the presence of the object.
     * @param key The looked-up key.
     * @param position The position written.
     * @return {@code true} if the object is present.
     */
    private static boolean locate(double[] hero, long key, double[] position)
    {
        final boolean found = key == HERO && Double.compare(hero[2], 0.0) != 0;
        if (found)
        {
            position[0] = hero[0];
            position[1] = hero[1];
        }
        return found;
    }
}
