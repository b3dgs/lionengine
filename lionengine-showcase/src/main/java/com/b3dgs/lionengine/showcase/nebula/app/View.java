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
package com.b3dgs.lionengine.showcase.nebula.app;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.Animator;
import com.b3dgs.lionengine.graphics.AnimatorState;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.nebula.Foe;
import com.b3dgs.lionengine.showcase.nebula.Kind;
import com.b3dgs.lionengine.showcase.nebula.Marks;
import com.b3dgs.lionengine.showcase.nebula.Phase;
import com.b3dgs.lionengine.showcase.nebula.Sky;
import com.b3dgs.lionengine.showcase.nebula.Stage;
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
 * white silhouette ({@link GameShader#FLASH}), the moth a line of light around it while nothing can hurt it
 * ({@link GameShader#OUTLINE}, ADR-0599). A wasp has the image baked from the template of the drone. An explosion plays
 * once, scaled to the size of what burst, from a fixed pool, so the game allocates nothing while it plays. Every sprite
 * is scaled by the zoom of the camera.
 * </p>
 */
final class View
{
    /** Explosions shown at once at most. */
    private static final int POOL = 24;
    /** Lean of the moth, in degrees per meter per second of climb. */
    private static final double LEAN = 1.6;
    /** Pulses per second of the light around the moth while safe. */
    private static final double PULSE_RATE = 4.0;
    /** Color of the light around the moth while safe. */
    private static final int SHIELD_COLOR = 0x7CF6FF;
    /** Faintest light around the moth while safe. */
    private static final double FAINT = 0.35;
    /** Time over which the light around the moth goes, in seconds. */
    private static final double FADE = 0.5;
    /** Color of a foe just hit. */
    private static final int HIT = 0xFFFFFF;
    /** Degrees per radian. */
    private static final double DEGREES = 180.0 / Math.PI;

    /**
     * Creates the sprite of a sheet.
     *
     * @param sheet The sheet.
     * @param image The image of the sheet, or a variant of it laid out the same.
     * @param layer The layer.
     * @return The sprite.
     */
    private static Sprite sprite(SpriteSheet sheet, Image image, int layer)
    {
        final Sprite sprite = new Sprite(sheet, image);
        sprite.setLayer(layer);
        return sprite;
    }

    /** Particles of the flight. */
    private final Particles particles;
    /** Render commands of the frame. */
    private final CommandBuffer commands;
    /** The moth. */
    private final Sprite moth;
    /** The sparks, the pickups, the orbs and the bullets. */
    private final Sprite shot;
    /** The explosions. */
    private final Sprite explosion;
    /** The drones. */
    private final Sprite drone;
    /** The wasps. */
    private final Sprite wasp;
    /** The rocks and the pebbles. */
    private final Sprite stone;
    /** The silhouette of a foe just hit. */
    private final Material silhouette = GameShader.FLASH.createMaterial(HIT);
    /** The light around the moth while safe. */
    private final Material shield = GameShader.OUTLINE.createMaterial(SHIELD_COLOR);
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
    /** The view of the camera of the frame drawn. */
    private final CameraView shown = new CameraView();
    /** Zoom of the frame drawn. */
    private double zoom;

    /**
     * Creates the drawing.
     *
     * @param game The game.
     */
    View(Game game)
    {
        particles = game.getParticles();
        commands = game.getCommands();
        final Assets assets = game.getAssets();
        final SpriteSheet moths = assets.getMoth();
        final SpriteSheet effects = assets.getEffects();
        final SpriteSheet foes = assets.getFoes();
        final SpriteSheet rocks = assets.getRocks();
        moth = sprite(moths, moths.getImage(), Layers.MOTH);
        shot = sprite(effects, effects.getImage(), Layers.SHOTS);
        explosion = sprite(effects, effects.getImage(), Layers.BURSTS);
        drone = sprite(foes, foes.getImage(), Layers.FOES);
        wasp = sprite(foes, assets.getWasp(), Layers.FOES);
        stone = sprite(rocks, rocks.getImage(), Layers.FOES);
        wings.play(moths.getAnimation(Assets.FLY));
        fins.play(foes.getAnimation(Assets.DRONE));
        pulse.play(effects.getAnimation(Assets.ORB));
        twinkle.play(effects.getAnimation(Assets.TWINKLE));
        bursting = effects.getAnimation(Assets.BURSTING);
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
        final Marks marks = stage.getBursts();
        for (int i = 0; i < marks.getCount(); i++)
        {
            burstX[next] = marks.getX(i);
            burstY[next] = marks.getY(i);
            burstSize[next] = marks.getSize(i);
            bursts[next].play(bursting);
            next = (next + 1) % POOL;
        }
        particles.update(stage, seconds);
    }

    /**
     * Looks at the flight, before a frame is drawn.
     *
     * @param camera The camera.
     * @param alpha The interpolation between the last two steps.
     * @return What the camera shows, the same object at each call.
     */
    CameraView look(Camera camera, double alpha)
    {
        shown.sample(camera, alpha);
        zoom = camera.getZoom().getValue();
        return shown;
    }

    /**
     * Draws a flight as the camera last looked at it, without the angle of the view, which the viewport gives.
     *
     * @param stage The flight.
     * @param alpha The interpolation between the last two steps.
     */
    void render(Stage stage, double alpha)
    {
        final Sky sky = stage.getSky();
        renderShots(sky, alpha);
        renderFoes(sky, alpha);
        if (stage.getPhase() != Phase.LOST)
        {
            moth.setMaterial(getShield(stage.getSafe()));
            moth.setFrame(wings.getFrame());
            moth.setRotation(sky.getMotion(sky.getMoth()).getVelocityY() * LEAN);
            draw(moth, sky.getMothPosition(), alpha);
        }
        renderBursts();
        particles.render(commands, shown, alpha);
    }

    /**
     * Returns the light around the moth: it pulses while nothing can hurt it, and goes over the last moments.
     *
     * @param safe The time left during which nothing can hurt it, in seconds.
     * @return The material, {@code null} once it can be hurt.
     */
    private Material getShield(double safe)
    {
        if (safe <= 0.0)
        {
            return null;
        }
        final double wave = (1.0 + Math.cos(2.0 * Math.PI * PULSE_RATE * safe)) / 2.0;
        final double light = FAINT + (1.0 - FAINT) * wave;
        shield.setValue(GameShader.AMOUNT, (float) (light * Math.min(1.0, safe / FADE)));
        return shield;
    }

    /**
     * Draws the sparks, the pickups, the orbs and the bullets, told apart by their collision layer; a bullet shows the
     * cell of its weapon and a pickup the icon of its weapon ({@link Cells}).
     *
     * @param sky The objects.
     * @param alpha The interpolation between the last two steps.
     */
    private void renderShots(Sky sky, double alpha)
    {
        final Query query = sky.getShotQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final int layer = sky.getLayer(id);
            shot.setFrame(switch (layer)
            {
                case Sky.BOLT_LAYER -> Cells.getBullet(sky.getWeapon(id));
                case Sky.PICKUP_LAYER -> Cells.getIcon(sky.getWeapon(id));
                case Sky.ORB_LAYER -> pulse.getFrame();
                default -> twinkle.getFrame();
            });
            shot.setRotation(layer == Sky.BOLT_LAYER ? getDirection(sky.getMotion(id)) : 0.0);
            draw(shot, sky.getPosition(id), alpha);
        }
    }

    /**
     * Returns the direction of a velocity.
     *
     * @param motion The velocity.
     * @return The angle, in degrees counter-clockwise from the right.
     */
    private static double getDirection(Movable motion)
    {
        return Math.atan2(motion.getVelocityY(), motion.getVelocityX()) * DEGREES;
    }

    /**
     * Draws the foes.
     *
     * @param sky The objects.
     * @param alpha The interpolation between the last two steps.
     */
    private void renderFoes(Sky sky, double alpha)
    {
        final Query query = sky.getFoeQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Foe foe = sky.getFoe(id);
            draw(foe.getKind().isStone() ? showStone(foe) : showFlyer(foe, i), sky.getPosition(id), alpha);
        }
    }

    /**
     * Sets up the sprite of a rock or a pebble, turned by its spin.
     *
     * @param foe The stone.
     * @return The sprite, to draw at once.
     */
    private Sprite showStone(Foe foe)
    {
        stone.setFrame(foe.getKind() == Kind.ROCK ? Cells.ROCK : Cells.PEBBLE);
        stone.setRotation(foe.getAngle());
        stone.setMaterial(foe.isFlashing() ? silhouette : null);
        return stone;
    }

    /**
     * Sets up the sprite of a drone or a wasp, its animation one frame apart from the one of the foe before.
     *
     * @param foe The foe.
     * @param rank Its rank among the foes.
     * @return The sprite, to draw at once.
     */
    private Sprite showFlyer(Foe foe, int rank)
    {
        final Sprite sprite = foe.getKind() == Kind.WASP ? wasp : drone;
        sprite.setMaterial(foe.isFlashing() ? silhouette : null);
        final Animation beat = fins.getAnimation();
        sprite.setFrame(beat.getFrame((fins.getFrameIndex() + rank) % beat.getFrameCount()));
        return sprite;
    }

    /**
     * Draws the explosions playing.
     */
    private void renderBursts()
    {
        for (int i = 0; i < POOL; i++)
        {
            if (bursts[i].getState() == AnimatorState.PLAYING)
            {
                final double scale = burstSize[i] * Game.PIXELS_PER_METER / explosion.getWidth() * zoom;
                explosion.setFrame(bursts[i].getFrame());
                explosion.setScale(scale, scale);
                explosion.render(commands, shown.toScreenX(burstX[i]), shown.toScreenY(burstY[i]));
            }
        }
    }

    /**
     * Draws a sprite centered on an object, scaled by the zoom.
     *
     * @param sprite The sprite, its frame and its rotation set.
     * @param position The position of the object.
     * @param alpha The interpolation between the last two steps.
     */
    private void draw(Sprite sprite, Transformable position, double alpha)
    {
        final double x = position.getX(alpha);
        final double y = position.getY(alpha);
        sprite.setScale(zoom, zoom);
        sprite.render(commands, shown.toScreenX(x), shown.toScreenY(y));
    }
}
