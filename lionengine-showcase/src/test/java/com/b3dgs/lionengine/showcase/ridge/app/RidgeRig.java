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
package com.b3dgs.lionengine.showcase.ridge.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.ShowcaseMenu;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * A headless Windfall Ridge for the tests of its scenes: the game on the headless platform with the fake audio backend
 * and two gamepad slots, its frames run one update step each, the menu played by its options, and the texts of the last
 * frame read back.
 */
final class RidgeRig implements AutoCloseable
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    static final long FRAME = 16_666_667L;
    /** Most rows of a page. */
    private static final int MAX_ROWS = 16;
    /** Most frames of a wait: ten minutes. */
    private static final int LIMIT = 36_000;

    /** The game. */
    private final Game game;
    /** The platform. */
    private final HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private final RecordingBackend renderer = new RecordingBackend(OutputFilter.CRT);
    /** The audio backend. */
    private final FakeAudioBackend audio;
    /** The gamepad slots, with motors, not connected. */
    private final List<FakeDevice> pads;
    /** Time of the clock of the loop. */
    private final long[] now = new long[1];

    /**
     * Creates the game and starts it, the menu shown.
     */
    RidgeRig()
    {
        this(null, false);
    }

    /**
     * Creates the game and starts it as a launcher does, the menu shown.
     *
     * @param saves The saves it keeps its settings in, {@code null} for none.
     */
    RidgeRig(SettingsFixture saves)
    {
        this(saves, false);
    }

    /**
     * Creates the game and starts it as a launcher does, the menu shown.
     *
     * @param saves The saves it keeps its settings in, {@code null} for none.
     * @param touch {@code true} to play it by touch.
     */
    RidgeRig(SettingsFixture saves, boolean touch)
    {
        this(saves, touch, null);
    }

    /**
     * Creates the game and starts it as a launcher does, the menu shown.
     *
     * @param saves The saves it keeps its settings in, {@code null} for none.
     * @param touch {@code true} to play it by touch.
     * @param backend The audio backend it plays on, {@code null} for the one that records.
     */
    RidgeRig(SettingsFixture saves, boolean touch, AudioBackend backend)
    {
        final Log log = saves == null ? new Log() : saves.getLog();
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        log.getSink());
        platform.setDisplayModes(List.of(new DisplayMode(1920, 1080, 60, 32)));
        // A test plays whole matches, thousands of frames: every frame kept would not fit the heap of a 32-bit JVM
        renderer.keepLastFrames(1);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], log));
        if (saves != null)
        {
            game.keepSettings(saves.getStore());
        }
        game.enableNetwork();
        game.enableCrt();
        if (touch)
        {
            game.enableTouch();
        }
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(backend == null ? audio : backend);
        final InputState idle = new InputState(new BindingsBuilder().build());
        pads = List.of(new FakeDevice(game.getInbox(), idle, 1, false),
                       new FakeDevice(game.getInbox(), idle, 2, false));
        pads.forEach(pad -> pad.setMotors(true));
        game.attachGamepads(List.<InputDevice>copyOf(pads));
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
     * Runs frames until a state is reached.
     *
     * @param state The state.
     * @return The number of frames run.
     */
    int until(BooleanSupplier state)
    {
        int count = 0;
        while (!state.getAsBoolean())
        {
            frames(1);
            count++;
            assertTrue(count < LIMIT, "Never reached");
        }
        return count;
    }

    /**
     * Touches a place of the frame with the first finger, a frame long, as an adapter of a touch screen does.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     */
    void tapAt(double x, double y)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        frames(2);
        input.setPointer(0, x, y, false);
        input.release(PointerButton.LEFT);
        frames(2);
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
     * Holds a key or a button for some frames.
     *
     * @param code The input code.
     * @param count The number of frames.
     */
    void hold(int code, int count)
    {
        game.getInput().press(code);
        frames(count);
        game.getInput().release(code);
        frames(1);
    }

    /**
     * Moves the choice of the page shown down to an option.
     *
     * @param option The option, of the page shown.
     */
    void choose(MenuOption<Game> option)
    {
        final MenuScene menu = getMenu();
        for (int i = 0; i < MAX_ROWS && menu.getSelected() != option; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals(option, menu.getSelected());
    }

    /**
     * Goes back to the main page, then opens another one from its option.
     *
     * @param option The option of the main page that opens it.
     */
    void openPage(MenuOption<Game> option)
    {
        while (getMenu().getPage() != ShowcaseMenu.MAIN)
        {
            tap(Key.ESCAPE);
        }
        choose(option);
        tap(Key.ENTER);
    }

    /**
     * Starts a match from the menu.
     *
     * @return The match.
     */
    PlayScene play()
    {
        while (getMenu().getPage() != ShowcaseMenu.MAIN)
        {
            tap(Key.ESCAPE);
        }
        choose(Options.PLAY);
        tap(Key.ENTER);
        return getPlay();
    }

    /**
     * Returns the menu, the active scene.
     *
     * @return The menu.
     */
    MenuScene getMenu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the match, the active scene.
     *
     * @return The match.
     */
    PlayScene getPlay()
    {
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Tells whether a text is drawn in the frame, by the glyphs it is made of.
     *
     * @param text The text.
     * @param color Its color.
     * @return {@code true} if it is drawn.
     */
    boolean isDrawn(CharSequence text, int color)
    {
        final CommandBuffer scratch = new CommandBuffer(Game.WIDTH, Game.HEIGHT, text.length());
        game.getAssets().getFont().draw(scratch, text, 0.0, 0.0, new TextStyle().tint(color));
        final List<RenderCommand> wanted = read(scratch);
        final List<RenderCommand> glyphs = getDrawn(Layers.TEXT).stream()
                                                                .filter(command -> command.getTint() == color)
                                                                .toList();
        for (int from = 0; from + wanted.size() <= glyphs.size(); from++)
        {
            int same = 0;
            while (same < wanted.size() && isSame(wanted.get(same), glyphs.get(from + same)))
            {
                same++;
            }
            if (same == wanted.size())
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Tells whether the text of a key is drawn in the frame.
     *
     * @param key The key, without a placeholder.
     * @param color Its color.
     * @return {@code true} if it is drawn.
     */
    boolean isShown(String key, int color)
    {
        return isDrawn(game.getStrings().get(key), color);
    }

    /**
     * Returns the render commands of a layer, in the order they are drawn.
     *
     * @param layer The layer.
     * @return A copy of each command.
     */
    List<RenderCommand> getDrawn(int layer)
    {
        return read(game.getCommands()).stream().filter(command -> command.getLayer() == layer).toList();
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
     * Returns the game.
     *
     * @return The game.
     */
    Game getGame()
    {
        return game;
    }

    /**
     * Returns the platform.
     *
     * @return The platform.
     */
    HeadlessPlatform getPlatform()
    {
        return platform;
    }

    /**
     * Returns the renderer.
     *
     * @return The renderer.
     */
    RecordingBackend getRenderer()
    {
        return renderer;
    }

    /**
     * Returns the audio backend.
     *
     * @return The backend.
     */
    FakeAudioBackend getAudio()
    {
        return audio;
    }

    /**
     * Returns a gamepad.
     *
     * @param slot The slot, from {@code 0}.
     * @return The gamepad, not connected until the test connects it.
     */
    FakeDevice getPad(int slot)
    {
        return pads.get(slot);
    }

    @Override
    public void close()
    {
        game.close();
    }
}
