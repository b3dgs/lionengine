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
package com.b3dgs.lionengine.examples.depth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthCorridorExample}: at every frame of the walk, the feet of the pillars of each side on one
 * screen line through the vanishing point and one ratio of their distance from that point to their drawn height; the
 * order far to near; the walk in two legs and its fades; the keys and the values drawn; no allocation per frame
 * (REQ-DEPTH-002, REQ-DEPTH-004, REQ-DOC-001, ADR-0250, ADR-0254).
 */
final class DepthCorridorExampleTest
{
    /** The step of the loop, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps in a second. */
    private static final int SECOND = 60;
    /** Half the height of the pillar image, from its pivot to its foot, in pixels. */
    private static final double HALF_PILLAR = 24.0;
    /** Height of the pillar image, in pixels. */
    private static final double PILLAR_HEIGHT = 48.0;
    /** Pixels per meter at the reference depth. */
    private static final double PIXELS = 16.0;
    /** Largest distance of a foot from the line of its side, in pixels: the rounding of a {@code float}. */
    private static final double ON_LINE = 0.01;
    /** Largest difference of the ratio of a side, in pixels of distance: one logical pixel. */
    private static final double ONE_PIXEL = 1.0;
    /** Tolerance of a value moved by steps. */
    private static final double TOLERANCE = 1.0e-9;
    /** Bytes a round of frames may allocate: the noise of the measure. */
    private static final long ALLOCATION_TOLERANCE = 512L;

    /** The backend that records the textures. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The input state. */
    private final InputState input = new InputState(DepthKeys.createBindings());
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(DepthCorridorExample.WIDTH,
                                                             DepthCorridorExample.HEIGHT,
                                                             256);
    /** The font. */
    private DepthFont font;
    /** The pillar image, for its texture. */
    private Image pillar;
    /** The example. */
    private DepthCorridorExample example;
    /** Number of pillar commands of the left side in the last frame checked. */
    private int left;
    /** Number of pillar commands of the right side in the last frame checked. */
    private int right;
    /** Number checked, so that the frames are used. */
    private long sink;

    /**
     * Creates the test.
     */
    DepthCorridorExampleTest()
    {
        super();
    }

    /**
     * Creates the example over the packaged images and the font of the launchers.
     */
    @BeforeEach
    void prepare()
    {
        final ImageCache cache = DepthArt.createCache(backend);
        font = DepthFont.load(backend);
        pillar = cache.load(DepthArt.PILLAR);
        example = new DepthCorridorExample(cache, backend, font.font());
    }

    /**
     * Releases the example, the image and the font.
     */
    @AfterEach
    void release()
    {
        example.close();
        pillar.release();
        font.release();
    }

    /**
     * Runs steps with the keys as they are.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            input.advance();
            example.update(input, STEP);
        }
    }

    /**
     * Draws a frame into cleared commands.
     *
     * @param alpha The interpolation factor.
     */
    private void render(double alpha)
    {
        commands.clear();
        example.render(commands, alpha);
    }

    /**
     * Checks the pillars of a frame from its commands: on each side, every foot on the line from the vanishing point
     * through the foot the model gives, and the same ratio of the distance from the vanishing point to the drawn
     * height; and each pillar at least as large as the one drawn before it.
     */
    private void checkPillars()
    {
        final Projection projection = example.getProjection();
        final double vanishingX = projection.getVanishingX();
        final double vanishingY = projection.getVanishingY();
        final double lineX = example.getHalfWidth() * PIXELS;
        final double lineY = example.getCameraHeight() * PIXELS;
        final double length = Math.hypot(lineX, lineY);
        final double ratio = length / PILLAR_HEIGHT;
        left = 0;
        right = 0;
        float previous = 0.0F;
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            if (command.getTexture() == pillar.getTexture())
            {
                final double footX = command.getX() - vanishingX;
                final double footY = command.getY() + HALF_PILLAR * command.getScaleY() - vanishingY;
                final double side = Math.signum(footX);
                final double offLine = Math.abs(footX * lineY - footY * side * lineX) / length;
                final double height = PILLAR_HEIGHT * command.getScaleY();
                final double distance = Math.hypot(footX, footY);

                assertTrue(offLine < ON_LINE, () -> "Foot off its line by " + offLine);
                assertTrue(Math.abs(distance - ratio * height) < ONE_PIXEL, () -> "Ratio off by " + distance);
                commands.read(rank, command);
                assertTrue(command.getScaleY() >= previous, "A nearer pillar is drawn before a farther one");
                assertEquals(command.getScaleX(), command.getScaleY());

                previous = command.getScaleY();
                if (side < 0.0)
                {
                    left++;
                }
                else
                {
                    right++;
                }
            }
        }
        sink += left + right;
    }

    /**
     * At the entrance, the camera on the axis at 1.5 m: the door and the 24 pillars are drawn, twelve on each side.
     * The first pillar, at {@code (-3, 0, 8)}, has the scale {@code 20 / 8 = 2.5}: its pivot at
     * {@code 160 - 3 * 2.5 * 16 = 40}, its foot at {@code 90 + 1.5 * 2.5 * 16 = 150}. The door, at 104 m, has the scale
     * {@code 20 / 104}, its foot at {@code 90 + 1.5 * 16 * 20 / 104}.
     */
    @Test
    void testEntrance()
    {
        render(0.0);
        checkPillars();

        assertEquals(DepthCorridorExample.PILLARS + 1, example.getScene().getDrawn());
        assertEquals(DepthCorridorExample.PILLARS / 2, left);
        assertEquals(DepthCorridorExample.PILLARS / 2, right);


        final RenderCommand command = new RenderCommand();
        commands.read(2 + DepthCorridorExample.PILLARS, command);
        assertEquals(pillar.getTexture(), command.getTexture());
        assertEquals(2.5F, command.getScaleY());
        assertEquals(40.0F, command.getX());
        assertEquals(150.0F, command.getY() + 24.0F * 2.5F);

        final float doorScale = 20.0F / 104.0F;

        commands.read(2, command);
        assertEquals(DepthCorridorExample.SCENE_LAYER, command.getLayer());
        assertEquals(doorScale, command.getScaleY(), 1.0e-6F);
        assertEquals(160.0F, command.getX());
        assertEquals(90.0F + 1.5F * 16.0F * doorScale, command.getY() + 32.0F * doorScale, 1.0e-4F);
        commands.read(0, command);
        assertEquals(DepthCorridorExample.BACKGROUND_LAYER, command.getLayer());
    }

    /**
     * Through the whole walk and the start of the next one, at every step and between two steps: the pillars of each
     * side stand on their line and keep their ratio, whatever the depth of the camera; the pillars the camera passed
     * are no longer drawn (at the end of the walk the last ones are behind it or outside the frame), and all of them
     * are again after the walk started again.
     */
    @Test
    void testPillarsAtEveryFrame()
    {
        final int steps = (int) ((DepthCorridorExample.LEG_SECONDS * 2.0 + DepthCorridorExample.FADE_SECONDS * 2.0)
                                 * SECOND);
        int fewest = DepthCorridorExample.PILLARS;
        for (int i = 0; i < steps; i++)
        {
            run(1);
            render(0.5);
            checkPillars();
            render(1.0);
            checkPillars();
            fewest = Math.min(fewest, left + right);
        }

        assertEquals(0, fewest);
        assertEquals(DepthCorridorExample.PILLARS, left + right);
        assertTrue(sink > 0L);
    }

    /**
     * Runs steps until the fade reaches an opacity, within two seconds.
     *
     * @param opacity The opacity to reach.
     * @return The number of steps run.
     */
    private int runUntilFade(double opacity)
    {
        int steps = 0;
        while (Double.compare(example.getFade(), opacity) != 0 && steps < 2 * SECOND)
        {
            run(1);
            steps++;
        }
        return steps;
    }

    /**
     * The walk: the picture fades from black in a second; the camera is at the middle stop after the first leg and
     * 8 m before the door after the second, where the door is 2.5 times its size; then the picture fades to black in
     * a second, and at the step that ends the fade the camera is back at the entrance, the picture fading from black
     * again.
     */
    @Test
    void testWalkAndFades()
    {
        assertEquals(0.0, example.getCameraZ(1.0));
        assertEquals(1.0, example.getFade());

        run(SECOND / 2);

        assertEquals(0.5, example.getFade(), TOLERANCE);
        assertTrue(example.getCameraZ(1.0) > 0.0);
        assertTrue(example.getCameraZ(0.0) < example.getCameraZ(0.5));
        assertTrue(example.getCameraZ(0.5) < example.getCameraZ(1.0));

        run(SECOND / 2);

        assertEquals(0.0, example.getFade(), TOLERANCE);

        run(5 * SECOND);

        assertEquals(DepthCorridorExample.LAST_STOP / 2.0, example.getCameraZ(1.0), 1.0e-6);

        run(3 * SECOND);

        assertEquals(DepthCorridorExample.LAST_STOP * 0.75, example.getCameraZ(1.0), 1.0e-6);
        assertEquals(0.0, example.getFade());

        run(3 * SECOND);
        render(1.0);

        assertEquals(DepthCorridorExample.LAST_STOP, example.getCameraZ(1.0), 1.0e-6);
        final RenderCommand command = new RenderCommand();
        commands.read(2, command);
        assertEquals(2.5F, command.getScaleY(), 1.0e-5F);

        run(SECOND / 2);

        assertTrue(example.getFade() > 0.4 && example.getFade() < 0.6, () -> "Fade: " + example.getFade());
        assertEquals(DepthCorridorExample.LAST_STOP, example.getCameraZ(1.0));

        final int toBlack = runUntilFade(1.0);

        assertTrue(toBlack >= SECOND / 2 && toBlack <= SECOND / 2 + 2, () -> "Steps to black: " + toBlack);
        assertEquals(0.0, example.getCameraZ(0.0));
        assertEquals(0.0, example.getCameraZ(1.0));
        assertEquals(1.0, example.getFade());

        final int toClear = runUntilFade(0.0);

        assertTrue(toClear >= SECOND && toClear <= SECOND + 1, () -> "Steps to clear: " + toClear);
        assertTrue(example.getCameraZ(1.0) > 0.0);
    }

    /**
     * The fade is drawn over the scene and under the values while it is not clear, and not at all once it is.
     */
    @Test
    void testFadeCommand()
    {
        render(1.0);
        int fades = 0;
        int texts = 0;
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            if (command.getLayer() == DepthCorridorExample.FADE_LAYER)
            {
                fades++;
                assertEquals(1.0F, command.getAlpha());
                assertEquals(DepthCorridorExample.WIDTH, command.getScaleX());
                assertEquals(DepthCorridorExample.HEIGHT, command.getScaleY());
            }
            else if (command.getLayer() == DepthCorridorExample.TEXT_LAYER)
            {
                texts++;
            }
        }

        assertEquals(1, fades);
        assertTrue(texts > 30);

        run(SECOND);
        render(1.0);
        final int last = commands.size();

        for (int rank = 0; rank < last; rank++)
        {
            commands.read(rank, command);
            assertNotEquals(DepthCorridorExample.FADE_LAYER, command.getLayer());
        }
    }

    /**
     * The keys change the three values while the camera walks, at 2 m and 10 m per second, and the text follows:
     * the left arrow narrows the corridor, whose pillars move in the world; page down lowers the camera; the up arrow
     * moves the reference depth away, and every scale grows with it.
     */
    @Test
    void testKeys()
    {
        assertEquals("REFERENCE DEPTH 20.0 M   HEIGHT 1.5 M   HALF-WIDTH 3.0 M", example.getText());

        input.press(Key.LEFT);
        run(SECOND / 2);
        input.release(Key.LEFT);

        assertEquals(2.0, example.getHalfWidth(), TOLERANCE);

        input.press(Key.PAGE_DOWN);
        run(SECOND / 4);
        input.release(Key.PAGE_DOWN);

        assertEquals(1.0, example.getCameraHeight(), TOLERANCE);

        input.press(Key.UP);
        run(SECOND / 2);
        input.release(Key.UP);
        run(1);

        assertEquals(25.0, example.getProjection().getReferenceDepth(), TOLERANCE);
        assertEquals("REFERENCE DEPTH 25.0 M   HEIGHT 1.0 M   HALF-WIDTH 2.0 M", example.getText());

        render(1.0);
        checkPillars();

        assertTrue(left > 0);
        assertTrue(right > 0);

        input.press(Key.D);
        input.press(Key.E);
        input.press(Key.S);
        run(SECOND / 4);

        assertEquals(2.5, example.getHalfWidth(), TOLERANCE);
        assertEquals(1.5, example.getCameraHeight(), TOLERANCE);
        assertEquals(22.5, example.getProjection().getReferenceDepth(), TOLERANCE);
    }

    /**
     * Each value stays inside its range, however long its key is held or whatever is set.
     */
    @Test
    void testRanges()
    {
        input.press(Key.RIGHT);
        input.press(Key.PAGE_UP);
        input.press(Key.UP);
        run(6 * SECOND);

        assertEquals(DepthCorridorExample.MAX_HALF_WIDTH, example.getHalfWidth());
        assertEquals(DepthCorridorExample.MAX_HEIGHT, example.getCameraHeight());
        assertEquals(DepthCorridorExample.MAX_REFERENCE_DEPTH, example.getProjection().getReferenceDepth());
        assertEquals("REFERENCE DEPTH 60.0 M   HEIGHT 6.0 M   HALF-WIDTH 8.0 M", example.getText());

        example.setHalfWidth(0.0);
        example.setCameraHeight(0.0);
        example.setReferenceDepth(0.0);

        assertEquals(DepthCorridorExample.MIN_HALF_WIDTH, example.getHalfWidth());
        assertEquals(DepthCorridorExample.MIN_HEIGHT, example.getCameraHeight());
        assertEquals(DepthCorridorExample.MIN_REFERENCE_DEPTH, example.getProjection().getReferenceDepth());
        assertEquals("REFERENCE DEPTH 5.0 M   HEIGHT 0.3 M   HALF-WIDTH 1.0 M", example.getText());

        example.setHalfWidth(Double.POSITIVE_INFINITY);
        example.setCameraHeight(Double.NEGATIVE_INFINITY);

        assertEquals(DepthCorridorExample.MAX_HALF_WIDTH, example.getHalfWidth());
        assertEquals(DepthCorridorExample.MIN_HEIGHT, example.getCameraHeight());
        assertThrows(IllegalArgumentException.class, () -> example.setHalfWidth(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> example.setCameraHeight(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> example.setReferenceDepth(Double.NaN));
        assertEquals(DepthCorridorExample.MAX_HALF_WIDTH, example.getHalfWidth());
        assertEquals(DepthCorridorExample.MIN_HEIGHT, example.getCameraHeight());
        assertEquals(DepthCorridorExample.MIN_REFERENCE_DEPTH, example.getProjection().getReferenceDepth());
        assertEquals("REFERENCE DEPTH 5.0 M   HEIGHT 0.3 M   HALF-WIDTH 8.0 M", example.getText());

        render(1.0);
        checkPillars();
    }

    /**
     * Frames of the walk, stepped and drawn, allocate nothing, the end of the walk and its new start included.
     */
    @Test
    void testFramesNoAllocation()
    {
        final Runnable round = () ->
        {
            for (int i = 0; i < 8 * SECOND; i++)
            {
                run(1);
                render(0.5);
                sink += commands.size();
            }
        };
        round.run();
        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(sink > 0L);
    }

    /**
     * Closing releases the three images and the texture of the fade, and empties the layer: of the textures of an
     * example with a cache of its own, none stays.
     */
    @Test
    void testClose()
    {
        final ImageCache cache = DepthArt.createCache(backend);
        final DepthCorridorExample other = new DepthCorridorExample(cache, backend, font.font());
        final ResourceKey[] keys =
        {
            DepthArt.PILLAR, DepthArt.DOOR, DepthArt.MOUNTAINS
        };
        final int[] textures = new int[keys.length + 1];
        for (int i = 0; i < keys.length; i++)
        {
            final Image image = cache.load(keys[i]);
            textures[i] = image.getTexture();
            image.release();
        }
        textures[keys.length] = -1;
        commands.clear();
        other.render(commands, 1.0);
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            if (command.getLayer() == DepthCorridorExample.FADE_LAYER)
            {
                textures[keys.length] = command.getTexture();
            }
        }
        for (final int texture : textures)
        {
            assertTrue(backend.isAlive(texture), () -> "Texture not alive: " + texture);
        }

        other.close();

        for (final int texture : textures)
        {
            assertFalse(backend.isAlive(texture), () -> "Texture left: " + texture);
        }
        assertEquals(0, other.getScene().size());
    }
}
