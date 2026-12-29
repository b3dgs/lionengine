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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.examples.shadow.ShadowPanel;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.opengl.GlRenderBackend;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Sharp and soft shadow of {@code render-opengl} on the OpenGL ES 2.0 context of a device (ADR-0603, REQ-SPRITE-023):
 * the panel of the examples is drawn and checked, before and after the activity is stopped and started again, which may
 * lose the context.
 */
@RunWith(AndroidJUnit4.class)
public final class AndroidShadowTest
{
    /** Frames presented before a capture. */
    private static final int SETTLE = 4;

    /** Renderer of the game. */
    private GlRenderBackend renderer;

    /**
     * Creates the test.
     */
    public AndroidShadowTest()
    {
        super();
    }

    /**
     * Reads the logical frame at the center of each of its pixels on the surface, and checks the panel.
     *
     * @param game The game.
     * @return What is not as expected, empty when all is.
     */
    private static String check(SurfaceGame game)
    {
        final int start = game.frames.get();
        assertTrue(SurfaceGame.waitFor(() -> game.frames.get() >= start + SETTLE && game.surfaceWidth > 0));
        final int[] surface = game.capture();
        assertNotNull(surface);
        final PresentationGeometry geometry = game.geometry;
        final int[] frame = new int[ShadowPanel.WIDTH * ShadowPanel.HEIGHT];
        for (int i = 0; i < frame.length; i++)
        {
            final int x = geometry.x() + (int) ((i % ShadowPanel.WIDTH + 0.5) * geometry.scaleX());
            final int y = geometry.y() + (int) ((i / ShadowPanel.WIDTH + 0.5) * geometry.scaleY());
            frame[i] = surface[y * game.surfaceWidth + x];
        }
        return ShadowPanel.check(frame, ShadowPanel.WIDTH, 0, 0);
    }

    /**
     * The panel is drawn as on the other renderers, again after a stop of the activity.
     */
    @Test
    public void testPanel()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.FULL_WINDOW,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          List.of());
        final CommandBuffer[] commands = new CommandBuffer[1];
        final SurfaceGame game = new SurfaceGame(ShadowPanel.WIDTH,
                                                 ShadowPanel.HEIGHT,
                                                 request,
                                                 (textures, buffer) -> commands[0] = buffer);
        try (ActivityScenario<GameActivity> scenario = ActivityScenario.launch(GameActivity.class))
        {
            final ShadowPanel[] panel = new ShadowPanel[1];
            game.beforePresent = () ->
            {
                if (panel[0] == null)
                {
                    panel[0] = new ShadowPanel(renderer);
                }
                commands[0].clear();
                panel[0].render(commands[0], 0, 0);
            };
            scenario.onActivity(activity -> game.start(activity,
                                                       new Resources(new MemoryProvider()),
                                                       backend -> renderer = backend));
            assertEquals("", check(game));
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);
            scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);
            assertEquals("", check(game));
        }
    }
}
