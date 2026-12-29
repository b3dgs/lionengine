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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.MixerGroup;
import com.b3dgs.lionengine.audio.Reverb;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.Shelter;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedLight;
import com.b3dgs.lionengine.testsupport.RecordedStage;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the night of Grim Hollow and of its echoes (ADR-0619): the lights and the shapes of a frame, the day which
 * has none, and the part of the effects that echoes under a roof.
 */
final class NightTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** Tolerance of a gain. */
    private static final double DELTA = 1.0e-9;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /** The renderer. */
    private RecordingBackend renderer;

    /**
     * Creates the test.
     */
    NightTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown.
     */
    @BeforeEach
    void start()
    {
        renderer = new RecordingBackend(OutputFilter.NONE);
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Presses and releases a key.
     *
     * @param code The key.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Starts the hunt, its first message gone.
     *
     * @return The scene of the hunt.
     */
    private PlayScene play()
    {
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Puts the soldier somewhere, the camera on it.
     *
     * @param scene The scene of the hunt.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    private void put(PlayScene scene, double x, double y)
    {
        final Transformable soldier = scene.getStage().getRealm().getPosition(scene.getStage().getRealm().getSoldier());
        soldier.setPosition(x, y);
        soldier.setPreviousPosition(x, y);
        scene.getCamera().snap();
        frames(3);
    }

    /**
     * Finds the middle of a cell of a shelter.
     *
     * @param level The level.
     * @param shelter The shelter.
     * @return Its place, in meters.
     */
    private static double[] find(Level level, Shelter shelter)
    {
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                if (level.getShelter(x + 0.5, y + 0.5) == shelter)
                {
                    return new double[]
                    {
                        x + 0.5, y + 0.5
                    };
                }
            }
        }
        throw new AssertionError("No " + shelter);
    }

    /**
     * Returns the part of the effects that echoes.
     *
     * @return The part.
     */
    private double getEchoes()
    {
        return game.getSounds().getAudio().getGroup(MixerGroup.EFFECTS).getReverbSend();
    }

    /**
     * Returns the lighting stages of the last frame.
     *
     * @return The stages.
     */
    private List<RecordedStage> getStages()
    {
        return renderer.getStages(renderer.getFrameCount() - 1);
    }

    /**
     * The night is one stage over the world: the lantern on the soldier first, the shapes of the walls and of the
     * soldier; near a fire, one more light, soft, whose strength changes with time.
     */
    @Test
    void testNight()
    {
        final PlayScene scene = play();
        final Field field = scene.getStage().getRealm().getField();
        int fire = 0;
        while (field.getKind(fire) != PropKind.FIRE)
        {
            fire++;
        }
        put(scene, field.getX(fire) + 1.5, field.getY(fire) - 1.5);

        assertEquals(1, getStages().size());
        final RecordedStage night = getStages().get(0);
        assertEquals(View.EFFECT_LAYER, night.layer());
        assertTrue(night.lights().size() > 1);
        assertTrue(night.occluders().size() > 1);
        assertFalse(night.occluders().get(0).edges().isEmpty());
        final RecordedLight lantern = night.lights().get(0);
        final RecordedLight flame = night.lights().get(1);
        assertTrue(lantern.radius() > flame.radius());
        assertEquals(Game.WIDTH / 2.0, lantern.x(), Game.WIDTH / 4.0);
        frames(SECOND / 6);
        assertTrue(Math.abs(getStages().get(0).lights().get(1).intensity() - flame.intensity()) > 1.0e-3F);
    }

    /**
     * The day of the options has no lighting stage, and the night comes back with the option.
     */
    @Test
    void testDay()
    {
        game.getSettings().toggleNight();
        play();
        assertTrue(getStages().isEmpty());
        game.getSettings().toggleNight();
        frames(1);
        assertEquals(1, getStages().size());
    }

    /**
     * A lightning brings the light of the moon to white, then lets it go.
     */
    @Test
    void testLightning()
    {
        assertEquals(Night.MOON, Night.brighten(Night.MOON, 0.0));
        assertEquals(0xFFFFFF, Night.brighten(Night.MOON, 1.0));
        assertEquals(0x7F7F7F, Night.brighten(0x000000, 0.5));
        assertEquals(0xFF7F7F, Night.brighten(0xFF0000, 0.5));
    }

    /**
     * The effects echo in the chapel and in the house, each with its own reverb, no more in the open air, and not in
     * the menu.
     */
    @Test
    void testEchoes()
    {
        final PlayScene scene = play();
        final Level level = scene.getStage().getLevel();
        assertEquals(0.0, getEchoes(), DELTA);

        final double[] chapel = find(level, Shelter.CHAPEL);
        put(scene, chapel[0], chapel[1]);
        assertTrue(getEchoes() > 0.0);
        assertTrue(getEchoes() < Echo.CHAPEL_SEND);
        frames(SECOND);
        assertEquals(Echo.CHAPEL_SEND, getEchoes(), DELTA);
        assertSame(Reverb.HALL, audio.getReverb());

        final double[] house = find(level, Shelter.HOUSE);
        put(scene, house[0], house[1]);
        frames(SECOND);
        assertEquals(Echo.HOUSE_SEND, getEchoes(), DELTA);
        assertSame(Reverb.ROOM, audio.getReverb());

        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(0.0, getEchoes(), DELTA);
    }
}
