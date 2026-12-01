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
package com.b3dgs.lionengine.examples.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.runtime.SceneManager;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link SoundCheck} headless, on {@link FakeAudioBackend} and the files packaged for {@link SoundCheckDesktop}
 * ({@link SoundFiles}):
 * the OGG music streams, looping, from the entry; the chime plays at the first step then once a second; the light
 * flashes and dims; the master pause holds the output; the exit stops the music and releases the sounds and the
 * textures (REQ-AUDIO-001, REQ-AUDIO-002, REQ-DOC-001, ADR-0126).
 */
final class SoundCheckTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Format of the sounds of the example. */
    private static final PcmFormat FORMAT = new PcmFormat(22_050, PcmFormat.MONO);
    /** Tolerance on the opacity of the light. */
    private static final double EPSILON = 1.0E-3;
    /** Side of the light texture, in pixels. */
    private static final int LIGHT = 64;

    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Renderer recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Commands of the frame. */
    private final CommandBuffer commands = new CommandBuffer(SoundCheck.WIDTH, SoundCheck.HEIGHT, 4);
    /** Scenes. */
    private final SceneManager scenes = new SceneManager();
    /** Loop of the game. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, clock, new Log(), scenes, (alpha, delta) ->
    {
        commands.clear();
        scenes.render(alpha, delta);
        backend.present(commands);
    });
    /** Audio backend of the test. */
    private final FakeAudioBackend audioBackend = new FakeAudioBackend(loop.getInbox());
    /** Audio system. */
    private final Audio audio = new Audio(audioBackend);
    /** Scene under test. */
    private final SoundCheck scene = new SoundCheck(audio,
                                                    SoundFiles.createResources(),
                                                    backend.getTextureStore(),
                                                    commands);

    /**
     * Creates the test: the scene active after a first iteration.
     */
    SoundCheckTest()
    {
        scenes.switchTo(scene);
        loop.iterate();
    }

    /**
     * Runs iterations of one step each.
     *
     * @param steps The number of steps.
     */
    private void steps(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            clock.advance(STEP_NANOS);
            loop.iterate();
        }
    }

    /**
     * Returns the opacity of the light in the last frame.
     *
     * @return The opacity.
     */
    private double light()
    {
        final List<RecordedCommand> frame = backend.getLastFrame();
        return frame.stream().filter(command -> command.getSourceWidth() == LIGHT).findFirst().orElseThrow().getAlpha();
    }

    /**
     * Entering streams the OGG music, looping, and loads the WAV chime, both decoded at their rate.
     */
    @Test
    void testEnter()
    {
        assertTrue(scene.getMusic().isStreamed());
        assertTrue(scene.getMusic().isLooping());
        assertTrue(scene.getMusic().isPlaying());
        assertTrue(scene.getMusicVoice() > AudioBackend.NO_VOICE);
        assertEquals(FORMAT, scene.getMusic().getFormat());
        assertEquals(FORMAT, scene.getChime().getFormat());
        assertEquals(0.4, scene.getChime().getDuration(), EPSILON);
        assertEquals(1, audioBackend.getStreams().size());
    }

    /**
     * The chime plays at the first step, then once a second.
     */
    @Test
    void testChimes()
    {
        steps(1);
        assertEquals(1, scene.getChimes());
        assertEquals(1, audioBackend.getPlayed().size());
        steps(RATE - 1);
        assertEquals(1, scene.getChimes());
        steps(1);
        assertEquals(2, scene.getChimes());
        steps(2 * RATE);
        assertEquals(4, scene.getChimes());
        assertEquals(4, audioBackend.getPlayed().size());
    }

    /**
     * The light is full at a chime, dims within the flash, and a dot is drawn per chime.
     */
    @Test
    void testLight()
    {
        steps(1);
        assertEquals(1.0, light(), EPSILON);
        steps(RATE / 2);
        assertEquals(0.2, light(), EPSILON);
        assertEquals(2, backend.getLastFrame().size());
        steps(RATE / 2);
        assertEquals(3, backend.getLastFrame().size());
    }

    /**
     * The master pause holds the output of the backend, as the wiring does in the background.
     */
    @Test
    void testMasterPause()
    {
        audio.setMasterPaused(true);
        assertTrue(audioBackend.isOutputPaused());
        audio.setMasterPaused(false);
        assertFalse(audioBackend.isOutputPaused());
    }

    /**
     * Exiting stops the music and releases the sounds and the textures.
     */
    @Test
    void testExit()
    {
        steps(1);
        final int texture = backend.getLastFrame().get(0).getTexture();
        assertTrue(backend.isAlive(texture));

        scenes.clear();

        assertFalse(audioBackend.isPlaying(scene.getMusicVoice()));
        assertTrue(scene.getMusic().isReleased());
        assertTrue(scene.getChime().isReleased());
        assertFalse(backend.isAlive(texture));
    }

    /**
     * A file that is not packaged is refused with an exception naming it.
     */
    @Test
    void testMissingFile()
    {
        final ResourceKey missing = new ResourceKey("missing.wav");

        final IOException exception = assertThrows(IOException.class, () -> SoundFiles.open(missing));

        assertTrue(exception.getMessage().contains("missing.wav"));
    }
}
