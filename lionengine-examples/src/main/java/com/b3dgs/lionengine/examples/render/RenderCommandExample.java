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
package com.b3dgs.lionengine.examples.render;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Viewport;

/**
 * Example for the author of a render backend: read the entries of a frame in drawing order, each with one call
 * (REQ-DOC-001, REQ-SPRITE-010, ADR-0156).
 *
 * <p>
 * A game never reads the command buffer: it fills it, and the backend attached to the platform draws it. A backend
 * keeps one {@link RenderCommand} and calls {@link CommandBuffer#read(int, RenderCommand)} for each rank from
 * {@code 0} to {@link CommandBuffer#size()}: the entries come by ascending layer, then in the order they were added,
 * each with its viewport already resolved (the whole logical frame when none was set). Nothing is allocated per
 * entry.
 * </p>
 *
 * @since 11.0.0
 */
public final class RenderCommandExample
{
    /** Width of the logical frame, in pixels. */
    public static final int FRAME_WIDTH = 320;
    /** Height of the logical frame, in pixels. */
    public static final int FRAME_HEIGHT = 240;

    /** Texture of the background. */
    private static final int BACKGROUND = 1;
    /** Texture of the hero. */
    private static final int HERO = 2;
    /** Texture of the mini map. */
    private static final int MINI_MAP = 3;
    /** Size of the hero and of the mini map, in pixels. */
    private static final int SIZE = 16;
    /** Layer of the hero, above the background. */
    private static final int HERO_LAYER = 1;
    /** Horizontal position of the hero, in pixels. */
    private static final float HERO_X = 160.0F;
    /** Vertical position of the hero, in pixels. */
    private static final float HERO_Y = 120.0F;
    /** Position of the mini map in its viewport, in pixels. */
    private static final float MARKER = 4.0F;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 4;
    /** Separator of two coordinates. */
    private static final String COMMA = ",";
    /** Viewport of the mini map, in the top-left corner of the frame. */
    private static final Viewport CORNER = new Viewport(8, 8, 64, 48);

    /**
     * Private constructor.
     */
    private RenderCommandExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Fills a frame as a game does, then reads it as a backend does.
     *
     * @return One line per entry, in drawing order: its layer, its texture, its position and its viewport.
     */
    public static List<String> readFrame()
    {
        // The game: the hero is added first, but its layer draws it after the background and the mini map.
        final CommandBuffer commands = new CommandBuffer(FRAME_WIDTH, FRAME_HEIGHT, CAPACITY);
        commands.add(HERO, 0, 0, SIZE, SIZE).position(HERO_X, HERO_Y).layer(HERO_LAYER);
        commands.add(BACKGROUND, 0, 0, FRAME_WIDTH, FRAME_HEIGHT);
        commands.setViewport(CORNER);
        commands.add(MINI_MAP, 0, 0, SIZE, SIZE).position(MARKER, MARKER);
        commands.resetViewport();

        // The backend: one holder, one read per entry.
        final List<String> drawn = new ArrayList<>();
        final RenderCommand command = new RenderCommand();
        final int size = commands.size();
        for (int rank = 0; rank < size; rank++)
        {
            commands.read(rank, command);
            drawn.add("layer " + command.getLayer()
                      + " texture "
                      + command.getTexture()
                      + " at "
                      + command.getX()
                      + COMMA
                      + command.getY()
                      + " in "
                      + command.getViewportX()
                      + COMMA
                      + command.getViewportY()
                      + " "
                      + command.getViewportWidth()
                      + "x"
                      + command.getViewportHeight());
        }
        return drawn;
    }

    /**
     * Runs the example: logs the entries read. A Java 25 launch entry point, without arguments.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        for (final String line : readFrame())
        {
            log.log(LogLevel.INFO, "Entry: " + line);
        }
    }
}
