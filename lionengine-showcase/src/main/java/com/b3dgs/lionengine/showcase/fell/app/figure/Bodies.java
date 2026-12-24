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

import com.b3dgs.lionengine.graphics.skeleton.SkeletonPlayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.fell.Loadout;

/**
 * The bodies of a match, made once: those that lie where they fell, and the living that run back to their camp once a
 * round is over, before the next one brings fresh soldiers in.
 *
 * <p>
 * A soldier that leaves turns its back to the fight, its weapon on the shoulder, and fades once it is past its camp, so
 * that no one takes it for a fighter. It starts early enough to be past the place of the fresh soldier before that one
 * is there, from any end of the arena.
 * </p>
 */
final class Bodies
{
    /** Bodies that lie at once: the older ones fade. */
    static final int KEPT = 6;

    /** Bodies made: the soldiers, those that leave, those that lie and those that fade. */
    private static final int COUNT = 12;
    /** Speed of a soldier that leaves, in meters per second. */
    private static final double LEAVE_SPEED = 5.0;
    /** Ground covered by the two steps of its stride, in meters. */
    private static final double STRIDE = 2.0;
    /** Place it starts to fade at, in meters from the middle. */
    private static final double FADE = 6.6;
    /** Place it is gone at. */
    private static final double GONE = 7.8;
    /** Blend to its run, in seconds. */
    private static final double BLEND = 0.12;
    /** Turn of the weapon that lays it on the shoulder, in degrees. */
    private static final double SHOULDER = 72.0;
    /** Lean of the chest of a soldier that runs, in degrees. */
    private static final double LEAN = -9.0;

    /** Files. */
    private final Art art;
    /** Bodies that are free. */
    private final Figure[] free = new Figure[COUNT];
    /** Bodies that lie, the oldest first. */
    private final Figure[] lying = new Figure[COUNT];
    /** Soldiers that leave. */
    private final Figure[] leaving = new Figure[COUNT];
    /** Number of bodies free. */
    private int freeCount;
    /** Number of bodies that lie. */
    private int lyingCount;
    /** Number of soldiers that leave. */
    private int leavingCount;

    /**
     * Makes the bodies.
     *
     * @param art The files.
     */
    Bodies(Art art)
    {
        this.art = art;
        for (int i = 0; i < COUNT; i++)
        {
            free[i] = new Figure(art);
        }
        freeCount = COUNT;
    }

    /**
     * Takes a body that is free, or the oldest one that lies if there is none.
     *
     * @return The body.
     */
    Figure take()
    {
        if (freeCount == 0)
        {
            remove();
        }
        freeCount--;
        return free[freeCount];
    }

    /**
     * Gives a body back.
     *
     * @param figure The body.
     */
    void give(Figure figure)
    {
        free[freeCount] = figure;
        freeCount++;
    }

    /**
     * Removes the oldest body that lies.
     */
    private void remove()
    {
        give(lying[0]);
        lyingCount--;
        System.arraycopy(lying, 1, lying, 0, lyingCount);
    }

    /**
     * Frees every body.
     */
    void clear()
    {
        while (lyingCount > 0)
        {
            remove();
        }
        dismiss();
    }

    /**
     * Frees the soldiers that leave, whether they are gone or not: a fight starts.
     */
    void dismiss()
    {
        while (leavingCount > 0)
        {
            leavingCount--;
            stand(leaving[leavingCount]);
            give(leaving[leavingCount]);
        }
    }

    /**
     * Gives a soldier that left the carriage of a fighter back.
     *
     * @param figure The body.
     */
    private static void stand(Figure figure)
    {
        figure.getSkeleton().setBoneOffset(Bones.WEAPON_HAND, 0.0);
        figure.getSkeleton().setBoneOffset(Bones.TORSO, 0.0);
    }

    /**
     * Leaves a body where it fell.
     *
     * @param figure The body.
     */
    void lie(Figure figure)
    {
        figure.place(figure.getX(), 0.0);
        lying[lyingCount] = figure;
        lyingCount++;
    }

    /**
     * Has a soldier run back to its camp.
     *
     * @param figure The body.
     * @param loadout What it carries.
     */
    void leave(Figure figure, Loadout loadout)
    {
        figure.place(figure.getX(), 0.0);
        figure.getSkeleton().setMirrored(figure.getSide().getFacing() > 0);
        figure.getSkeleton().setBoneOffset(Bones.WEAPON_HAND, SHOULDER);
        figure.getSkeleton().setBoneOffset(Bones.TORSO, LEAN);
        figure.getSkeleton().getBase().play(Stance.of(loadout).getWalk(false), BLEND);
        leaving[leavingCount] = figure;
        leavingCount++;
    }

    /**
     * Advances the bodies.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (int i = 0; i < lyingCount; i++)
        {
            lying[i].move(lying[i].getX(), 0.0);
        }
        for (int i = 0; i < lyingCount - KEPT; i++)
        {
            lying[i].setOpacity(Math.max(0.0, lying[i].getOpacity() - step));
        }
        if (lyingCount > KEPT && lying[0].getOpacity() <= 0.0)
        {
            remove();
        }
        for (int i = leavingCount - 1; i >= 0; i--)
        {
            run(leaving[i], step);
            if (leaving[i].getOpacity() <= 0.0)
            {
                stand(leaving[i]);
                give(leaving[i]);
                leavingCount--;
                leaving[i] = leaving[leavingCount];
            }
        }
    }

    /**
     * Runs a soldier to its camp.
     *
     * @param figure The body.
     * @param step The step, in seconds.
     */
    private void run(Figure figure, double step)
    {
        final int way = -figure.getSide().getFacing();
        figure.move(figure.getX() + way * LEAVE_SPEED * step, 0.0);
        figure.setOpacity(Math.clamp((GONE - figure.getX() * way) / (GONE - FADE), 0.0, 1.0));
        final double strides = Math.abs(figure.getX()) / STRIDE;
        final SkeletonPlayer player = figure.getSkeleton().getBase();
        player.setTime(strides * art.getDuration(player.getAnimation()));
        figure.getSkeleton().update(step);
    }

    /**
     * Draws the bodies.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param shadows The layer of the shadows.
     * @param layer The layer of those that lie; those that leave are on the next one.
     */
    void render(CommandBuffer commands, View view, double alpha, int shadows, int layer)
    {
        for (int i = 0; i < lyingCount; i++)
        {
            lying[i].renderShadow(commands, view, alpha, shadows);
            lying[i].render(commands, view, alpha, 0.0, layer);
        }
        for (int i = 0; i < leavingCount; i++)
        {
            leaving[i].renderShadow(commands, view, alpha, shadows);
            leaving[i].render(commands, view, alpha, 0.0, layer + 1);
        }
    }

    /**
     * Returns the number of bodies that lie.
     *
     * @return The number, those that fade included.
     */
    int getLying()
    {
        return lyingCount;
    }

    /**
     * Returns the number of soldiers that leave.
     *
     * @return The number.
     */
    int getLeaving()
    {
        return leavingCount;
    }

    /**
     * Returns a soldier that leaves.
     *
     * @param index Its rank.
     * @return The body.
     */
    Figure getLeaving(int index)
    {
        return leaving[index];
    }

    /**
     * Returns the number of bodies that are free.
     *
     * @return The number.
     */
    int getFree()
    {
        return freeCount;
    }
}
