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

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.Feat;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.Phase;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Soldier;

/**
 * The soldiers of a match, as the scenes use them: the two figures posed from the rules, what their blows throw
 * (blood, sparks, splinters, dust), the parts cut off, and what stays on the ground until the match ends (REQ-DOC-001,
 * ADR-0504).
 *
 * <p>
 * A match: {@link #start(Duel)}. A step: {@link #update(Duel, double)} after the step of the rules, whose events it
 * reads. A frame: {@link #render(CommandBuffer, double, int)} after {@link #setView(double, double, double, int)}
 * gave the place of the arena on the frame. The images are loaded by the constructor, on the thread that creates the
 * game, and released by {@link #release()}. Runtime thread only; a step and a frame allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Figures
{
    /** Layers drawn on, counted from the layer given to {@link #render(CommandBuffer, double, int)}. */
    public static final int LAYERS = 8;

    /** Time after the end of a round when the winner leaves, in seconds. */
    private static final double GLORY = 1.7;
    /** Layer of the marks on the ground and of the shadows. */
    private static final int GROUND = 0;
    /** Layer of what lies on the ground; those that leave are on the next one. */
    private static final int LYING = 1;
    /** Layer of the soldier drawn behind; the other one is on the next one. */
    private static final int SOLDIERS = 3;
    /** Layer of what flies; the lights are on the next one. */
    private static final int FLYING = 5;

    /** Files. */
    private final Art art;
    /** Place of the arena on the frame. */
    private final View view = new View();
    /** Bodies of the match. */
    private final Bodies bodies;
    /** Soldiers, by side. */
    private final Fighter[] fighters;
    /** Parts cut off, and halves of shields. */
    private final Pieces pieces;
    /** What the blows throw. */
    private final Effects effects;
    /** Soldiers of the menu. */
    private final Display display;
    /** Phase of the duel at the last step. */
    private Phase phase = Phase.MATCH_END;
    /** Side of the soldier drawn before the other one. */
    private Side front = Side.LEFT;
    /** {@code true} if blood is shown. */
    private boolean blood;
    /** {@code true} if the cuts are shown. */
    private boolean cuts;
    /** {@code true} if the last step cut something. */
    private boolean severed;
    /** Place of the cut, in meters. */
    private double severX;
    /** {@code true} once the files are released. */
    private boolean released;

    /**
     * Creates the figures and loads their files.
     *
     * @param resources The resources of the game, serving the files of the figures under {@code figures/}.
     * @param textures The texture store of the render backend.
     */
    public Figures(Resources resources, TextureStore textures)
    {
        super();

        art = Art.create(resources, textures);
        bodies = new Bodies(art);
        effects = new Effects(resources, textures, art);
        pieces = new Pieces(art);
        display = new Display(art);
        fighters = new Fighter[]
        {
            new Fighter(Side.LEFT, art), new Fighter(Side.RIGHT, art)
        };
    }

    /**
     * Chooses what a blow shows.
     *
     * @param shownBlood {@code true} to show blood.
     * @param shownCuts {@code true} to show the cuts of the last blow of a round (a head, an arm, a leg); they need the
     *            blood.
     */
    public void setGore(boolean shownBlood, boolean shownCuts)
    {
        blood = shownBlood;
        cuts = shownBlood && shownCuts;
        effects.setBlood(shownBlood);
    }

    /**
     * Tells whether blood is shown.
     *
     * @return {@code true} if blood is shown.
     */
    public boolean isBlood()
    {
        return blood;
    }

    /**
     * Tells whether the cuts are shown.
     *
     * @return {@code true} if the cuts are shown.
     */
    public boolean isCuts()
    {
        return cuts;
    }

    /**
     * Starts a match: the ground is cleared of what the match before left, and the two soldiers take the loadouts of
     * the settings of the duel.
     *
     * @param duel The duel, started.
     */
    public void start(Duel duel)
    {
        for (final Fighter fighter : fighters)
        {
            if (!fighter.isAway())
            {
                bodies.give(fighter.retire());
            }
        }
        bodies.clear();
        pieces.clear();
        effects.clear();
        severed = false;
        front = Side.LEFT;
        phase = duel.getPhase();
        enter(duel);
    }

    /**
     * Brings two fresh soldiers in.
     *
     * @param duel The duel.
     */
    private void enter(Duel duel)
    {
        for (final Fighter fighter : fighters)
        {
            fighter.enter(bodies.take(), duel.getSoldier(fighter.getSide()));
        }
    }

    /**
     * Opens the next round: the killed stay where they fell, and who is still there leaves.
     *
     * @param duel The duel.
     */
    private void renew(Duel duel)
    {
        for (final Fighter fighter : fighters)
        {
            if (fighter.isDead())
            {
                bodies.lie(fighter.retire());
            }
            else if (!fighter.isAway())
            {
                bodies.leave(fighter.retire(), fighter.getLoadout());
            }
        }
        enter(duel);
    }

    /**
     * Has the living of a round that is over run back to their camps, after a moment of glory.
     *
     * @param duel The duel.
     */
    private void leave(Duel duel)
    {
        if (phase == Phase.ROUND_END && duel.getPhaseTime() >= GLORY)
        {
            for (final Fighter fighter : fighters)
            {
                if (fighter.isDone(duel.getSoldier(fighter.getSide())))
                {
                    bodies.leave(fighter.retire(), fighter.getLoadout());
                }
            }
        }
        else if (phase == Phase.FIGHT)
        {
            bodies.dismiss();
        }
    }

    /**
     * Advances the figures by one step, after the step of the rules: the poses, what the events of the step throw, the
     * parts cut off and what lies on the ground.
     *
     * @param duel The duel, its step done.
     * @param stepSeconds The step, in seconds, positive.
     */
    public void update(Duel duel, double stepSeconds)
    {
        if (phase != Phase.INTRO && duel.getPhase() == Phase.INTRO)
        {
            renew(duel);
        }
        phase = duel.getPhase();
        leave(duel);
        severed = false;
        for (int i = 0; i < duel.getEventCount(); i++)
        {
            read(duel.getEvent(i));
        }
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            read(duel.getFeat(i));
        }
        pieces.update(stepSeconds);
        for (final Fighter fighter : fighters)
        {
            if (!fighter.isAway())
            {
                follow(fighter, duel.getSoldier(fighter.getSide()), stepSeconds);
            }
        }
        effects.mark(pieces.getBounces());
        effects.update(stepSeconds);
        bodies.update(stepSeconds);
    }

    /**
     * Advances a soldier: its pose, its stump, and the head it walks into.
     *
     * @param fighter The soldier as it is drawn.
     * @param soldier The soldier of the rules.
     * @param step The step, in seconds.
     */
    private void follow(Fighter fighter, Soldier soldier, double step)
    {
        fighter.update(soldier, step);
        if (Fighter.isForward(soldier))
        {
            front = fighter.getSide();
        }
        if (fighter.getGlow().getSlam() != null)
        {
            effects.slam(fighter.getGlow().getSlam(), fighter.getFigure());
        }
        if (fighter.getWound() > 0.0)
        {
            effects.leak(fighter.getFigure(), fighter.getWounded(), fighter.getWound());
        }
        final double bleeding = fighter.bleed(step);
        if (bleeding > 0.0)
        {
            effects.spurt(fighter.getFigure(), fighter.getCut(), bleeding);
        }
        if (!fighter.isDead())
        {
            pieces.kick(fighter.getFigure(), fighter.getSpeed());
        }
    }

    /**
     * Shows an event.
     *
     * @param event The event.
     */
    private void read(DuelEvent event)
    {
        final double strength = event.getStrength();
        switch (event.getKind())
        {
            case HIT_FLESH, HIT_LEATHER, HIT_PLATE -> hit(getFighter(event), event);
            case BLOCK_SHIELD, BLOCK_WEAPON ->
            {
                getFighter(event).take(strength / 2.0, false);
                fighters[event.getSide().getOther().ordinal()].getPosture().stop();
            }
            case PARRY -> fighters[event.getSide().getOther().ordinal()].take(strength, false);
            case CLASH -> clash(strength);
            case LAND -> getFighter(event).getPosture().land();
            case SHIELD_BROKEN -> pieces.split(getFighter(event).getFigure(), -event.getSide().getFacing());
            case DEATH -> kill(event);
            case FALL -> effects.fall(getFighter(event).getFigure());
            default ->
            {
                // The other events change no body: the effects below show what they throw.
            }
        }
        effects.add(event);
    }

    /**
     * Shows a feat: what the scene shows of it, the flash of the screen and the shout, is not here.
     *
     * @param feat The feat.
     */
    private void read(Feat feat)
    {
        final Fighter fighter = fighters[feat.getSide().ordinal()];
        switch (feat.getKind())
        {
            case SPECIAL_START -> effects.gather(fighter.getFigure());
            case SPECIAL_LANDED -> effects.land(feat);
            case COUNTER_START ->
            {
                fighter.getGlow().flick();
                effects.flick(fighter.getFigure());
            }
            case COUNTER_LANDED -> effects.counter(feat);
            default ->
            {
                // The body follows the end of a special blow by itself; the zones landed are for the display.
            }
        }
    }

    /**
     * Hits a soldier.
     *
     * @param fighter The soldier.
     * @param event The hit.
     */
    private void hit(Fighter fighter, DuelEvent event)
    {
        fighter.take(event.getStrength(), true);
        fighter.wound(event.getZone(), event.getKind() == EventKind.HIT_PLATE ? 0.0 : event.getStrength());
        effects.hit(event, fighter.getFigure());
    }

    /**
     * Returns the soldier of an event.
     *
     * @param event The event, of a side.
     * @return The soldier as it is drawn.
     */
    private Fighter getFighter(DuelEvent event)
    {
        return fighters[event.getSide().ordinal()];
    }

    /**
     * Shakes both soldiers, their weapons met.
     *
     * @param strength The strength of the clash.
     */
    private void clash(double strength)
    {
        for (final Fighter fighter : fighters)
        {
            fighter.take(strength, false);
            fighter.getPosture().clash();
        }
    }

    /**
     * Kills a soldier: the part its last blow cuts flies away.
     *
     * @param event The event.
     */
    private void kill(DuelEvent event)
    {
        final Fighter fighter = getFighter(event);
        final Cut cut = cuts ? Cut.of(event.getZone()) : null;
        if (cut != null)
        {
            final int direction = -event.getSide().getFacing();
            pieces.cut(fighter.getFigure(), cut, fighter.getLoadout().weapon(), direction, event.getStrength());
            severed = true;
            severX = event.getX();
        }
        fighter.die(cut);
        front = event.getSide().getOther();
    }

    /**
     * Tells whether the last step cut a part off a soldier.
     *
     * @return {@code true} for one step, with {@link #getSeverX()}.
     */
    public boolean isSevered()
    {
        return severed;
    }

    /**
     * Returns the place of the last cut.
     *
     * @return The place along the ground, in meters.
     */
    public double getSeverX()
    {
        return severX;
    }

    /**
     * Returns the number of bounces of the last step: a cut part or a half of a shield that meets the ground, a head
     * that is kicked.
     *
     * @return The number of bounces, each read with its rank from {@code 0}.
     */
    public int getBounceCount()
    {
        return pieces.getBounces().getCount();
    }

    /**
     * Returns the place of a bounce.
     *
     * @param index The rank of the bounce.
     * @return The place along the ground, in meters.
     * @throws IndexOutOfBoundsException If the last step has no such bounce.
     */
    public double getBounceX(int index)
    {
        return pieces.getBounces().getX(index);
    }

    /**
     * Returns the strength of a bounce.
     *
     * @param index The rank of the bounce.
     * @return The strength, in {@code [0, 1]}.
     * @throws IndexOutOfBoundsException If the last step has no such bounce.
     */
    public double getBounceStrength(int index)
    {
        return pieces.getBounces().getStrength(index);
    }

    /**
     * Tells whether a head bounced, or was kicked.
     *
     * @param index The rank of the bounce.
     * @return {@code false} for a cut limb or a half of a shield.
     * @throws IndexOutOfBoundsException If the last step has no such bounce.
     */
    public boolean isBounceHead(int index)
    {
        return pieces.getBounces().isHead(index);
    }

    /**
     * Gives the place of the arena on the frame and the light of the hour, before
     * {@link #render(CommandBuffer, double, int)}.
     *
     * @param originX The frame column of the middle of the arena, in pixels.
     * @param groundY The frame line of the ground under the soldiers, in pixels.
     * @param pixelsPerMeter The pixels of the frame per meter, positive.
     * @param tint The color to multiply the pictures with, {@code 0xAARRGGBB}; what gives its own light keeps its
     *            colors.
     */
    public void setView(double originX, double groundY, double pixelsPerMeter, int tint)
    {
        view.set(originX, groundY, pixelsPerMeter, tint);
    }

    /**
     * Draws what lies on the ground, the soldiers and what flies.
     *
     * @param commands The render commands.
     * @param alpha The position of the frame between the last two steps, in {@code [0, 1]}.
     * @param layer The first of the {@value #LAYERS} layers to draw on.
     */
    public void render(CommandBuffer commands, double alpha, int layer)
    {
        effects.renderGround(commands, view, layer + GROUND);
        pieces.renderShadows(commands, view, alpha, layer + GROUND);
        bodies.render(commands, view, alpha, layer + GROUND, layer + LYING);
        for (final Fighter fighter : fighters)
        {
            if (!fighter.isAway())
            {
                fighter.renderShadow(commands, view, alpha, layer + GROUND);
                final int rank = fighter.getSide() == front ? 1 : 0;
                fighter.render(commands, view, alpha, layer + SOLDIERS + rank);
            }
        }
        pieces.render(commands, view, alpha, layer + LYING, layer + FLYING);
        effects.render(commands, view, alpha, layer + FLYING);
    }

    /**
     * Draws one soldier standing in a loadout, for a menu that arms it.
     *
     * @param commands The render commands.
     * @param side The army of the soldier, which also gives the way it faces.
     * @param loadout The loadout to show.
     * @param seconds The time since the menu opened, in seconds, for its breathing.
     * @param x The frame column of its feet, in pixels.
     * @param y The frame line of its feet, in pixels.
     * @param scale The scale of the figure, positive; {@code 1} is the size of the closest view of a match.
     * @param layer The layer to draw on.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    public void renderPreview(CommandBuffer commands,
                              Side side,
                              Loadout loadout,
                              double seconds,
                              double x,
                              double y,
                              double scale,
                              int layer)
    {
        display.place(x, y, scale);
        display.render(commands, side, loadout, seconds, layer);
    }

    /**
     * Returns a soldier as it is drawn, for the tests.
     *
     * @param side The army.
     * @return The soldier.
     */
    Fighter getFighter(Side side)
    {
        return fighters[side.ordinal()];
    }

    /**
     * Returns the bodies of the match, for the tests.
     *
     * @return The bodies.
     */
    Bodies getBodies()
    {
        return bodies;
    }

    /**
     * Returns the parts cut off, for the tests.
     *
     * @return The parts.
     */
    Pieces getPieces()
    {
        return pieces;
    }

    /**
     * Returns what the blows throw, for the tests.
     *
     * @return The effects.
     */
    Effects getEffects()
    {
        return effects;
    }

    /**
     * Releases the files of the figures; calling it again does nothing.
     */
    public void release()
    {
        if (!released)
        {
            released = true;
            effects.release();
            art.release();
        }
    }
}
