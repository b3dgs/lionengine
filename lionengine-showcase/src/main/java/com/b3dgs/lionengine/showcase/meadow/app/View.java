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

import java.util.List;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Effects;
import com.b3dgs.lionengine.showcase.meadow.Hero;
import com.b3dgs.lionengine.showcase.meadow.Kind;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.Monster;
import com.b3dgs.lionengine.showcase.meadow.Physics;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tiles;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.TrackRider;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws a stage through the camera: the tiles of the level as a {@link TileMap}, the coins in view, the den, the
 * hearts, the props (planks, lifts and crates), the rigid bodies, the back of the loops, the monsters and the fox at
 * the positions interpolated between the last two steps, the front of the loops, then the effects.
 *
 * <p>
 * The map is drawn from the pixel rectangle of the camera, so it scrolls and shakes with it. The sprites are one meter
 * square, standing on the bottom of their box. The fox faces where it runs, stands, runs, jumps, falls, winces when
 * hit and blinks while safe; it is thrown when it loses a life and hides in its den once the level is cleared. Round a
 * loop it runs turned by the angle of the track, its feet on the ring; it passes behind the front of the loop, the
 * lower quarter where it enters, and in front of the rest (ADR-0312). The
 * monsters face where they go (their sprites face left), and lie flat or dazed once stomped. A bumping block is drawn
 * raised over its hidden tile. A rigid body is drawn turned at its angle of the last step: a square one as a crate, a
 * longer one as a wooden beam, the board of a plank along its long side.
 * </p>
 *
 * <p>
 * The map is drawn with a palette per line ({@link Raster}, ADR-0301), and so is every cell of the tileset drawn here
 * outside the map: a bumping block, a plank, a lift, a crate and a beam take the colors of the tiles around them.
 * </p>
 */
final class View
{
    /** Layer of the tiles, the den and a bumping block. */
    static final int TILE_LAYER = 5;
    /** Layer of the coins and the hearts. */
    static final int ITEM_LAYER = 6;
    /** Layer of the monsters. */
    static final int MONSTER_LAYER = 7;
    /** Layer of the fox. */
    static final int HERO_LAYER = 8;
    /** Layer of the effects. */
    static final int EFFECT_LAYER = 9;

    /** Center of a tile, from its corner, in meters. */
    private static final double CENTER = 0.5;
    /** Frames per animation row. */
    private static final int FRAMES = 4;
    /** Row of the fox running. */
    private static final int RUN_ROW = 1;
    /** Cell of the fox rising. */
    private static final int JUMP_CELL = 8;
    /** Cell of the fox falling. */
    private static final int FALL_CELL = 9;
    /** Cell of the fox hit. */
    private static final int HURT_CELL = 10;
    /** Cell of the fox thrown. */
    private static final int THROWN_CELL = 11;
    /** Row of the defeated monsters. */
    private static final int DEFEATED_ROW = 4;
    /** Row of the hearts. */
    private static final int HEART_ROW = 1;
    /** Row of the hit marks. */
    private static final int MARK_ROW = 2;
    /** Row of the splashes. */
    private static final int SPLASH_ROW = 3;
    /** Speed under which the fox stands, in meters per second. */
    private static final double STILL = 0.5;
    /** Blinks per second of the fox while safe. */
    private static final double BLINK = 12.0;
    /** Rise of a block hit from below, in meters. */
    private static final double BUMP_HEIGHT = 0.3;
    /** Rise of a coin out of a block, in meters. */
    private static final double COIN_RISE = 1.6;
    /** Rise of the points of a stomp, in meters. */
    private static final double POINTS_RISE = 1.0;
    /** Spin of the fox thrown, in degrees per second. */
    private static final double SPIN = 540.0;
    /** Height of the board of a plank, the top of {@link Tiles#PLANK}, in pixels. */
    private static final int BOARD = 10;
    /** Turn of a beam drawn along the vertical side of its body, in degrees. */
    private static final double QUARTER = 90.0;
    /** Half the height of a sprite of the fox, in meters. */
    private static final double HALF_SPRITE = 0.5;
    /** Radians per degree. */
    private static final double RADIANS = Math.PI / 180.0;

    /** Images. */
    private final Assets assets;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Text drawer. */
    private final GameText text;
    /** Background, for the animation time. */
    private final Backdrop backdrop;
    /** Colors of the tiles line by line, for the cells of the tileset drawn outside the map. */
    private final Raster raster;
    /** Dust of the fox and sparkles of the coins. */
    private final Particles particles;

    /**
     * Creates the drawing.
     *
     * @param game The game.
     */
    View(Game game)
    {
        assets = game.getAssets();
        commands = game.getCommands();
        text = game.getText();
        backdrop = game.getBackdrop();
        raster = game.getRaster();
        particles = game.getParticles();
        assets.getMap().setLayer(TILE_LAYER);
    }

    /**
     * Draws a stage.
     *
     * @param stage The stage.
     * @param view The camera of the scene, sampled for the frame.
     * @param alpha The presentation factor of the loop, in {@code [0, 1]}.
     */
    void render(Stage stage, CameraView view, double alpha)
    {
        final int left = view.getPixelX();
        assets.getMap().render(commands, left, view.getPixelY(), Game.WIDTH, Game.HEIGHT);
        renderBump(stage, view);
        renderCoins(stage, view, left);
        renderItems(stage, view, alpha);
        renderProps(stage, view, alpha);
        renderBodies(stage, view, alpha);
        renderLoops(stage, view, false);
        renderMonsters(stage, view, alpha);
        renderHero(stage, view, alpha);
        renderLoops(stage, view, true);
        renderEffects(stage, view);
        particles.render(commands, view, alpha);
    }

    /**
     * Draws the block bumping, raised over its hidden tile.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     */
    private void renderBump(Stage stage, CameraView view)
    {
        final int tile = stage.getBumpTile();
        if (tile >= 0)
        {
            final int width = stage.getLevel().getWidth();
            final double rise = Math.sin(stage.getBumpProgress() * Math.PI) * BUMP_HEIGHT;
            final int row = tile / width;
            drawCell(assets.getTiles(), stage.getBumpCell(), view, tile % width + CENTER, row + rise);
            commands.layer(TILE_LAYER);
            raster.color(commands);
        }
    }

    /**
     * Draws the coins in view, turning.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param left The left edge of the view, in pixels from the start of the level: the columns in view are read
     *            from it, without a view rectangle created each frame.
     */
    private void renderCoins(Stage stage, CameraView view, int left)
    {
        final Level level = stage.getLevel();
        final int first = Math.max(0, Math.floorDiv(left, Assets.CELL));
        final int last = Math.min(level.getWidth() - 1, Math.floorDiv(left + Game.WIDTH, Assets.CELL));
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = first; x <= last; x++)
            {
                if (stage.hasCoin(x, y))
                {
                    drawCell(assets.getItems(), backdrop.getFrame(x), view, x + CENTER, y);
                    commands.layer(ITEM_LAYER);
                }
            }
        }
    }

    /**
     * Draws the den, with the fox inside once the level is cleared, and the hearts, beating.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderItems(Stage stage, CameraView view, double alpha)
    {
        final Actors actors = stage.getActors();
        final Query query = actors.getItemQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = actors.getTransformables().get(id);
            final double x = x(position, alpha);
            final double bottom = y(position, alpha) - position.getHeight() / 2.0;
            if (actors.getItems().get(id).isGoal())
            {
                final SpriteSheet den = assets.getDen();
                den.draw(commands, stage.getState() == StageState.CLEARED ? 1 : 0)
                    .position((float) (view.toScreenX(x) - den.getCellWidth() / 2.0),
                              (float) (view.toScreenY(bottom) - den.getCellHeight()))
                    .layer(TILE_LAYER);
            }
            else
            {
                drawCell(assets.getItems(), HEART_ROW * FRAMES + backdrop.getFrame(0), view, x, bottom);
                commands.layer(ITEM_LAYER);
            }
        }
    }

    /**
     * Draws the props: a plank as the wood of the plank tile, a lift as slabs of stone, a crate as its tile.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderProps(Stage stage, CameraView view, double alpha)
    {
        final Actors actors = stage.getActors();
        final Query query = actors.getPropQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = actors.getTransformables().get(id);
            final double x = x(position, alpha);
            final double y = y(position, alpha);
            final double height = position.getHeight();
            switch (actors.getProps().get(id).getKind())
            {
                case PLANK -> renderSlab(Tiles.PLANK, view, x, y, position.getWidth(), height);
                case LIFT -> renderSlab(Tiles.STONE, view, x, y, position.getWidth(), height);
                default ->
                {
                    drawCell(assets.getTiles(), Tiles.CRATE, view, x, y - height / 2.0);
                    commands.layer(ITEM_LAYER);
                    raster.color(commands);
                }
            }
        }
    }

    /**
     * Draws the rigid bodies, turned at their angle: a square one as a crate, a longer one as a beam, one of
     * several boards as its beams.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderBodies(Stage stage, CameraView view, double alpha)
    {
        final Physics physics = stage.getActors().getPhysics();
        final Query query = physics.getQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Transformable position = stage.getActors().getTransformables().get(id);
            final RigidBody body = physics.getBodies().get(id);
            if (body.isCompound())
            {
                renderParts(body.getCompoundShape(), view, position, alpha);
            }
            else if (body.getConvexShape() instanceof final OrientedBox box)
            {
                final float x = (float) view.toScreenX(x(position, alpha));
                final float y = (float) view.toScreenY(y(position, alpha));
                final double angle = body.getAngle();
                if (Double.compare(box.getHalfWidth(), box.getHalfHeight()) == 0)
                {
                    renderCrate(box.getHalfWidth(), x, y, (float) angle);
                }
                else
                {
                    final boolean upright = box.getHalfHeight() > box.getHalfWidth();
                    renderBeam(Math.max(box.getHalfWidth(), box.getHalfHeight()),
                               2.0 * Math.min(box.getHalfWidth(), box.getHalfHeight()),
                               x,
                               y,
                               upright ? angle + QUARTER : angle);
                }
            }
        }
    }

    /**
     * Draws a crate body: the crate tile, scaled to its side and turned around its center.
     *
     * @param half The half side of the body, in meters.
     * @param x The horizontal center on screen, in pixels.
     * @param y The vertical center on screen, in pixels.
     * @param angle The angle, in degrees, counter-clockwise.
     */
    private void renderCrate(double half, float x, float y, float angle)
    {
        final SpriteSheet sheet = assets.getTiles();
        final float pivot = (float) (sheet.getCellWidth() / 2.0);
        final float scale = (float) (2.0 * half);
        sheet.draw(commands, Tiles.CRATE)
             .position(x, y)
             .pivot(pivot, pivot)
             .scale(scale, scale)
             .rotation(angle)
             .layer(ITEM_LAYER);
        raster.color(commands);
    }

    /**
     * Draws a body of several boards, each as a beam, where the shapes of the body place them.
     *
     * @param shape The shapes of the body, each a box, placed at the last step of the dynamics.
     * @param view The view of the frame.
     * @param position The position of the body.
     * @param alpha The presentation factor of the loop.
     */
    private void renderParts(CompoundShape shape, CameraView view, Transformable position, double alpha)
    {
        final double moveX = x(position, alpha) - shape.getX();
        final double moveY = y(position, alpha) - shape.getY();
        for (int i = 0; i < shape.getPartCount(); i++)
        {
            final ConvexPolygon board = shape.getPolygon(i);
            final double x0 = board.getVertexX(0);
            final double y0 = board.getVertexY(0);
            final double first = Math.hypot(board.getVertexX(1) - x0, board.getVertexY(1) - y0);
            final double second = Math.hypot(board.getVertexX(2) - board.getVertexX(1),
                                             board.getVertexY(2) - board.getVertexY(1));
            final double angle = Math.toDegrees(Math.atan2(board.getVertexY(1) - y0, board.getVertexX(1) - x0));
            renderBeam(Math.max(first, second) / 2.0,
                       Math.min(first, second),
                       (float) view.toScreenX((x0 + board.getVertexX(2)) / 2.0 + moveX),
                       (float) view.toScreenY((y0 + board.getVertexY(2)) / 2.0 + moveY),
                       second > first ? angle + QUARTER : angle);
        }
    }

    /**
     * Draws a beam: the board of a plank in pieces of one meter at most along its long side, as thick as its short
     * side, each piece turned around the center of the beam.
     *
     * @param half The half length, in meters.
     * @param thickness The thickness, in meters.
     * @param x The horizontal center on screen, in pixels.
     * @param y The vertical center on screen, in pixels.
     * @param angle The angle of the length, in degrees, counter-clockwise.
     */
    private void renderBeam(double half, double thickness, float x, float y, double angle)
    {
        final SpriteSheet sheet = assets.getTiles();
        final int cell = sheet.getCellWidth();
        final float scale = (float) (thickness * cell / BOARD);
        final float middle = (float) (BOARD / 2.0);
        final int count = (int) Math.ceil(2.0 * half);
        for (int i = 0; i < count; i++)
        {
            final int width = (int) Math.min(cell, Math.round((2.0 * half - i) * cell));
            commands.add(sheet.getImage().getTexture(),
                         sheet.getCellX(Tiles.PLANK),
                         sheet.getCellY(Tiles.PLANK),
                         width,
                         BOARD)
                    .position(x, y)
                    .pivot((float) ((half - i) * cell), middle)
                    .scale(1.0F, scale)
                    .rotation((float) angle)
                    .layer(ITEM_LAYER);
            raster.color(commands);
        }
    }

    /**
     * Draws a slab: the top of a tile repeated along its width, as thick as the slab.
     *
     * @param tile The tile.
     * @param view The view of the frame.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param width The width, in meters.
     * @param thickness The height, in meters.
     */
    private void renderSlab(int tile, CameraView view, double x, double y, double width, double thickness)
    {
        final SpriteSheet sheet = assets.getTiles();
        final double top = view.toScreenY(y + thickness / 2.0);
        final int pixels = (int) Math.round(thickness * sheet.getCellHeight());
        final int count = (int) Math.ceil(width);
        for (int i = 0; i < count; i++)
        {
            final double left = x - width / 2.0 + i;
            commands.add(sheet.getImage().getTexture(),
                         sheet.getCellX(tile),
                         sheet.getCellY(tile),
                         (int) Math.min(sheet.getCellWidth(), Math.round((width - i) * sheet.getCellWidth())),
                         pixels)
                    .position((float) view.toScreenX(left), (float) top)
                    .layer(ITEM_LAYER);
            raster.color(commands);
        }
    }

    /**
     * Draws the monsters.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderMonsters(Stage stage, CameraView view, double alpha)
    {
        final Actors actors = stage.getActors();
        final Query query = actors.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Monster monster = actors.getMonsters().get(id);
            final Transformable position = actors.getTransformables().get(id);
            final int row = monster.getKind().ordinal();
            final int cell;
            if (monster.isDefeated())
            {
                cell = DEFEATED_ROW * FRAMES + row;
            }
            else
            {
                cell = row * FRAMES + backdrop.getFrame(i);
            }
            drawCell(assets.getMonsters(),
                     cell,
                     view,
                     x(position, alpha),
                     y(position, alpha) - position.getHeight() / 2.0);
            final boolean right = monster.getDirection() > 0 && monster.getKind() != Kind.BAT;
            commands.scale(right ? -1.0F : 1.0F, 1.0F).layer(MONSTER_LAYER);
            raster.colorMonster(commands);
        }
    }

    /**
     * Draws the back of the loops behind the monsters and the fox, or their front over them.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param front {@code true} for the front, {@code false} for the back.
     */
    private void renderLoops(Stage stage, CameraView view, boolean front)
    {
        final SpriteSheet sheet = assets.getLoop();
        final int cell = front ? 1 : 0;
        final List<Level.Loop> loops = stage.getLevel().getLoops();
        for (int i = 0; i < loops.size(); i++)
        {
            final Level.Loop loop = loops.get(i);
            sheet.draw(commands, cell)
                 .position((float) (view.toScreenX(loop.x()) - sheet.getCellWidth() / 2.0),
                           (float) (view.toScreenY(loop.y()) - sheet.getCellHeight()))
                 .layer(front ? HERO_LAYER : TILE_LAYER);
        }
    }

    /**
     * Draws the fox; round a loop, turned by the angle of the track with its feet on it, the center of its box half
     * its height away from them.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     * @param alpha The presentation factor of the loop.
     */
    private void renderHero(Stage stage, CameraView view, double alpha)
    {
        final Actors actors = stage.getActors();
        final long id = actors.getHero();
        final Hero hero = actors.getHeroes().get(id);
        final boolean blink = hero.getSafe() > 0.0 && (int) (hero.getSafe() * BLINK) % 2 == 0;
        final StageState state = stage.getState();
        if (state == StageState.CLEARED || blink && state == StageState.PLAYING)
        {
            return;
        }
        final Transformable position = actors.getTransformables().get(id);
        final TrackRider rider = actors.getRider();
        final double angle = rider.getAngle() * RADIANS;
        final double rise = HALF_SPRITE - position.getHeight() / 2.0;
        drawCell(assets.getFox(),
                 getHeroCell(stage, hero, id),
                 view,
                 x(position, alpha) - Math.sin(angle) * rise,
                 y(position, alpha) + Math.cos(angle) * rise - HALF_SPRITE);
        if (state == StageState.DYING)
        {
            commands.rotation((float) ((Tuning.DEATH_TIME - stage.getClock()) * SPIN));
        }
        else if (rider.isRiding())
        {
            commands.rotation((float) rider.getAngle());
        }
        commands.scale((float) hero.getFacing(), 1.0F).layer(HERO_LAYER);
        raster.colorFox(commands);
    }

    /**
     * Returns the cell of the fox.
     *
     * @param stage The stage.
     * @param hero The fox trait.
     * @param id The fox.
     * @return The cell of the fox sheet.
     */
    private int getHeroCell(Stage stage, Hero hero, long id)
    {
        final Actors actors = stage.getActors();
        final TrackRider rider = actors.getRider();
        final double velocityX = actors.getMovables().get(id).getVelocityX();
        final double velocityY = actors.getMovables().get(id).getVelocityY();
        final double speed = rider.isRiding() ? rider.getSpeed() : velocityX;
        final int cell;
        if (stage.getState() == StageState.DYING)
        {
            cell = THROWN_CELL;
        }
        else if (hero.getKnock() > 0.0)
        {
            cell = HURT_CELL;
        }
        else if (!actors.getJumpables().get(id).isGrounded()
                 && !actors.isOnLoop()
                 && stage.getState() == StageState.PLAYING)
        {
            cell = velocityY > 0.0 ? JUMP_CELL : FALL_CELL;
        }
        else if (Math.abs(speed) > STILL)
        {
            cell = RUN_ROW * FRAMES + backdrop.getFrame(0);
        }
        else
        {
            cell = (int) (backdrop.getTime() * 2.0) % FRAMES;
        }
        return cell;
    }

    /**
     * Draws the effects: coins rising out of the blocks, points rising over the stomps, marks of the hits.
     *
     * @param stage The stage.
     * @param view The view of the frame.
     */
    private void renderEffects(Stage stage, CameraView view)
    {
        final Effects effects = stage.getEffects();
        for (int i = 0; i < Effects.COUNT; i++)
        {
            if (effects.isActive(i))
            {
                renderEffect(effects, i, view);
            }
        }
    }

    /**
     * Draws one effect playing.
     *
     * @param effects The effects.
     * @param index The effect, playing.
     * @param view The view of the frame.
     */
    private void renderEffect(Effects effects, int index, CameraView view)
    {
        final double progress = effects.getProgress(index);
        final double x = effects.getX(index);
        final double y = effects.getY(index);
        switch (effects.getType(index))
        {
            case Effects.SPLASH -> drawSplash(x, progress, view);
            case Effects.POINTS -> text.drawNumber(effects.getValue(index),
                                                   view.toScreenX(x),
                                                   view.toScreenY(y + progress * POINTS_RISE),
                                                   1,
                                                   Hud.WHITE);
            default -> drawPop(effects.getType(index) == Effects.COIN, progress, view, x, y);
        }
    }

    /**
     * Draws a coin rising out of a block or the mark of a hit.
     *
     * @param coin {@code true} for a coin, {@code false} for a mark.
     * @param progress The progress of the effect, from {@code 0} to {@code 1}.
     * @param view The view of the frame.
     * @param x The horizontal center, in meters.
     * @param y The vertical position, in meters.
     */
    private void drawPop(boolean coin, double progress, CameraView view, double x, double y)
    {
        final int frame = Math.min(FRAMES - 1, (int) (progress * FRAMES));
        final double rise = coin ? Math.sin(progress * Math.PI) * COIN_RISE : -0.5;
        drawCell(assets.getItems(), (coin ? 0 : MARK_ROW * FRAMES) + frame, view, x, y + rise);
        commands.layer(EFFECT_LAYER);
    }

    /**
     * Draws a splash with its base on the surface of the water as the frame shows it, tide included. Nothing when the
     * surface is under the frame.
     *
     * @param x The horizontal center, in meters.
     * @param progress The progress of the splash, from {@code 0} to {@code 1}.
     * @param view The view of the frame.
     */
    private void drawSplash(double x, double progress, CameraView view)
    {
        final int line = raster.getWaterLine();
        if (line < Game.HEIGHT)
        {
            final SpriteSheet sheet = assets.getItems();
            final int cell = SPLASH_ROW * FRAMES + Math.min(FRAMES - 1, (int) (progress * FRAMES));
            sheet.draw(commands, cell)
                 .position((float) (view.toScreenX(x) - sheet.getCellWidth() / 2.0),
                           (float) (line - (double) sheet.getCellHeight()))
                 .layer(EFFECT_LAYER);
        }
    }

    /**
     * Adds the command of a cell of one meter standing on a point; the caller completes it.
     *
     * @param sheet The sheet.
     * @param cell The cell.
     * @param view The view of the frame.
     * @param x The horizontal center, in meters.
     * @param bottom The bottom, in meters.
     */
    private void drawCell(SpriteSheet sheet, int cell, CameraView view, double x, double bottom)
    {
        final float half = (float) (sheet.getCellWidth() / 2.0);
        sheet.draw(commands, cell)
             .position((float) view.toScreenX(x), (float) (view.toScreenY(bottom) - half))
             .pivot(half, half);
    }

    /**
     * Returns the horizontal position an object is drawn at, between its last two steps.
     *
     * @param position The position of the object.
     * @param alpha The presentation factor of the loop.
     * @return The horizontal center, in meters.
     */
    private static double x(Transformable position, double alpha)
    {
        return position.getX(alpha);
    }

    /**
     * Returns the vertical position an object is drawn at, between its last two steps.
     *
     * @param position The position of the object.
     * @param alpha The presentation factor of the loop.
     * @return The vertical center, in meters.
     */
    private static double y(Transformable position, double alpha)
    {
        return position.getY(alpha);
    }

}
