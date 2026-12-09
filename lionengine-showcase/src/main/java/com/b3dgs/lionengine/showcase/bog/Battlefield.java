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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * What a fight leaves in the view (ADR-0272, "Combat"; ADR-0286): the bodies, their death drawn first ({@code die},
 * 4 frames facing down, mirrored for the left facings) then the body ({@code body}) until it vanishes, among the
 * actors sorted by depth; and the shots, half a meter above their shadow, the arrow turned to its flight. The view
 * draws only what the side of the player sees ({@link Selection#isSeen(Match, int, long)}).
 */
final class Battlefield
{
    /** Height of a shot above its shadow, in pixels. */
    static final int FLIGHT = 8;
    /** Frame of the arrow in the sheet of the shots. */
    private static final int ARROW = 0;
    /** Frame of the sling stone. */
    private static final int STONE = 1;
    /** Frame of the shadow. */
    private static final int SHADOW = 2;

    /** The command buffer. */
    private final CommandBuffer commands;
    /** The sprites. */
    private final Sprites sprites;
    /** The deaths of the unit kinds, by ordinal. */
    private final Animation[] deaths;
    /** The bodies of the unit kinds, by ordinal. */
    private final Animation[] bodies;

    /**
     * Returns the drawing of the fights.
     *
     * @param commands The command buffer.
     * @param sprites The sprites.
     * @return The drawing.
     */
    static Battlefield create(CommandBuffer commands, Sprites sprites)
    {
        return new Battlefield(commands, sprites);
    }

    /**
     * Creates the drawing of the fights.
     *
     * @param commands The command buffer.
     * @param sprites The sprites.
     */
    private Battlefield(CommandBuffer commands, Sprites sprites)
    {
        this.commands = commands;
        this.sprites = sprites;
        final Kind[] kinds = Kind.values();
        deaths = new Animation[kinds.length];
        bodies = new Animation[kinds.length];
        for (final Kind kind : kinds)
        {
            if (kind.isUnit())
            {
                deaths[kind.ordinal()] = sprites.getUnit(kind).getAnimation("die");
                bodies[kind.ordinal()] = sprites.getUnit(kind).getAnimation("body");
            }
        }
    }

    /**
     * Draws a body: its death, then the body.
     *
     * @param board The objects.
     * @param id The body.
     * @param lens The world as the frame shows it.
     */
    void renderBody(Board board, long id, Lens lens)
    {
        final Body body = board.getBody(id);
        final Kind kind = body.getKind();
        final Animation death = deaths[kind.ordinal()];
        final double dying = death.getFrameCount() * death.getFrameDuration(0);
        final int cell = body.getTime() < dying
                ? View.frame(death, body.getTime())
                : bodies[kind.ordinal()].getFrame(0);
        final SpriteSheet sheet = sprites.getUnit(kind);
        final Image image = sprites.getUnitImage(kind, body.getSide());
        final Image laid = sheet.getImage();
        final Transformable position = board.getPosition(id);
        final int x = lens.toViewX(position.getX());
        final int y = lens.toViewY(position.getY());
        commands.add(image.getTexture(),
                     sheet.getCellX(cell) - laid.getTextureX() + image.getTextureX(),
                     sheet.getCellY(cell) - laid.getTextureY() + image.getTextureY(),
                     sheet.getCellWidth(),
                     sheet.getCellHeight())
                .position((float) x, (float) y)
                .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY())
                .scale(body.getFacing().isMirrored() ? -1.0F : 1.0F, 1.0F)
                .layer(View.ACTOR_LAYER);
    }

    /**
     * Draws the shots a side sees: the shadow on the ground, the shot above it.
     *
     * @param match The match.
     * @param side The side of the player.
     * @param lens The world as the frame shows it.
     * @param alpha The interpolation of the positions.
     */
    void renderShots(Match match, int side, Lens lens, double alpha)
    {
        final Board board = match.getBoard();
        final Query shots = board.getShots();
        final SpriteSheet sheet = sprites.getShots();
        final Image image = sheet.getImage();
        for (int i = 0; i < shots.getCount(); i++)
        {
            final long id = shots.getId(i);
            if (Selection.isSeen(match, side, id))
            {
                final Shot shot = board.getShot(id);
                final Transformable position = board.getPosition(id);
                final double previousX = position.getPreviousX();
                final double previousY = position.getPreviousY();
                final int x = lens.toViewX(previousX + (position.getX() - previousX) * alpha);
                final int y = lens.toViewY(previousY + (position.getY() - previousY) * alpha);
                add(image, sheet, SHADOW, x, y).layer(View.ACTOR_LAYER);
                final double angle = Math.toDegrees(Math.atan2(shot.getAimY() - position.getY(),
                                                               shot.getAimX() - position.getX()));
                add(image, sheet, shot.isArrow() ? ARROW : STONE, x, y - FLIGHT).rotation((float) angle)
                                                                                  .layer(View.ACTOR_LAYER);
            }
        }
    }

    /**
     * Adds a cell of the sheet of the shots centered on a point.
     *
     * @param image The image of the sheet.
     * @param sheet The sheet.
     * @param cell The cell.
     * @param x The horizontal coordinate of the point, in pixels of the view.
     * @param y The vertical coordinate of the point, in pixels of the view.
     * @return The command buffer, the entry last.
     */
    private CommandBuffer add(Image image, SpriteSheet sheet, int cell, int x, int y)
    {
        return commands.add(image.getTexture(),
                            sheet.getCellX(cell),
                            sheet.getCellY(cell),
                            sheet.getCellWidth(),
                            sheet.getCellHeight())
                       .position((float) x, (float) y)
                       .pivot((float) sheet.getPivotX(), (float) sheet.getPivotY());
    }
}
