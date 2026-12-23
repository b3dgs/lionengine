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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * A headless Copper Coast for the tests of its views and scenes: the game on the headless platform with the fake audio
 * backend and a fake gamepad, its frames run one update step each, and the render commands of its last frame read back,
 * the texts included.
 */
final class CoastRig implements AutoCloseable
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    static final long FRAME = 16_666_667L;
    /** Highest voice looked at. */
    private static final int VOICES = 2048;

    /** The game. */
    private final Game game;
    /** The platform. */
    private final HeadlessPlatform platform;
    /** The audio backend. */
    private final FakeAudioBackend audio;
    /** The gamepad of the first slot, with motors, not connected. */
    private final FakeDevice pad;
    /** Time of the clock of the loop. */
    private final long[] now = new long[1];

    /**
     * Creates the game and starts it, the menu shown.
     *
     * @param sound {@code true} to attach the fake audio backend, {@code false} for a game without sound.
     */
    CoastRig(boolean sound)
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        // A test drives whole runs, thousands of frames, and reads the commands of the game, never an earlier frame:
        // every frame kept would not fit the heap of a 32-bit JVM (ADR-0396).
        renderer.keepLastFrames(1);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        audio = new FakeAudioBackend(game.getInbox());
        if (sound)
        {
            game.attach(audio);
        }
        pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 1, false);
        pad.setMotors(true);
        game.attachGamepads(List.<InputDevice>of(pad));
        game.start();
        frames(2);
    }

    /**
     * Runs frames, one update step each while the time scale is {@code 1}.
     *
     * @param count The number of frames.
     */
    void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Presses and releases a key or a button, with a frame after each.
     *
     * @param code The input code.
     */
    void tap(int code)
    {
        game.getInput().press(code);
        frames(1);
        game.getInput().release(code);
        frames(1);
    }

    /**
     * Starts a race from the menu, its choice on play.
     *
     * @return The race scene.
     */
    PlayScene play()
    {
        tap(Key.ENTER);
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the render commands of the frame, in the order they are drawn.
     *
     * @return A copy of each command.
     */
    List<RenderCommand> getDrawn()
    {
        return read(game.getCommands());
    }

    /**
     * Returns the render commands of a layer, in the order they are drawn.
     *
     * @param layer The layer.
     * @return A copy of each command.
     */
    List<RenderCommand> getDrawn(int layer)
    {
        return getDrawn().stream().filter(command -> command.getLayer() == layer).toList();
    }

    /**
     * Returns the cells of the display drawn in the frame.
     *
     * @param cell The cell of the sheet of the display.
     * @return A copy of each command that draws it.
     */
    List<RenderCommand> getIcons(int cell)
    {
        final Assets assets = game.getAssets();
        return getDrawn(Hud.LAYER).stream()
                                  .filter(command -> command.getTexture() == assets.getHud().getImage().getTexture())
                                  .filter(command -> command.getSourceX() == assets.getHud().getCellX(cell)
                                                     && command.getSourceY() == assets.getHud().getCellY(cell))
                                  .toList();
    }

    /**
     * Finds a text drawn in the frame by the glyphs it is made of.
     *
     * @param text The text.
     * @param color Its color.
     * @return The first glyph of each place it is drawn at.
     */
    List<RenderCommand> find(CharSequence text, int color)
    {
        final CommandBuffer scratch = new CommandBuffer(Game.WIDTH, Game.HEIGHT, text.length());
        game.getAssets().getFont().draw(scratch, text, 0.0, 0.0, new TextStyle().tint(color));
        final List<RenderCommand> wanted = read(scratch);
        final List<RenderCommand> glyphs = getDrawn(Assets.TEXT_LAYER).stream()
                                                                      .filter(command -> command.getTint() == color)
                                                                      .toList();
        final List<RenderCommand> found = new ArrayList<>();
        for (int from = 0; from + wanted.size() <= glyphs.size(); from++)
        {
            int same = 0;
            while (same < wanted.size() && isSame(wanted.get(same), glyphs.get(from + same)))
            {
                same++;
            }
            if (same == wanted.size())
            {
                found.add(glyphs.get(from));
            }
        }
        return found;
    }

    /**
     * Tells whether a text is drawn in the frame.
     *
     * @param key The key of the text, without a placeholder.
     * @param color Its color.
     * @return {@code true} if it is drawn.
     */
    boolean isShown(String key, int color)
    {
        return !find(game.getStrings().get(key), color).isEmpty();
    }

    /**
     * Tells whether two commands draw the same glyph.
     *
     * @param first The first one.
     * @param second The second one.
     * @return {@code true} if they read the same place of the font.
     */
    private static boolean isSame(RenderCommand first, RenderCommand second)
    {
        return first.getSourceX() == second.getSourceX() && first.getSourceY() == second.getSourceY()
               && first.getSourceWidth() == second.getSourceWidth();
    }

    /**
     * Copies render commands.
     *
     * @param commands The commands.
     * @return A copy of each one, in the order they are drawn.
     */
    private static List<RenderCommand> read(CommandBuffer commands)
    {
        final List<RenderCommand> read = new ArrayList<>();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            final RenderCommand command = new RenderCommand();
            commands.read(rank, command);
            read.add(command);
        }
        return read;
    }

    /**
     * Returns the voices of the looping sounds playing: the engine, then the tyres.
     *
     * @return The voices, in the order they started.
     */
    List<Integer> getLoops()
    {
        final List<Integer> loops = new ArrayList<>();
        for (int voice = 0; voice < VOICES; voice++)
        {
            if (audio.isLooping(voice))
            {
                loops.add(Integer.valueOf(voice));
            }
        }
        return loops;
    }

    /**
     * Counts the voices playing on one side.
     *
     * @param pan The pan.
     * @return The number of voices with that pan.
     */
    int countPanned(double pan)
    {
        int count = 0;
        for (int voice = 0; voice < VOICES; voice++)
        {
            if (audio.isPlaying(voice) && audio.getPan(voice) == pan)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the game.
     *
     * @return The game.
     */
    Game getGame()
    {
        return game;
    }

    /**
     * Returns the audio backend.
     *
     * @return The backend, attached or not.
     */
    FakeAudioBackend getAudio()
    {
        return audio;
    }

    /**
     * Returns the gamepad.
     *
     * @return The gamepad of the first slot.
     */
    FakeDevice getPad()
    {
        return pad;
    }

    @Override
    public void close()
    {
        game.close();
    }
}
