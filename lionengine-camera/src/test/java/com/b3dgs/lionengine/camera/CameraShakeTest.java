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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.camera.CameraSamples.Area;
import com.b3dgs.lionengine.camera.CameraSamples.Transform;

/**
 * Test the shake of {@link Camera} and its noise: the hash, lattice and noise reference values of the default seed
 * (bit-exact), the offsets of a reference shake, the linear decay to zero at the duration at several step rates, the
 * strongest shake winning, the reseed at the next shake, the logical position unchanged, the offset interpolated with
 * {@code alpha}, picking with and without the shake, and every refusal (REQ-CAM-006, REQ-CAM-007, REQ-CAM-008,
 * REQ-CAM-009, ADR-0029, ADR-0034, ADR-0094).
 *
 * <p>
 * The reference values were computed by an independent implementation of the formulas of ADR-0034; the Android device
 * test {@code CameraTest} checks the same offsets on the Android emulator.
 * </p>
 */
final class CameraShakeTest
{
    /** Step at 60 steps per second, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Amplitude of the reference shake, in meters. */
    private static final double AMPLITUDE = 0.5;
    /** Frequency of the reference shake, in Hz. */
    private static final double FREQUENCY = 12.0;
    /** Duration of the reference shake, in seconds: 30 steps at 60 steps per second. */
    private static final double DURATION = 0.5;
    /** Scale of the camera of the tests, in pixels per meter. */
    private static final double SCALE = 16.0;
    /** Tolerance of the screen values, in pixels. */
    private static final double PIXEL_TOLERANCE = 1.0E-9;
    /** Horizontal offsets of the reference shake after steps 1 to 29, in meters, default seed (bit-exact). */
    private static final double[] REFERENCE_X =
    {
        0.2167543907960256, 0.27646026611328123, 0.3439028084278107, 0.39354724884033204, 0.403569241364797,
        0.3875776290893555, 0.37177402973175044, 0.3560043811798096, 0.3401377916336059, 0.3240667978922526,
        0.25619390805562336, 0.125969660282135, -0.012618025143941242, -0.11564499537150065, -0.14922085404396057,
        -0.1189990520477295, -0.06560215950012208, -0.01109309196472168, 0.02782108982404073, 0.03977739810943604,
        0.033173972368240365, 0.02392180760701498, 0.015118753910064701, 0.008784306049346921, 0.00586112340291341,
        0.010420314470926919, 0.01806683540344238, 0.02020142873128255, 0.013517912228902178
    };
    /** Vertical offsets of the reference shake after steps 1 to 29, in meters, default seed (bit-exact). */
    private static final double[] REFERENCE_Y =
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
    CameraShakeTest()
    {
        super();
    }

    /**
     * Creates the camera of the tests, 320 by 240 pixels for 20 m, at 16 pixels per meter, centered on the origin.
     *
     * @return The camera.
     */
    private static Camera create()
    {
        return new Camera(320, 240, 20.0);
    }

    /**
     * Runs update steps, each after a capture.
     *
     * @param camera The camera.
     * @param steps The number of steps.
     * @param stepSeconds The step, in seconds.
     */
    private static void run(Camera camera, int steps, double stepSeconds)
    {
        for (int i = 0; i < steps; i++)
        {
            camera.capture();
            camera.update(stepSeconds);
        }
    }

    /**
     * Asserts that a shake request is refused with a message and that the camera is unchanged.
     *
     * @param camera The camera.
     * @param call The call.
     * @param message The expected message.
     */
    private static void assertRefused(Camera camera, Runnable call, String message)
    {
        final boolean shaking = camera.getShake().isRunning();
        final double amplitude = camera.getShake().getAmplitude();
        final Transform transform = CameraSamples.transform(camera, 0.5);

        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, call::run);

        assertEquals(message, error.getMessage());
        assertEquals(shaking, camera.getShake().isRunning());
        assertEquals(amplitude, camera.getShake().getAmplitude());
        assertEquals(transform, CameraSamples.transform(camera, 0.5));
    }

    /**
     * The MurmurHash3 finalizer gives its reference values: {@code 0} for {@code 0}, {@code 0x514E28B7} for
     * {@code 1}.
     */
    @Test
    void testFmix32()
    {
        assertEquals(0, CameraShake.fmix32(0));
        assertEquals(0x514E28B7, CameraShake.fmix32(1));
        assertEquals(0x31AD192A, CameraShake.fmix32(CameraShake.DEFAULT_SEED));
    }

    /**
     * The lattice values of the default seed are the signed 24 high bits of the hash, per axis.
     */
    @Test
    void testLatticeReference()
    {
        final int seed = CameraShake.DEFAULT_SEED;
        final int[] x =
        {
            3_255_577, 8_124_922, 8_155_408, -5_007_021
        };
        final int[] y =
        {
            6_525_536, 8_235_220, -3_091_236, 1_537_259
        };
        for (int i = 0; i < x.length; i++)
        {
            assertEquals(x[i], CameraShake.lattice(seed, CameraShake.AXIS_X, i));
            assertEquals(y[i], CameraShake.lattice(seed, CameraShake.AXIS_Y, i));
        }
        assertEquals(CameraShake.fmix32(seed) >> 8, CameraShake.lattice(seed, CameraShake.AXIS_X, 0));
    }

    /**
     * The noise of the default seed at fixed-point coordinates: the lattice value at a whole coordinate, the smoothstep
     * weight between two, and a far coordinate.
     */
    @Test
    void testNoiseReference()
    {
        final int seed = CameraShake.DEFAULT_SEED;

        assertEquals(3_255_577, CameraShake.noise(seed, CameraShake.AXIS_X, 0L));
        assertEquals(6_525_536, CameraShake.noise(seed, CameraShake.AXIS_Y, 0L));
        assertEquals(5_690_249, CameraShake.noise(seed, CameraShake.AXIS_X, 0x8000L));
        assertEquals(7_380_378, CameraShake.noise(seed, CameraShake.AXIS_Y, 0x8000L));
        assertEquals(8_124_922, CameraShake.noise(seed, CameraShake.AXIS_X, 0x1_0000L));
        assertEquals(8_140_165, CameraShake.noise(seed, CameraShake.AXIS_X, 0x1_8000L));
        assertEquals(2_571_992, CameraShake.noise(seed, CameraShake.AXIS_Y, 0x1_8000L));
        assertEquals(-2_950_392, CameraShake.noise(seed, CameraShake.AXIS_X, 0x2_C000L));
        assertEquals(814_056, CameraShake.noise(seed, CameraShake.AXIS_Y, 0x2_C000L));
        assertEquals(-7_214_520, CameraShake.noise(seed, CameraShake.AXIS_X, 0x123_4567L));
        assertEquals(925_015, CameraShake.noise(seed, CameraShake.AXIS_Y, 0x123_4567L));
        assertEquals(4_933_729, CameraShake.noise(7, CameraShake.AXIS_X, 0x1_8000L));
        assertEquals(-1_574_606, CameraShake.noise(7, CameraShake.AXIS_Y, 0x1_8000L));
    }

    /**
     * The noise stays between the two lattice values around each coordinate, so in [-2^23, 2^23), and is continuous:
     * it reaches the next lattice value at the next whole coordinate.
     */
    @Test
    void testNoiseRange()
    {
        final int seed = CameraShake.DEFAULT_SEED;
        for (long coordinate = 0L; coordinate < 0x40_0000L; coordinate += 0x123L)
        {
            for (int axis = CameraShake.AXIS_X; axis <= CameraShake.AXIS_Y; axis++)
            {
                final int index = (int) (coordinate >> 16);
                final int first = CameraShake.lattice(seed, axis, index);
                final int second = CameraShake.lattice(seed, axis, index + 1);
                final int value = CameraShake.noise(seed, axis, coordinate);
                final long at = coordinate;

                assertTrue(value >= Math.min(first, second) && value <= Math.max(first, second), () -> "At " + at);
                assertTrue(value >= -(1 << 23) && value < 1 << 23, () -> "At " + at);
                assertEquals(second, CameraShake.noise(seed, axis, (index + 1L) << 16));
            }
        }
    }

    /**
     * The reference shake, 0.5 m at 12 Hz for 0.5 s, gives its reference offsets bit for bit at each of its 29 steps
     * at 60 steps per second, through the view transform of a camera on the origin, and its amplitude decays linearly;
     * on step 30 it ends with no offset.
     */
    @Test
    void testReferenceOffsets()
    {
        final Camera camera = create();
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);

        assertTrue(camera.getShake().isRunning());
        assertEquals(AMPLITUDE, camera.getShake().getAmplitude());
        assertEquals(new Transform(SCALE, 160.0, 120.0), CameraSamples.transform(camera, 1.0));

        for (int step = 1; step < 30; step++)
        {
            // Without capture the step start keeps no offset, so the frame at alpha 1 is the offset of the step.
            camera.update(STEP);
            final Transform transform = CameraSamples.transform(camera, 1.0);
            final int index = step - 1;

            assertEquals(160.0 - REFERENCE_X[index] * SCALE, transform.offsetX(), () -> "Step " + index);
            assertEquals(120.0 + REFERENCE_Y[index] * SCALE, transform.offsetY(), () -> "Step " + index);
            assertEquals(AMPLITUDE * (1.0 - step * STEP / DURATION), camera.getShake().getAmplitude());
            assertTrue(camera.getShake().isRunning());
        }
        camera.update(STEP);

        assertFalse(camera.getShake().isRunning());
        assertEquals(0.0, camera.getShake().getAmplitude());
        assertEquals(new Transform(SCALE, 160.0, 120.0), CameraSamples.transform(camera, 1.0));
    }

    /**
     * The package-private shake gives the reference offsets exactly, and the same offsets for the same seed.
     */
    @Test
    void testShakeOffsetsExact()
    {
        final CameraShake shake = new CameraShake();
        shake.start(AMPLITUDE, FREQUENCY, DURATION);
        for (int i = 0; i < REFERENCE_X.length; i++)
        {
            shake.update(STEP);

            assertEquals(REFERENCE_X[i], shake.getOffsetX(1.0));
            assertEquals(REFERENCE_Y[i], shake.getOffsetY(1.0));
        }
    }

    /**
     * A shake of half a second ends on the step that reaches its duration at 30, 60 and 120 steps per second: the
     * amplitude decays to zero there and the view is the one of the camera without shake.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testDecayToZeroAtDuration(int rate)
    {
        final Camera camera = create();
        camera.setPosition(3.0, -2.0);
        final Camera still = create();
        still.setPosition(3.0, -2.0);
        still.capture();
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        final int steps = rate / 2;

        run(camera, steps - 1, 1.0 / rate);

        assertTrue(camera.getShake().isRunning());
        assertEquals(AMPLITUDE / steps, camera.getShake().getAmplitude(), 1.0E-12);
        assertNotEquals(CameraSamples.transform(still, 1.0), CameraSamples.transform(camera, 1.0));

        run(camera, 1, 1.0 / rate);

        assertFalse(camera.getShake().isRunning());
        assertEquals(0.0, camera.getShake().getAmplitude());
        assertEquals(CameraSamples.transform(still, 1.0), CameraSamples.transform(camera, 1.0));
        assertEquals(CameraSamples.area(still, 1.0), CameraSamples.area(camera, 1.0));
        assertEquals(CameraSamples.view(still, 1.0).getPixelX(), CameraSamples.view(camera, 1.0).getPixelX());
        assertEquals(CameraSamples.view(still, 1.0).getPixelY(), CameraSamples.view(camera, 1.0).getPixelY());

        run(camera, 1, 1.0 / rate);

        assertEquals(CameraSamples.transform(still, 0.0), CameraSamples.transform(camera, 0.0));
    }

    /**
     * The strongest shake wins: while a shake of 0.5 m has decayed to 0.25 m, a shake of 0.2 m is ignored and the
     * running one goes on unchanged; one of 0.25 m, as strong as the current amplitude, replaces it and starts over;
     * and a stronger one replaces that.
     */
    @Test
    void testStrongestWins()
    {
        final Camera camera = create();
        final Camera reference = create();
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        reference.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        run(camera, 15, STEP);
        run(reference, 15, STEP);

        assertEquals(0.25, camera.getShake().getAmplitude(), 1.0E-15);

        camera.getShake().start(0.2, 30.0, 2.0);
        run(camera, 5, STEP);
        run(reference, 5, STEP);

        assertEquals(CameraSamples.transform(reference, 0.5), CameraSamples.transform(camera, 0.5));
        assertEquals(reference.getShake().getAmplitude(), camera.getShake().getAmplitude());

        final double current = camera.getShake().getAmplitude();
        camera.getShake().start(current, FREQUENCY, DURATION);

        assertEquals(current, camera.getShake().getAmplitude());

        run(camera, 29, STEP);

        assertTrue(camera.getShake().isRunning());

        camera.getShake().start(1.0, FREQUENCY, DURATION);

        assertEquals(1.0, camera.getShake().getAmplitude());

        run(camera, 30, STEP);

        assertFalse(camera.getShake().isRunning());
    }

    /**
     * A new seed takes effect at the next shake: the running shake keeps its offsets; the next one follows the noise of
     * the new seed; two cameras with the same seed shake the same way, and different seeds differently.
     */
    @Test
    void testReseedAtNextShake()
    {
        final Camera camera = create();
        final Camera reference = create();

        assertEquals(CameraShake.DEFAULT_SEED, camera.getShake().getSeed());

        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        reference.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        run(camera, 3, STEP);
        run(reference, 3, STEP);
        camera.getShake().reseed(7);
        run(camera, 3, STEP);
        run(reference, 3, STEP);

        assertEquals(7, camera.getShake().getSeed());
        assertEquals(CameraSamples.transform(reference, 0.5), CameraSamples.transform(camera, 0.5));

        run(camera, 30, STEP);
        run(reference, 30, STEP);
        final Camera seven = create();
        seven.getShake().reseed(7);
        camera.getShake().start(1.0, 3.0, 1.0);
        seven.getShake().start(1.0, 3.0, 1.0);
        reference.getShake().start(1.0, 3.0, 1.0);
        for (int i = 0; i < 10; i++)
        {
            camera.update(STEP);
            seven.update(STEP);
            reference.update(STEP);
        }
        final Transform transform = CameraSamples.transform(camera, 1.0);

        // Coordinate 10 / 60 * 3 * 2^16 = 0x8000, decay 5 / 6: offsets of seed 7 (bit-exact).
        assertEquals(160.0 - 0.19490957260131836 * SCALE, transform.offsetX());
        assertEquals(120.0 + -0.6471805771191915 * SCALE, transform.offsetY());
        assertEquals(CameraSamples.transform(seven, 1.0), transform);
        assertNotEquals(CameraSamples.transform(reference, 1.0), transform);
    }

    /**
     * The shake never changes the logical position, nor the scale of the step, while following and zooming.
     */
    @Test
    void testLogicalPositionUnchanged()
    {
        final FakeFollowLookup lookup = new FakeFollowLookup();
        lookup.place(1L, 4.0, 2.0);
        final Camera camera = create();
        final Camera still = create();
        camera.getFollow().setLookup(lookup);
        still.getFollow().setLookup(lookup);
        camera.getFollow().start(1L);
        still.getFollow().start(1L);
        camera.getZoom().animate(2.0, 0.25);
        still.getZoom().animate(2.0, 0.25);
        camera.getShake().start(1.0, 20.0, 0.5);
        for (int i = 0; i < 40; i++)
        {
            lookup.place(1L, 4.0 + i / 8.0, 2.0 - i / 16.0);
            run(camera, 1, STEP);
            run(still, 1, STEP);

            assertEquals(still.getX(), camera.getX());
            assertEquals(still.getY(), camera.getY());
            assertEquals(still.getZoom().getValue(), camera.getZoom().getValue());
            assertEquals(still.getPixelsPerMeter(), camera.getPixelsPerMeter());
        }
    }

    /**
     * The frames show the offset interpolated with {@code alpha} between the step start and the current step, and
     * the offsets of picking are those of the center without it.
     */
    @Test
    void testOffsetInterpolated()
    {
        final Camera camera = create();
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        run(camera, 5, STEP);

        for (final double alpha : new double[]
        {
            0.0, 0.25, 0.5, 0.75, 1.0
        })
        {
            final double x = REFERENCE_X[3] + (REFERENCE_X[4] - REFERENCE_X[3]) * alpha;
            final double y = REFERENCE_Y[3] + (REFERENCE_Y[4] - REFERENCE_Y[3]) * alpha;
            final Transform transform = CameraSamples.transform(camera, alpha);

            assertEquals(160.0 - x * SCALE, transform.offsetX(), PIXEL_TOLERANCE);
            assertEquals(120.0 + y * SCALE, transform.offsetY(), PIXEL_TOLERANCE);
            assertEquals(new Transform(SCALE, 160.0, 120.0), CameraSamples.picking(camera, alpha));
        }
    }

    /**
     * The view rectangle and the pixel rectangle of the tile map include the shake, as the view transform does.
     */
    @Test
    void testFrameReadsIncludeShake()
    {
        final Camera camera = create();
        camera.setPosition(10.0, 5.0);
        camera.capture();
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        run(camera, 5, STEP);
        final double x = 10.0 + REFERENCE_X[4];
        final double y = 5.0 + REFERENCE_Y[4];

        final Area rectangle = CameraSamples.area(camera, 1.0);

        assertEquals(x - 10.0, rectangle.x(), 1.0E-12);
        assertEquals(y - 7.5, rectangle.y(), 1.0E-12);
        assertEquals(20.0, rectangle.width());
        assertEquals(15.0, rectangle.height());
        assertEquals((int) Math.floor(x * SCALE - 160.0), CameraSamples.view(camera, 1.0).getPixelX());
        assertEquals((int) Math.floor(y * SCALE - 120.0), CameraSamples.view(camera, 1.0).getPixelY());
        // Unshaken, the pixel rectangle starts at (0, -40); the shake moves it by (6.46, 6.54) pixels.
        assertEquals(6, CameraSamples.view(camera, 1.0).getPixelX());
        assertEquals(-34, CameraSamples.view(camera, 1.0).getPixelY());
        assertEquals(0, CameraSamples.view(camera, 1.0).getPixelX() - (int) Math.floor(REFERENCE_X[4] * SCALE));
    }

    /**
     * Picking ignores the shake: its offsets are those of the same camera unshaken, so the screen point of a world
     * point drawn with the shake picks back the world point moved by the shake offset, while the conversion that
     * includes the shake gives it back exactly.
     */
    @Test
    void testPickingWithAndWithoutShake()
    {
        final Camera camera = create();
        final Camera still = create();
        camera.setPosition(10.0, 5.0);
        still.setPosition(10.0, 5.0);
        camera.getZoom().animate(2.0, 0.0);
        still.getZoom().animate(2.0, 0.0);
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        run(camera, 5, STEP);
        run(still, 5, STEP);

        final CameraView view = CameraSamples.view(camera, 1.0);
        final double screenX = view.toScreenX(12.0);
        final double screenY = view.toScreenY(1.5);

        assertEquals(CameraSamples.transform(still, 1.0), CameraSamples.picking(camera, 1.0));
        assertNotEquals(CameraSamples.transform(camera, 1.0), CameraSamples.picking(camera, 1.0));
        assertEquals(12.0, view.toWorldX(screenX), 1.0E-12);
        assertEquals(1.5, view.toWorldY(screenY), 1.0E-12);
        assertEquals(12.0 - REFERENCE_X[4], view.toPickingX(screenX), 1.0E-12);
        assertEquals(1.5 - REFERENCE_Y[4], view.toPickingY(screenY), 1.0E-12);
    }

    /**
     * Without a shake, the offsets with and without the shake are the same, at every {@code alpha}.
     */
    @Test
    void testNoShakeSameTransforms()
    {
        final Camera camera = create();
        camera.setPosition(1.0, 2.0);
        camera.capture();
        camera.translate(1.0, -1.0);

        assertFalse(camera.getShake().isRunning());
        assertEquals(0.0, camera.getShake().getAmplitude());
        for (final double alpha : new double[]
        {
            0.0, 0.5, 1.0
        })
        {
            assertEquals(CameraSamples.picking(camera, alpha), CameraSamples.transform(camera, alpha));
        }
    }

    /**
     * Every invalid shake is refused with a message, the camera and its running shake unchanged; an invalid
     * {@code alpha} is refused.
     */
    @Test
    void testRefusals()
    {
        final Camera camera = create();
        camera.getShake().start(AMPLITUDE, FREQUENCY, DURATION);
        run(camera, 2, STEP);

        assertRefused(camera,
                      () -> camera.getShake().start(0.0, 1.0, 1.0),
                      "Shake amplitude must be finite and positive: 0.0");
        assertRefused(camera,
                      () -> camera.getShake().start(-1.0, 1.0, 1.0),
                      "Shake amplitude must be finite and positive: -1.0");
        assertRefused(camera,
                      () -> camera.getShake().start(Double.NaN, 1.0, 1.0),
                      "Shake amplitude must be finite and positive: NaN");
        assertRefused(camera,
                      () -> camera.getShake().start(Double.POSITIVE_INFINITY, 1.0, 1.0),
                      "Shake amplitude must be finite and positive: Infinity");
        assertRefused(camera,
                      () -> camera.getShake().start(1.0, 0.0, 1.0),
                      "Shake frequency must be finite and positive: 0.0");
        assertRefused(camera,
                      () -> camera.getShake().start(1.0, Double.NaN, 1.0),
                      "Shake frequency must be finite and positive: NaN");
        assertRefused(camera,
                      () -> camera.getShake().start(1.0, 1.0, 0.0),
                      "Shake duration must be finite and positive: 0.0");
        assertRefused(camera,
                      () -> camera.getShake().start(1.0, 1.0, Double.POSITIVE_INFINITY),
                      "Shake duration must be finite and positive: Infinity");
        assertRefused(camera, () -> CameraSamples.picking(camera, 1.5), "Alpha must be in [0, 1]: 1.5");
    }
}
