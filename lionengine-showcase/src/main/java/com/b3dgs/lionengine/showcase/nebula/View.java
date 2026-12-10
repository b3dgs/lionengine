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
package com.b3dgs.lionengine.showcase.nebula;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.AnimatorState;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws a flight through the camera: the sparks, the weapon pickups, the orbs and the bullets, the foes, the moth, the
 * explosions and the additive sparks of the hits, at the positions interpolated between the last two steps.
 *
 * <p>
 * The animations are the named ones of the sheet definitions, each advanced by an {@link Animator} with the update
 * steps, so they slow down with the game in the slow motion of a hit and stop in a pause; the foes of a row show the
 * same animation one frame apart. A stone turns by the angle of its spin, a bolt points where it flies, and the moth
 * leans up and down as it climbs and dives: the rotation of the render commands. A foe just hit shows for a moment its
 * white silhouette, a wasp with the image baked from the template of the drone. An explosion plays once, scaled to
 * the size of what burst, from a fixed pool, so the game allocates nothing while it plays. Every sprite is scaled by
 * the zoom of the camera.
 * </p>
 */
final class View
{
    /** Layer of the sparks, the orbs and the bolts. */
    static final int SHOT_LAYER = 4;
    /** Layer of the foes. */
    static final int FOE_LAYER = 5;
    /** Layer of the moth. */
    static final int MOTH_LAYER = 6;
    /** Layer of the explosions. */
    static final int BURST_LAYER = 7;

    /** Explosions shown at once at most. */
    private static final int POOL = 24;
    /** Cell of the rock. */
    private static final int ROCK_CELL = 0;
    /** Cell of the pebble. */
    private static final int PEBBLE_CELL = 1;
    /** Lean of the moth, in degrees per meter per second of climb. */
    private static final double LEAN = 1.6;
    /** Blinks per second of the moth while safe. */
    private static final double BLINK = 12.0;
    /** Pixels of the sprites per meter, at a zoom of one. */
    private static final double PIXELS_PER_METER = Game.WIDTH / Tuning.WIDTH;
    /** Degrees per radian. */
    private static final double DEGREES = 180.0 / Math.PI;

    /** Images. */
    private final Assets assets;
    /** Particles of the flight. */
    private final Particles particles;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** Wings of the moth. */
    private final Animator wings = new Animator();
    /** Fins of the drones and the wasps. */
    private final Animator fins = new Animator();
    /** Pulse of the orbs. */
    private final Animator pulse = new Animator();
    /** Twinkle of the sparks. */
    private final Animator twinkle = new Animator();
    /** Explosions, each playing once. */
    private final Animator[] bursts = new Animator[POOL];
    /** Horizontal center of each explosion, in meters. */
    private final double[] burstX = new double[POOL];
    /** Vertical center of each explosion, in meters. */
    private final double[] burstY = new double[POOL];
    /** Size of each explosion, in meters. */
    private final double[] burstSize = new double[POOL];
    /** Animation of an explosion. */
    private final Animation bursting;
    /** Next explosion replaced. */
    private int next;
    /** Transform of the frame drawn. */
    private ViewTransform transform;
    /** Zoom of the frame drawn. */
    private double zoom;
    /** Scale of the sprites of the frame drawn: the zoom. */
    private float scale;

    /**
     * Creates the drawing.
     *
     * @param game The game.
     */
    View(Game game)
    {
        assets = game.getAssets();
        particles = game.getParticles();
        commands = game.getCommands();
        wings.play(assets.getMoth().getAnimation(Assets.FLY));
        fins.play(assets.getFoes().getAnimation(Assets.DRONE));
        pulse.play(assets.getEffects().getAnimation(Assets.ORB));
        twinkle.play(assets.getEffects().getAnimation(Assets.TWINKLE));
        bursting = assets.getEffects().getAnimation(Assets.BURSTING);
        for (int i = 0; i < POOL; i++)
        {
            bursts[i] = new Animator();
        }
    }

    /**
     * Removes every explosion, before a flight.
     */
    void reset()
    {
        for (final Animator burst : bursts)
        {
            burst.stop();
        }
        particles.reset();
    }

    /**
     * Advances the animations by one update step and starts the explosions of the bursts of the step.
     *
     * @param stage The flight, just updated.
     * @param seconds The time of the step, in seconds.
     */
    void update(Stage stage, double seconds)
    {
        wings.update(seconds);
        fins.update(seconds);
        pulse.update(seconds);
        twinkle.update(seconds);
        for (final Animator burst : bursts)
        {
            burst.update(seconds);
        }
        for (int i = 0; i < stage.getBurstCount(); i++)
        {
            burstX[next] = stage.getBurstX(i);
            burstY[next] = stage.getBurstY(i);
            burstSize[next] = stage.getBurstSize(i);
            bursts[next].play(bursting);
            next = (next + 1) % POOL;
        }
        particles.update(stage, seconds);
    }

    /**
     * Draws a flight.
     *
     * @param stage The flight.
     * @param camera The camera.
     * @param alpha The interpolation between the last two steps.
     */
    void render(Stage stage, Camera camera, double alpha)
    {
        transform = camera.getViewTransform(alpha);
        zoom = camera.getZoom();
        scale = (float) zoom;
        final Sky sky = stage.getSky();
        renderShots(sky, alpha);
        renderFoes(sky, alpha);
        final boolean blink = stage.getSafe() > 0.0 && (int) (stage.getSafe() * BLINK) % 2 == 0;
        if (stage.getPhase() != Phase.LOST && !blink)
        {
            final long moth = sky.getMoth();
            final SpriteSheet sheet = assets.getMoth();
            draw(sheet, sheet.getImage(), wings.getFrame(), sky.getPosition(moth), alpha)
                .rotation((float) (sky.getMotion(moth).getVelocityY() * LEAN))
                .scale(scale, scale)
                .layer(MOTH_LAYER);
        }
        renderBursts();
        particles.render(commands, transform, alpha);
    }

    /**
     * Draws the sparks, the pickups, the orbs and the bullets, told apart by their collision layer; a bullet shows the
     * cell of its weapon and a pickup the icon of its weapon.
     *
     * @param sky The objects.
     * @param alpha The interpolation between the last two steps.
     */
    private void renderShots(Sky sky, double alpha)
    {
        final SpriteSheet sheet = assets.getEffects();
        final Query query = sky.getShotQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final int layer = sky.getLayer(id);
            final Movable motion = sky.getMotion(id);
            final int cell;
            double angle = 0.0;
            if (layer == Sky.BOLT_LAYER)
            {
                cell = sky.getWeapon(id).getBulletCell();
                angle = Math.atan2(motion.getVelocityY(), motion.getVelocityX()) * DEGREES;
            }
            else if (layer == Sky.PICKUP_LAYER)
            {
                cell = sky.getWeapon(id).getIconCell();
            }
            else
            {
                cell = layer == Sky.ORB_LAYER ? pulse.getFrame() : twinkle.getFrame();
            }
            draw(sheet, sheet.getImage(), cell, sky.getPosition(id), alpha).rotation((float) angle)
                                                                         .scale(scale, scale)
                                                                         .layer(SHOT_LAYER);
        }
    }

    /**
     * Draws the foes.
     *
     * @param sky The objects.
     * @param alpha The interpolation between the last two steps.
     */
    private void renderFoes(Sky sky, double alpha)
    {
        final Animation beat = fins.getAnimation();
        final Query query = sky.getFoeQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Foe foe = sky.getFoe(id);
            if (foe.getKind().isStone())
            {
                renderStone(foe, sky.getPosition(id), alpha);
            }
            else
            {
                final SpriteSheet sheet = assets.getFoes();
                final Image normal = foe.getKind() == Kind.WASP ? assets.getWasp() : sheet.getImage();
                final int frame = beat.getFrame((fins.getFrameIndex() + i) % beat.getFrameCount());
                draw(sheet, foe.isFlashing() ? assets.getFoeFlash() : normal, frame, sky.getPosition(id), alpha);
            }
            commands.scale(scale, scale).layer(FOE_LAYER);
        }
    }

    /**
     * Adds the command of a rock or a pebble, turned by its spin; the caller completes it.
     *
     * @param foe The stone.
     * @param position Its position.
     * @param alpha The interpolation between the last two steps.
     */
    private void renderStone(Foe foe, Transformable position, double alpha)
    {
        final SpriteSheet sheet = assets.getRocks();
        final Image image = foe.isFlashing() ? assets.getRockFlash() : sheet.getImage();
        final int cell = foe.getKind() == Kind.ROCK ? ROCK_CELL : PEBBLE_CELL;
        draw(sheet, image, cell, position, alpha).rotation((float) foe.getAngle());
    }

    /**
     * Draws the explosions playing.
     */
    private void renderBursts()
    {
        final SpriteSheet sheet = assets.getEffects();
        final float half = (float) (sheet.getCellWidth() / 2.0);
        for (int i = 0; i < POOL; i++)
        {
            if (bursts[i].getState() == AnimatorState.PLAYING)
            {
                final int cell = bursts[i].getFrame();
                final float size = (float) (burstSize[i] * PIXELS_PER_METER / sheet.getCellWidth() * zoom);
                commands.add(sheet.getImage().getTexture(),
                             sheet.getCellX(cell),
                             sheet.getCellY(cell),
                             sheet.getCellWidth(),
                             sheet.getCellHeight())
                        .position((float) transform.toScreenX(burstX[i]), (float) transform.toScreenY(burstY[i]))
                        .pivot(half, half)
                        .scale(size, size)
                        .layer(BURST_LAYER);
            }
        }
    }

    /**
     * Adds the command of a cell of a sheet centered on an object, taken from an image laid out as the sheet; the
     * caller completes it.
     *
     * @param sheet The sheet.
     * @param image The image of the sheet, or a variant of it.
     * @param cell The cell.
     * @param position The position of the object.
     * @param alpha The interpolation between the last two steps.
     * @return The render commands, the entry added.
     */
    private CommandBuffer draw(SpriteSheet sheet, Image image, int cell, Transformable position, double alpha)
    {
        final double x = position.getPreviousX() + (position.getX() - position.getPreviousX()) * alpha;
        final double y = position.getPreviousY() + (position.getY() - position.getPreviousY()) * alpha;
        return commands.add(image.getTexture(),
                            sheet.getCellX(cell),
                            sheet.getCellY(cell),
                            sheet.getCellWidth(),
                            sheet.getCellHeight())
                       .position((float) transform.toScreenX(x), (float) transform.toScreenY(y))
                       .pivot((float) (sheet.getCellWidth() / 2.0), (float) (sheet.getCellHeight() / 2.0));
    }
}
