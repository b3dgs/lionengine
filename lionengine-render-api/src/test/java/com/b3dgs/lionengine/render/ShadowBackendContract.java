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
package com.b3dgs.lionengine.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Contract suite of the shadows the lights of a {@link RenderBackend} cast behind the occluders of a lighting stage
 * (ADR-0603, REQ-SPRITE-023).
 *
 * <p>
 * Published in the {@code render-api} test JAR: every backend that draws pixels binds it by extending this class and
 * creating a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels. Each frame is compared, pixel
 * by pixel, with the light counted here ray by ray from {@value #RAYS} points of the source of each light, within
 * {@value #TOLERANCE} per channel, but for the pixels on the border of a sharp shadow. A binding over a fake graphics
 * library, which draws no pixel, returns {@code false} from {@link #isDrawn()}: the pixels are then not checked.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class ShadowBackendContract
{
    /** Logical frame width of the suite. */
    protected static final int WIDTH = 320;
    /** Logical frame height of the suite. */
    protected static final int HEIGHT = 240;
    /** Points of the source of a light, the ends left out. */
    private static final int RAYS = 512;
    /** Largest difference per channel. */
    private static final int TOLERANCE = 3;
    /** Color of the frame under the lights. */
    private static final int GROUND = 0xFFE0C0A0;
    /** Ambient color. */
    private static final int AMBIENT = 0x101820;
    /** Largest part of the pixels left out as borders of sharp shadows. */
    private static final double MAX_BORDER = 0.05;

    /**
     * Light of a check, in pixels of the frame.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param radius The radius.
     * @param color The color.
     * @param size The size of the source.
     */
    private record Light(double x, double y, double radius, int color, double size)
    {
        /**
         * Adds the light to the last stage.
         *
         * @param commands The commands.
         */
        void add(CommandBuffer commands)
        {
            commands.light((float) x, (float) y, (float) radius, color, 1.0F).lightSize((float) size);
        }
    }

    /**
     * Returns the part of the source of a light hidden from a pixel.
     *
     * @param light The light.
     * @param size The half length of the source.
     * @param walls The edges that stop the light, four values each: start and end.
     * @param x The horizontal place of the pixel center.
     * @param y The vertical place of the pixel center.
     * @return The part, in {@code [0, 1]}.
     */
    private static double hidden(Light light, double size, double[] walls, double x, double y)
    {
        final double dx = light.x - x;
        final double dy = light.y - y;
        final double length = Math.max(Math.hypot(dx, dy), 1.0E-9);
        int stopped = 0;
        for (int ray = 0; ray < RAYS; ray++)
        {
            final double place = size * ((2.0 * ray + 1.0) / RAYS - 1.0);
            final double toX = light.x - dy / length * place;
            final double toY = light.y + dx / length * place;
            boolean crossed = false;
            for (int wall = 0; wall < walls.length; wall += 4)
            {
                crossed |= isCrossed(x, y, toX, toY, walls, wall);
            }
            if (crossed)
            {
                stopped++;
            }
        }
        return (double) stopped / RAYS;
    }

    /**
     * Tells whether a ray crosses an edge.
     *
     * @param x The horizontal start of the ray.
     * @param y The vertical start of the ray.
     * @param toX The horizontal end of the ray.
     * @param toY The vertical end of the ray.
     * @param walls The edges.
     * @param wall The first value of the edge.
     * @return {@code true} if it does.
     */
    private static boolean isCrossed(double x, double y, double toX, double toY, double[] walls, int wall)
    {
        final double startX = walls[wall] - x;
        final double startY = walls[wall + 1] - y;
        final double endX = walls[wall + 2] - x;
        final double endY = walls[wall + 3] - y;
        final double rayX = toX - x;
        final double rayY = toY - y;
        final double first = rayX * startY - rayY * startX;
        final double second = rayX * endY - rayY * endX;
        final double cross = (endY - startY) * rayX - (endX - startX) * rayY;
        final double along = ((endX - startX) * -startY + (endY - startY) * startX) / cross;
        return first * second <= 0.0 && Math.abs(cross) > 1.0E-12 && isInside(along);
    }

    /**
     * Tells whether a place along a ray is between its ends.
     *
     * @param along The place, {@code 0} at the start and {@code 1} at the end.
     * @return {@code true} if it is.
     */
    private static boolean isInside(double along)
    {
        return along > 0.0 && along < 1.0;
    }

    /**
     * Compares a frame with the light counted ray by ray.
     *
     * @param frame The frame.
     * @param lights The lights.
     * @param walls The edges that stop each light, by light.
     */
    private static void assertFrame(int[] frame, List<Light> lights, List<double[]> walls)
    {
        int border = 0;
        for (int row = 0; row < HEIGHT; row++)
        {
            for (int column = 0; column < WIDTH; column++)
            {
                final double[] sums =
                {
                    AMBIENT >> 16 & 0xFF, AMBIENT >> 8 & 0xFF, AMBIENT & 0xFF
                };
                boolean sharp = true;
                for (int i = 0; i < lights.size(); i++)
                {
                    sharp &= add(sums, lights.get(i), walls.get(i), column + 0.5, row + 0.5);
                }
                if (sharp)
                {
                    assertPixel(sums, frame, column, row);
                }
                else
                {
                    border++;
                }
            }
        }
        assertTrue(border < MAX_BORDER * WIDTH * HEIGHT, "Pixels left out: " + border);
    }

    /**
     * Adds a light to the light of a pixel.
     *
     * @param sums The channels of the light of the pixel.
     * @param light The light.
     * @param walls The edges that stop it.
     * @param x The horizontal place of the pixel center.
     * @param y The vertical place of the pixel center.
     * @return {@code false} if the pixel is on the border of a sharp shadow.
     */
    private static boolean add(double[] sums, Light light, double[] walls, double x, double y)
    {
        final double t = Math.hypot(x - light.x, y - light.y) / light.radius;
        boolean sharp = true;
        if (t < 1.0)
        {
            double part = hidden(light, Math.max(light.size, 1.0E-6), walls, x, y);
            if (light.size < 0.5)
            {
                final double near = hidden(light, 0.2, walls, x, y);
                sharp = near <= 0.0 || near >= 1.0;
                part = near;
            }
            for (int channel = 0; channel < sums.length; channel++)
            {
                final double color = light.color >> 16 - channel * 8 & 0xFF;
                sums[channel] += color * (1.0 - t) * (1.0 - t) * (1.0 - part);
            }
        }
        return sharp;
    }

    /**
     * Checks a pixel.
     *
     * @param sums The channels of its light.
     * @param frame The frame.
     * @param column The column.
     * @param row The row.
     */
    private static void assertPixel(double[] sums, int[] frame, int column, int row)
    {
        final int actual = frame[row * WIDTH + column];
        for (int channel = 0; channel < sums.length; channel++)
        {
            final int shift = 16 - channel * 8;
            final double expected = (GROUND >> shift & 0xFF) * Math.min(sums[channel], 255.0) / 255.0;
            final double difference = (actual >> shift & 0xFF) - expected;
            assertTrue(Math.abs(difference) <= TOLERANCE,
                       () -> column + "," + row + ": " + Integer.toHexString(actual) + " for " + expected);
        }
    }

    /**
     * Creates commands that cover the frame with {@link #GROUND}, then light it.
     *
     * @param backend The backend.
     * @return The commands.
     */
    private static CommandBuffer commands(RenderBackend backend)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        final int ground = backend.getTextureStore().create(1, 1, new int[]
        {
            GROUND
        });
        commands.add(ground, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        commands.lighting(0, AMBIENT);
        return commands;
    }

    /**
     * Creates a backend ready to present frames of {@link #WIDTH} by {@link #HEIGHT} pixels on a surface of the same
     * size, without output filter.
     *
     * @return The backend.
     */
    protected abstract RenderBackend createBackend();

    /**
     * Tells whether the frames the backend captures are the pixels its render commands drew.
     *
     * @return {@code true} by default, {@code false} for a binding over a fake graphics library.
     */
    protected boolean isDrawn()
    {
        return true;
    }

    /**
     * Presents the commands and captures the logical frame drawn, skipping the rest of the test when the binding does
     * not draw pixels.
     *
     * @param backend The backend.
     * @param commands The commands.
     * @return The frame.
     */
    private int[] presentAndRead(RenderBackend backend, CommandBuffer commands)
    {
        backend.present(commands);
        Assumptions.assumeTrue(isDrawn(), "The backend does not capture the pixels it draws");
        final int[] frame = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, frame);
        return frame;
    }

    /**
     * A light without size leaves a sharp shadow behind a solid, which is lit itself, and behind a wall; the shadow of
     * one light does not dim another one.
     */
    @Test
    void testSharp()
    {
        final RenderBackend backend = createBackend();
        final List<Light> lights = List.of(new Light(100.3, 90.7, 90.0, 0xFFC080, 0.0),
                                           new Light(200.2, 140.6, 110.0, 0x80A0FF, 0.0),
                                           new Light(300.4, 20.6, 60.0, 0x40FF40, 0.0));
        final CommandBuffer commands = commands(backend);
        commands.occluder(Occluder.rectangle(-10.0, -8.0, 20.0, 16.0), 150.0F, 110.0F);
        final Occluder wall = new Occluder();
        wall.addLine(0.0, 0.0, 40.0, 10.0);
        commands.occluder(wall, 70.0F, 130.0F);
        lights.forEach(light -> light.add(commands));

        final int[] frame = presentAndRead(backend, commands);

        // From the first light, the light leaves the crate by its right and bottom sides; from the second one by its
        // left and top ones.
        final double[] first =
        {
            160.0, 102.0, 160.0, 118.0, 160.0, 118.0, 140.0, 118.0, 70.0, 130.0, 110.0, 140.0
        };
        final double[] second =
        {
            140.0, 102.0, 140.0, 118.0, 140.0, 102.0, 160.0, 102.0, 70.0, 130.0, 110.0, 140.0
        };
        assertFrame(frame, lights, List.of(first, second, new double[0]));
    }

    /**
     * A light with a size leaves a half-shadow, exact along the sides of a solid that follow each other, whatever the
     * order its points turn; a solid turned casts the shadow of its sides turned.
     */
    @Test
    void testSoft()
    {
        final RenderBackend backend = createBackend();
        final Light light = new Light(120.0, 100.0, 150.0, 0xFFFFFF, 9.0);
        final Occluder crate = new Occluder();
        crate.addOutline(-15.0, -15.0, -15.0, 15.0, 15.0, 15.0, 15.0, -15.0);
        final CommandBuffer commands = commands(backend);
        light.add(commands);
        commands.occluder(crate, 180.0F, 100.0F, 45.0F);

        final int[] frame = presentAndRead(backend, commands);

        final double half = 15.0 * Math.sqrt(2.0);
        assertFrame(frame, List.of(light), List.of(new double[]
        {
            180.0, 100.0 - half, 180.0 + half, 100.0, 180.0 + half, 100.0, 180.0, 100.0 + half
        }));
    }

    /**
     * A light inside a solid is not stopped by it, and is by the others; a light set to cast no shadow is stopped by
     * none.
     */
    @Test
    void testInside()
    {
        final RenderBackend backend = createBackend();
        final List<Light> lights = List.of(new Light(100.0, 100.0, 80.0, 0xFFFFFF, 0.0),
                                           new Light(250.0, 100.0, 60.0, 0xFFFFFF, 0.0));
        final CommandBuffer commands = commands(backend);
        lights.get(0).add(commands);
        lights.get(1).add(commands);
        commands.lightShadows(false);
        final Occluder shapes = new Occluder();
        shapes.addOutline(90.0, 90.0, 110.0, 90.0, 110.0, 110.0, 90.0, 110.0);
        shapes.addOutline(130.0, 90.0, 140.0, 90.0, 140.0, 110.0, 130.0, 110.0);
        shapes.addLine(230.0, 80.0, 230.0, 120.0);
        commands.occluder(shapes, 0.0F, 0.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertFrame(frame, lights, List.of(new double[]
        {
            140.0, 90.0, 140.0, 110.0, 130.0, 90.0, 140.0, 90.0, 130.0, 110.0, 140.0, 110.0
        }, new double[0]));
    }

    /**
     * A side of a solid lets in the light that enters the solid and stops the light that leaves it.
     */
    @Test
    void testFaces()
    {
        final RenderBackend backend = createBackend();
        final Light light = new Light(160.0, 80.0, 150.0, 0xFFFFFF, 5.0);
        final Occluder ground = new Occluder();
        ground.addFace(0.0, 120.0, 320.0, 120.0);
        ground.addFace(320.0, 160.0, 0.0, 160.0);
        final CommandBuffer commands = commands(backend);
        light.add(commands);
        commands.occluder(ground, 0.0F, 0.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertFrame(frame, List.of(light), List.of(new double[]
        {
            320.0, 160.0, 0.0, 160.0
        }));
    }

    /**
     * The occluders follow the zoom and the rotation of the viewport with the lights, and nothing changes outside it.
     */
    @Test
    void testViewport()
    {
        final RenderBackend backend = createBackend();
        final CommandBuffer commands = commands(backend);
        commands.clear();
        final int ground = backend.getTextureStore().create(1, 1, new int[]
        {
            GROUND
        });
        commands.add(ground, 0, 0, 1, 1).scale(WIDTH, HEIGHT);
        commands.setViewport(new Viewport(40, 20, 200, 200, 2.0F), 90.0);
        commands.lighting(0, AMBIENT);
        commands.light(50.0F, 30.0F, 60.0F, 0xFFFFFF, 1.0F).lightSize(2.0F);
        final Occluder wall = new Occluder();
        wall.addLine(-10.0, 0.0, 10.0, 0.0);
        commands.occluder(wall, 50.0F, 50.0F);

        final int[] frame = presentAndRead(backend, commands);

        // Seen from a view turned by 90 degrees counter-clockwise, up is on the right.
        final Light light = new Light(180.0, 120.0, 120.0, 0xFFFFFF, 4.0);
        final double[] walls =
        {
            140.0, 100.0, 140.0, 140.0
        };
        for (int row = 0; row < HEIGHT; row++)
        {
            for (int column = 0; column < WIDTH; column++)
            {
                if (column >= 40 && column < 240 && row >= 20 && row < 220)
                {
                    final double[] sums =
                    {
                        AMBIENT >> 16 & 0xFF, AMBIENT >> 8 & 0xFF, AMBIENT & 0xFF
                    };
                    add(sums, light, walls, column + 0.5, row + 0.5);
                    assertPixel(sums, frame, column, row);
                }
                else
                {
                    assertEquals(GROUND, frame[row * WIDTH + column] | 0xFF000000);
                }
            }
        }
    }

    /**
     * More edges than a batch holds: a wall cut in many pieces leaves the shadow of the whole wall, without a gap.
     */
    @Test
    void testManyEdges()
    {
        final RenderBackend backend = createBackend();
        final Light light = new Light(160.0, 60.0, 180.0, 0xFFFFFF, 0.0);
        final Occluder wall = new Occluder();
        final int pieces = 400;
        for (int piece = 0; piece < pieces; piece++)
        {
            wall.addLine(60.0 + piece * 0.5, 100.0, 60.0 + (piece + 1) * 0.5, 100.0);
        }
        final CommandBuffer commands = commands(backend);
        light.add(commands);
        commands.occluder(wall, 0.0F, 0.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertFrame(frame, List.of(light), List.of(new double[]
        {
            60.0, 100.0, 260.0, 100.0
        }));
    }

    /**
     * The shadows of a lighting stay in it, and those of the next frame are its own.
     */
    @Test
    void testStages()
    {
        final RenderBackend backend = createBackend();
        final Light light = new Light(160.0, 100.0, 100.0, 0xFFFFFF, 0.0);
        final CommandBuffer commands = commands(backend);
        light.add(commands);
        commands.occluder(Occluder.rectangle(200.0, 80.0, 10.0, 40.0), 0.0F, 0.0F);
        backend.present(commands);
        final CommandBuffer next = commands(backend);
        light.add(next);
        next.lighting(1, 0xFFFFFF);
        next.occluder(Occluder.rectangle(200.0, 80.0, 10.0, 40.0), 0.0F, 0.0F);

        final int[] frame = presentAndRead(backend, next);

        assertFrame(frame, List.of(light), List.of(new double[0]));
    }

    /**
     * A shadow falls on a surface with a normal map, which the light it lets through still lights by its direction.
     */
    @Test
    void testNormals()
    {
        final RenderBackend backend = createBackend();
        final int texture = backend.getTextureStore().create(1, 1, new int[]
        {
            0xFFFFFFFF
        });
        final int normals = backend.getTextureStore().create(1, 1, new int[]
        {
            0xFF8080FF
        });
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        commands.add(texture, 0, 0, 1, 1).scale(WIDTH, HEIGHT).normalMap(normals);
        commands.lighting(0, 0x000000);
        commands.light(100.5F, 100.5F, 100.0F, 0xFFFFFF, 1.0F).lightHeight(30.0F);
        commands.occluder(Occluder.rectangle(130.0, 90.0, 10.0, 20.0), 0.0F, 0.0F);

        final int[] frame = presentAndRead(backend, commands);

        assertEquals(0x000000, frame[100 * WIDTH + 150] & 0xFFFFFF);
        assertEquals(frame[100 * WIDTH + 60] & 0xFFFFFF, frame[100 * WIDTH + 100 - 40] & 0xFFFFFF);
        // Forty pixels away, a light thirty pixels high is seen at three fifths by a flat surface.
        assertEquals(255.0 * 0.6 * 0.6 * 0.6, (double) (frame[100 * WIDTH + 60] & 0xFF), 3.0);
    }
}
