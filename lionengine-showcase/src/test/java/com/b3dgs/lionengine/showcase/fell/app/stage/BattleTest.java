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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests {@link Battle}.
 */
final class BattleTest
{
    /** Seed of the battles. */
    private static final long SEED = 7L;
    /** Seconds in a minute. */
    private static final double MINUTE = 60.0;

    /** The rig. */
    private final StageRig rig = new StageRig();
    /** The ground. */
    private final Battlefield field = new Battlefield(rig.camera.getProjection());
    /** The battle. */
    private final Battle battle = new Battle(rig.pictures, field);

    /**
     * Creates the test.
     */
    BattleTest()
    {
        super();

        battle.start(SEED);
    }

    /**
     * Releases the rig.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Advances the battle.
     *
     * @param seconds The time, in seconds.
     */
    private void run(double seconds)
    {
        for (int i = 0; i < Math.round(seconds / StageRig.STEP); i++)
        {
            battle.update(StageRig.STEP);
        }
    }

    /**
     * Draws the battle.
     *
     * @return The commands.
     */
    private List<RecordedCommand> draw()
    {
        battle.render(rig.commands, Layers.BATTLE, 1.0);
        return rig.present();
    }

    /**
     * Lists the places of the companies and what they do, for some minutes.
     *
     * @param seed The seed.
     * @return The places, each second.
     */
    private List<String> list(long seed)
    {
        final List<String> places = new ArrayList<>();
        battle.start(seed);
        for (int second = 0; second < 180; second++)
        {
            run(1.0);
            final StringBuilder line = new StringBuilder();
            for (int row = 0; row < Battlefield.ROWS; row++)
            {
                for (int army = 0; army < 2; army++)
                {
                    final Company company = battle.getRow(row).getCompany(army, 0);
                    line.append(company.getX(0.0)).append(company.getPose()).append(' ');
                }
            }
            places.add(line.append(battle.getClamor().getStrength()).append(battle.getClamor().poll()).toString());
        }
        return places;
    }

    /**
     * The same seed gives the same battle, another one another battle.
     */
    @Test
    void testSeed()
    {
        final List<String> first = list(SEED);

        assertEquals(first, list(SEED));
        assertNotEquals(first, list(SEED + 1L));
    }

    /**
     * Over the longest match and more, no army ends: the rows clash and form again all the time, the fronts go to both
     * sides within their reach, both armies win some and lose some, riders go out and come back.
     */
    @Test
    void testLife()
    {
        final int[] wins = new int[2];
        final int[] fallen = new int[2];
        double least = 0.0;
        double most = 0.0;
        int out = 0;
        int calm = 0;
        for (int i = 0; i < 20.0 * MINUTE / StageRig.STEP; i++)
        {
            battle.update(StageRig.STEP);
            int fights = 0;
            for (int row = 0; row < Battlefield.ROWS; row++)
            {
                final Row ranks = battle.getRow(row);
                fights += ranks.isFighting() ? 1 : 0;
                least = Math.min(least, ranks.getFront());
                most = Math.max(most, ranks.getFront());
                if (ranks.getWinner() != Row.NONE)
                {
                    wins[ranks.getWinner()]++;
                }
                // The crimson army stays on the left of the azure one.
                assertTrue(ranks.getCompany(0, 0).getX(0.0) < ranks.getCompany(1, 0).getX(0.0));
            }
            calm = fights > 0 ? 0 : calm + 1;
            assertTrue(calm < 10.0 / StageRig.STEP);
            out += battle.getRiders().isOut() ? 1 : 0;
            fallen[0] = Math.max(fallen[0], battle.getTraces().count(Trace.CRIMSON));
            fallen[1] = Math.max(fallen[1], battle.getTraces().count(Trace.AZURE));
        }

        assertTrue(wins[0] > 60 && wins[1] > 60);
        assertTrue(fallen[0] > 5 && fallen[1] > 5);
        assertTrue(least < -4.0 && least >= -Row.REACH);
        assertTrue(most > 4.0 && most <= Row.REACH);
        assertTrue(out > MINUTE / StageRig.STEP);
        assertTrue(out < 12.0 * MINUTE / StageRig.STEP);
    }

    /**
     * The battle stays in its band at every view, over the forest and behind the duel, smaller than a soldier by far;
     * and both colors are there, the crimson one on the left.
     *
     * @param left The place of the left soldier.
     * @param right The place of the right one.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "-1.0, 1.0", "-5.975, 5.975", "4.9, 5.975"
    })
    void testBand(double left, double right)
    {
        final int crimson = texture("company-crimson");
        final int azure = texture("company-azure");
        for (int i = 0; i < 400; i++)
        {
            rig.camera.frame(left, 0.0, right, 0.0);
            rig.camera.update(StageRig.STEP);
        }
        rig.camera.sample(1.0);
        final double duel = rig.camera.getProjection().toScreenY(0.0, 0.0);
        for (int second = 0; second < 240; second++)
        {
            run(1.0);
            double reds = 0.0;
            double blues = 0.0;
            int red = 0;
            int blue = 0;
            for (final RecordedCommand command : draw())
            {
                final double top = command.getY() - command.getPivotY();
                final double bottom = top + command.getSourceHeight();
                assertEquals(Layers.BATTLE, command.getLayer());
                assertEquals(1.0F, Math.abs(command.getScaleX()));
                assertTrue(top > 150.0);
                assertTrue(bottom < duel - 15.0);
                if (command.getTexture() == crimson)
                {
                    red++;
                    reds += command.getX();
                }
                else if (command.getTexture() == azure)
                {
                    blue++;
                    blues += command.getX();
                }
            }
            assertTrue(red >= 6);
            assertTrue(blue >= 6);
            assertTrue(reds / red < blues / blue);
        }
    }

    /**
     * Returns the texture of a picture.
     *
     * @param name Its name.
     * @return The handle.
     */
    private int texture(String name)
    {
        final Image image = rig.pictures.load(name);
        return image.getTexture();
    }

    /**
     * Everything has the colors of the landscape: those the light of the weather and the hour are on.
     *
     * @param kind The weather.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        Stage.WEATHER_CLEAR, Stage.WEATHER_RAIN, Stage.WEATHER_STORM, Stage.WEATHER_SNOW, Stage.WEATHER_FOG,
        Stage.WEATHER_DUST
    })
    void testLight(int kind)
    {
        int palette = 0;
        int armies = 0;
        int haze = 0;
        // The rig of the test holds the pictures of its own battle.
        try (StageRig other = new StageRig())
        {
            final Landscape landscape = new Landscape(other.pictures, other.hours, other.camera, other.weather);
            landscape.getBattle().start(SEED);
            other.weather(kind);
            for (int i = 0; i < 1200; i++)
            {
                landscape.update(StageRig.STEP);
            }
            other.hours.resolve(other.weather.getLight(), other.weather.getFlash() > 0.0);
            landscape.render(other.commands, 0, 1.0);
            for (final RecordedCommand command : other.present())
            {
                if (command.getLayer() == Layers.FOREST)
                {
                    palette = command.getLinePalette();
                }
                else if (command.getLayer() == Layers.BATTLE)
                {
                    armies++;
                    assertEquals(palette, command.getLinePalette());
                }
                else if (command.getLayer() == Layers.MIDDLE_HAZE)
                {
                    haze++;
                }
            }
        }
        assertTrue(armies > 20);
        // The fog and the dust come over the armies.
        assertEquals(kind == Stage.WEATHER_FOG || kind == Stage.WEATHER_DUST, haze > 0);
    }

    /**
     * An army with much more ardour pushes the other one back and cheers when it stands; the other one stays.
     */
    @Test
    void testSurge()
    {
        run(20.0);
        battle.setMood(1.0, 0.2);
        run(60.0);
        boolean cheers = false;
        int wins = 0;
        for (int i = 0; i < 60.0 / StageRig.STEP; i++)
        {
            battle.update(StageRig.STEP);
            for (int row = 0; row < Battlefield.ROWS; row++)
            {
                final Row ranks = battle.getRow(row);
                assertTrue(ranks.getFront() > 0.0);
                cheers |= ranks.getCompany(0, Row.COMPANY_COUNT - 1).getPose() == Pose.CHEER;
                assertNotEquals(Pose.CHEER, ranks.getCompany(1, Row.COMPANY_COUNT - 1).getPose());
                wins += ranks.getWinner() == 0 ? 1 : 0;
            }
        }
        assertTrue(cheers);
        assertTrue(wins > 8);
    }

    /**
     * Armies without much ardour stand apart, without a noise, until they have some again.
     */
    @Test
    void testLull()
    {
        run(30.0);
        battle.setMood(0.2, 0.2);
        run(16.0);
        battle.getClamor().poll();
        for (int i = 0; i < 600; i++)
        {
            battle.update(StageRig.STEP);
            for (int row = 0; row < Battlefield.ROWS; row++)
            {
                assertFalse(battle.getRow(row).isFighting());
            }
        }
        assertEquals(0.0, battle.getClamor().getStrength(), 0.001);
        assertEquals(Stage.CRY_NONE, battle.getClamor().poll());
        assertSame(Pose.STAND, battle.getRow(1).getCompany(0, 1).getPose());

        battle.setMood(0.5, 0.5);
        run(8.0);
        assertTrue(battle.getClamor().getStrength() > 0.2);
    }

    /**
     * An army without ardour flees out of the frame, its back to the enemy, who follows; it comes back with some.
     *
     * @param army The army.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1
    })
    void testRout(int army)
    {
        run(20.0);
        battle.setMood(army, 1.0 - army);
        run(1.0);
        assertTrue(battle.getRow(2).getCompany(army, 0).isFleeing());
        run(15.0);
        for (int row = 0; row < Battlefield.ROWS; row++)
        {
            for (int i = 0; i < Row.COMPANY_COUNT; i++)
            {
                final double column = field.getColumn(row, battle.getRow(row).getCompany(army, i).getX(0.0));
                assertTrue(column < 0.0 || column > StageCamera.WIDTH);
            }
            assertSame(Pose.CHEER, battle.getRow(row).getCompany(1 - army, 0).getPose());
        }
        battle.setMood(0.5, 0.5);
        run(30.0);
        assertTrue(Math.abs(battle.getRow(2).getCompany(army, 0).getX(0.0)) < 12.0);
    }

    /**
     * The noise never jumps, goes up to a strong one with ardour and down again; the cries come one by one, that of the
     * army that becomes proud among them.
     */
    @Test
    void testClamor()
    {
        final int[] cries = new int[Stage.CRY_AZURE + 1];
        double last = 0.0;
        double most = 0.0;
        double since = 60.0;
        for (int i = 0; i < 10.0 * MINUTE / StageRig.STEP; i++)
        {
            if (i == 6000)
            {
                battle.setMood(0.3, 1.0);
            }
            battle.update(StageRig.STEP);
            final double now = battle.getClamor().getStrength();
            assertTrue(now >= 0.0 && now <= 1.0);
            assertTrue(Math.abs(now - last) < 0.025);
            last = now;
            most = Math.max(most, now);
            final int cry = battle.getClamor().poll();
            cries[cry]++;
            since += StageRig.STEP;
            if (cry != Stage.CRY_NONE)
            {
                assertTrue(since > 3.9);
                since = 0.0;
            }
        }
        assertTrue(most > 0.95);
        assertTrue(cries[Stage.CRY_CHARGE] > 5);
        assertTrue(cries[Stage.CRY_CRIMSON] > 0);
        assertTrue(cries[Stage.CRY_AZURE] > cries[Stage.CRY_CRIMSON]);

        battle.start(SEED);
        assertEquals(0.0, battle.getClamor().getStrength(), 0.0);
        battle.setMood(1.0, 0.5);
        assertEquals(Stage.CRY_CRIMSON, battle.getClamor().poll());
        assertEquals(Stage.CRY_NONE, battle.getClamor().poll());
    }

    /**
     * The rises the men stand on are those of the picture.
     */
    @Test
    void testRises()
    {
        final Image image = rig.pictures.load("rises");
        final int width = image.getWidth();
        for (int x = 0; x < width; x++)
        {
            int height = 0;
            while (height < image.getHeight() && (rgb(image, x, image.getHeight() - 1 - height) >>> 24) > 0)
            {
                height++;
            }
            assertEquals(Battlefield.getRise(x + 0.5 - width / 2.0), height, 1.0);
        }
    }

    /**
     * Returns a pixel of a picture.
     *
     * @param image The picture.
     * @param x The column.
     * @param y The line.
     * @return The color.
     */
    private int rgb(Image image, int x, int y)
    {
        return rig.backend.getPixels(image.getTexture())[y * image.getWidth() + x];
    }
}
