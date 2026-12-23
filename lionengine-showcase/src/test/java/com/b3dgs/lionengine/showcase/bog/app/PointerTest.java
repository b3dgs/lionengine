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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.platform.FakeSystemCursor;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.bog.Fixtures;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of the cursor of the game (real-time-strategy.md, "Display"; ADR-0277): the shape by context and its hot spot,
 * the system cursor hidden where the platform offers it, the cursor drawn inside the frame only and only then.
 */
final class PointerTest
{
    /**
     * Creates a headless platform.
     *
     * @return The platform.
     */
    private static HeadlessPlatform platform()
    {
        return new HeadlessPlatform(Game.WIDTH,
                                    Game.HEIGHT,
                                    DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                    new Log().getSink());
    }

    /**
     * The shape follows the context: the scroll arrow first, then a targeting (forbidden off the world), then the
     * cross-hair over another side with own units selected, the tools of the workers (axe, pick, hammer), the bracket
     * over anything else, the arrow.
     */
    @Test
    void testShapes()
    {
        final int none = Commands.NONE;
        assertEquals(Pointer.SCROLL + 3, Pointer.choose(3, true, Commands.MOVE, Pointer.HOVER_OTHER, Pointer.COMMANDING));
        assertEquals(Pointer.TARGET, Pointer.choose(Scroll.NONE, true, Commands.MOVE, Pointer.HOVER_NONE, 1));
        assertEquals(Pointer.FORBIDDEN, Pointer.choose(Scroll.NONE, false, Commands.MOVE, Pointer.HOVER_NONE, 1));
        assertEquals(Pointer.TARGET, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_OTHER, Pointer.COMMANDING));
        assertEquals(Pointer.SELECT, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_OTHER, Pointer.IDLE));
        assertEquals(Pointer.SELECT, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_OWN, Pointer.COMMANDING));
        assertEquals(Pointer.SELECT, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_MINE, Pointer.COMMANDING));
        assertEquals(Pointer.ARROW, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_NONE, Pointer.COMMANDING));
        assertEquals(Pointer.ARROW, Pointer.choose(Scroll.NONE, false, none, Pointer.HOVER_OWN, Pointer.IDLE));
        assertEquals(Pointer.AXE, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_TREE, Pointer.WORKING));
        assertEquals(Pointer.ARROW, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_TREE, Pointer.COMMANDING));
        assertEquals(Pointer.PICK, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_MINE, Pointer.WORKING));
        assertEquals(Pointer.HAMMER, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_SITE, Pointer.WORKING));
        assertEquals(Pointer.SELECT, Pointer.choose(Scroll.NONE, true, none, Pointer.HOVER_SITE, Pointer.IDLE));
        assertEquals(Pointer.HAMMER, Pointer.choose(Scroll.NONE, true, Commands.PLACE, Pointer.HOVER_TREE, 2));
        assertEquals(Pointer.FORBIDDEN, Pointer.choose(Scroll.NONE, false, Commands.PLACE, Pointer.HOVER_NONE, 2));
        assertEquals(Pointer.AXE, Pointer.choose(Scroll.NONE, true, Commands.GATHER, Pointer.HOVER_TREE, 2));
        assertEquals(Pointer.PICK, Pointer.choose(Scroll.NONE, true, Commands.GATHER, Pointer.HOVER_MINE, 2));
        assertEquals(Pointer.FORBIDDEN, Pointer.choose(Scroll.NONE, true, Commands.GATHER, Pointer.HOVER_NONE, 2));
        assertEquals(Pointer.SELECT, Pointer.choose(Scroll.NONE, true, Commands.NONE, Pointer.HOVER_OWN, 2));
    }

    /**
     * Each shape has its hot spot: the tip of the arrow, the middle of the bracket, the tip of a scroll arrow.
     */
    @Test
    void testHotSpots()
    {
        assertEquals(1, Pointer.getHotX(Pointer.ARROW));
        assertEquals(1, Pointer.getHotY(Pointer.ARROW));
        assertEquals(8, Pointer.getHotX(Pointer.SELECT));
        assertEquals(8, Pointer.getHotY(Pointer.TARGET));
        assertEquals(8, Pointer.getHotX(Pointer.FORBIDDEN));
        assertEquals(0, Pointer.getHotY(Pointer.SCROLL));
        assertEquals(14, Pointer.getHotX(Pointer.SCROLL + 2));
        assertEquals(0, Pointer.getHotX(Pointer.SCROLL + 7));
        assertEquals(3, Pointer.getHotX(Pointer.AXE));
        assertEquals(3, Pointer.getHotY(Pointer.PICK));
        assertEquals(3, Pointer.getHotX(Pointer.HAMMER));
    }

    /**
     * Where the platform offers the system cursor, the game hides it and draws its own inside the frame; without it,
     * the game draws none.
     */
    @Test
    void testDrawn()
    {
        final HeadlessPlatform platform = platform();
        final FakeSystemCursor system = new FakeSystemCursor();
        platform.setCapability(SystemCursor.class, system);
        final Pointer pointer = new Pointer(platform);
        assertTrue(pointer.isDrawn());
        assertEquals(List.of(Boolean.FALSE), system.getRequests());
        assertFalse(system.isVisible());
        try (Fixtures fixtures = new Fixtures())
        {
            final SheetLoader loader = new SheetLoader(fixtures.getResources());
            final SpriteSheet sheet = loader.load(fixtures.getGroup(), new ResourceKey("sheets/cursor.json"));
            final CommandBuffer commands = new CommandBuffer(Game.WIDTH, Game.HEIGHT, 4);
            pointer.render(commands, sheet, Pointer.SELECT, 100.0, 50.0, true);
            assertEquals(1, commands.size());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(100.0F - Pointer.getHotX(Pointer.SELECT), command.getX());
            assertEquals(50.0F - Pointer.getHotY(Pointer.SELECT), command.getY());
            assertEquals(Pointer.LAYER, command.getLayer());
            pointer.render(commands, sheet, Pointer.ARROW, 100.0, 50.0, false);
            assertEquals(1, commands.size());
            final Pointer none = new Pointer(platform());
            assertFalse(none.isDrawn());
            none.render(commands, sheet, Pointer.ARROW, 100.0, 50.0, true);
            assertEquals(1, commands.size());
        }
    }
}
