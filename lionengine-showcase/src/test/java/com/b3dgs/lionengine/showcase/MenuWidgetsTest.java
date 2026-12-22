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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Test the pages of a menu as {@code ui} widgets, over a game of its own: the rows a platform does not offer are hidden
 * and the others placed again, the rows that do not apply are disabled, a key shows {@code ...} while it is captured
 * (ADR-0225).
 */
final class MenuWidgetsTest
{
    /** Folder of the game whose font the test uses, in the resources. */
    private static final String ROOT = "com/b3dgs/lionengine/showcase/rally";
    /** Key of the font file. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** The rows of the pages. */
    private static final Row[][] ROWS =
    {
        {
            Row.PLAY, Row.SPEED, Row.CRT, Row.KEY
        },
        {
            Row.BACK
        }
    };

    /**
     * The settings the rows show.
     */
    private static final class Game
    {
        /** Whether the platform offers the CRT. */
        private boolean crt;
        /** Whether the speed applies. */
        private boolean active = true;
        /** The speed. */
        private String speed = "FAST";
    }

    /**
     * The rows of the test.
     */
    private enum Row implements MenuRow<Game>
    {
        /** An action. */
        PLAY,
        /** A value. */
        SPEED,
        /** A value the platform may not offer. */
        CRT,
        /** A key. */
        KEY,
        /** An action of the second page. */
        BACK;

        @Override
        public String getLabel(Game game)
        {
            return name();
        }

        @Override
        public boolean hasValue()
        {
            return this == SPEED || this == CRT;
        }

        @Override
        public boolean isKey()
        {
            return this == KEY;
        }

        @Override
        public String getValue(Game game)
        {
            return this == KEY ? "SPACE" : game.speed;
        }

        @Override
        public boolean isAvailable(Game game)
        {
            return this != CRT || game.crt;
        }

        @Override
        public boolean isActive(Game game)
        {
            return this != SPEED || game.active;
        }

        @Override
        public boolean isGapBefore()
        {
            return this == KEY;
        }
    }

    /** The cache and its recording backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The sheets of the font. */
    private SheetGroup sheets;
    /** The font. */
    private BitmapFont font;
    /** The screen. */
    private UiScreen screen;
    /** The game. */
    private final Game game = new Game();
    /** The key waiting, if any. */
    private Row waiting;
    /** Where the rows are put. */
    private final MenuLayout layout = new MenuLayout(2, 80, 20, 100, 300);
    /** The pages. */
    private MenuWidgets<Game, Row> pages;

    /**
     * Creates the test.
     */
    MenuWidgetsTest()
    {
        super();
    }

    /**
     * Creates the screen and the pages, the CRT hidden.
     */
    @BeforeEach
    void setUp()
    {
        final Resources resources = new Resources(new ClassPathProvider(getClass().getClassLoader(), ROOT));
        final ImageCache cache = new ImageCache(resources, backend);
        sheets = new SheetGroup(cache);
        font = new FontLoader(resources).load(sheets, FONT);
        screen = new UiScreen(MenuUi.theme(font, layout.scale(), 0xFFFFFFFF, 0xFF808080, 0xFFFF0000), cache, backend);
        pages = new MenuWidgets<>(game, screen, layout, layout.getTop(font), ROWS, row -> row == waiting);
    }

    /**
     * Releases the screen and the font.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        sheets.release();
    }

    /**
     * The top of the first row is the line of the text above the offset the screen centers its text by.
     */
    @Test
    void testTop()
    {
        assertEquals(80 - MenuUi.textOffset(font, 2, 20), layout.getTop(font));
        assertEquals(2, layout.scale());
    }

    /**
     * A widget is made for each row of each page, a hidden one for a row the platform does not offer, rows one under
     * the other from the first row.
     */
    @Test
    void testCreate()
    {
        final int top = layout.getTop(font);

        assertEquals(3, pages.size(0));
        assertEquals(1, pages.size(1));
        assertEquals("PLAY", pages.get(0, 0).getLabel().toString());
        assertEquals("SPEED", pages.get(0, 1).getLabel().toString());
        assertEquals("KEY", pages.get(0, 2).getLabel().toString());
        assertNull(pages.get(0, 3));
        assertEquals(top, pages.get(0, 0).getY());
        assertEquals(top + 20, pages.get(0, 1).getY());
        assertEquals(top + 60, pages.get(0, 2).getY());
        assertEquals(100, pages.get(0, 0).getX());
        assertEquals(200, pages.get(0, 0).getWidth());
        assertEquals(top, pages.get(1, 0).getY());
    }

    /**
     * An action has no value, a value row a stepped choice that shows the value of the game at each frame, a key
     * shows its key and {@code ...} while it is captured.
     */
    @Test
    void testValues()
    {
        final Widget key = pages.get(0, 2);

        assertEquals("", pages.get(0, 0).getValueText().toString());
        assertTrue(pages.get(0, 1) instanceof Choice);
        assertEquals("FAST", pages.get(0, 1).getValueText().toString());
        game.speed = "SLOW";
        assertEquals("SLOW", pages.get(0, 1).getValueText().toString());
        assertEquals("SPACE", key.getValueText().toString());
        waiting = Row.KEY;
        assertEquals("...", key.getValueText().toString());
    }

    /**
     * A row with a gap above it is put one empty row lower, the height of the page counts the gap, and the first row
     * shown has none.
     */
    @Test
    void testGap()
    {
        assertEquals(4 * 20, pages.getHeight(0));
        assertEquals(20, pages.getHeight(1));
        game.crt = true;
        pages.refresh();
        assertEquals(5 * 20, pages.getHeight(0));
    }

    /**
     * A row that appears is shown and the rows are placed again, a row that does not apply is disabled.
     */
    @Test
    void testRefresh()
    {
        final int top = layout.getTop(font);

        game.crt = true;
        game.active = false;
        pages.refresh();

        assertEquals(4, pages.size(0));
        assertEquals("CRT", pages.get(0, 2).getLabel().toString());
        assertEquals(top + 40, pages.get(0, 2).getY());
        assertEquals(top + 80, pages.get(0, 3).getY());
        assertFalse(pages.get(0, 1).isEnabled());
        assertTrue(pages.get(0, 0).isEnabled());

        game.crt = false;
        game.active = true;
        pages.refresh();

        assertEquals(3, pages.size(0));
        assertEquals("KEY", pages.get(0, 2).getLabel().toString());
        assertEquals(top + 60, pages.get(0, 2).getY());
        assertTrue(pages.get(0, 1).isEnabled());
    }

    /**
     * A page opens with the choice on the row asked, or on the next one that applies.
     */
    @Test
    void testOpen()
    {
        pages.open(screen, 0, Row.SPEED);

        assertSame(pages.get(0), screen.getPage());
        assertEquals(0, pages.getIndex(screen.getPage()));
        assertSame(pages.get(0, 1), screen.getPage().getFocus());
        assertSame(Row.SPEED, pages.getOption(screen.getPage().getFocus()));
        assertTrue(pages.get(0, 0).isEnabled());

        screen.closePage();
        game.active = false;
        pages.refresh();
        pages.open(screen, 0, Row.SPEED);
        assertSame(Row.KEY, pages.getOption(screen.getPage().getFocus()));
    }

    /**
     * The game steps a value itself: each step tells its direction, a confirmation the next one, and the value shown is
     * the one of the game (ADR-0467).
     */
    @Test
    void testSteps()
    {
        final List<Integer> steps = new ArrayList<>();
        screen.setListener(new UiListener()
        {
            @Override
            public void onStepped(Widget widget, int direction)
            {
                assertSame(Row.SPEED, pages.getOption(widget));
                steps.add(Integer.valueOf(direction));
                game.speed = "STEP " + steps.size();
            }
        });
        pages.open(screen, 0, Row.SPEED);
        final UiInput input = new UiInput();
        input.setHeld(Direction.LEFT, true);
        screen.update(input, 0.01);
        input.setHeld(Direction.LEFT, false);
        input.setHeld(Direction.RIGHT, true);
        screen.update(input, 0.01);
        input.setHeld(Direction.RIGHT, false);
        input.setConfirmPressed(true);
        screen.update(input, 0.01);

        assertEquals(List.of(-1, 1, 1), steps);
        assertEquals("STEP 3", pages.get(0, 1).getValueText().toString());
    }

    /**
     * The page of the screen tells the page of the menu, none for a page that is not one of the menu, and a widget its
     * row.
     */
    @Test
    void testLookup()
    {
        assertEquals(1, pages.getIndex(pages.get(1)));
        assertEquals(-1, pages.getIndex(null));
        assertSame(Row.BACK, pages.getOption(pages.get(1, 0)));
        assertNull(pages.getOption(null));
    }
}
