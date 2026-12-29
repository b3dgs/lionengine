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
package com.b3dgs.lionengine.examples.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.TextEdit;
import com.b3dgs.lionengine.platform.Clipboard;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.FakeClipboard;
import com.b3dgs.lionengine.platform.FakeTextEntry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.TextEntry;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link TextFieldExample} on a headless platform with a fake text entry and a fake clipboard (REQ-DOC-001,
 * REQ-UI-009, ADR-0593).
 */
final class TextFieldExampleTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Creates the test.
     */
    TextFieldExampleTest()
    {
        super();
    }

    /**
     * Presses a key for one step, then releases it.
     *
     * @param scene The scene.
     * @param state The input.
     * @param code The code.
     */
    private static void tap(TextFieldExample scene, InputState state, int code)
    {
        state.press(code);
        scene.update(STEP);
        state.release(code);
        scene.update(STEP);
    }

    /**
     * The name is typed as the page opens, spaces included, corrected and copied; enter goes on to the port, which
     * takes the digits of what is pasted; the entry stops at the end and every image is released.
     */
    @Test
    void testPlay()
    {
        final HeadlessPlatform platform = new HeadlessPlatform(TextFieldExample.WIDTH,
                                                               TextFieldExample.HEIGHT,
                                                               new DisplayRequest(ScreenMode.WINDOWED,
                                                                                  null,
                                                                                  null,
                                                                                  ScalingPolicy.INTEGER,
                                                                                  Collections.emptyList()),
                                                               new Log().getSink());
        final FakeTextEntry entry = new FakeTextEntry();
        final FakeClipboard clipboard = new FakeClipboard();
        platform.setCapability(TextEntry.class, entry);
        platform.setCapability(Clipboard.class, clipboard);
        final InputState state = new InputState(TextFieldExample.bindings());
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = MenuDemoSetup.createResources();
        final ImageCache cache = MenuDemoSetup.createCache(resources, backend);
        final CommandBuffer commands = new CommandBuffer(TextFieldExample.WIDTH, TextFieldExample.HEIGHT, 256);
        final TextFieldExample scene = new TextFieldExample(platform, state, resources, cache, commands, backend);

        scene.enter();
        assertEquals(TextFieldExample.NAME, scene.getEdited());
        assertTrue(entry.isStarted());
        "Ann".codePoints().forEach(state::type);
        state.type(' ');
        tap(scene, state, Key.SPACE);
        state.type('B');
        scene.update(STEP);
        tap(scene, state, Key.HOME);
        tap(scene, state, Key.DELETE);
        state.type('E');
        scene.update(STEP);
        assertEquals("Enn B", scene.getName());
        state.edit(TextEdit.SELECT_ALL);
        state.edit(TextEdit.COPY);
        scene.update(STEP);
        assertEquals("Enn B", clipboard.getText());

        tap(scene, state, Key.ENTER);
        assertEquals(TextFieldExample.PORT, scene.getEdited());
        state.paste("port 77-77\n");
        scene.update(STEP);
        assertEquals("7777", scene.getPort());
        scene.render(0.0, STEP);
        assertTrue(commands.size() > 0);
        tap(scene, state, Key.ENTER);
        assertEquals("", scene.getEdited());
        assertFalse(entry.isStarted());

        scene.exit();
        assertEquals(0, cache.size());
    }
}
