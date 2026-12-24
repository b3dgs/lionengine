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

import java.util.List;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.graphics.skeleton.Skeleton;
import com.b3dgs.lionengine.graphics.skeleton.SkeletonPicture;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Weapon;

/**
 * The parts that lie or fly over the arena: the cut heads, arms and legs, and the halves of the broken shields. They
 * stay until the next match, the oldest ones fading away when there are too many; a head on the ground is kicked by a
 * soldier who walks into it.
 */
final class Pieces
{
    /** Parts at once. */
    private static final int CAPACITY = 24;
    /** Parts kept: the older ones fade. */
    private static final int KEPT = 20;

    /** Seed of the numbers. */
    private static final long SEED = 0x4EADL;

    /** Radius of a head, in meters. */
    private static final double HEAD = 0.17;
    /** Pixels of the pictures between the joint of a head and its center, up. */
    private static final double HEAD_CENTER = -13.0;
    /** Pixels between the hand and the center of a cut arm, up along the weapon. */
    private static final double ARM_CENTER = -10.0;
    /** Pixels between the knee and the center of a cut leg, down. */
    private static final double LEG_CENTER = 14.0;
    /** Far end of each weapon over the hand, in pixels, up. */
    private static final double[] TIPS =
    {
        -56.0, -46.0, -84.0, -77.0
    };
    /** Near end of each weapon under the hand, in pixels. */
    private static final double[] ENDS =
    {
        10.0, 13.0, 26.0, 28.0
    };
    /** Edge of an axe from its haft, to the front, in pixels. */
    private static final double EDGE = 18.0;
    /** Height of the edge of an axe, a share of that of its tip. */
    private static final double EDGE_HEIGHT = 0.7;
    /** Heel and toe of a foot from its ankle, in pixels. */
    private static final double HEEL = -6.0;
    /** Toe of a foot. */
    private static final double TOE = 13.0;
    /** Sole of a foot under its ankle. */
    private static final double SOLE = 7.0;
    /** Radius of a shield, in pixels. */
    private static final double SHIELD = 22.0;
    /** Center of a half of a shield from the center of the shield, in pixels. */
    private static final double HALF = 9.0;
    /** Speeds a cut part leaves at along the ground, by cut, in meters per second. */
    private static final double[] SPEEDS =
    {
        0.4, 0.8, 1.8
    };
    /** Speeds a cut part leaves at up, by cut. */
    private static final double[] RISES =
    {
        3.8, 2.8, 2.6
    };
    /** Turns of a cut part, by cut, in degrees per second. */
    private static final double[] TURNS =
    {
        460.0, 420.0, 330.0
    };
    /** Cell of the left half of a shield; the right one follows. */
    private static final int HALVES = 4;

    /** Scale of the shadow of a part on the ground. */
    private static final double SHADE = 0.6;
    /** Height the shadow of a part is gone at, in meters. */
    private static final double SHADE_HEIGHT = 3.0;

    /** Distance a soldier kicks a head from, in meters. */
    private static final double KICK_REACH = 0.36;
    /** Height a head is kicked under, in meters. */
    private static final double KICK_HEIGHT = 0.5;
    /** Speed a soldier kicks a head from, in meters per second. */
    private static final double KICK_SPEED = 0.6;
    /** Speed added to a head kicked. */
    private static final double KICK = 1.9;
    /** Slowest and fastest rise of a head kicked. */
    private static final double KICK_RISE = 2.2;
    /** Turn of a head kicked, in degrees per second. */
    private static final double KICK_TURN = 540.0;
    /** Time between two kicks, in seconds. */
    private static final double KICK_PAUSE = 0.35;
    /** Strength of the sound of a kick. */
    private static final double KICK_SOUND = 0.6;

    /** Files. */
    private final Art art;
    /** Numbers of the view, which change nothing in the rules. */
    private final RandomSource random = new RandomSource(SEED);
    /** Bounces of the step. */
    private final Bounces bounces = new Bounces();
    /** Parts. */
    private final Piece[] pool = new Piece[CAPACITY];
    /** Number of parts made. */
    private int made;
    /** Time before another kick. */
    private double pause;

    /**
     * Creates the parts.
     *
     * @param art The files.
     */
    Pieces(Art art)
    {
        this.art = art;
        for (int i = 0; i < CAPACITY; i++)
        {
            pool[i] = new Piece();
        }
    }

    /**
     * Removes every part.
     */
    void clear()
    {
        random.reseed(SEED);
        made = 0;
        pause = 0.0;
        bounces.clear();
    }

    /**
     * Takes the next part.
     *
     * @return The part.
     */
    private Piece take()
    {
        final Piece piece = pool[made % CAPACITY];
        made++;
        return piece;
    }

    /**
     * Cuts a part off a body, as it is seen: it starts from the place of its slots.
     *
     * @param figure The body.
     * @param cut What is cut.
     * @param weapon The weapon of the body.
     * @param direction The direction of the blow.
     * @param strength The strength of the blow.
     */
    void cut(Figure figure, Cut cut, Weapon weapon, int direction, double strength)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final Piece piece = take();
        final String joint = cut.getJoint();
        switch (cut)
        {
            case HEAD ->
            {
                start(piece, figure, joint, HEAD_CENTER);
                piece.setRound(HEAD);
            }
            case ARM ->
            {
                start(piece, figure, Bones.WEAPON_HAND, ARM_CENTER);
                addWeapon(piece, figure, weapon);
            }
            default -> startLeg(piece, figure, joint);
        }
        final List<String> slots = cut.getSlots();
        for (int i = 0; i < slots.size(); i++)
        {
            final String slot = slots.get(i);
            final SkeletonPicture picture = art.getPicture(slot, skeleton.getAttachment(slot));
            final String bone = art.getBone(slot);
            addPicture(piece, figure, picture.sheet(), picture.frame(), bone);
        }
        addPicture(piece, figure, Art.WOUNDS, cut.getCap(), joint);
        cut.open(skeleton);
        launch(piece, cut, direction, strength);
    }

    /**
     * Starts a piece that is a leg, which lands on its joint and its foot.
     *
     * @param piece The piece.
     * @param figure The body.
     * @param joint The bone the leg is cut at.
     */
    private static void startLeg(Piece piece, Figure figure, String joint)
    {
        start(piece, figure, joint, LEG_CENTER);
        addCorner(piece, figure, joint, 0.0, 0.0);
        addCorner(piece, figure, Bones.FOOT, HEEL, SOLE);
        addCorner(piece, figure, Bones.FOOT, TOE, SOLE);
    }

    /**
     * Throws a part that was cut.
     *
     * @param piece The part.
     * @param cut What is cut.
     * @param direction The direction of the blow.
     * @param strength The strength of the blow.
     */
    private void launch(Piece piece, Cut cut, int direction, double strength)
    {
        final int kind = cut.ordinal();
        final double along = direction * (SPEEDS[kind] + strength + random.nextDouble());
        piece.launch(along, RISES[kind] + strength + random.nextDouble(), -direction * TURNS[kind]);
    }

    /**
     * Breaks the shield of a body in two.
     *
     * @param figure The body.
     * @param direction The direction of the blow.
     */
    void split(Figure figure, int direction)
    {
        final Side side = figure.getSide();
        final double x = figure.getBoneX(Bones.SHIELD_HAND);
        final double height = figure.getBoneHeight(Bones.SHIELD_HAND);
        for (int half = 0; half < 2; half++)
        {
            final int away = half * 2 - 1;
            final Piece piece = take();
            final double center = x + away * HALF / View.ART;
            piece.start(center, height, false);
            piece.add(art.getSheet(Art.SHIELDS), HALVES + half, art.getImage(Art.SHIELDS, side), x, height, 0.0);
            piece.addCorner(x, height + SHIELD / View.ART);
            piece.addCorner(x + away * SHIELD / View.ART, height);
            piece.addCorner(x, height - SHIELD / View.ART);
            piece.launch(away * (1.0 + random.nextDouble()) + direction,
                         2.0 + random.nextDouble(),
                         -away * random.nextDouble(1.0, 2.0) * KICK_TURN / 2.0);
        }
    }

    /**
     * Starts a part at a point of a bone.
     *
     * @param piece The part.
     * @param figure The body.
     * @param bone The bone.
     * @param down The place of the center down the bone, in pixels.
     */
    private static void start(Piece piece, Figure figure, String bone, double down)
    {
        final double turned = figure.getSkeleton().getBoneRotation(bone);
        piece.start(figure.getBoneX(bone) + down * Angles.sin(turned) / View.ART,
                    figure.getBoneHeight(bone) - down * Angles.cos(turned) / View.ART,
                    figure.getSkeleton().isMirrored());
    }

    /**
     * Adds a picture of a body to a part.
     *
     * @param piece The part.
     * @param figure The body.
     * @param key The sheet.
     * @param frame The cell.
     * @param bone The bone it follows.
     */
    private void addPicture(Piece piece, Figure figure, ResourceKey key, int frame, String bone)
    {
        final SpriteSheet sheet = art.getSheet(key);
        piece.add(sheet,
                  frame,
                  art.getImage(key, figure.getSide()),
                  figure.getBoneX(bone),
                  figure.getBoneHeight(bone),
                  figure.getSkeleton().getBoneRotation(bone));
    }

    /**
     * Adds a corner of a body to a part.
     *
     * @param piece The part.
     * @param figure The body.
     * @param bone The bone.
     * @param right The place of the corner along the bone, to the front, in pixels.
     * @param down Its place down the bone.
     */
    private static void addCorner(Piece piece, Figure figure, String bone, double right, double down)
    {
        final Skeleton skeleton = figure.getSkeleton();
        final double turned = skeleton.getBoneRotation(bone);
        final double front = skeleton.isMirrored() ? -right : right;
        final double cos = Angles.cos(turned);
        final double sin = Angles.sin(turned);
        piece.addCorner(figure.getBoneX(bone) + (front * cos + down * sin) / View.ART,
                        figure.getBoneHeight(bone) - (down * cos - front * sin) / View.ART);
    }

    /**
     * Adds the corners of a cut arm: the elbow, and the ends of the weapon it holds.
     *
     * @param piece The part.
     * @param figure The body.
     * @param weapon The weapon.
     */
    private static void addWeapon(Piece piece, Figure figure, Weapon weapon)
    {
        final String hand = Bones.WEAPON_HAND;
        final double tip = TIPS[weapon.ordinal()];
        addCorner(piece, figure, Cut.ARM.getJoint(), 0.0, 0.0);
        addCorner(piece, figure, hand, 0.0, tip);
        addCorner(piece, figure, hand, 0.0, ENDS[weapon.ordinal()]);
        if (weapon.isAxe())
        {
            addCorner(piece, figure, hand, EDGE, tip * EDGE_HEIGHT);
        }
    }

    /**
     * Has a soldier kick the head it walks into.
     *
     * @param figure The soldier.
     * @param speed Its speed along the ground, in meters per second.
     * @return {@code true} if it kicked one.
     */
    boolean kick(Figure figure, double speed)
    {
        boolean kicked = false;
        for (int i = 0; i < Math.min(made, CAPACITY) && pause <= 0.0; i++)
        {
            final Piece piece = pool[i];
            final double gap = piece.getX() - figure.getX();
            final double direction = Math.signum(speed);
            if (piece.isHead()
                && Math.abs(speed) > KICK_SPEED
                && Math.abs(gap) < KICK_REACH
                && isAhead(piece, gap * direction))
            {
                piece.launch(speed + direction * (KICK + random.nextDouble()),
                             KICK_RISE + random.nextDouble(),
                             -direction * KICK_TURN);
                bounces.add(piece.getX(), KICK_SOUND, true);
                pause = KICK_PAUSE;
                kicked = true;
            }
        }
        return kicked;
    }

    /**
     * Tells whether a head is in front of a foot.
     *
     * @param piece The head.
     * @param ahead How far it is ahead of the soldier, in meters.
     * @return {@code true} if it can be kicked.
     */
    private static boolean isAhead(Piece piece, double ahead)
    {
        return ahead > 0.0 && piece.getY() < KICK_HEIGHT;
    }

    /**
     * Advances the parts.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        bounces.clear();
        pause -= step;
        for (int i = 0; i < Math.min(made, CAPACITY); i++)
        {
            pool[i].update(step, bounces);
        }
        for (int i = Math.max(0, made - CAPACITY); i < made - KEPT; i++)
        {
            final Piece old = pool[i % CAPACITY];
            old.setOpacity(Math.max(0.0, old.getOpacity() - step));
        }
    }

    /**
     * Draws the parts, those that lie behind the soldiers and those that fly before them.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param behind The layer of those that lie.
     * @param before The layer of those that fly.
     */
    void render(CommandBuffer commands, View view, double alpha, int behind, int before)
    {
        for (int i = Math.max(0, made - CAPACITY); i < made; i++)
        {
            final Piece piece = pool[i % CAPACITY];
            if (piece.getOpacity() > 0.0)
            {
                piece.render(commands, view, alpha, piece.isResting() ? behind : before);
            }
        }
    }

    /**
     * Draws the shadows of the parts, smaller for those that are high.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param alpha The position of the frame between two steps.
     * @param layer The layer.
     */
    void renderShadows(CommandBuffer commands, View view, double alpha, int layer)
    {
        final SpriteSheet sheet = art.getSheet(Art.SHADOW);
        for (int i = Math.max(0, made - CAPACITY); i < made; i++)
        {
            final Piece piece = pool[i % CAPACITY];
            final double share = SHADE * Math.max(0.0, 1.0 - piece.getY() / SHADE_HEIGHT);
            view.stamp(commands, sheet, 0, sheet.getImage(), piece.getX(alpha), 0.0)
                .scale((float) (view.getFactor() * share), (float) (view.getFactor() * share))
                .alpha((float) piece.getOpacity())
                .layer(layer);
        }
    }

    /**
     * Returns the bounces of the step.
     *
     * @return The bounces.
     */
    Bounces getBounces()
    {
        return bounces;
    }

    /**
     * Returns the number of parts.
     *
     * @return The number.
     */
    int getCount()
    {
        return Math.min(made, CAPACITY);
    }

    /**
     * Returns a part.
     *
     * @param index The rank, the oldest one first.
     * @return The part.
     */
    Piece get(int index)
    {
        return pool[(Math.max(0, made - CAPACITY) + index) % CAPACITY];
    }
}
