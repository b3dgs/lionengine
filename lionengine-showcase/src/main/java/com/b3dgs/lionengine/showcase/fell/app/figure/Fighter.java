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
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Zone;

/**
 * The soldier of an army as it is drawn: its body, its pose, the trail of its weapon, and how it takes the blows.
 */
final class Fighter
{
    /** Time a soldier hit is white, in seconds. */
    private static final double FLASH = 0.05;
    /** Time a blow shakes a soldier, in seconds. */
    private static final double JOLT = 0.14;
    /** How far a blow of full strength shakes a soldier, in meters. */
    private static final double JOLT_REACH = 0.07;
    /** Highest turn of the thigh of a foot that steps behind a guard, in degrees. */
    private static final double SHUFFLE = 15.0;
    /** Rate at which the feet start and stop to step, in a second. */
    private static final double SHUFFLE_RATE = 9.0;
    /** Strength a wound loses in a second. */
    private static final double CLOSING = 5.0;
    /** Time a stump spurts, in seconds. */
    private static final double BLEEDING = 1.6;
    /** Half a turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** Bones of the two legs, the rear one first. */
    private static final String[][] LEGS =
    {
        {
            "thigh-near", "shin-near", "foot-near"
        },
        {
            "thigh-far", Bones.SHIN, Bones.FOOT
        }
    };

    /** Army. */
    private final Side side;
    /** Pose. */
    private final Posture posture;
    /** Trail of the weapon. */
    private final Trail trail;
    /** Light on the weapon. */
    private final Glow glow;
    /** Body. */
    private Figure figure;
    /** What it carries. */
    private Loadout loadout = Loadout.DEFAULT;
    /** Time left white. */
    private double flashTime;
    /** Time left shaken. */
    private double joltTime;
    /** Strength of the blow that shakes it. */
    private double force;
    /** Side the blow shakes it to. */
    private int sway = 1;
    /** Zone of the last wound. */
    private Zone zone = Zone.MID;
    /** What is left of its strength. */
    private double wound;
    /** What the last blow cut, {@code null} for nothing. */
    private Cut cut;
    /** {@code true} once killed. */
    private boolean dead;
    /** {@code true} once its body is given up. */
    private boolean away = true;
    /** Time left to the spurt of a stump. */
    private double bleedingTime;
    /** How much the feet step behind a guard, in {@code [0, 1]}. */
    private double shuffleRaise;
    /** Speed along the ground, in meters per second. */
    private double speed;

    /**
     * Creates a soldier without a body.
     *
     * @param side The army.
     * @param art The files.
     */
    Fighter(Side side, Art art)
    {
        this.side = side;
        posture = new Posture(art);
        trail = new Trail(art);
        glow = new Glow(art);
    }

    /**
     * Enters the arena.
     *
     * @param body The body.
     * @param soldier The soldier.
     */
    void enter(Figure body, Soldier soldier)
    {
        figure = body;
        loadout = soldier.getLoadout();
        figure.enter(side, loadout);
        figure.place(soldier.getX(), soldier.getHeight());
        posture.reset(figure.getSkeleton().getBase());
        trail.clear();
        glow.clear();
        flashTime = 0.0;
        joltTime = 0.0;
        cut = null;
        dead = false;
        away = false;
        bleedingTime = 0.0;
        wound = 0.0;
        shuffleRaise = 0.0;
        lift(0.0);
    }

    /**
     * Tells whether the soldier can leave a round that is over: alive, and done with its last move.
     *
     * @param soldier The soldier.
     * @return {@code true} if it stands or raises its weapon.
     */
    boolean isDone(Soldier soldier)
    {
        final boolean idle = soldier.getMove() == Move.STAND || soldier.getMove() == Move.VICTORY;
        return !dead && !away && idle;
    }

    /**
     * Tells whether the soldier gave its body up.
     *
     * @return {@code true} until the next round.
     */
    boolean isAway()
    {
        return away;
    }

    /**
     * Gives its body up, for the round that follows: nothing is drawn of the soldier any more.
     *
     * @return The body, as it stands or lies, in its colors.
     */
    Figure retire()
    {
        away = true;
        trail.clear();
        glow.clear();
        shuffleRaise = 0.0;
        lift(0.0);
        figure.setWhite(false);
        return figure;
    }

    /**
     * Dies.
     *
     * @param newCut What the last blow cuts, {@code null} for nothing.
     */
    void die(Cut newCut)
    {
        dead = true;
        cut = newCut;
        bleedingTime = newCut == null ? 0.0 : BLEEDING;
        posture.cut(newCut);
    }

    /**
     * Bleeds from what was cut.
     *
     * @param step The step, in seconds.
     * @return The share of the time of the spurt left, {@code 0} without a stump that bleeds.
     */
    double bleed(double step)
    {
        bleedingTime = Math.max(0.0, bleedingTime - step);
        return bleedingTime / BLEEDING;
    }

    /**
     * Takes a blow.
     *
     * @param strength The strength, in {@code [0, 1]}.
     * @param white {@code true} to turn white for an instant.
     */
    void take(double strength, boolean white)
    {
        joltTime = JOLT;
        force = strength;
        if (white)
        {
            flashTime = FLASH;
            figure.setWhite(true);
        }
    }

    /**
     * Is wounded.
     *
     * @param newZone The zone.
     * @param strength The strength of the blow, in {@code [0, 1]}.
     */
    void wound(Zone newZone, double strength)
    {
        zone = newZone;
        wound = strength;
    }

    /**
     * Follows the soldier for a step.
     *
     * @param soldier The soldier, its step done.
     * @param step The step, in seconds.
     */
    void update(Soldier soldier, double step)
    {
        speed = (soldier.getX() - soldier.getPreviousX()) / step;
        figure.move(soldier.getX(), soldier.getHeight());
        hold(soldier);
        if (flashTime > 0.0)
        {
            flashTime -= step;
            if (flashTime <= 0.0)
            {
                figure.setWhite(false);
            }
        }
        joltTime = Math.max(0.0, joltTime - step);
        wound = Math.max(0.0, wound - step * CLOSING);
        sway = -sway;
        shuffle(soldier, step);
        posture.update(soldier, step);
        figure.pose(step);
        glow.update(soldier, posture.isStopped(), step);
        trail.setLight(glow.getLight() > 0.0, Glow.getColor(side));
        trail.update(figure, posture.isSwinging(soldier), step);
    }

    /**
     * Shows the shield as it is: whole, battered, or gone.
     *
     * @param soldier The soldier.
     */
    private void hold(Soldier soldier)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final String shown = Dress.getShield(skeleton);
        if (shown != null)
        {
            if (!soldier.hasShield())
            {
                Dress.hold(skeleton, null);
            }
            else if (soldier.getShield() < Tuning.SHIELD / 2.0 && !Dress.BATTERED.equals(shown))
            {
                Dress.hold(skeleton, Dress.BATTERED);
            }
        }
    }

    /**
     * Has the feet step while the soldier moves in a pose that has no walk of its own.
     *
     * @param soldier The soldier.
     * @param step The step, in seconds.
     */
    private void shuffle(Soldier soldier, double step)
    {
        final boolean dragged = switch (soldier.getMove())
        {
            case WINDUP -> Math.abs(speed) > 0.0 && soldier.getTechnique().getSpecial() == null;
            case GUARD, EXHAUSTED -> Math.abs(speed) > 0.0;
            default -> false;
        };
        final double way = dragged ? SHUFFLE_RATE * step : -SHUFFLE_RATE * step;
        shuffleRaise = Math.clamp(shuffleRaise + way, 0.0, 1.0);
        lift(soldier.getStride());
    }

    /**
     * Lifts the foot that steps.
     *
     * @param stride The part of the stride done.
     */
    private void lift(double stride)
    {
        final Skeleton skeleton = figure.getSkeleton();
        for (int i = 0; i < LEGS.length; i++)
        {
            final double part = stride * 2.0 - i;
            final boolean stepping = part >= 0.0 && part < 1.0;
            final double raised = stepping ? SHUFFLE * shuffleRaise * Angles.sin(part * HALF_TURN) : 0.0;
            skeleton.setBoneOffset(LEGS[i][0], raised);
            skeleton.setBoneOffset(LEGS[i][1], -raised - raised);
            skeleton.setBoneOffset(LEGS[i][2], raised);
        }
    }

    /**
     * Draws the soldier and the trail of its weapon.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, double alpha, int layer)
    {
        trail.render(commands, view, layer);
        final double shaken = sway * force * JOLT_REACH * joltTime / JOLT;
        glow.renderBehind(commands, view, figure, alpha, layer);
        figure.render(commands, view, alpha, shaken, layer);
        glow.renderOver(commands, view, figure, alpha, layer);
    }

    /**
     * Draws the shadow of the soldier.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void renderShadow(CommandBuffer commands, View view, double alpha, int layer)
    {
        figure.renderShadow(commands, view, alpha, layer);
    }

    /**
     * Tells whether the soldier strikes, so that it is drawn before the other one.
     *
     * @param soldier The soldier.
     * @return {@code true} during its attack.
     */
    static boolean isForward(Soldier soldier)
    {
        return soldier.getMove() == Move.WINDUP || soldier.getMove() == Move.STRIKE;
    }

    /**
     * Returns the army.
     *
     * @return The side.
     */
    Side getSide()
    {
        return side;
    }

    /**
     * Returns the body.
     *
     * @return The body, {@code null} before the first round.
     */
    Figure getFigure()
    {
        return figure;
    }

    /**
     * Returns the pose.
     *
     * @return The pose.
     */
    Posture getPosture()
    {
        return posture;
    }

    /**
     * Returns the light on the weapon.
     *
     * @return The light.
     */
    Glow getGlow()
    {
        return glow;
    }

    /**
     * Returns the trail of the weapon.
     *
     * @return The trail.
     */
    Trail getTrail()
    {
        return trail;
    }

    /**
     * Returns what the soldier carries.
     *
     * @return The loadout.
     */
    Loadout getLoadout()
    {
        return loadout;
    }

    /**
     * Returns the speed along the ground.
     *
     * @return The speed, in meters per second, negative to the left.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Tells whether the soldier was killed.
     *
     * @return {@code true} until the next round.
     */
    boolean isDead()
    {
        return dead;
    }

    /**
     * Returns the zone of the last wound.
     *
     * @return The zone.
     */
    Zone getWounded()
    {
        return zone;
    }

    /**
     * Returns what is left of the last wound.
     *
     * @return Its strength, {@code 0} once it no longer bleeds.
     */
    double getWound()
    {
        return wound;
    }

    /**
     * Returns what the last blow cut.
     *
     * @return The cut, {@code null} for nothing.
     */
    Cut getCut()
    {
        return cut;
    }

    /**
     * Tells whether the soldier is white from a blow.
     *
     * @return {@code true} for an instant after a hit.
     */
    boolean isWhite()
    {
        return flashTime > 0.0;
    }
}
