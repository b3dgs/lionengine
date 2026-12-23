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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the CRT page of the menu of Fox Hop, offered as the launcher does it, before the first frame: its row in the
 * options, the page, the display request and the values given to the renderer (REQ-FILTER-001, REQ-FILTER-005,
 * REQ-DOC-001, ADR-0143).
 */
final class CrtMenuTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Number of rows of the options page before the CRT row. */
    private static final int BEFORE_CRT = 5;
    /** Page of the keys. */
    private static final int KEYS = 2;
    /** Page of the CRT. */
    private static final int CRT = 3;

    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private RecordingBackend renderer;
    /** The game. */
    private Game game;

    /**
     * Creates the game.
     */
    @BeforeEach
    void create()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()));
        game.attach(new SilentAudioBackend());
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Starts the game and runs frames.
     *
     * @param count The number of frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a key, with a frame after each.
     *
     * @param code The key.
     * @param times The number of times.
     */
    private void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            game.getInput().press(code);
            frames(1);
            game.getInput().release(code);
            frames(1);
        }
    }

    /**
     * Returns the menu.
     *
     * @return The menu, the active scene.
     */
    private MenuScene menu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Opens the options page.
     */
    private void openOptions()
    {
        tap(Key.DOWN, 1);
        tap(Key.ENTER, 1);
        assertEquals(1, menu().getPage());
    }

    /**
     * Without the CRT the options page has no CRT row: the language takes its row, and the next one leads to the keys.
     */
    @Test
    void testNotOffered()
    {
        game.start();
        frames(2);
        openOptions();

        tap(Key.DOWN, BEFORE_CRT + 1);
        tap(Key.ENTER, 1);

        assertEquals(KEYS, menu().getPage());
    }

    /**
     * With the CRT offered before the first frame, the options page opens the CRT page, which switches the filter on
     * and gives a parameter to the renderer; back returns to the options.
     */
    @Test
    void testCrtPage()
    {
        game.enableCrt();
        game.start();
        frames(2);
        openOptions();

        tap(Key.DOWN, BEFORE_CRT);
        tap(Key.ENTER, 1);
        assertEquals(CRT, menu().getPage());
        assertEquals(6, menu().size());

        tap(Key.ENTER, 1);
        assertTrue(game.getDisplay().isCrtOn());
        assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());

        tap(Key.DOWN, 1);
        tap(Key.RIGHT, 1);
        assertEquals("40%", game.getDisplay().getCrtParameterLabel(DisplayOptions.CRT_SCANLINE));
        assertEquals(0.4F, renderer.getParameter(OutputFilter.CRT, "scanline"), 0.0F);

        tap(Key.ESCAPE, 1);
        assertEquals(1, menu().getPage());
    }

    /**
     * With the CRT offered, as the launchers offer it, the options page has eleven options and reaches the help line:
     * the panel behind them stops above that line, at the row 339, instead of passing under it (ADR-0301).
     */
    @Test
    void testPanel()
    {
        game.enableCrt();
        game.start();
        frames(2);
        openOptions();
        frames(1);

        final int white = game.getAssets().getWhite().getTexture();
        final RecordedCommand panel = renderer.getLastFrame()
                                              .stream()
                                              .filter(command -> command.getTexture() == white)
                                              .findFirst()
                                              .orElseThrow();
        assertEquals(9, menu().size());
        assertEquals(136.0F, panel.getX());
        assertEquals(74.0F, panel.getY());
        assertEquals(368.0F, panel.getScaleX() * panel.getSourceWidth());
        assertEquals(257.0F, panel.getScaleY() * panel.getSourceHeight());
    }

    /**
     * A menu built before the CRT was offered lists it once it is entered again.
     */
    @Test
    void testOfferedLate()
    {
        game.start();
        frames(2);
        game.enableCrt();
        game.showMatch();
        frames(2);
        game.showMenu();
        frames(2);
        openOptions();

        tap(Key.DOWN, BEFORE_CRT);
        tap(Key.ENTER, 1);

        assertEquals(CRT, menu().getPage());
    }
}
