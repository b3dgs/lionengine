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
package com.b3dgs.lionengine.showcase.fell.app.hud;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The display of Crimson Fell without its game: its files, a font of the showcase, and the render commands of its last
 * frame read back.
 */
final class HudRig
{
    /** First layer given to the display. */
    static final int LAYER = 20;
    /** Layer of the texts. */
    static final int TEXT_LAYER = 40;

    /** Width of the strips of the bars and of the marks. */
    private static final int CELL = 16;
    /** Width of the picture of the marks. */
    private static final int MARKS_WIDTH = 14 * CELL;

    /** Render backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Render commands. */
    private final CommandBuffer commands = new CommandBuffer(Hud.WIDTH, 360, 2048);
    /** Font. */
    private final BitmapFont font;
    /** Text drawer. */
    private final GameText text;
    /** Display. */
    private final Hud hud;

    /**
     * Creates the display.
     */
    HudRig()
    {
        final Resources fonts = new Resources(new ClassPathProvider(HudRig.class.getClassLoader(),
                                                                    "com/b3dgs/lionengine/showcase/coast"));
        font = new FontLoader(fonts).load(new SheetGroup(new ImageCache(fonts, new RecordingBackend()
                                                                                                    .getTextureStore())),
                                          new ResourceKey("fonts/proportional.fnt"));
        text = new GameText(font, TEXT_LAYER, commands);
        hud = new Hud(PackagedResources.create(Duel.class), backend.getTextureStore());
    }

    /**
     * Plays steps of a fight and follows them.
     *
     * @param fight The fight.
     * @param count The number of steps.
     */
    void steps(Fights fight, int count)
    {
        for (int i = 0; i < count; i++)
        {
            fight.step();
            hud.update(fight.getDuel(), Fights.STEP);
        }
    }

    /**
     * Draws a frame.
     *
     * @param duel The duel.
     * @param seconds The real time since the frame before.
     * @return The commands of the frame, in the order they are drawn.
     */
    List<RenderCommand> frame(Duel duel, double seconds)
    {
        commands.clear();
        hud.render(commands, text, duel, seconds, LAYER);
        return read(commands);
    }

    /**
     * Draws a frame and keeps the pictures of a color.
     *
     * @param duel The duel.
     * @param tint The color.
     * @return The commands, from left to right.
     */
    List<RenderCommand> getTinted(Duel duel, int tint)
    {
        return frame(duel, 0.0).stream()
                               .filter(command -> command.getLayer() < TEXT_LAYER && command.getTint() == tint)
                               .sorted((one, two) -> Float.compare(one.getX(), two.getX()))
                               .toList();
    }

    /**
     * Draws a frame and keeps the cells of a mark.
     *
     * @param duel The duel.
     * @param mark The mark.
     * @return The commands, from left to right.
     */
    List<RenderCommand> getMarks(Duel duel, int mark)
    {
        return frame(duel, 0.0).stream()
                               .filter(command -> command.getLayer() < TEXT_LAYER)
                               .filter(command -> backend.getTextureWidth(command.getTexture()) == MARKS_WIDTH)
                               .filter(command -> command.getSourceX() == mark * CELL)
                               .sorted((one, two) -> Float.compare(one.getX(), two.getX()))
                               .toList();
    }

    /**
     * Draws a frame and finds a text in it by its glyphs.
     *
     * @param duel The duel.
     * @param line The text.
     * @param color Its color, whatever its opacity.
     * @return The glyphs of the text, empty if it is not drawn in that color.
     */
    List<RenderCommand> find(Duel duel, CharSequence line, int color)
    {
        final CommandBuffer scratch = new CommandBuffer(Hud.WIDTH, 360, line.length());
        font.draw(scratch, line, 0.0, 0.0, new TextStyle());
        final List<RenderCommand> wanted = read(scratch);
        final List<RenderCommand> glyphs = frame(duel, 0.0).stream()
                                                           .filter(command -> command.getLayer() == TEXT_LAYER)
                                                           .filter(command -> (command.getTint() & 0xFFFFFF) == color)
                                                           .toList();
        for (int from = 0; from + wanted.size() <= glyphs.size(); from++)
        {
            int same = 0;
            while (same < wanted.size()
                   && wanted.get(same).getSourceX() == glyphs.get(from + same).getSourceX()
                   && wanted.get(same).getSourceY() == glyphs.get(from + same).getSourceY())
            {
                same++;
            }
            if (same == wanted.size())
            {
                return glyphs.subList(from, from + same);
            }
        }
        return List.of();
    }

    /**
     * Copies render commands.
     *
     * @param buffer The commands.
     * @return A copy of each one, in the order they are drawn.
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
     * Returns the width of a stretch of a bar.
     *
     * @param command The command.
     * @return The width, in pixels.
     */
    static int getWidth(RenderCommand command)
    {
        return Math.round(command.getScaleX() * command.getSourceWidth());
    }

    /**
     * Returns the display.
     *
     * @return The display.
     */
    Hud getHud()
    {
        return hud;
    }

    /**
     * Returns the text drawer.
     *
     * @return The text drawer.
     */
    GameText getText()
    {
        return text;
    }

    /**
     * Returns the render commands.
     *
     * @return The buffer.
     */
    CommandBuffer getCommands()
    {
        return commands;
    }

    /**
     * Returns the render backend.
     *
     * @return The backend.
     */
    RecordingBackend getBackend()
    {
        return backend;
    }
}
