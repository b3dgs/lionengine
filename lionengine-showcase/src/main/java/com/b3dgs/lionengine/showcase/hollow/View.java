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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Draws the hollow through the camera: the ground, the things standing on it, the bodies, the loot, the fighters and
 * the props, the tops of the tall things, then the arrows and the effects.
 *
 * <p>
 * The three tile layers of the level are drawn in whole pixels from the pixel rectangle of the camera, and every
 * sprite is placed from that same rectangle, so that nothing slides against the tiles. On the layer of the fighters,
 * the bodies come first, then the loot, then the living, the trees, the barrels and the fires from the farthest to
 * the nearest, so that the one in front hides the one behind: the soldier walks behind the leaves of a tree and in
 * front of its trunk (ADR-0188). The tops layer then hides whoever walks behind a wall.
 * </p>
 */
final class View
{
    /** Layer of the ground. */
    static final int GROUND_LAYER = 1;
    /** Layer of the things standing on the ground, the shimmer of the water and the shadows. */
    static final int THING_LAYER = 2;
    /** Layer of the bodies, the loot, the fighters and the props. */
    static final int ACTOR_LAYER = 3;
    /** Layer of the tops of the tall things. */
    static final int TOP_LAYER = 4;
    /** Layer of the arrows and the effects. */
    static final int EFFECT_LAYER = 5;
    /** Layer of the weather. */
    static final int SKY_LAYER = 6;
    /** Tint of a struck fighter. */
    static final int STRUCK = 0xFFFF7068;

    /** Most fighters sorted in a frame. */
    private static final int CAPACITY = 64;
    /** Animation of each effect type. */
    private static final String[] EFFECTS =
    {
        "slash", "burn"
    };
    /** Animation of the glint of the loot. */
    private static final String GLINT = "glint";
    /** Animation of an arrow in flight. */
    private static final String ARROW = "arrow";
    /** Animation of a bolt in flight. */
    private static final String BOLT = "bolt";
    /** Time a body takes to fade before it is removed, in seconds. */
    private static final double FADE = 1.0;
    /** Time the loot takes to hop when it lands, in seconds. */
    private static final double HOP_TIME = 0.3;
    /** Height of the hop of the loot, in meters. */
    private static final double HOP = 0.3;
    /** Time between two glints of an item, in seconds. */
    private static final double GLINT_PERIOD = 2.4;
    /** Delay of the glint from an item to the next, in seconds. */
    private static final double GLINT_SHIFT = 0.37;
    /** Distance of the shadow of an item under its middle, in meters. */
    private static final double LOOT_SHADOW = 0.3;
    /** Opacity of the shadow of an item or an arrow. */
    private static final float SHADE = 0.6F;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The assets. */
    private final Assets assets;
    /** The blood, the bone shards and the splinters. */
    private final Gore gore;
    /** The smoke and the embers of the fires. */
    private final Fumes fumes;
    /** The splashes of the rain. */
    private final Drizzle drizzle;
    /** The command buffer. */
    private final CommandBuffer commands;
    /** The brush. */
    private final Brush brush;
    /** What stands on the ground beside the tiles. */
    private final Scenery scenery;
    /** The soldier. */
    private final Puppet puppet;
    /** The definitions of the items, in the order of the loot sheet. */
    private final List<ItemDefinition> definitions;
    /** The living fighters of the frame, from the farthest to the nearest. */
    private final long[] sorted = new long[CAPACITY];
    /** The height of each sorted fighter, in meters. */
    private final double[] heights = new double[CAPACITY];
    /** Count of sorted fighters. */
    private int count;

    /**
     * Creates the view.
     *
     * @param game The game.
     */
    View(Game game)
    {
        assets = game.getAssets();
        gore = game.getGore();
        fumes = game.getFumes();
        drizzle = game.getDrizzle();
        commands = game.getCommands();
        brush = new Brush(commands);
        scenery = new Scenery(assets, brush);
        puppet = new Puppet(assets, brush);
        definitions = assets.getWares().getCatalog().getDefinitions();
    }

    /**
     * Draws a frame.
     *
     * @param stage The rules.
     * @param camera The camera.
     * @param factor The presentation factor of the frame.
     */
    void render(Stage stage, Camera camera, double factor)
    {
        brush.aim(camera, factor);
        final Level level = stage.getLevel();
        final int x = brush.getPixelX();
        final int y = brush.getPixelY();
        level.getGround().render(commands, x, y, Game.WIDTH, Game.HEIGHT);
        level.getThings().render(commands, x, y, Game.WIDTH, Game.HEIGHT);
        level.getTops().render(commands, x, y, Game.WIDTH, Game.HEIGHT);
        final Realm realm = stage.getRealm();
        scenery.renderGround(level, realm.getField(), stage.getClock());
        count = 0;
        final Query query = realm.getMonsterQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            place(stage, query.getId(i));
        }
        place(stage, realm.getSoldier());
        renderLoot(realm);
        renderStanding(stage);
        renderShots(stage.getShots());
        renderEffects(stage.getEffects());
        gore.render(commands, brush.getScale(), -x, Game.HEIGHT + (double) y, factor);
        fumes.render(commands, brush.getScale(), -x, Game.HEIGHT + (double) y, factor);
        drizzle.render(commands, brush.getScale(), -x, Game.HEIGHT + (double) y, factor);
    }

    /**
     * Returns the brush of the last frame drawn.
     *
     * @return The brush, placed as the camera was.
     */
    Brush getBrush()
    {
        return brush;
    }

    /**
     * Draws a fighter if it is dead, or keeps it for the sorted pass.
     *
     * @param stage The rules.
     * @param id The fighter.
     */
    private void place(Stage stage, long id)
    {
        final Realm realm = stage.getRealm();
        if (realm.getFighter(id).isDead())
        {
            renderFighter(stage, id);
        }
        else if (count < CAPACITY)
        {
            final double height = realm.getPosition(id).getY();
            int index = count;
            while (index > 0 && heights[index - 1] < height)
            {
                heights[index] = heights[index - 1];
                sorted[index] = sorted[index - 1];
                index--;
            }
            heights[index] = height;
            sorted[index] = id;
            count++;
        }
    }

    /**
     * Draws the living fighters and the standing props together, from the farthest to the nearest.
     *
     * @param stage The rules.
     */
    private void renderStanding(Stage stage)
    {
        final Realm realm = stage.getRealm();
        final Field field = realm.getField();
        final Transformable soldier = realm.getPosition(realm.getSoldier());
        int next = 0;
        for (int i = 0; i < field.getCount(); i++)
        {
            while (next < count && heights[next] > field.getY(i))
            {
                renderFighter(stage, sorted[next]);
                next++;
            }
            scenery.renderProp(field, i, soldier.getX(), soldier.getY(), stage.getClock());
        }
        while (next < count)
        {
            renderFighter(stage, sorted[next]);
            next++;
        }
    }

    /**
     * Draws a fighter: the soldier as it is equipped, a monster from its sheet.
     *
     * @param stage The rules.
     * @param id The fighter.
     */
    private void renderFighter(Stage stage, long id)
    {
        final Realm realm = stage.getRealm();
        if (id == realm.getSoldier())
        {
            puppet.render(stage);
        }
        else
        {
            final Fighter fighter = realm.getFighter(id);
            final Kind kind = realm.getMonster(id).getKind();
            final SpriteSheet sheet = assets.getMonsterSheet(kind);
            final Transformable position = realm.getPosition(id);
            final Facing facing = fighter.getFacing();
            final Animation animation = sheet.getAnimation(fighter.getPose().getAnimation(facing));
            final double x = brush.interpolate(position.getPreviousX(), position.getX());
            final double y = brush.interpolate(position.getPreviousY(), position.getY());
            final float opacity;
            if (fighter.isDead())
            {
                opacity = (float) Math.clamp((Tuning.CORPSE_TIME - fighter.getPoseTime()) / FADE, 0.0, 1.0);
            }
            else
            {
                opacity = 1.0F;
            }
            brush.draw(sheet,
                       assets.getMonsterImage(kind),
                       Brush.frame(animation, fighter.getPoseTime()),
                       x,
                       y - Tuning.BODY_HEIGHT * HALF)
                 .scale(facing.isMirrored() ? -1.0F : 1.0F, 1.0F)
                 .alpha(opacity)
                 .layer(ACTOR_LAYER);
            if (fighter.isStruck())
            {
                commands.tint(STRUCK);
            }
        }
    }

    /**
     * Draws the items on the ground: each over its shadow, hopping when it lands, with a glint now and then.
     *
     * @param realm The objects.
     */
    private void renderLoot(Realm realm)
    {
        final SpriteSheet sheet = assets.getLoot();
        final SpriteSheet effects = assets.getEffects();
        final Animation glint = effects.getAnimation(GLINT);
        final double glintTime = glint.getFrameCount() * glint.getFrameDuration(0);
        final Query query = realm.getLootQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Loot loot = realm.getLoot(id);
            final Transformable position = realm.getPosition(id);
            final double age = loot.getAge();
            final double hop = age < HOP_TIME ? Math.sin(age / HOP_TIME * Math.PI) * HOP : 0.0;
            final double x = position.getX();
            final double y = position.getY() + hop;
            brush.drawCentered(assets.getShadows(), Scenery.SHADOW_SMALL, x, position.getY() - LOOT_SHADOW)
                 .alpha(SHADE)
                 .layer(ACTOR_LAYER);
            brush.drawCentered(sheet, cellOf(loot.getItem().getDefinition()), x, y).layer(ACTOR_LAYER);
            final double phase = (age + i * GLINT_SHIFT) % GLINT_PERIOD;
            if (phase < glintTime)
            {
                brush.drawCentered(effects, Brush.frame(glint, phase), x, y).layer(ACTOR_LAYER);
            }
        }
    }

    /**
     * Returns the cell of an item in the loot sheet.
     *
     * @param definition The definition of the item.
     * @return Its index in the catalog.
     */
    private int cellOf(ItemDefinition definition)
    {
        int cell = 0;
        for (int i = 0; i < definitions.size(); i++)
        {
            if (definitions.get(i) == definition)
            {
                cell = i;
            }
        }
        return cell;
    }

    /**
     * Draws the arrows and the bolts in flight, each turned toward its aim over its shadow.
     *
     * @param shots The arrows and the bolts.
     */
    private void renderShots(Shots shots)
    {
        final SpriteSheet sheet = assets.getEffects();
        final int arrow = sheet.getAnimation(ARROW).getFrame(0);
        final int bolt = sheet.getAnimation(BOLT).getFrame(0);
        for (int i = 0; i < Shots.COUNT; i++)
        {
            if (shots.isActive(i))
            {
                final double x = shots.getX(i);
                final double y = shots.getY(i);
                brush.drawCentered(assets.getShadows(), Scenery.SHADOW_SMALL, x, y).alpha(SHADE).layer(ACTOR_LAYER);
                brush.drawCentered(sheet, shots.isBolt(i) ? bolt : arrow, x, y + Battle.CHEST)
                     .rotation((float) Math.toDegrees(Math.atan2(shots.getDirectionY(i), shots.getDirectionX(i))))
                     .layer(EFFECT_LAYER);
            }
        }
    }

    /**
     * Draws the effects.
     *
     * @param effects The effects.
     */
    private void renderEffects(Effects effects)
    {
        final SpriteSheet sheet = assets.getEffects();
        for (int i = 0; i < Effects.COUNT; i++)
        {
            if (effects.isActive(i))
            {
                final Animation animation = sheet.getAnimation(EFFECTS[effects.getType(i)]);
                brush.drawCentered(sheet, Brush.frame(animation, effects.getAge(i)), effects.getX(i), effects.getY(i))
                     .rotation((float) effects.getAngle(i))
                     .layer(EFFECT_LAYER);
            }
        }
    }
}
