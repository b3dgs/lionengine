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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.UIManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ViewSceneFactory;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Test of the {@link ViewPanel} without display (desktop-editor.md, "Views of the engine" and "Lifecycle and threads",
 * ADR-0364): a scene presented through {@code AwtRenderBackend} on a canvas never shown, its logical frame captured
 * with the expected pixels; two views at once with different scenes and frames; the whole scale of the frame painted in
 * the component.
 */
final class ViewPanelTest
{
    /** Opaque black, the clear color of the frame. */
    private static final int BLACK = 0xFF000000;
    /** Opaque red. */
    private static final int RED = 0xFFFF0000;
    /** Opaque green. */
    private static final int GREEN = 0xFF00FF00;
    /** Left edge of the square. */
    private static final int X = 10;
    /** Top edge of the square. */
    private static final int Y = 20;
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;

    /** Time of the clock of the views, in nanoseconds. */
    private long nanos;
    /** Views created, closed after each test. */
    private final List<ViewPanel> views = new ArrayList<>();

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        for (final ViewPanel view : views)
        {
            view.close();
        }
    }

    /**
     * Creates a view on the clock of the test.
     *
     * @param registry The registry of the game.
     * @param factory The factory of the scene.
     * @return The view.
     */
    private ViewPanel create(EditorRegistry registry, ViewSceneFactory factory)
    {
        final ViewPanel view = new ViewPanel(registry, factory, () -> nanos, new Log());
        views.add(view);
        return view;
    }

    /**
     * Runs frames of 60 Hz on views.
     *
     * @param frames The number of frames.
     * @param panels The views.
     */
    private void run(int frames, ViewPanel... panels)
    {
        for (int i = 0; i < frames; i++)
        {
            for (final ViewPanel panel : panels)
            {
                panel.iterate();
            }
            nanos += FRAME_NANOS;
        }
    }

    /**
     * Test a view that fills its panel: the frame takes the size of the panel at the next iteration and each time it
     * changes, its listener told once each time; without a size, and in a view that does not fill it, the frame keeps
     * the size of the game.
     */
    @Test
    void testFill()
    {
        final ViewPanel view = create(new EditorRegistry(), backend -> new SquareScene(backend, RED, X, Y));
        final List<Integer> widths = new ArrayList<>();
        view.fill(() -> widths.add(Integer.valueOf(view.getFrame().getWidth())));
        run(1, view);
        assertEquals(EditorRegistry.DEFAULT_LOGICAL_WIDTH, view.getFrame().getWidth());

        view.setSize(1001, 703);
        run(2, view);
        assertEquals(1001, view.getFrame().getWidth());
        assertEquals(703, view.getFrame().getHeight());
        assertEquals(RED, view.getFrame().getRGB(X + 2, Y));
        assertEquals(BLACK, view.getFrame().getRGB(1000, 702));
        assertEquals(1000.0, view.toFrameX(1000));

        view.setSize(200, 100);
        run(1, view);
        assertEquals(200, view.getFrame().getWidth());
        assertEquals(List.of(Integer.valueOf(1001), Integer.valueOf(200)), widths);
        assertThrows(IllegalArgumentException.class, () -> view.fill(null));
    }

    /**
     * Test the frame of a view: a scene presented through {@code AwtRenderBackend} on a canvas never shown, the logical
     * frame of the default size (640 by 360) captured after the present with the pixels of its known command, the rest
     * black.
     */
    @Test
    void testCapture()
    {
        final ViewPanel view = create(new EditorRegistry(), backend -> new SquareScene(backend, RED, X, Y));
        run(1, view);

        final BufferedImage frame = view.getFrame();
        assertEquals(EditorRegistry.DEFAULT_LOGICAL_WIDTH, frame.getWidth());
        assertEquals(EditorRegistry.DEFAULT_LOGICAL_HEIGHT, frame.getHeight());
        assertEquals(RED, frame.getRGB(X, Y));
        assertEquals(RED, frame.getRGB(X + 1, Y + 1));
        assertEquals(BLACK, frame.getRGB(X - 1, Y));
        assertEquals(BLACK, frame.getRGB(X + 2, Y));
        assertEquals(BLACK, frame.getRGB(X, Y + 2));
        assertEquals(BLACK, frame.getRGB(0, 0));

        // The next frame shows the next step: the square one pixel to the right.
        run(1, view);
        assertEquals(1L, view.getView().getSteps());
        assertEquals(BLACK, frame.getRGB(X, Y));
        assertEquals(RED, frame.getRGB(X + 2, Y));
    }

    /**
     * Test two views at once with different scenes and logical frames: each presents and captures its own frame.
     */
    @Test
    void testTwoViews()
    {
        final EditorRegistry small = new EditorRegistry();
        small.setLogicalFrame(64, 48);
        final ViewPanel first = create(new EditorRegistry(), backend -> new SquareScene(backend, RED, X, Y));
        final ViewPanel second = create(small, backend -> new SquareScene(backend, GREEN, Y, X));
        first.getView().pause();
        run(SquareScene.SIDE, first, second);

        assertEquals(0L, first.getView().getSteps());
        assertEquals(1L, second.getView().getSteps());
        assertEquals(64, second.getFrame().getWidth());
        assertEquals(48, second.getFrame().getHeight());
        assertEquals(RED, first.getFrame().getRGB(X, Y));
        assertEquals(BLACK, first.getFrame().getRGB(Y + 1, X));
        assertEquals(GREEN, second.getFrame().getRGB(Y + 1, X));
        assertEquals(BLACK, second.getFrame().getRGB(X, Y));
    }

    /**
     * Test the controls through the view: pause, one step and the time scale reach the loop of the view.
     */
    @Test
    void testControls()
    {
        final ViewPanel view = create(new EditorRegistry(), backend -> new SquareScene(backend, RED, X, Y));
        final EngineView engine = view.getView();
        engine.setTimeScale(EngineView.SCALE_HALF);
        run(61, view);
        assertEquals(30L, engine.getSteps());

        engine.pause();
        run(10, view);
        engine.step();
        run(1, view);
        assertEquals(31L, engine.getSteps());
        assertEquals(RED, view.getFrame().getRGB(X + 31, Y));
    }

    /**
     * Test the whole scale: the largest whole factor that fits, at least 1.
     */
    @Test
    void testFit()
    {
        assertEquals(1, ViewPanel.fit(100, 100, 640, 360));
        assertEquals(1, ViewPanel.fit(1279, 1000, 640, 360));
        assertEquals(2, ViewPanel.fit(1280, 720, 640, 360));
        assertEquals(2, ViewPanel.fit(2000, 1079, 640, 360));
        assertEquals(3, ViewPanel.fit(1920, 1080, 640, 360));
    }

    /**
     * Test the painting: the frame scaled by a whole factor, nearest neighbor, centered, the rest filled with the
     * background of the theme.
     */
    @Test
    void testPaint()
    {
        final EditorRegistry registry = new EditorRegistry();
        registry.setLogicalFrame(16, 8);
        final ViewPanel view = create(registry, backend -> new SquareScene(backend, RED, 1, 1));
        run(1, view);
        final Color background = UIManager.getColor("Panel.background");
        final int expected = background == null ? view.getBackground().getRGB() : background.getRGB();

        view.setSize(40, 20);
        final BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = image.createGraphics();
        view.paint(g);
        g.dispose();

        // Scale 2: the frame of 32 by 16 at (4, 2); the square at (1, 1) of the frame covers (6, 4) to (9, 7).
        assertEquals(expected | BLACK, image.getRGB(0, 0));
        assertEquals(expected | BLACK, image.getRGB(3, 10));
        assertEquals(BLACK, image.getRGB(4, 2));
        assertEquals(RED, image.getRGB(6, 4));
        assertEquals(RED, image.getRGB(9, 7));
        assertEquals(BLACK, image.getRGB(10, 7));
        assertEquals(expected | BLACK, image.getRGB(36, 10));
    }

    /**
     * Test the close: the scene closed, the view no longer iterated, nothing on a second close.
     */
    @Test
    void testClose()
    {
        final ViewPanel view = create(new EditorRegistry(), backend -> new SquareScene(backend, RED, X, Y));
        final SquareScene scene = (SquareScene) view.getView().getScene();
        run(SquareScene.SIDE, view);
        view.close();
        view.close();
        run(SquareScene.SIDE, view);

        assertTrue(scene.isClosed());
        assertFalse(view.getView().isActive());
        assertEquals(1, scene.getSteps());
        final ViewSceneFactory factory = backend -> new SquareScene(backend, RED, X, Y);
        final Log log = new Log();
        assertThrows(IllegalArgumentException.class, () -> new ViewPanel(null, factory, () -> 0L, log));
    }

    /**
     * Test a scene that fails: told once, stopped without stopping the other view, closed without an error.
     */
    @Test
    void testFailure()
    {
        final int[] calls = {0};
        final ViewPanel broken = create(new EditorRegistry(), backend -> new ViewScene()
        {
            @Override
            public void update(double stepSeconds)
            {
                calls[0]++;
                throw new IllegalStateException("Broken scene");
            }

            @Override
            public void render(CommandBuffer buffer, double alpha)
            {
                // Nothing to draw
            }

            @Override
            public void close()
            {
                throw new IllegalStateException("Broken close");
            }
        });
        final RefusalLine line = new RefusalLine(RefusalLine.NAME);
        broken.setFailure(line::stop);
        final SquareScene[] scene = new SquareScene[1];
        final ViewPanel other = create(new EditorRegistry(), backend ->
        {
            scene[0] = new SquareScene(backend, RED, X, Y);
            return scene[0];
        });

        run(5, broken, other);
        assertEquals(1, calls[0]);
        final String message = "The view stopped, open the file again: Broken scene";
        assertEquals(message, line.getLabel().getText());
        line.showPreview(null);
        assertEquals(message, line.getLabel().getText());
        assertTrue(scene[0].getSteps() > 1);

        broken.close();
    }
}
