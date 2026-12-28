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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.ShortSoundCache;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.FakeWindowAppearance;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.WindowAppearance;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.LoopState;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.runtime.SceneFlow;
import com.b3dgs.lionengine.runtime.SceneFlowBuilder;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link GameLaunch} and the {@link GameContext} it gives, as a launcher uses them, on the headless platform: the
 * options applied, the devices, the sounds and the saves given to the game, and the close in its order (ADR-0487).
 */
final class GameLaunchTest
{
    /** Title of the game. */
    private static final String TITLE = "Game";
    /** Logical width. */
    private static final int WIDTH = 32;
    /** Logical height. */
    private static final int HEIGHT = 16;
    /** Key of a sound. */
    private static final ResourceKey SOUND = new ResourceKey("sound.wav");
    /** Samples of the sound, one second. */
    private static final int SAMPLES = 8_000;
    /** Bytes of a sample, 16 bits. */
    private static final int SAMPLE_BYTES = 2;
    /** Bytes of the header of a WAV file. */
    private static final int WAV_HEADER = 44;
    /** Bytes of its format chunk. */
    private static final int WAV_FORMAT = 16;
    /** Action of the input state. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Key of a save. */
    private static final ResourceKey SAVE = new ResourceKey("save.json");

    /** What happened, in order. */
    private final List<String> events = new ArrayList<>();
    /** The lines logged. */
    private final List<String> lines = new ArrayList<>();
    /** The time. */
    private final ControllableClock clock = new ControllableClock();
    /** The platform. */
    private final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT);
    /** The options. */
    private LaunchOptions options = LaunchOptions.of(TITLE, WIDTH, HEIGHT).withLog(log());

    /**
     * Creates the test.
     */
    GameLaunchTest()
    {
        super();
    }

    /**
     * Creates a WAV file of one silent second.
     *
     * @return The bytes of the file.
     */
    private static byte[] silence()
    {
        final int data = SAMPLES * SAMPLE_BYTES;
        return ByteBuffer.allocate(WAV_HEADER + data)
                         .order(ByteOrder.LITTLE_ENDIAN)
                         .put("RIFF".getBytes(StandardCharsets.US_ASCII))
                         .putInt(WAV_HEADER + data - 8)
                         .put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII))
                         .putInt(WAV_FORMAT)
                         .putShort((short) 1)
                         .putShort((short) 1)
                         .putInt(SAMPLES)
                         .putInt(data)
                         .putShort((short) SAMPLE_BYTES)
                         .putShort((short) WAV_FORMAT)
                         .put("data".getBytes(StandardCharsets.US_ASCII))
                         .putInt(data)
                         .array();
    }

    /**
     * Creates a log that keeps every line.
     *
     * @return The log.
     */
    private Log log()
    {
        final Log log = new Log((level, message, error) -> lines.add(level + " " + message));
        log.setLevel(LogLevel.INFO);
        return log;
    }

    /**
     * Creates the launch.
     *
     * @return The launch.
     */
    private GameLaunch launch()
    {
        return new GameLaunch(options, platform, new RecordingBackend(), clock);
    }

    /**
     * Creates a scene that tells its exit.
     *
     * @param failure The failure of its exit, {@code null} for none.
     * @return The scene.
     */
    private Scene scene(RuntimeException failure)
    {
        return new TestScene(events, failure);
    }

    /**
     * Runs one step.
     */
    private void step()
    {
        clock.advance(options.loop().stepNanos());
        platform.iterate();
    }

    /**
     * The window gets the title, and the icon when the options hold one.
     */
    @Test
    void testAppearance()
    {
        final FakeWindowAppearance appearance = new FakeWindowAppearance();
        platform.setCapability(WindowAppearance.class, appearance);
        final WindowIcon before = appearance.getIcon();
        launch();

        assertEquals(TITLE, appearance.getTitle());
        assertSame(before, appearance.getIcon());

        final WindowIcon icon = new WindowIcon(1, 1, new int[1]);
        options = options.withIcon(icon);
        launch();

        assertSame(icon, appearance.getIcon());
        assertTrue(lines.isEmpty(), lines::toString);
    }

    /**
     * Without a window, the log tells that the title and the icon are not shown.
     */
    @Test
    void testNoWindow()
    {
        launch();

        assertEquals(1, lines.size());
        assertTrue(lines.get(0).startsWith("INFO No window"), lines::toString);
    }

    /**
     * The game gets what the launcher was created with, and defaults for the rest: silent, without a device nor a
     * gamepad, its saves in memory, a command buffer of the default capacity.
     */
    @Test
    void testDefaults()
    {
        final RecordingBackend renderer = new RecordingBackend();
        final GameLaunch launch = new GameLaunch(options, platform, renderer, clock);
        final GameContext context = launch.getContext();

        assertSame(options, context.getOptions());
        assertSame(platform, context.getPlatform());
        assertSame(renderer, context.getRenderer());
        assertSame(clock, context.getClock());
        assertSame(launch.getInbox(), context.getWiring().getInbox());
        assertNull(context.getDevice());
        assertEquals(0, context.getGamepads().getGamepadCount());
        final Gamepads gamepads = context.getGamepads();
        assertThrows(IllegalArgumentException.class, () -> gamepads.getGamepad(0));
        assertInstanceOf(SilentAudioBackend.class, context.getAudioBackend());
        context.getSaves().write(SAVE, new byte[1]);
        assertEquals(1, context.getSaves().list("").size());
        assertEquals(LaunchOptions.DEFAULT_COMMAND_CAPACITY, context.getWiring().getCommands().getCapacity());
    }

    /**
     * The command buffer of the frame has the capacity of the options from the start.
     */
    @Test
    void testCommandCapacity()
    {
        options = options.withCommandCapacity(4096);

        assertEquals(4096, launch().getContext().getWiring().getCommands().getCapacity());
    }

    /**
     * The loop runs at the update rate of the options.
     */
    @Test
    void testUpdateRate()
    {
        options = options.withUpdateRate(50);
        final GameLaunch launch = launch();
        final double[] steps = new double[1];
        launch.start(context -> new TestScene(events, null)
        {
            @Override
            public void update(double stepSeconds)
            {
                steps[0] = stepSeconds;
            }
        });
        step();
        step();

        assertEquals(0.02, steps[0], 0.0);
    }

    /**
     * An input state added by the game follows the built-in device and every gamepad.
     */
    @Test
    void testInput()
    {
        final GameLaunch launch = launch();
        final InputState other = new InputState(new BindingsBuilder().build());
        final FakeDevice device = new FakeDevice(launch.getInbox(), other);
        final FakeDevice gamepad = new FakeDevice(launch.getInbox(), other, 1, true);
        launch.setDevice(device);
        launch.setGamepads(new OneGamepad(gamepad));
        final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                     .bind(JUMP, GamepadButton.A)
                                                                     .build());
        launch.start(context ->
        {
            assertSame(device, context.getDevice());
            assertSame(gamepad, context.getGamepads().getGamepad(0));
            context.addInput(state);
            return scene(null);
        });
        step();
        device.press(Key.SPACE);
        step();
        assertTrue(state.wasPressed(JUMP));

        device.release(Key.SPACE);
        step();
        assertFalse(state.isDown(JUMP));

        gamepad.press(GamepadButton.A);
        step();
        assertTrue(state.wasPressed(JUMP));
    }

    /**
     * The audio system is created once over the backend of the launcher, pauses in the background, and its sounds stop
     * at the close, before the game releases them; the launcher closes the backend itself.
     */
    @Test
    void testAudio()
    {
        final GameLaunch launch = launch();
        final FakeAudioBackend backend = new FakeAudioBackend(launch.getInbox());
        launch.setAudioBackend(backend);
        final MemoryProvider files = new MemoryProvider();
        new SaveStore(files).write(SOUND, silence());
        launch.start(context ->
        {
            assertSame(backend, context.getAudioBackend());
            final Audio audio = context.getAudio();
            assertSame(audio, context.getAudio());
            audio.play(new ShortSoundCache(new Resources(files)).load(SOUND));
            context.onClose(() -> events.add("playing " + backend.getPlayingCount()));
            return scene(null);
        });
        step();
        assertEquals(1, backend.getPlayingCount());

        platform.post(PlatformEvent.Kind.BACKGROUND);
        step();
        assertTrue(backend.isOutputPaused());

        launch.close();
        assertEquals(List.of("exit", "playing 0"), events);
        assertFalse(backend.isClosed());
    }

    /**
     * A game that gave the wiring its own audio system cannot ask for the one of the context.
     */
    @Test
    void testOwnAudio()
    {
        final GameContext context = launch().getContext();
        context.getWiring().attachAudio(new Audio(context.getAudioBackend()));

        assertThrows(IllegalStateException.class, context::getAudio);
    }

    /**
     * The saves are opened under the name of the options, and stay in memory without a name.
     */
    @Test
    void testStorage()
    {
        final MemoryProvider folder = new MemoryProvider();
        final GameLaunch unnamed = launch();
        unnamed.openStorage((name, log, limit) -> new SaveStore(folder));
        unnamed.getContext().getSaves().write(SAVE, new byte[1]);
        assertFalse(folder.has(SAVE));

        options = options.withStorage("my-game");
        final GameLaunch named = launch();
        named.openStorage((name, log, limit) ->
        {
            events.add(name);
            return new SaveStore(folder);
        });
        final byte[] data =
        {
            1, 2
        };
        named.getContext().getSaves().write(SAVE, data);

        assertEquals(List.of("my-game"), events);
        assertArrayEquals(data, named.getContext().getSaves().read(SAVE, (key, content) -> content));
        assertTrue(folder.has(SAVE));
    }

    /**
     * The saves have the read limit of the options, under a name and in memory: a save longer than the default limit is
     * read, and one longer than the limit is refused.
     *
     * @throws IOException If a file cannot be written in memory.
     */
    @Test
    void testStorageReadLimit() throws IOException
    {
        final ResourceKey above = new ResourceKey("above.bin");
        final int limit = SaveStore.DEFAULT_READ_LIMIT + 1;
        final MemoryProvider folder = new MemoryProvider();
        write(folder, SAVE, limit);
        write(folder, above, limit + 1);
        options = options.withStorage("my-game", limit);
        final GameLaunch named = launch();
        named.openStorage((name, log, bytes) -> new SaveStore(folder, bytes));
        final SaveStore saves = named.getContext().getSaves();

        assertArrayEquals(new byte[limit], saves.read(SAVE, (key, content) -> content));
        assertThrows(ResourceException.class, () -> saves.read(above, (key, content) -> content));

        options = options.withStorage(null, 1);
        final GameLaunch unnamed = launch();
        unnamed.openStorage((name, log, bytes) -> new SaveStore(folder));
        final SaveStore memory = unnamed.getContext().getSaves();
        final byte[] tooLong = new byte[2];
        assertThrows(IllegalArgumentException.class, () -> memory.write(SAVE, tooLong));
    }

    /**
     * Writes a file of zeros.
     *
     * @param folder The provider.
     * @param key The key of the file.
     * @param size The size of the file, in bytes.
     * @throws IOException If the file cannot be written.
     */
    private static void write(MemoryProvider folder, ResourceKey key, int size) throws IOException
    {
        try (OutputStream output = folder.openWrite(key))
        {
            output.write(new byte[size]);
        }
    }

    /**
     * A folder that cannot be used is logged once, the saves are off and kept in memory, and the launch goes on.
     */
    @Test
    void testStorageOff()
    {
        options = options.withStorage("my-game");
        final GameLaunch launch = launch();
        lines.clear();
        launch.openStorage((name, log, limit) -> SaveStore.openOrOff((File) null, log, limit));
        launch.getContext().getSaves().write(SAVE, new byte[1]);

        assertTrue(launch.getContext().getSaves().isOff());
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).startsWith("WARNING No folder"), lines::toString);
    }

    /**
     * The scenes are left first, then the tasks run from the last one added to the first, once.
     */
    @Test
    void testClose()
    {
        final GameLaunch launch = launch();
        launch.start(context ->
        {
            context.onClose(() -> events.add("first"));
            context.onClose(() -> events.add("last"));
            return scene(null);
        });
        step();
        launch.getContext().getWiring().stop();
        step();
        assertEquals(LoopState.STOPPED, launch.getContext().getWiring().getLoop().getState());

        launch.close();
        launch.close();

        assertEquals(List.of("exit", "last", "first"), events);
    }

    /**
     * A failure of a step of the close does not keep the next ones from running; the first one is thrown.
     */
    @Test
    void testCloseFailures()
    {
        final GameLaunch launch = launch();
        final IllegalStateException first = new IllegalStateException("exit");
        final IllegalStateException second = new IllegalStateException("release");
        launch.start(context ->
        {
            context.onClose(() -> events.add("released"));
            context.onClose(() ->
            {
                throw second;
            });
            return scene(first);
        });
        step();

        final IllegalStateException thrown = assertThrows(IllegalStateException.class, launch::close);
        assertSame(first, thrown);
        assertArrayEquals(new Throwable[]
        {
            second
        }, thrown.getSuppressed());
        assertEquals(List.of("exit", "released"), events);
    }

    /**
     * What a game asked for before its creation failed is released by the close.
     */
    @Test
    void testFactoryFailure()
    {
        final IllegalStateException failure = new IllegalStateException("load");
        final GameLaunch launch = launch();
        final GameFactory factory = context ->
        {
            context.onClose(() -> events.add("released"));
            throw failure;
        };
        assertSame(failure, assertThrows(IllegalStateException.class, () -> launch.start(factory)));
        launch.close();

        assertEquals(List.of("released"), events);
    }

    /**
     * A factory that started a scene flow returns no scene: the flow gives the first one.
     */
    @Test
    void testSceneFlow()
    {
        final Scene scene = scene(null);
        final SceneFlow<GameContext> flow = new SceneFlowBuilder<GameContext>().scene("game:level", context -> scene)
                                                                               .start("game:level")
                                                                               .build();
        final GameLaunch launch = launch();
        launch.start(context ->
        {
            flow.start(context, context.getWiring().getScenes(), context.getWiring().getLoop());
            return null;
        });
        step();

        assertSame(scene, launch.getContext().getWiring().getScenes().getActive());
    }

    /**
     * Missing arguments, a factory without any scene and a second start are refused.
     */
    @Test
    void testRefusals()
    {
        final RecordingBackend renderer = new RecordingBackend();
        assertThrows(IllegalArgumentException.class, () -> new GameLaunch(null, platform, renderer, clock));
        assertThrows(IllegalArgumentException.class, () -> new GameLaunch(options, null, renderer, clock));
        assertThrows(IllegalArgumentException.class, () -> new GameLaunch(options, platform, null, clock));
        assertThrows(IllegalArgumentException.class, () -> new GameLaunch(options, platform, renderer, null));
        final GameLaunch launch = launch();
        assertThrows(IllegalArgumentException.class, () -> launch.setDevice(null));
        assertThrows(IllegalArgumentException.class, () -> launch.setGamepads(null));
        assertThrows(IllegalArgumentException.class, () -> launch.setAudioBackend(null));
        assertThrows(IllegalArgumentException.class, () -> launch.openStorage(null));
        assertThrows(IllegalArgumentException.class, () -> launch.start(null));
        final GameContext context = launch.getContext();
        assertThrows(IllegalArgumentException.class, () -> context.onClose(null));
        assertThrows(IllegalArgumentException.class, () -> context.addInput(null));
        assertThrows(IllegalStateException.class, () -> launch.start(game -> null));
        final Scene scene = scene(null);
        launch.start(game -> scene);
        assertThrows(IllegalStateException.class, () -> launch.start(game -> scene));
    }

    /**
     * One gamepad slot.
     *
     * @param slot The device of the slot.
     */
    private record OneGamepad(InputDevice slot) implements Gamepads
    {
        @Override
        public int getGamepadCount()
        {
            return 1;
        }

        @Override
        public InputDevice getGamepad(int index)
        {
            return slot;
        }
    }

    /**
     * Scene that tells its exit.
     */
    private static class TestScene implements Scene
    {
        /** What happened. */
        private final List<String> events;
        /** The failure of its exit, {@code null} for none. */
        private final RuntimeException failure;

        /**
         * Creates the scene.
         *
         * @param events What happened.
         * @param failure The failure of its exit, {@code null} for none.
         */
        TestScene(List<String> events, RuntimeException failure)
        {
            this.events = events;
            this.failure = failure;
        }

        @Override
        public void enter()
        {
            // Nothing to load.
        }

        @Override
        public void update(double stepSeconds)
        {
            // Nothing to simulate.
        }

        @Override
        public void render(double alpha, double unscaledDeltaSeconds)
        {
            // Nothing to draw.
        }

        @Override
        public void exit()
        {
            events.add("exit");
            if (failure != null)
            {
                throw failure;
            }
        }
    }
}
