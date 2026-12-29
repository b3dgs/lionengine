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

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The iris between two lives: the night closes in a circle on the fox that was lost, then opens from the one that
 * starts (ADR-0599). It is a ring drawn as one {@link Mesh}, its hole as wide as the time of the stage tells; nothing
 * is drawn while the game is played.
 */
final class Iris
{
    /** Render layer: over the world, under what the display writes on the same layer after it. */
    static final int LAYER = 10;
    /** Color outside of the hole. */
    static final int COLOR = 0xFF0C0A18;

    /** Time the iris takes to close, at the end of a life, in seconds. */
    private static final double CLOSE_TIME = 0.7;
    /** Time the iris takes to open, at the start of a life, in seconds. */
    private static final double OPEN_TIME = 0.6;
    /** Sides of the circle. */
    private static final int SIDES = 48;
    /** Triangles of a side of the ring. */
    private static final int TRIANGLES = 2;
    /** Radius from which the hole shows the whole frame, wherever its center is, in pixels. */
    private static final double FAR = Math.hypot(Game.WIDTH, Game.HEIGHT);
    /** Nearest the center of the hole goes to an edge of the frame, in pixels. */
    private static final double MARGIN = 24.0;

    /** The white image the ring is filled with. */
    private final Image white;
    /** The ring: the vertices of the hole, each followed by the one outside. */
    private final Mesh ring = new Mesh(2 * SIDES, TRIANGLES * SIDES);

    /**
     * Creates the iris.
     *
     * @param white The white image.
     */
    Iris(Image white)
    {
        super();

        this.white = white;
        for (int i = 0; i < 2 * SIDES; i++)
        {
            ring.addVertex(0.0, 0.0, white.getWidth() / 2.0, white.getHeight() / 2.0);
        }
        for (int side = 0; side < SIDES; side++)
        {
            final int here = 2 * side;
            final int next = 2 * ((side + 1) % SIDES);
            ring.addTriangle(here, here + 1, next + 1);
            ring.addTriangle(here, next + 1, next);
        }
    }

    /**
     * Returns how open the iris is.
     *
     * @param stage The stage.
     * @return {@code 0} closed, {@code 1} open.
     */
    static double getOpening(Stage stage)
    {
        final StageState state = stage.getState();
        final double opening;
        if (state == StageState.DYING && stage.getLives() > 0)
        {
            opening = stage.getClock() / CLOSE_TIME;
        }
        else if (state == StageState.READY)
        {
            opening = (Tuning.READY_TIME - stage.getClock()) / OPEN_TIME;
        }
        else
        {
            opening = 1.0;
        }
        return Math.clamp(opening, 0.0, 1.0);
    }

    /**
     * Draws the iris around the fox, unless it is open.
     *
     * @param commands The render commands of the frame.
     * @param stage The stage.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    void render(CommandBuffer commands, Stage stage, CameraView view, double alpha)
    {
        final double opening = getOpening(stage);
        if (opening < 1.0)
        {
            final Transformable fox = stage.getActors().getTransformables().get(stage.getActors().getHero());
            final double x = Math.clamp(view.toScreenX(fox.getX(alpha)), MARGIN, Game.WIDTH - MARGIN);
            final double y = Math.clamp(view.toScreenY(fox.getY(alpha)), MARGIN, Game.HEIGHT - MARGIN);
            // The square slows the hole down where it is small
            final double radius = FAR * opening * opening;
            for (int side = 0; side < SIDES; side++)
            {
                final double angle = 2.0 * Math.PI * side / SIDES;
                final double cos = Math.cos(angle);
                final double sin = Math.sin(angle);
                ring.setPosition(2 * side, x + cos * radius, y + sin * radius);
                ring.setPosition(2 * side + 1, x + cos * 2.0 * FAR, y + sin * 2.0 * FAR);
            }
            white.draw(commands).mesh(ring, WrapMode.CLAMP).tint(COLOR).layer(LAYER);
        }
    }
}
