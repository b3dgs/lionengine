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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Feat;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * What the events of a duel throw: blood, sparks, splinters and dust, and the marks they leave on the ground.
 */
final class Effects
{
    /** Drops of a blow of full strength on flesh. */
    private static final int DROPS = 46;
    /** Drops of the weakest blow. */
    private static final int DROPS_MIN = 9;
    /** Share of the blood that passes leather. */
    private static final double LEATHER = 0.5;
    /** Share of the blood that passes plate. */
    private static final double PLATE = 0.2;
    /** Embers of a special blow that lands. */
    private static final int EMBERS = 60;
    /** Glints of a weapon that flashes. */
    private static final int FLICK = 5;
    /** Sparks of a blow of full strength on steel. */
    private static final int SPARKS = 44;
    /** Sparks of the weakest one. */
    private static final int SPARKS_MIN = 12;
    /** Splinters of a blow of full strength on a shield. */
    private static final int SPLINTERS = 9;
    /** Splinters of the weakest one. */
    private static final int SPLINTERS_MIN = 2;
    /** Splinters of a shield that breaks. */
    private static final int BROKEN = 20;
    /** Mean speed of what a blow throws, in meters per second. */
    private static final double SPEED = 2.6;
    /** Mean rise of the blood of a blow. */
    private static final double RISE = 1.5;
    /** Strength from which a blow splashes the ground. */
    private static final double SPLASH = 0.35;
    /** Distance of a guard before a soldier, in meters. */
    private static final double GUARD = 0.5;
    /** Distance of a wound before a soldier. */
    private static final double SKIN = 0.12;
    /** Smallest stain. */
    private static final double STAIN = 0.55;
    /** Height of the middle of the dust and of a splash, in meters from the ground of the soldiers. */
    private static final double DUST = -0.04;
    /** Puffs of a landing and of each part of a body that falls, pieces of iron of a shield that breaks. */
    private static final int CLOUD = 3;
    /** Sparks for a glint. */
    private static final int SHARE = 4;
    /** Farthest place of the stain of a blow behind a soldier, in meters. */
    private static final double BODY = 1.4;
    /** Height of the middle of a head over its joint, in meters. */
    private static final double HEAD = 0.18;
    /** Slowest drop of a blow, a share of the mean speed. */
    private static final double WEAK = 0.3;
    /** Fastest drop of a blow, a share of the mean speed. */
    private static final double STRONG = 1.3;
    /** Drops for a clot. */
    private static final int CLOT = 6;
    /** Share of the drops that leave a spot on the ground. */
    private static final double MARKS = 0.7;
    /** Drops of a wound in each step after a blow of full strength. */
    private static final double LEAK = 7.0;
    /** Mean speed of the blood from a stump, in meters per second. */
    private static final double SPURT = 3.4;
    /** Drops of a spurt in a step at its start. */
    private static final double SPURT_DROPS = 3.0;
    /** Pulses of a spurt in a second, in degrees. */
    private static final double PULSE = 900.0;
    /** Seed of the numbers. */
    private static final long SEED = 0xFE11L;

    /** Numbers of the view, which change nothing in the rules. */
    private final RandomSource random = new RandomSource(SEED);
    /** Marks on the ground. */
    private final Stains stains;
    /** What flies: the blood, the sparks, the flashes, the dust and the splinters. */
    private final Sprays sprays;
    /** {@code true} if blood is shown. */
    private boolean blood;

    /**
     * Creates the effects.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     * @param art The files.
     */
    Effects(Resources resources, TextureStore textures, Art art)
    {
        stains = new Stains(art, random);
        sprays = new Sprays(resources, textures, art, random);
    }

    /**
     * Shows blood or not.
     *
     * @param value {@code true} to show blood.
     */
    void setBlood(boolean value)
    {
        blood = value;
    }

    /**
     * Removes everything, and starts the same numbers again.
     */
    void clear()
    {
        random.reseed(SEED);
        stains.clear();
        sprays.clear();
    }

    /**
     * Throws what an event does.
     *
     * @param event The event.
     */
    void add(DuelEvent event)
    {
        final int facing = event.getSide() == null ? 0 : event.getSide().getFacing();
        final double strength = event.getStrength();
        switch (event.getKind())
        {
            case HIT_FLESH, HIT_LEATHER, HIT_PLATE ->
            {
                // The wound is on the body: hit(DuelEvent, Figure).
            }
            case BLOCK_WEAPON -> clang(event.getX() + facing * GUARD, event.getHeight(), strength / 2.0);
            case PARRY -> clang(event.getX() + facing * GUARD, event.getHeight(), 1.0);
            case CLASH -> clang(event.getX(), event.getHeight(), 1.0);
            case BLOCK_SHIELD -> chip(event, facing, SPLINTERS_MIN + (int) (SPLINTERS * strength), false);
            case SHIELD_BROKEN -> chip(event, facing, BROKEN, true);
            default -> raise(event);
        }
    }

    /**
     * Raises the dust of an event on the ground.
     *
     * @param event The event.
     */
    private void raise(DuelEvent event)
    {
        final double x = event.getX();
        switch (event.getKind())
        {
            case STEP -> sprays.burst(SprayKind.STEP_DUST, 1, x, DUST);
            case JUMP -> sprays.burst(SprayKind.STEP_DUST, 2, x, DUST);
            case LAND -> sprays.burst(SprayKind.DUST, CLOUD, x, DUST);
            default ->
            {
                // The other events raise nothing: the starts, the ends, the clock, the breath.
            }
        }
    }

    /**
     * Raises the dust of a body that falls, and starts its pool.
     *
     * @param figure The body.
     */
    void fall(Figure figure)
    {
        final double middle = (figure.getBoneX(Bones.HIPS) + figure.getBoneX(Bones.NECK)) / 2.0;
        for (int i = -1; i <= 1; i++)
        {
            sprays.burst(SprayKind.DUST, CLOUD, middle + i * GUARD, DUST);
        }
        if (blood)
        {
            sprays.burst(SprayKind.SPLASH, 1, middle, DUST);
            stains.pool(middle, 1.0);
        }
    }

    /**
     * Returns the share of the blood of a blow that is shed through the armor of its zone.
     *
     * @param kind The kind of hit.
     * @return The share.
     */
    private static double getShare(EventKind kind)
    {
        return switch (kind)
        {
            case HIT_LEATHER -> LEATHER;
            case HIT_PLATE -> PLATE;
            default -> 1.0;
        };
    }

    /**
     * Shows a blow on a body, where the body is seen.
     *
     * @param event The event, a hit.
     * @param figure The body.
     */
    void hit(DuelEvent event, Figure figure)
    {
        final int back = -event.getSide().getFacing();
        final double strength = event.getStrength() * getShare(event.getKind());
        final double x = getWoundX(figure, event.getZone());
        final double height = getWoundHeight(figure, event.getZone());
        if (event.getKind() == EventKind.HIT_PLATE)
        {
            clang(x - back * SKIN, height, event.getStrength() / 2.0);
        }
        else if (!blood)
        {
            sprays.burst(SprayKind.FLASH, 1, x, height);
        }
        if (blood)
        {
            bleed(DROPS_MIN + (int) (DROPS * strength), x, height, back * SPEED, RISE);
            if (strength > SPLASH)
            {
                sprays.burst(SprayKind.SPLASH, 1, x + back * GUARD, DUST);
                stains.stain(x + back * random.nextDouble(SKIN, BODY), STAIN + strength / 2.0);
            }
        }
    }

    /**
     * Throws drops of blood and the clots among them, each carried its own way along that of the blow.
     *
     * @param count The number of drops.
     * @param x The place along the ground, in meters.
     * @param height The height.
     * @param speedX The mean speed along the ground, in meters per second.
     * @param speedY The mean speed up.
     */
    void bleed(int count, double x, double height, double speedX, double speedY)
    {
        for (int i = 1; i <= count; i++)
        {
            final SprayKind kind = i % CLOT == 0 ? SprayKind.CLOTS : SprayKind.BLOOD;
            final double force = random.nextDouble(WEAK, STRONG);
            sprays.get(kind).setVelocity(speedX * force, speedY * force);
            sprays.burst(kind, 1, x, height);
        }
    }

    /**
     * Leaves the spots of the drops that landed in the step.
     *
     * @param kind The drops or the clots.
     */
    private void settle(SprayKind kind)
    {
        final ParticleEmitter emitter = sprays.get(kind);
        for (int i = 0; i < emitter.getLandingCount(); i++)
        {
            if (random.nextDouble() < MARKS)
            {
                stains.spot(emitter.getLandingX(i), emitter.getLandingY(i), kind == SprayKind.CLOTS);
            }
        }
    }

    /**
     * Has a wound bleed for a step after a blow.
     *
     * @param figure The body.
     * @param zone The zone of the blow.
     * @param strength What is left of the strength of the blow, in {@code [0, 1]}.
     */
    void leak(Figure figure, Zone zone, double strength)
    {
        if (blood)
        {
            bleed((int) (LEAK * strength + random.nextDouble()),
                  getWoundX(figure, zone),
                  getWoundHeight(figure, zone),
                  -figure.getSide().getFacing() * SPEED / 2.0,
                  RISE);
        }
    }

    /**
     * Returns the place of a zone of a body.
     *
     * @param figure The body.
     * @param zone The zone.
     * @return The place along the ground, in meters.
     */
    private static double getWoundX(Figure figure, Zone zone)
    {
        return switch (zone)
        {
            case HIGH -> figure.getBoneX(Bones.HEAD);
            case LOW -> figure.getBoneX(Bones.KNEE);
            default -> (figure.getBoneX(Bones.HIPS) + figure.getBoneX(Bones.NECK)) / 2.0;
        };
    }

    /**
     * Returns the height of a zone of a body.
     *
     * @param figure The body.
     * @param zone The zone.
     * @return The height, in meters.
     */
    private static double getWoundHeight(Figure figure, Zone zone)
    {
        return switch (zone)
        {
            case HIGH -> figure.getBoneHeight(Bones.HEAD) + HEAD;
            case LOW -> figure.getBoneHeight(Bones.KNEE);
            default -> (figure.getBoneHeight(Bones.HIPS) + figure.getBoneHeight(Bones.NECK)) / 2.0;
        };
    }

    /**
     * Throws the sparks of steel on steel.
     *
     * @param x The place along the ground, in meters.
     * @param height The height.
     * @param strength The strength, in {@code [0, 1]}.
     */
    private void clang(double x, double height, double strength)
    {
        final int sparks = SPARKS_MIN + (int) (SPARKS * strength);
        sprays.burst(SprayKind.SPARKS, sparks, x, height);
        sprays.burst(SprayKind.GLINTS, sparks / SHARE + 1, x, height);
        sprays.burst(strength < 1.0 ? SprayKind.FLASH : SprayKind.GREAT_FLASH, 1, x, height);
    }

    /**
     * Raises the dust under a soldier that throws all its weight in a special blow.
     *
     * @param figure The soldier.
     */
    void gather(Figure figure)
    {
        sprays.burst(SprayKind.STEP_DUST, CLOUD, figure.getBoneX("foot-near"), DUST);
        sprays.burst(SprayKind.GLINTS, FLICK, Glow.getBladeX(figure), Glow.getBladeHeight(figure));
    }

    /**
     * Bursts at the contact of a special blow that lands: embers, the great flash, and dust off the ground.
     *
     * @param feat The feat, at the place of the opponent.
     */
    void land(Feat feat)
    {
        final double x = feat.getX() - feat.getSide().getFacing() * GUARD;
        sprays.burst(SprayKind.EMBERS, EMBERS, x, feat.getHeight());
        sprays.burst(SprayKind.GLINTS, FLICK * 2, x, feat.getHeight());
        sprays.burst(SprayKind.GREAT_FLASH, 1, x, feat.getHeight());
        sprays.burst(SprayKind.DUST, CLOUD, x, DUST);
    }

    /**
     * Shows the weight of a special blow at the end of its strike: the ground it sweeps or breaks.
     *
     * @param combo The combination.
     * @param figure The soldier.
     */
    void slam(Combo combo, Figure figure)
    {
        final double x = Glow.getBladeX(figure);
        switch (combo)
        {
            case CRUSHER ->
            {
                sprays.burst(SprayKind.DUST, CLOUD * 2, x, DUST);
                sprays.burst(SprayKind.SPARKS, SPARKS_MIN, x, 0.0);
            }
            case SCYTHE -> sprays.burst(SprayKind.STEP_DUST, CLOUD * 2, x, DUST);
            case LUNGE -> sprays.burst(SprayKind.STEP_DUST, CLOUD, figure.getBoneX(Bones.FOOT), DUST);
            default ->
            {
                // A blow that rises leaves the ground alone.
            }
        }
    }

    /**
     * Throws a few glints off the weapon at the start of a counterattack.
     *
     * @param figure The soldier.
     */
    void flick(Figure figure)
    {
        sprays.burst(SprayKind.GLINTS, FLICK, Glow.getBladeX(figure), Glow.getBladeHeight(figure));
    }

    /**
     * Bursts at the contact of a counterattack that lands.
     *
     * @param feat The feat, at the place of the opponent.
     */
    void counter(Feat feat)
    {
        final double x = feat.getX() - feat.getSide().getFacing() * GUARD;
        sprays.burst(SprayKind.GLINTS, FLICK * 2, x, feat.getHeight());
        sprays.burst(SprayKind.FLASH, 1, x, feat.getHeight());
    }

    /**
     * Throws the splinters of a shield.
     *
     * @param event The event.
     * @param facing The direction the soldier faces.
     * @param count The number of splinters.
     * @param broken {@code true} if the shield breaks.
     */
    private void chip(DuelEvent event, int facing, int count, boolean broken)
    {
        final double x = event.getX() + facing * GUARD;
        sprays.burst(SprayKind.getChips(event.getSide()), count, x, event.getHeight());
        sprays.burst(SprayKind.IRON, broken ? CLOUD : 0, x, event.getHeight());
        sprays.burst(SprayKind.FLASH, 1, x, event.getHeight());
    }

    /**
     * Spurts blood from the stump of a body.
     *
     * @param figure The body.
     * @param cut What was cut.
     * @param left The share of the time of the spurt left, from {@code 1} to {@code 0}.
     */
    void spurt(Figure figure, Cut cut, double left)
    {
        final double turned = figure.getSkeleton().getBoneRotation(cut.getStump());
        final int up = cut == Cut.HEAD ? 1 : -1;
        final double beat = Math.abs(Angles.sin(left * PULSE));
        final double speed = SPURT * left * (1.0 + beat) / 2.0;
        bleed((int) (SPURT_DROPS * left * beat + random.nextDouble()),
              figure.getBoneX(cut.getStump()),
              figure.getBoneHeight(cut.getStump()),
              -Angles.sin(turned) * up * speed,
              Angles.cos(turned) * up * speed);
    }

    /**
     * Marks the place a cut part bounced at.
     *
     * @param bounces The bounces of the step.
     */
    void mark(Bounces bounces)
    {
        for (int i = 0; blood && i < bounces.getCount(); i++)
        {
            if (bounces.isHead(i))
            {
                stains.stain(bounces.getX(i), STAIN);
            }
        }
    }

    /**
     * Advances the effects.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        stains.update(step);
        sprays.update(step);
        settle(SprayKind.BLOOD);
        settle(SprayKind.CLOTS);
    }

    /**
     * Draws the marks on the ground.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param layer The layer.
     */
    void renderGround(CommandBuffer commands, View view, int layer)
    {
        stains.render(commands, view, layer);
    }

    /**
     * Draws what flies, and the lights on the next layer.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        sprays.render(commands, view, alpha, layer);
    }

    /**
     * Returns the marks on the ground.
     *
     * @return The marks.
     */
    Stains getStains()
    {
        return stains;
    }

    /**
     * Returns the sparks, the flashes, the dust and the splinters.
     *
     * @return The sprays.
     */
    Sprays getSprays()
    {
        return sprays;
    }

    /**
     * Releases the emitters.
     */
    void release()
    {
        sprays.release();
    }
}
