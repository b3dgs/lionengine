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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;

/**
 * Tests the demos of the sprites.
 */
final class SpritesTest
{
    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();

    /**
     * Creates the test.
     */
    SpritesTest()
    {
        super();
    }

    /**
     * Releases the demo.
     */
    @AfterEach
    void close()
    {
        fixture.close();
    }

    /**
     * Returns the places of the corners of a mesh.
     *
     * @param mesh The mesh.
     * @return The places, in pixels.
     */
    private static float[] read(Mesh mesh)
    {
        final float[] places = new float[2 * mesh.getVertexCount()];
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            places[2 * i] = mesh.getX(i);
            places[2 * i + 1] = mesh.getY(i);
        }
        return places;
    }

    /**
     * Test the crowd: as many walkers as asked, each drawn, and none left in the stone.
     */
    @Test
    void testCrowd()
    {
        final CrowdDemo demo = fixture.open(CrowdDemo::new);
        final Crowd crowd = demo.getCrowd();
        fixture.play(1.0);

        assertEquals(1_000, crowd.getCount());
        assertTrue(fixture.getFrame().size() > crowd.getCount());

        fixture.tap(DemoControls.FIRST);

        assertEquals(Crowd.MOST, crowd.getCount());

        fixture.tap(DemoControls.FIRST);

        assertEquals(250, crowd.getCount());

        crowd.setStone(Crowd.WIDTH / 2.0, Crowd.HEIGHT / 2.0);
        for (int i = 0; i < 120; i++)
        {
            crowd.update(DemoFixture.STEP);
        }
        for (int i = 0; i < crowd.getCount(); i++)
        {
            final double x = crowd.getPlace(i).getX() - Crowd.WIDTH / 2.0;
            final double y = crowd.getPlace(i).getY() - Crowd.HEIGHT / 2.0;

            assertTrue(Math.hypot(x, y) > Crowd.STONE / 2.0);
        }
    }

    /**
     * Test the crowd: the two groups go each its way.
     */
    @Test
    void testCrowdGroups()
    {
        final Crowd crowd = new Crowd();
        crowd.setCount(100);
        crowd.setStone(Crowd.WIDTH / 2.0, 1.0);
        final double[] before = new double[crowd.getCount()];
        for (int i = 0; i < before.length; i++)
        {
            before[i] = crowd.getPlace(i).getX();
        }
        for (int i = 0; i < 30; i++)
        {
            crowd.update(DemoFixture.STEP);
        }
        int right = 0;
        int wrong = 0;
        for (int i = 0; i < before.length; i++)
        {
            final double moved = crowd.getPlace(i).getX() - before[i];
            right += crowd.isRight(i) ? 1 : 0;
            // A walker that leaves by a side comes back by the other, far away.
            wrong += Math.abs(moved) < Crowd.WIDTH / 2.0 && moved > 0.0 != crowd.isRight(i) ? 1 : 0;
        }

        assertEquals(before.length / 2, right);
        assertTrue(wrong < before.length / 10, "Walkers the wrong way: " + wrong);
    }

    /**
     * Test the skeleton: its move goes on, and its parts are drawn.
     */
    @Test
    void testSkeleton()
    {
        final SkeletonDemo demo = fixture.open(SkeletonDemo::new);
        fixture.play(0.5);
        final String move = fixture.getLine(0);

        assertTrue(demo.getWalker().getDefinition().getBones().size() >= 12);
        assertTrue(fixture.getFrame().size() > 12);

        fixture.tap(DemoControls.FIRST);

        assertNotEquals(move, fixture.getLine(0));
    }

    /**
     * Test the colors: the action changes the way, and each way but the tint, which the demo draws, gives other colors.
     */
    @Test
    void testColors()
    {
        final ColorsDemo demo = fixture.open(ColorsDemo::new);
        fixture.step();
        final Coloring way = demo.getWay();
        fixture.tap(DemoControls.FIRST);

        assertNotSame(way, demo.getWay());

        for (final Coloring coloring : List.of(Coloring.SWAP, Coloring.GRADING, Coloring.MASK))
        {
            assertNotEquals(coloring.getTransform(1), coloring.getTransform(2), coloring.name());
        }
    }

    /**
     * Test the meshes: the corners move, and the image is another with the action.
     */
    @Test
    void testMeshes()
    {
        final MeshesDemo demo = fixture.open(MeshesDemo::new);
        for (int i = 0; i < 3; i++)
        {
            fixture.step();
            final Mesh mesh = demo.getMesh();
            final float[] places = read(mesh);
            final float u = mesh.getU(0);
            fixture.play(0.5);

            assertTrue(!Arrays.equals(places, read(mesh)) || u != mesh.getU(0), "Mesh " + i);

            fixture.tap(DemoControls.FIRST);

            assertNotSame(mesh, demo.getMesh());
        }
    }

    /**
     * Test the jelly: poked, it comes back to rest.
     */
    @Test
    void testJelly()
    {
        final Jelly jelly = new Jelly(64);
        final DemoControls controls = new DemoControls();
        final float[] rest = read(jelly.getMesh());
        controls.getInput().getState().setPointer(0, 320.0, 167.0, true);
        controls.getInput().getState().press(PointerButton.LEFT);
        controls.getInput().advance();
        jelly.update(controls, DemoFixture.STEP);
        controls.getInput().getState().setPointer(0, 360.0, 167.0, true);
        controls.getInput().advance();
        for (int i = 0; i < 20; i++)
        {
            jelly.update(controls, DemoFixture.STEP);
        }
        float most = 0.0F;
        final float[] pulled = read(jelly.getMesh());
        for (int i = 0; i < rest.length; i++)
        {
            most = Math.max(most, Math.abs(pulled[i] - rest[i]));
        }

        assertTrue(most > 1.0F && most < 200.0F, "Pulled by " + most);
    }

    /**
     * Test the painting: strokes are drawn while the brush moves only, as many a step whatever the image holds.
     */
    @Test
    void testTarget()
    {
        fixture.open(TargetDemo::new);
        fixture.press(Key.RIGHT);
        fixture.play(0.5);
        final String held = fixture.getLine(0);
        fixture.release(Key.RIGHT);
        fixture.play(0.5);
        final String still = fixture.getLine(0);

        assertNotEquals(held, still);

        fixture.press(Key.LEFT);
        fixture.play(0.5);

        assertEquals(held, fixture.getLine(0));
    }

    /**
     * Test the scripts: every letter of each sample is in its font.
     *
     * @param script The script.
     * @throws IOException If the font cannot be read.
     * @throws FontFormatException If the file is not a font.
     */
    @ParameterizedTest
    @EnumSource(Script.class)
    void testLetters(Script script) throws IOException, FontFormatException
    {
        final Font font;
        try (InputStream file = fixture.getKit().getResources().open(script.getFont()))
        {
            font = Font.createFont(Font.TRUETYPE_FONT, file);
        }

        assertEquals(-1, font.canDisplayUpTo(script.getSample().replace("\n", "")));
    }

    /**
     * Test the text: the action goes through the scripts.
     */
    @Test
    void testText()
    {
        final TextDemo demo = fixture.open(TextDemo::new);
        for (final Script script : Script.values())
        {
            fixture.step();

            assertSame(script, demo.getScript());
            assertTrue(fixture.getFrame().size() > 20);

            fixture.tap(DemoControls.FIRST);
        }

        assertSame(Script.LATIN, demo.getScript());
    }
}
