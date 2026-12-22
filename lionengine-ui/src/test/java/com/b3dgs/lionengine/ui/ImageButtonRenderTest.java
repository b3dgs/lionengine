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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link ImageButton} drawn by {@link UiScreen} on the recording backend: its icon in the middle of its
 * rectangle at the scale of the theme over its fill, its tint when disabled, a changed icon, its key hint in the
 * bottom-right corner in the hint color, its label and value text not drawn, the images acquired the first time an
 * icon of their key is drawn and released at the close, the refusals, its activation, and no allocation per frame once
 * each icon was drawn (REQ-UI-007, ADR-0272 decision 10, ADR-0276).
 *
 * <p>
 * The sheet of the icons is 48 by 16 pixels, three icons of 16 by 16 side by side; the second sheet 16 by 16 pixels.
 * The buttons are 32 by 32 pixels at {@code (20, 40)} and {@code (60, 40)}; the second one has the focus, so that the
 * first is drawn without fill.
 * </p>
 */
final class ImageButtonRenderTest
{
    /** Layer of the fills and the icons. */
    private static final int LAYER = 3;
    /** Key of the sheet of the icons. */
    private static final ResourceKey SHEET = new ResourceKey("ui/icons.png");
    /** Key of the second sheet. */
    private static final ResourceKey OTHER = new ResourceKey("ui/other.png");
    /** Size of an icon. */
    private static final int ICON = 16;
    /** The second icon of the sheet. */
    private static final Icon MOVE = new Icon(SHEET, ICON, 0, ICON, ICON);
    /** The third icon of the sheet. */
    private static final Icon STOP = new Icon(SHEET, 2 * ICON, 0, ICON, ICON);
    /** The icon of the second sheet. */
    private static final Icon BUILD = new Icon(OTHER, 0, 0, ICON, ICON);
    /** Left edge of the first button. */
    private static final int LEFT = 20;
    /** Top edge of the buttons. */
    private static final int TOP = 40;
    /** Size of a button. */
    private static final int SIZE = 32;
    /** Frames of a round of the allocation test. */
    private static final int FRAMES = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per frame. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Returns the commands of a layer.
     *
     * @param frame The recorded frame.
     * @param layer The layer.
     * @return The commands of that layer, in presentation order.
     */
    private static List<RecordedCommand> layer(List<RecordedCommand> frame, int layer)
    {
        return frame.stream().filter(command -> command.getLayer() == layer).toList();
    }

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The commands of a frame. */
    private CommandBuffer commands;
    /** The screen. */
    private UiScreen screen;
    /** The button drawn without fill. */
    private ImageButton button;

    /**
     * Creates the fixture with the two sheets, and a screen of the default theme with two buttons, the second focused.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        fixture.addImage(SHEET, 3 * ICON, ICON);
        fixture.addImage(OTHER, ICON, ICON);
        commands = new CommandBuffer(320, 180, 64);
        screen = fixture.createScreen();
        open(screen);
    }

    /**
     * Closes the screen and releases the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Opens a page of two image buttons on a screen, the second focused, and keeps the first.
     *
     * @param target The screen.
     */
    private void open(UiScreen target)
    {
        final Page page = new Page(target);
        button = new ImageButton("move", "MOVE");
        button.setValueText("VALUE");
        page.add(button);
        final ImageButton focused = new ImageButton("focused", "");
        page.add(focused);
        page.row(LEFT, TOP, SIZE, SIZE, 8);
        target.open(page);
        page.link(button, Direction.RIGHT, focused);
        final UiInput input = new UiInput();
        input.setHeld(Direction.RIGHT, true);
        target.update(input, 0.0);
    }

    /**
     * Draws a frame of a screen and records it.
     *
     * @param target The screen.
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw(UiScreen target)
    {
        commands.clear();
        target.render(commands, LAYER);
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
     * The icon is one entry of its sheet: its rectangle, in the middle of the button, at scale 1, without tint, on the
     * layer of the fills, before the fill of the focused button; the label and the value text are not drawn.
     */
    @Test
    void testIcon()
    {
        button.setIcon(MOVE);
        assertSame(MOVE, button.getIcon());
        final List<RecordedCommand> frame = draw(screen);

        final List<RecordedCommand> fills = layer(frame, LAYER);
        assertEquals(2, fills.size());
        final RecordedCommand icon = fills.get(0);
        assertEquals(texture(SHEET), icon.getTexture());
        assertEquals(ICON, icon.getSourceX());
        assertEquals(0, icon.getSourceY());
        assertEquals(ICON, icon.getSourceWidth());
        assertEquals(ICON, icon.getSourceHeight());
        assertEquals(LEFT + 8.0F, icon.getX());
        assertEquals(TOP + 8.0F, icon.getY());
        assertEquals(1.0F, icon.getScaleX());
        assertEquals(1.0F, icon.getScaleY());
        assertEquals(CommandBuffer.NO_TINT, icon.getTint());
        assertEquals(1.0F, icon.getAlpha());
        assertTrue(layer(frame, LAYER + 1).isEmpty());
    }

    /**
     * At the scale 2, the icon covers twice its size, still in the middle of the button.
     */
    @Test
    void testScale()
    {
        try (UiScreen scaled = new UiScreen(new UiTheme(fixture.getFont()).withScale(2),
                                            fixture.getCache(),
                                            fixture.getBackend()))
        {
            open(scaled);
            button.setIcon(STOP);
            final RecordedCommand icon = layer(draw(scaled), LAYER).get(0);
            assertEquals(2 * ICON, icon.getSourceX());
            assertEquals(2.0F, icon.getScaleX());
            assertEquals(2.0F, icon.getScaleY());
            assertEquals((float) LEFT, icon.getX());
            assertEquals((float) TOP, icon.getY());
        }
    }

    /**
     * A disabled button draws its icon with the disabled icon tint of the theme, the default one or another.
     */
    @Test
    void testDisabledTint()
    {
        button.setIcon(MOVE);
        button.setEnabled(false);
        assertEquals(UiTheme.DEFAULT_DISABLED_ICON_TINT, layer(draw(screen), LAYER).get(0).getTint());

        try (UiScreen tinted = new UiScreen(new UiTheme(fixture.getFont()).withDisabledIconTint(0x80FF0000),
                                            fixture.getCache(),
                                            fixture.getBackend()))
        {
            open(tinted);
            button.setIcon(MOVE);
            button.setEnabled(false);
            assertEquals(0x80FF0000, layer(draw(tinted), LAYER).get(0).getTint());
            button.setEnabled(true);
            assertEquals(CommandBuffer.NO_TINT, layer(draw(tinted), LAYER).get(0).getTint());
        }
    }

    /**
     * The key hint: its right edge at the padding from the right edge of the button, its bottom at the padding from
     * the bottom edge, in the hint color, on the layer of the texts; read at each frame.
     */
    @Test
    void testHint()
    {
        final StringBuilder hint = new StringBuilder("M");
        button.setHint(hint);
        assertSame(hint, button.getHint());
        List<RecordedCommand> texts = layer(draw(screen), LAYER + 1);
        assertEquals(1, texts.size());
        assertEquals(LEFT + SIZE - 2.0F - UiFixture.ADVANCE, texts.get(0).getX());
        assertEquals(TOP + SIZE - 2.0F - UiFixture.GLYPH, texts.get(0).getY());
        assertEquals(UiTheme.DEFAULT_HINT_COLOR, texts.get(0).getTint());

        hint.append('2');
        texts = layer(draw(screen), LAYER + 1);
        assertEquals(2, texts.size());
        assertEquals(LEFT + SIZE - 2.0F - 2 * UiFixture.ADVANCE, texts.get(0).getX());

        try (UiScreen colored = new UiScreen(new UiTheme(fixture.getFont()).withHintColor(0xFF00FF00),
                                             fixture.getCache(),
                                             fixture.getBackend()))
        {
            open(colored);
            button.setHint("S");
            assertEquals(0xFF00FF00, layer(draw(colored), LAYER + 1).get(0).getTint());
        }
    }

    /**
     * A changed icon is drawn from the next frame; an icon of another key acquires its image the first time it is
     * drawn, once, and the screen releases both at its close; no icon draws nothing.
     */
    @Test
    void testChangedIconAndRelease()
    {
        final ImageCache cache = fixture.getCache();
        assertEquals(1, cache.size());
        button.setIcon(MOVE);
        draw(screen);
        assertEquals(2, cache.size());
        button.setIcon(STOP);
        assertEquals(2 * ICON, layer(draw(screen), LAYER).get(0).getSourceX());
        assertEquals(2, cache.size());
        button.setIcon(BUILD);
        final RecordedCommand icon = layer(draw(screen), LAYER).get(0);
        assertEquals(texture(OTHER), icon.getTexture());
        assertEquals(0, icon.getSourceX());
        assertEquals(3, cache.size());
        button.setIcon(MOVE);
        draw(screen);
        assertEquals(3, cache.size());
        button.setIcon(null);
        assertNull(button.getIcon());
        assertEquals(1, layer(draw(screen), LAYER).size());

        final int sheetTexture = texture(SHEET);
        screen.close();
        assertEquals(1, cache.size());
        assertFalse(cache.has(SHEET, ImageCache.DECODED));
        assertFalse(fixture.getBackend().isAlive(sheetTexture));
    }

    /**
     * The images of the icons of a page are acquired when it opens, hidden buttons included, so that no frame reads a
     * file; an invalid icon leaves the page closed (KIT-22, ADR-0467).
     */
    @Test
    void testAcquiredAtOpening()
    {
        final Page page = new Page(screen);
        final ImageButton build = new ImageButton("build", "");
        build.setIcon(BUILD);
        build.setVisible(false);
        page.add(build);
        final Page before = screen.getPage();
        assertFalse(fixture.getCache().has(OTHER, ImageCache.DECODED));

        screen.open(page);
        assertTrue(fixture.getCache().has(OTHER, ImageCache.DECODED));

        screen.closePage();
        build.setIcon(new Icon(OTHER, 1, 0, ICON, ICON));
        assertThrows(IllegalStateException.class, () -> screen.open(page));
        assertEquals(before, screen.getPage());
    }

    /**
     * An icon whose rectangle leaves its image is refused when it is drawn, naming its key; a missing image throws the
     * exception of the cache; the icon, the hint and the constructors refuse invalid values.
     */
    @Test
    void testRefused()
    {
        button.setIcon(new Icon(SHEET, 2 * ICON + 1, 0, ICON, ICON));
        final IllegalStateException wide = assertThrows(IllegalStateException.class, () -> screen.render(commands, 0));
        assertTrue(wide.getMessage().contains(SHEET.toString()), wide::getMessage);
        button.setIcon(new Icon(SHEET, 0, 1, ICON, ICON));
        assertThrows(IllegalStateException.class, () -> screen.render(commands, 0));
        button.setIcon(new Icon(new ResourceKey("ui/missing.png"), 0, 0, ICON, ICON));
        assertThrows(ResourceException.class, () -> screen.render(commands, 0));
        button.setIcon(new Icon(SHEET, 0, 0, 3 * ICON, ICON));
        commands.clear();
        screen.render(commands, 0);

        assertThrows(IllegalArgumentException.class, () -> new Icon(null, 0, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Icon(SHEET, -1, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Icon(SHEET, 0, -1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Icon(SHEET, 0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Icon(SHEET, 0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> button.setHint(null));
        assertEquals("", button.getHint());
        assertThrows(IllegalArgumentException.class, () -> new ImageButton("page", "PAGE", null));
        assertThrows(IllegalArgumentException.class, () -> new ImageButton("", "EMPTY"));
    }

    /**
     * An image button opens its page and is told to the listener, as a button; one of another screen's page is
     * refused.
     */
    @Test
    void testActivation()
    {
        final Page build = new Page(screen);
        build.add(new Button("hall", "HALL"));
        final ImageButton opener = new ImageButton("build", "BUILD", build);
        assertTrue(opener.hasTargetPage());
        assertSame(build, opener.getTargetPage());
        assertFalse(button.hasTargetPage());
        assertNull(button.getTargetPage());
        screen.getPage().add(opener);
        final Recorder recorder = new Recorder();
        screen.setListener(recorder);
        opener.setShortcut('B');
        final UiInput input = new UiInput();
        input.addShortcut('B');
        screen.update(input, 0.0);
        assertSame(build, screen.getPage());
        assertEquals(List.of("activated:build"), recorder.take());

        try (UiScreen other = fixture.createScreen())
        {
            final Page foreign = new Page(other);
            final ImageButton wrong = new ImageButton("wrong", "", build);
            assertThrows(IllegalArgumentException.class, () -> foreign.add(wrong));
        }
    }

    /**
     * Drawing image buttons whose icons change among icons already drawn, with a hint, allocates nothing: at least one
     * allocation per frame would be at least 16 bytes per frame.
     */
    @Test
    void testNoAllocation()
    {
        final Icon[] icons =
        {
            MOVE, STOP, BUILD, null
        };
        for (final Icon icon : icons)
        {
            button.setIcon(icon);
            draw(screen);
        }
        final StringBuilder hint = new StringBuilder("M");
        button.setHint(hint);
        final int[] result = new int[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                button.setIcon(icons[i % icons.length]);
                button.setEnabled(i % 3 != 0);
                hint.setCharAt(0, (char) ('A' + i % 26));
                commands.clear();
                screen.render(commands, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }
}
