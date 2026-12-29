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
package com.b3dgs.lionengine.showcase.ridge.app.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.Language;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the display of Windfall Ridge from the numbers and the texts given to it, by the commands it draws.
 */
final class HudTest
{
    /** First layer of the display. */
    private static final int LAYER = 3;
    /** Layer of the texts. */
    private static final int TEXT = 9;
    /** Number of crops. */
    private static final int CROPS = 7;
    /** Color of the health of the first crew. */
    private static final int RUSSET = 0xFFEC623E;
    /** Color of the health of the second crew. */
    private static final int DAMSON = 0xFF7A78EC;
    /** Color of the health just lost. */
    private static final int LOST = 0xFFFFF0D0;
    /** Color of the numbers. */
    private static final int LIGHT = 0xFFFFF6E0;
    /** Color of a clock that hurries. */
    private static final int ALARM = 0xFFFF6A48;
    /** Color of the name of the crop. */
    private static final int GOLD = 0xFFFFE27A;

    /** The resources. */
    private final Resources resources = PackagedResources.create(RidgeData.class);
    /** The images. */
    private final ImageCache cache = new ImageCache(resources, new RecordingBackend().getTextureStore());
    /** The sheets of the font. */
    private final SheetGroup sheets = new SheetGroup(cache);
    /** The font. */
    private final BitmapFont font = new FontLoader(resources).load(sheets,
                                                                   new ResourceKey("fonts/proportional.fnt"));
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(640, 360, 256);
    /** The text drawer. */
    private final GameText text = new GameText(font, TEXT, commands);
    /** The display. */
    private final Hud hud = new Hud(resources, cache, CROPS);

    /**
     * Releases the pictures.
     */
    @AfterEach
    void close()
    {
        hud.release();
        sheets.release();
    }

    /**
     * Draws a frame.
     *
     * @return The commands.
     */
    private List<RenderCommand> frame()
    {
        commands.clear();
        hud.render(commands, text, LAYER);
        return read(commands);
    }

    /**
     * Copies commands.
     *
     * @param buffer The commands.
     * @return A copy of each.
     */
    private static List<RenderCommand> read(CommandBuffer buffer)
    {
        final List<RenderCommand> read = new ArrayList<>();
        for (int rank = 0; rank < buffer.size(); rank++)
        {
            final RenderCommand command = new RenderCommand();
            buffer.read(rank, command);
            read.add(command);
        }
        return read;
    }

    /**
     * Returns the first command of a color in the frame.
     *
     * @param tint The color.
     * @return The command.
     */
    private RenderCommand get(int tint)
    {
        return frame().stream().filter(command -> command.getTint() == tint).findFirst().orElseThrow();
    }

    /**
     * Tells whether a text is drawn, by the letters of a color.
     *
     * @param wanted The text.
     * @param color The color.
     * @return {@code true} if its letters follow each other in the frame.
     */
    private boolean isDrawn(String wanted, int color)
    {
        final CommandBuffer scratch = new CommandBuffer(640, 360, wanted.length());
        font.draw(scratch, wanted, 0.0, 0.0, new TextStyle().tint(color));
        return write(frame(), color).contains(write(read(scratch), color));
    }

    /**
     * Writes the places in the font of the letters of a color.
     *
     * @param drawn The commands.
     * @param color The color.
     * @return The places, one after the other.
     */
    private static String write(List<RenderCommand> drawn, int color)
    {
        final StringBuilder places = new StringBuilder();
        for (final RenderCommand command : drawn)
        {
            if (command.getTint() == color)
            {
                places.append(command.getSourceX()).append(',').append(command.getSourceY()).append(';');
            }
        }
        return places.toString();
    }

    /**
     * A crew starts whole; the health lost goes at once and leaves a pale part that goes after it, toward the outside.
     */
    @Test
    void testHealth()
    {
        hud.start("LEFT", "RIGHT", "POWER");
        assertEquals((float) CrewPanel.WIDTH, get(RUSSET).getScaleX() * get(RUSSET).getSourceWidth());
        assertEquals((float) CrewPanel.EDGE, get(RUSSET).getX());
        assertEquals((float) (640 - CrewPanel.EDGE - CrewPanel.WIDTH), get(DAMSON).getX());

        hud.setHealth(1, 0.25);
        assertEquals(CrewPanel.WIDTH, get(DAMSON).getScaleX() * get(DAMSON).getSourceWidth());
        for (int i = 0; i < 32; i++)
        {
            hud.update(1.0 / 60.0);
        }
        assertEquals(25.0F, get(DAMSON).getScaleX() * get(DAMSON).getSourceWidth());
        assertEquals((float) (640 - CrewPanel.EDGE - 25), get(DAMSON).getX());
        final RenderCommand lost = frame().stream()
                                          .filter(command -> command.getTint() == LOST && command.getX() > 320.0F)
                                          .findFirst()
                                          .orElseThrow();
        assertTrue(lost.getScaleX() * lost.getSourceWidth() > 70.0F);
        for (int i = 0; i < 150; i++)
        {
            hud.update(1.0 / 60.0);
        }
        assertTrue(frame().stream()
                          .filter(command -> command.getTint() == LOST && command.getX() > 320.0F)
                          .allMatch(command -> command.getScaleX() * command.getSourceWidth() == 25.0F));
    }

    /**
     * The clock is drawn, in red when it hurries, and not at all without a turn.
     */
    @Test
    void testClock()
    {
        hud.setClock(18);
        assertTrue(isDrawn("18", LIGHT));
        hud.setClock(4);
        assertTrue(isDrawn("4", ALARM));
        assertFalse(isDrawn("4", LIGHT));
        hud.setClock(Hud.NO_CLOCK);
        assertTrue(frame().stream().noneMatch(command -> command.getTint() == LIGHT || command.getTint() == ALARM));
    }

    /**
     * The wind fills its gauge from the middle, to its side, with an arrow that way.
     */
    @Test
    void testWind()
    {
        final int still = frame().size();
        hud.setWind(6);
        final List<RenderCommand> right = frame();
        assertEquals(still + 2, right.size());
        final RenderCommand fill = right.stream().filter(command -> command.getX() == 322.0F).findFirst().orElseThrow();
        assertEquals(26, fill.getSourceWidth());
        assertTrue(right.stream().anyMatch(command -> command.getX() == 368.0F && command.getScaleX() > 0.0F));
        hud.setWind(-10);
        final List<RenderCommand> left = frame();
        assertTrue(left.stream().anyMatch(command -> command.getX() == 275.0F && command.getSourceWidth() == 43));
        assertTrue(left.stream().anyMatch(command -> command.getX() == 272.0F && command.getScaleX() < 0.0F));
    }

    /**
     * The crops show their counts and the name of the chosen one while a person plays, in each of two languages.
     *
     * @param language The language.
     */
    @ParameterizedTest
    @EnumSource(value = Language.class, names = {"ENGLISH", "FRENCH"})
    void testCrops(Language language)
    {
        final GameStrings strings = new GameStrings(resources);
        strings.setLanguage(language);
        final String name = strings.get("crop.chestnut");
        hud.start(strings.get("crew.russets"), strings.get("crew.damsons"), strings.get("hud.power"));
        hud.setCount(0, Hud.ENDLESS);
        hud.setCount(1, 3);
        hud.setCount(2, 12);
        hud.setChosen(2, name);
        assertFalse(isDrawn(name, GOLD));
        hud.setActive(true);
        hud.setGauges(0.62, 1.0);
        assertTrue(isDrawn(name, GOLD));
        assertTrue(isDrawn("312", LIGHT));
        assertTrue(isDrawn("62", LIGHT));
        assertTrue(isDrawn(strings.get("hud.power"), LIGHT));
        assertTrue(isDrawn(strings.get("crew.russets"), 0xFFFFC8A0));
        assertTrue(isDrawn(strings.get("crew.damsons"), 0xFFD8DEFF));
    }

    /**
     * A banner drops, shows its text and goes; the one of the result stays.
     */
    @Test
    void testBanner()
    {
        hud.announce("DRAW", Hud.STYLE_GOLD, 1.0);
        assertFalse(isDrawn("DRAW", LIGHT));
        hud.update(0.5);
        assertTrue(isDrawn("DRAW", LIGHT));
        assertEquals(10, frame().stream().filter(command -> command.getLayer() == LAYER + 1).count());
        hud.update(0.6);
        assertFalse(isDrawn("DRAW", LIGHT));
        hud.announce("A LONG BANNER FOR A RESULT TOLD", 1, Hud.FOREVER);
        hud.update(100.0);
        assertTrue(isDrawn("A LONG BANNER FOR A RESULT TOLD", LIGHT));
        assertTrue(frame().stream().filter(command -> command.getLayer() == LAYER + 1).count() > 10);
    }

    /**
     * The panel of the pause has nine parts that cover its size, its title and its lines inside.
     */
    @Test
    void testPanel()
    {
        commands.clear();
        hud.renderPanel(commands, text, "PAUSE", new String[] {"ONE", "TWO"}, LAYER);
        final List<RenderCommand> parts = read(commands).stream()
                                                        .filter(command -> command.getLayer() == LAYER)
                                                        .toList();
        assertEquals(9, parts.size());
        final RenderCommand first = parts.getFirst();
        final RenderCommand last = parts.getLast();
        assertEquals(480.0F, last.getX() + last.getSourceWidth() - first.getX());
        assertEquals(480.0F - 16.0F, parts.get(1).getScaleX() * parts.get(1).getSourceWidth());
        for (final RenderCommand command : read(commands))
        {
            assertTrue(command.getY() >= first.getY() && command.getY() < last.getY() + last.getSourceHeight());
        }
    }
}
