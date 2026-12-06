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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests that {@link DisplayOptions}, {@link CrtOptions} and {@link KeySlots} give and take their state in a settings
 * file: the screen mode, the sizes and the CRT come back and are requested from the platform, a choice the platform
 * does not offer keeps the current one with a warning, and the CRT read before it is offered applies once it is
 * (REQ-SAVE-006, REQ-SAVE-007, ADR-0193).
 */
final class DisplaySaveTest
{
    /** The texts, in English. */
    private static final GameStrings STRINGS = TestStrings.create();
    /** Logical frame width. */
    private static final int WIDTH = 320;
    /** Logical frame height. */
    private static final int HEIGHT = 180;
    /** Format of the documents of the tests. */
    private static final String FORMAT = "showcase.test.settings";
    /** Key of the documents of the tests. */
    private static final ResourceKey KEY = new ResourceKey("test/settings.json");
    /** Large display mode of the fake monitor. */
    private static final DisplayMode LARGE = new DisplayMode(1920, 1080, 60, 32);
    /** Small display mode of the fake monitor. */
    private static final DisplayMode SMALL = new DisplayMode(1280, 720, 60, 32);

    /** The saves, whose log keeps the warnings. */
    private final SettingsFixture saves = new SettingsFixture();
    /** The platform of the options written. */
    private final HeadlessPlatform first = platform(true);
    /** The renderer of the platform of the options written. */
    private final RecordingBackend firstRenderer = renderer(first);

    /**
     * Creates and starts a platform with a monitor.
     *
     * @param full {@code true} if the monitor offers the full screen mode too.
     * @return The platform.
     */
    private HeadlessPlatform platform(boolean full)
    {
        final HeadlessPlatform created = new HeadlessPlatform(WIDTH,
                                                              HEIGHT,
                                                              DisplayOptions.initialRequest(WIDTH, HEIGHT),
                                                              saves.getLog().getSink());
        created.setDisplayModes(List.of(SMALL, LARGE));
        created.setScreenModeSupported(ScreenMode.FULL_SCREEN, full);
        return created;
    }

    /**
     * Attaches a CRT renderer to a platform and starts it.
     *
     * @param platform The platform.
     * @return The renderer.
     */
    private static RecordingBackend renderer(HeadlessPlatform platform)
    {
        final RecordingBackend renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, () -> 0L, new Log(), step ->
        {
            // Nothing is updated.
        }, (alpha, delta) -> renderer.present(new CommandBuffer(WIDTH, HEIGHT, 1)));
        platform.start(loop, loop.getInbox());
        return renderer;
    }

    /**
     * Writes a document holding the display options.
     *
     * @param display The options.
     * @return The document.
     */
    private static byte[] write(DisplayOptions display)
    {
        final JsonWriter writer = new JsonWriter().beginObject()
                                                  .name(Configuration.FORMAT)
                                                  .value(FORMAT)
                                                  .name(Configuration.VERSION)
                                                  .value(1);
        display.write(writer);
        return writer.endObject().toBytes();
    }

    /**
     * Reads a document with the display options.
     *
     * @param display The options.
     * @param data The document.
     */
    private void read(DisplayOptions display, byte[] data)
    {
        display.read(SettingsReader.parse(KEY, data, FORMAT, 1, saves.getLog()));
    }

    /**
     * Writes a document of the display members in the object {@code display}.
     *
     * @param members The members of the object, such as {@code "screen": "WINDOWED"}.
     * @return The document.
     */
    private static byte[] document(String members)
    {
        return ("{\"format\": \"" + FORMAT + "\", \"version\": 1, \"display\": {" + members + "}}")
                .getBytes(StandardCharsets.UTF_8);
    }

    /**
     * The screen mode, the sizes and the CRT written by a display come back in another one over the same monitor, and
     * the platform is asked for them; the CRT is requested once it is offered.
     */
    @Test
    void testRoundTrip()
    {
        final DisplayOptions written = new DisplayOptions(first, WIDTH, HEIGHT);
        written.enableCrt(firstRenderer);
        while (!"FULL SCREEN".equals(written.getScreenLabel(STRINGS)))
        {
            written.cycleScreen(1);
        }
        written.cycleResolution(1);
        written.cycleScreen(-1);
        written.cycleResolution(1);
        written.toggleCrt();
        written.cycleCrtParameter(DisplayOptions.CRT_SCANLINE, 1);
        written.cycleCrtParameter(DisplayOptions.CRT_CURVATURE, -1);
        final byte[] data = write(written);

        final HeadlessPlatform second = platform(true);
        final RecordingBackend renderer = renderer(second);
        final DisplayOptions read = new DisplayOptions(second, WIDTH, HEIGHT);
        read(read, data);
        assertEquals(written.getScreenLabel(STRINGS), read.getScreenLabel(STRINGS));
        assertEquals(written.getResolutionLabel(STRINGS), read.getResolutionLabel(STRINGS));
        assertFalse(read.isCrtOn());
        assertFalse(read.hasCrt());

        read.enableCrt(renderer);
        second.iterate();
        assertTrue(read.isCrtOn());
        assertEquals("40%", read.getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertEquals(written.getCrtParameterLabel(DisplayOptions.CRT_CURVATURE),
                     read.getCrtParameterLabel(DisplayOptions.CRT_CURVATURE));
        assertEquals(0.4F, renderer.getParameter(OutputFilter.CRT, "scanline"), 0.0F);
        assertEquals(firstRenderer.getParameter(OutputFilter.CRT, "curvature"),
                     renderer.getParameter(OutputFilter.CRT, "curvature"),
                     0.0F);
        assertEquals(List.of(OutputFilter.CRT), second.getEffectiveResult().effective().filters());
        assertArrayEqualsDocuments(data, write(read));
        assertEquals(0, saves.getWarnings());
    }

    /**
     * Checks that two documents are the same text.
     *
     * @param expected The expected document.
     * @param actual The document written.
     */
    private static void assertArrayEqualsDocuments(byte[] expected, byte[] actual)
    {
        assertEquals(new String(expected, StandardCharsets.UTF_8), new String(actual, StandardCharsets.UTF_8));
    }

    /**
     * A display read after the CRT is offered gives the values to the renderer at once.
     */
    @Test
    void testReadAfterOffered()
    {
        final DisplayOptions written = new DisplayOptions(first, WIDTH, HEIGHT);
        written.enableCrt(firstRenderer);
        written.toggleCrt();
        written.cycleCrtParameter(DisplayOptions.CRT_MASK, 2);
        final byte[] data = write(written);

        final HeadlessPlatform second = platform(true);
        final RecordingBackend renderer = renderer(second);
        final DisplayOptions read = new DisplayOptions(second, WIDTH, HEIGHT);
        read.enableCrt(renderer);
        read(read, data);

        assertTrue(read.isCrtOn());
        assertEquals(0.2F, renderer.getParameter(OutputFilter.CRT, "mask"), 0.0F);
        assertEquals("20%", read.getCrtParameterLabel(DisplayOptions.CRT_MASK));
        second.iterate();
        assertEquals(List.of(OutputFilter.CRT), second.getEffectiveResult().effective().filters());
    }

    /**
     * A screen mode the platform does not support, a window that is not one of its sizes, a display mode it lacks and a
     * CRT level out of range keep the current choice, each with a warning; the other members are read.
     */
    @Test
    void testNotOffered()
    {
        final HeadlessPlatform second = platform(false);
        final RecordingBackend renderer = renderer(second);
        final DisplayOptions read = new DisplayOptions(second, WIDTH, HEIGHT);
        read.enableCrt(renderer);

        read(read, document("\"screen\": \"FULL_SCREEN\", \"windowWidth\": 640, \"windowHeight\": 360,"
                            + " \"modeWidth\": 800, \"modeHeight\": 600,"
                            + " \"crt\": {\"on\": true, \"scanline\": 11, \"mask\": 3}"));

        assertEquals(3, saves.getWarnings(), saves.getMessages().toString());
        assertEquals("WINDOWED", read.getScreenLabel(STRINGS));
        assertEquals("640X360", read.getResolutionLabel(STRINGS));
        assertTrue(read.isCrtOn());
        assertEquals("30%", read.getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertEquals("30%", read.getCrtParameterLabel(DisplayOptions.CRT_MASK));
    }

    /**
     * A document without the object {@code display}, or with it empty, changes nothing and logs nothing.
     */
    @Test
    void testMissing()
    {
        final DisplayOptions read = new DisplayOptions(first, WIDTH, HEIGHT);
        final String before = new String(write(read), StandardCharsets.UTF_8);

        read(read, ("{\"format\": \"" + FORMAT + "\", \"version\": 1}").getBytes(StandardCharsets.UTF_8));
        read(read, document(""));

        assertEquals(before, new String(write(read), StandardCharsets.UTF_8));
        assertEquals(0, saves.getWarnings());
    }

    /**
     * The keys are written as an array of key names by slot and read back in the same slots; another array keeps the
     * keys, with a warning.
     */
    @Test
    void testKeys()
    {
        final KeySlots keys = new KeySlots(Key.UP, Key.DOWN, Key.SPACE);
        keys.set(2, Key.ENTER);
        final JsonWriter writer = new JsonWriter().beginObject()
                                                  .name(Configuration.FORMAT)
                                                  .value(FORMAT)
                                                  .name(Configuration.VERSION)
                                                  .value(1);
        keys.write(writer, "keys");
        final byte[] data = writer.endObject().toBytes();
        final String expected = """
            "keys": [
                "KEY_UP",
                "KEY_DOWN",
                "KEY_ENTER"
              ]""";
        assertTrue(new String(data, StandardCharsets.UTF_8).contains(expected));

        final KeySlots read = new KeySlots(Key.A, Key.B, Key.C);
        read.read(SettingsReader.parse(KEY, data, FORMAT, 1, saves.getLog()), "keys");
        assertEquals(Key.UP, read.get(0));
        assertEquals(Key.DOWN, read.get(1));
        assertEquals(Key.ENTER, read.get(2));
        assertEquals("ENTER", read.getLabel(2));

        final String repeated = "{\"format\": \"" + FORMAT + "\", \"version\": 1,"
                                + " \"keys\": [\"KEY_A\", \"KEY_A\", \"KEY_B\"]}";
        final byte[] twice = repeated.getBytes(StandardCharsets.UTF_8);
        read.read(SettingsReader.parse(KEY, twice, FORMAT, 1, saves.getLog()), "keys");
        assertEquals(Key.ENTER, read.get(2));
        assertEquals(1, saves.getWarnings());
    }
}
