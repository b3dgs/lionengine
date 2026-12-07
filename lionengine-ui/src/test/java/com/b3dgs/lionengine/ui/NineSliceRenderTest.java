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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageAtlas;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the nine-slice images of a theme drawn by {@link UiScreen} on the recording backend: the recorded commands
 * of an image at the size of the image, larger, at the scale 2 and smaller than its borders, the fallback of a state
 * without image to the image of the normal state under its fill, the background of a list, the images acquired from
 * the cache at the creation of the screen and released at its close, the refusals, and no allocation per frame
 * (REQ-UI-006, ADR-0198 decision 9, ADR-0222).
 *
 * <p>
 * The frame image is 12 by 12 pixels with the borders left 3, top 4, right 2 and bottom 5: its columns are
 * {@code [0, 3)}, {@code [3, 10)} and {@code [10, 12)}, its rows {@code [0, 4)}, {@code [4, 7)} and {@code [7, 12)}.
 * The widgets have empty labels, so that a frame holds only their images and fills.
 * </p>
 */
final class NineSliceRenderTest
{
    /** Layer of the fills and images. */
    private static final int LAYER = 4;
    /** Left edge of the widget. */
    private static final int LEFT = 10;
    /** Top edge of the widget. */
    private static final int TOP = 20;
    /** Size of the frame image. */
    private static final int SIZE = 12;
    /** Key of the frame image. */
    private static final ResourceKey FRAME = new ResourceKey("ui/frame.png");
    /** Key of an image without borders, 4 by 4 pixels. */
    private static final ResourceKey PLAIN = new ResourceKey("ui/plain.png");
    /** Size of the image without borders. */
    private static final int PLAIN_SIZE = 4;
    /** The nine-slice of the frame image. */
    private static final NineSlice FRAME_SLICE = new NineSlice(FRAME, 3, 4, 2, 5);
    /** The nine-slice of the image without borders. */
    private static final NineSlice PLAIN_SLICE = new NineSlice(PLAIN, 0, 0, 0, 0);
    /** Left edge of each column of the frame image. */
    private static final int[] SOURCE_X =
    {
        0, 3, 10
    };
    /** Width of each column of the frame image. */
    private static final int[] SOURCE_WIDTH =
    {
        3, 7, 2
    };
    /** Top edge of each row of the frame image. */
    private static final int[] SOURCE_Y =
    {
        0, 4, 7
    };
    /** Height of each row of the frame image. */
    private static final int[] SOURCE_HEIGHT =
    {
        4, 3, 5
    };
    /** A fill color. */
    private static final int FILL = 0x80102030;
    /** Frames of a round of the allocation test. */
    private static final int FRAMES = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per frame. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Checks the command of a part of the frame image.
     *
     * @param command The command.
     * @param texture The texture of the image.
     * @param column The column of the part in the image.
     * @param row The row of the part in the image.
     * @param columns The left edges then the widths of the three columns in the frame.
     * @param rows The top edges then the heights of the three rows in the frame.
     */
    private static void assertPart(RecordedCommand command,
                                   int texture,
                                   int column,
                                   int row,
                                   int[] columns,
                                   int[] rows)
    {
        final int x = columns[column];
        final int y = rows[row];
        final int width = columns[SliceAxis.SPANS + column];
        final int height = rows[SliceAxis.SPANS + row];
        assertEquals(texture, command.getTexture());
        assertEquals(SOURCE_X[column], command.getSourceX());
        assertEquals(SOURCE_Y[row], command.getSourceY());
        assertEquals(SOURCE_WIDTH[column], command.getSourceWidth());
        assertEquals(SOURCE_HEIGHT[row], command.getSourceHeight());
        assertEquals((float) x, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals(width / (float) SOURCE_WIDTH[column], command.getScaleX());
        assertEquals(height / (float) SOURCE_HEIGHT[row], command.getScaleY());
        assertEquals(0.0F, command.getRotation());
        assertEquals(0.0F, command.getPivotX());
        assertEquals(0.0F, command.getPivotY());
        assertEquals(CommandBuffer.NO_TINT, command.getTint());
        assertEquals(1.0F, command.getAlpha());
        assertEquals(LAYER, command.getLayer());
        assertEquals(BlendMode.NORMAL, command.getBlend());
    }

    /**
     * Checks the nine commands of the frame image over a rectangle, row by row, each row from the left.
     *
     * @param frame The recorded frame.
     * @param first The rank of the first command.
     * @param texture The texture of the image.
     * @param columns The left edges then the widths of the three columns in the frame.
     * @param rows The top edges then the heights of the three rows in the frame.
     * @return The rank after the last command.
     */
    private static int assertNine(List<RecordedCommand> frame, int first, int texture, int[] columns, int[] rows)
    {
        int rank = first;
        for (int row = 0; row < SliceAxis.SPANS; row++)
        {
            for (int column = 0; column < SliceAxis.SPANS; column++)
            {
                final int width = columns[SliceAxis.SPANS + column];
                final int height = rows[SliceAxis.SPANS + row];
                if (width > 0 && height > 0)
                {
                    assertPart(frame.get(rank), texture, column, row, columns, rows);
                    rank++;
                }
            }
        }
        return rank;
    }

    /**
     * Checks a fill command of the shapes of the screen over a rectangle.
     *
     * @param command The command.
     * @param width The width of the rectangle.
     * @param height The height of the rectangle.
     * @param argb The fill color.
     */
    private static void assertFill(RecordedCommand command, int width, int height, int argb)
    {
        assertEquals(1, command.getSourceWidth());
        assertEquals(1, command.getSourceHeight());
        assertEquals((float) LEFT, command.getX());
        assertEquals((float) TOP, command.getY());
        assertEquals((float) width, command.getScaleX());
        assertEquals((float) height, command.getScaleY());
        assertEquals(argb, command.getTint());
        assertEquals(LAYER, command.getLayer());
    }

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The commands of a frame. */
    private CommandBuffer commands;

    /**
     * Creates the fixture with the two images in its resources.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        fixture.addImage(FRAME, SIZE, SIZE);
        fixture.addImage(PLAIN, PLAIN_SIZE, PLAIN_SIZE);
        commands = new CommandBuffer(320, 180, 64);
    }

    /**
     * Releases the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Creates a screen of a theme over the font of the fixture.
     *
     * @param theme The theme.
     * @return The screen, to close.
     */
    private UiScreen createScreen(UiTheme theme)
    {
        return new UiScreen(theme, fixture.getCache(), fixture.getBackend());
    }

    /**
     * Opens a page holding one widget at {@code (LEFT, TOP)}.
     *
     * @param screen The screen.
     * @param widget The widget.
     * @param width The width of the widget.
     * @param height The height of the widget.
     */
    private static void open(UiScreen screen, Widget widget, int width, int height)
    {
        final Page page = new Page(screen);
        page.add(widget);
        widget.setBounds(LEFT, TOP, width, height);
        screen.open(page);
    }

    /**
     * Draws a frame of a screen and records it.
     *
     * @param screen The screen.
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw(UiScreen screen)
    {
        commands.clear();
        screen.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * Returns the texture of an image of the cache.
     *
     * @param key The key of the image, cached.
     * @return The texture handle.
     */
    private int texture(ResourceKey key)
    {
        final Image image = fixture.getCache().acquire(key, ImageCache.DECODED);
        final int texture = image.getTexture();
        image.release();
        return texture;
    }

    /**
     * Over a rectangle of the size of the image, the nine parts are drawn at their size, each where it lies in the
     * image.
     */
    @Test
    void testSizeOfImage()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            open(screen, new Label("frame", ""), SIZE, SIZE);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(9, frame.size());
            assertNine(frame, 0, texture(FRAME), new int[]
            {
                10, 13, 20, 3, 7, 2
            }, new int[]
            {
                20, 24, 27, 4, 3, 5
            });
        }
    }

    /**
     * Over a larger rectangle, the corners are drawn at their size, the top and bottom edges stretched across the width
     * between the corners, the left and right edges across the height between them, and the center over both.
     */
    @Test
    void testLarger()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            open(screen, new Label("frame", ""), 40, 30);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(9, frame.size());
            assertNine(frame, 0, texture(FRAME), new int[]
            {
                10, 13, 48, 3, 35, 2
            }, new int[]
            {
                20, 24, 45, 4, 21, 5
            });
            assertEquals(5.0F, frame.get(1).getScaleX());
            assertEquals(7.0F, frame.get(4).getScaleY());
        }
    }

    /**
     * At the scale 2 of the theme, the borders are drawn twice as large, the edges and the center stretched over what
     * is left.
     */
    @Test
    void testScale()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withScale(2).withImage(WidgetState.NORMAL, FRAME_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            open(screen, new Label("frame", ""), 40, 30);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(9, frame.size());
            assertNine(frame, 0, texture(FRAME), new int[]
            {
                10, 16, 46, 6, 30, 4
            }, new int[]
            {
                20, 28, 40, 8, 12, 10
            });
            assertEquals(2.0F, frame.get(0).getScaleX());
            assertEquals(2.0F, frame.get(0).getScaleY());
        }
    }

    /**
     * Over a rectangle smaller than its borders, the two borders of each axis share its size in proportion to their
     * sizes, {@code floor(4 * 3 / 5) = 2} and {@code floor(6 * 4 / 9) = 2}, and no edge nor center is drawn; over a
     * rectangle as wide as its borders, no center column is drawn.
     */
    @Test
    void testSmallerThanBorders()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            final Label label = new Label("frame", "");
            open(screen, label, 4, 6);
            List<RecordedCommand> frame = draw(screen);

            assertEquals(4, frame.size());
            assertNine(frame, 0, texture(FRAME), new int[]
            {
                10, 12, 12, 2, 0, 2
            }, new int[]
            {
                20, 22, 22, 2, 0, 4
            });

            label.setBounds(LEFT, TOP, 5, SIZE);
            frame = draw(screen);
            assertEquals(6, frame.size());
            assertNine(frame, 0, texture(FRAME), new int[]
            {
                10, 13, 13, 3, 0, 2
            }, new int[]
            {
                20, 24, 27, 4, 3, 5
            });
        }
    }

    /**
     * An image without borders is one command, its center stretched over the rectangle.
     */
    @Test
    void testWithoutBorders()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, PLAIN_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            open(screen, new Label("plain", ""), 20, 10);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(1, frame.size());
            final RecordedCommand command = frame.get(0);
            assertEquals(texture(PLAIN), command.getTexture());
            assertEquals(PLAIN_SIZE, command.getSourceWidth());
            assertEquals(PLAIN_SIZE, command.getSourceHeight());
            assertEquals((float) LEFT, command.getX());
            assertEquals((float) TOP, command.getY());
            assertEquals(5.0F, command.getScaleX());
            assertEquals(2.5F, command.getScaleY());
        }
    }

    /**
     * A state with its own image draws it in place of its fill; a state without image of its own draws the image of
     * the normal state with its fill over it; a theme without images draws the fills alone.
     */
    @Test
    void testFallback()
    {
        final UiTheme framed = new UiTheme(fixture.getFont()).withFillColor(WidgetState.NORMAL, FILL)
                                                            .withFillColor(WidgetState.DISABLED, FILL)
                                                            .withImage(WidgetState.NORMAL, FRAME_SLICE);
        try (UiScreen screen = createScreen(framed))
        {
            final Button button = new Button("button", "");
            open(screen, button, SIZE, SIZE);
            List<RecordedCommand> frame = draw(screen);
            assertEquals(10, frame.size());
            final int rank = assertNine(frame, 0, texture(FRAME), new int[]
            {
                10, 13, 20, 3, 7, 2
            }, new int[]
            {
                20, 24, 27, 4, 3, 5
            });
            assertFill(frame.get(rank), SIZE, SIZE, UiTheme.DEFAULT_FILL_FOCUSED);

            button.setEnabled(false);
            frame = draw(screen);
            assertEquals(10, frame.size());
            assertEquals(texture(FRAME), frame.get(0).getTexture());
            assertFill(frame.get(9), SIZE, SIZE, FILL);
        }

        try (UiScreen screen = createScreen(framed.withImage(WidgetState.FOCUSED, PLAIN_SLICE)))
        {
            open(screen, new Button("button", ""), SIZE, SIZE);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(1, frame.size());
            assertEquals(texture(PLAIN), frame.get(0).getTexture());
        }

        try (UiScreen screen = createScreen(new UiTheme(fixture.getFont())))
        {
            open(screen, new Button("button", ""), SIZE, SIZE);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(1, frame.size());
            assertFill(frame.get(0), SIZE, SIZE, UiTheme.DEFAULT_FILL_FOCUSED);
        }
    }

    /**
     * A list draws the image of its state over its rectangle, then the selection color over its selected row.
     */
    @Test
    void testList()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.FOCUSED, PLAIN_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            open(screen, new ListBox("list", new Rows(2), SIZE), 40, 2 * SIZE);
            final List<RecordedCommand> frame = draw(screen);

            final RecordedCommand image = frame.get(0);
            assertEquals(texture(PLAIN), image.getTexture());
            assertEquals(10.0F, image.getScaleX());
            assertEquals(6.0F, image.getScaleY());
            assertFill(frame.get(1), 40, SIZE, UiTheme.DEFAULT_SELECTION_COLOR);
        }
    }

    /**
     * The screen acquires one handle of each image of its theme when it is created, an image given to two states
     * twice, and releases them at its close, the textures with them; a second close changes nothing.
     */
    @Test
    void testReleasedAtClose()
    {
        final ImageCache cache = fixture.getCache();
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE)
                                                           .withImage(WidgetState.PRESSED, FRAME_SLICE)
                                                           .withImage(WidgetState.FOCUSED, PLAIN_SLICE);
        assertEquals(1, cache.size());
        final UiScreen screen = createScreen(theme);
        assertEquals(3, cache.size());
        final int frameTexture = texture(FRAME);
        final int plainTexture = texture(PLAIN);
        assertNotEquals(frameTexture, plainTexture);
        assertTrue(fixture.getBackend().isAlive(frameTexture));

        final UiScreen other = createScreen(theme);
        other.close();
        assertEquals(3, cache.size());

        screen.close();
        assertEquals(1, cache.size());
        assertFalse(cache.has(FRAME, ImageCache.DECODED));
        assertFalse(fixture.getBackend().isAlive(frameTexture));
        assertFalse(fixture.getBackend().isAlive(plainTexture));
        screen.close();
        assertEquals(1, cache.size());
    }

    /**
     * A missing image and borders leaving no center pixel are refused at the creation of the screen, the images already
     * acquired being released.
     */
    @Test
    void testRefused()
    {
        final ImageCache cache = fixture.getCache();
        final UiTheme base = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE);
        final UiTheme missing = base.withImage(WidgetState.FOCUSED,
                                               new NineSlice(new ResourceKey("ui/missing.png"), 0, 0, 0, 0));
        final UiTheme wide = base.withImage(WidgetState.PRESSED, new NineSlice(PLAIN, 2, 0, 2, 0));
        final UiTheme high = base.withImage(WidgetState.DISABLED, new NineSlice(PLAIN, 0, 1, 0, 3));

        assertThrows(ResourceException.class, () -> createScreen(missing));
        assertEquals(1, cache.size());
        assertThrows(IllegalArgumentException.class, () -> createScreen(wide));
        assertEquals(1, cache.size());
        assertThrows(IllegalArgumentException.class, () -> createScreen(high));
        assertEquals(1, cache.size());
        final UiScreen screen = createScreen(base.withImage(WidgetState.PRESSED, new NineSlice(PLAIN, 2, 1, 1, 2)));
        assertEquals(3, cache.size());
        screen.close();
        assertEquals(1, cache.size());
    }

    /**
     * Drawing a page of images in every state allocates nothing: at least one allocation per frame would be at least
     * 16 bytes per frame.
     */
    @Test
    void testNoAllocation()
    {
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE)
                                                           .withImage(WidgetState.FOCUSED, PLAIN_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            final Page page = new Page(screen);
            final Button first = new Button("first", "FIRST");
            page.add(first);
            page.add(new Button("second", "SECOND"));
            final Label disabled = new Label("disabled", "OFF");
            disabled.setEnabled(false);
            page.add(disabled);
            page.add(new ListBox("list", new Rows(3), SIZE));
            page.column(LEFT, TOP, 60, 2 * SIZE, 2);
            screen.open(page);
            final int[] result = new int[1];

            final long allocated = AllocationMeasure.steadyState(() ->
            {
                for (int i = 0; i < FRAMES; i++)
                {
                    first.setBounds(LEFT, TOP, 1 + i % 40, 1 + i % 30);
                    commands.clear();
                    screen.render(commands, LAYER);
                    result[0] += commands.size();
                }
            }, ALLOCATION_TOLERANCE);

            assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
            assertTrue(result[0] > 0);
        }
    }

    /**
     * A packed image draws its nine parts from its page, each source moved by the place of the image in the page, the
     * rest unchanged (ADR-0228, REQ-ATLAS-002).
     */
    @Test
    void testPacked()
    {
        final ImageAtlas atlas = fixture.getCache().pack(List.of(PLAIN, FRAME));
        final Image image = atlas.get(FRAME);
        final UiTheme theme = new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, FRAME_SLICE);
        try (UiScreen screen = createScreen(theme))
        {
            open(screen, new Label("frame", ""), SIZE, SIZE);
            final List<RecordedCommand> frame = draw(screen);

            assertEquals(9, frame.size());
            assertTrue(image.getTextureX() > 0);
            for (int rank = 0; rank < frame.size(); rank++)
            {
                final RecordedCommand command = frame.get(rank);
                assertEquals(image.getTexture(), command.getTexture());
                assertEquals(SOURCE_X[rank % SliceAxis.SPANS] + image.getTextureX(), command.getSourceX());
                assertEquals(SOURCE_Y[rank / SliceAxis.SPANS] + image.getTextureY(), command.getSourceY());
                assertEquals(SOURCE_WIDTH[rank % SliceAxis.SPANS], command.getSourceWidth());
                assertEquals(SOURCE_HEIGHT[rank / SliceAxis.SPANS], command.getSourceHeight());
            }
        }
        finally
        {
            atlas.release();
        }
    }
}
