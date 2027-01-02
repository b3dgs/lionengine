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
package com.b3dgs.lionengine.showcase.demos.app;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.LargeAngles;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.demos.Demo;
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Checks that the steps and the frames of each technical demo allocate nothing in steady state.
 */
final class AllocationTest
{
    /** The length of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The steps measured together. */
    private static final int ROUND = 60;
    /**
     * The bytes of a round that allocates in each of its steps: the smallest object, 16 bytes, 60 times. Less is an
     * event, as a word of the report that changes when the runner leaves the ground.
     */
    private static final long LEAST = 960L;

    /**
     * Creates the test.
     */
    AllocationTest()
    {
        super();
    }

    /**
     * Test a demo, but the two that draw into a texture, which the renderer of the tests records in new objects; the
     * walk of Moonlit Colonnade is measured without its reflection in its own package.
     *
     * @param entry The demo.
     */
    @ParameterizedTest
    @EnumSource(value = DemoEntry.class, mode = EnumSource.Mode.EXCLUDE, names =
    {
        "COLONNADE", "TARGET"
    })
    void testStepAndFrame(DemoEntry entry)
    {
        final SettingsFixture saves = new SettingsFixture();
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                                               saves.getLog().getSink());
        final Game game = Game.create(GameContexts.create(platform, new RecordingBackend(), () -> 0L, saves.getLog()));
        game.attach(new SilentAudioBackend());
        final DemoKit kit = new DemoKit(game, game.getResources(), game.getAudio(), game.getControls());
        try
        {
            final Demo demo = entry.create(kit);
            final CommandBuffer commands = game.getCommands();
            final Runnable round = () ->
            {
                for (int i = 0; i < ROUND; i++)
                {
                    demo.update(STEP);
                    commands.clear();
                    demo.render(commands, 1.0);
                }
            };
            LargeAngles.compute();
            final long allocated = AllocationMeasure.steadyState(round, LEAST);

            assertTrue(allocated < LEAST, () -> entry + " allocates " + allocated + " bytes in a second");
        }
        finally
        {
            kit.close();
            game.close();
        }
    }
}
