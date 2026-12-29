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
package com.b3dgs.lionengine.showcase.hollow.app;

import java.util.List;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.showcase.GameShader;
import com.b3dgs.lionengine.showcase.hollow.Battle;
import com.b3dgs.lionengine.showcase.hollow.Effects;
import com.b3dgs.lionengine.showcase.hollow.Facing;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Fighter;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.Loot;
import com.b3dgs.lionengine.showcase.hollow.Realm;
import com.b3dgs.lionengine.showcase.hollow.Shots;
import com.b3dgs.lionengine.showcase.hollow.Stage;
import com.b3dgs.lionengine.showcase.hollow.Tiles;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.tilemap.TileMap;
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
 * front of its trunk (ADR-0188). The low props of the tiles (a rock, small stones, a bush, a stump, a grave, a cross,
 * old bones) sort with them by the middle of their base: their tile lies under everyone, and its upright part, the same
 * pixels without the shadow on the ground, is drawn again in that order, so that it hides the feet of a walker behind
 * it and is hidden by a walker before it (ADR-0313). The tops layer then hides whoever walks behind a wall.
 * </p>
 *
 * <p>
 * The world, its layers, props, fighters, loot, arrows, effects and particles, is drawn under the zoomed viewport of
 * the camera ({@link Brush}, ADR-0352); the weather, the display, the inventory screen, the virtual buttons, the flash
 * and the cursor are drawn after it at their own size.
 * </p>
 */
final class View
{
    /** Layer of the ground. */
    static final int GROUND_LAYER = 1;
    /** Layer of the things standing on the ground, the water shimmering among them, and the shadows. */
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
    static final int STRUCK = 0xFFD8C8;
    /** How much of the color of a hit a struck fighter takes. */
    static final float STRUCK_AMOUNT = 0.7F;
    /** Color of the grains of a corpse as they go. */
    private static final int EMBER = 0xD8582A;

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
    /** How far out of the frame a low prop is still drawn, in meters. */
    private static final double LOW_MARGIN = 1.0;
    /** Half of the width of a monster the pointer aims at, in meters. */
    private static final double AIM_WIDTH = 0.45;
    /** Height of a monster the pointer aims at under its position, in meters. */
    private static final double AIM_BELOW = 0.3;
    /** Height of a monster the pointer aims at above its position, in meters. */
    private static final double AIM_ABOVE = 1.1;

    /** The assets. */
    private final Assets assets;
    /** The blood, the smoke, the rain splashes and the dust. */
    private final Particles particles;
    /** The command buffer. */
    private final CommandBuffer commands;
    /** The brush. */
    private final Brush brush;
    /** What stands on the ground beside the tiles. */
    private final Scenery scenery;
    /** The soldier. */
    private final Puppet puppet;
    /** The flash of a struck fighter. */
    private final Material flash = createStruck();
    /** The end of a corpse, eaten grain by grain. */
    private final Material ashes = GameShader.DISSOLVE.createMaterial(EMBER);
    /** The definitions of the items, in the order of the loot sheet. */
    private final List<ItemDefinition> definitions;
    /** The living fighters of the frame, from the farthest to the nearest. */
    private final long[] sorted = new long[CAPACITY];
    /** The height of each sorted fighter, in meters. */
    private final double[] heights = new double[CAPACITY];
    /** Count of sorted fighters. */
    private int count;
    /** The next sorted fighter to draw. */
    private int nextFighter;
    /** The next low prop to draw. */
    private int nextLow;

    /**
     * Creates the view.
     *
     * @param game The game.
     */
    View(Game game)
    {
        assets = game.getAssets();
        particles = game.getParticles();
        commands = game.getCommands();
        brush = new Brush(commands);
        scenery = new Scenery(assets, brush);
        puppet = new Puppet(assets, brush);
        definitions = assets.getWares().getCatalog().getDefinitions();
    }

    /**
     * Creates the flash of a struck fighter.
     *
     * @return The material.
     */
    static Material createStruck()
    {
        return GameShader.FLASH.createMaterial(STRUCK, STRUCK_AMOUNT);
    }

    /**
     * Returns the height of the feet of a walker, where its picture stands.
     *
     * @param position The place of the walker.
     * @param factor The presentation factor of the frame.
     * @return The vertical coordinate, in meters.
     */
    static double getFeet(Transformable position, double factor)
    {
        return position.getY(factor) - Tuning.BODY_HEIGHT * HALF;
    }

    /**
     * Draws a frame: the world under the zoomed viewport of the brush, then the whole frame without zoom again, for
     * what is drawn over the world at its own size (ADR-0352).
     *
     * @param stage The rules.
     * @param camera The camera.
     * @param factor The presentation factor of the frame.
     */
    void render(Stage stage, Camera camera, double factor)
    {
        brush.aim(camera, factor);
        commands.setViewport(brush.getViewport());
        final Level level = stage.getLevel();
        renderTiles(level.getGround(), GROUND_LAYER);
        renderTiles(level.getThings(), THING_LAYER);
        renderTiles(level.getTops(), TOP_LAYER);
        final Realm realm = stage.getRealm();
        scenery.renderGround(realm.getField());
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
        particles.render(commands, brush.getScale(), -brush.getPixelX(), brush.getTop(), factor);
        commands.resetViewport();
    }

    /**
     * Draws a tile layer of the level, the part in the frame.
     *
     * @param map The tiles.
     * @param layer The layer they are drawn on.
     */
    private void renderTiles(TileMap map, int layer)
    {
        map.setLayer(layer);
        map.render(commands, brush.getPixelX(), brush.getPixelY(), brush.getWidth(), brush.getHeight());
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
        final Level level = stage.getLevel();
        nextFighter = 0;
        nextLow = 0;
        scenery.begin(field.getCount(), stage.getClock());
        for (int i = 0; i < field.getCount(); i++)
        {
            renderFarther(stage, level, field.getY(i));
            scenery.renderProp(field, i, soldier.getX(), soldier.getY(), stage.getClock());
        }
        renderFarther(stage, level, Double.NEGATIVE_INFINITY);
    }

    /**
     * Draws the living fighters and the low props not drawn yet that stand farther than a place, from the farthest to
     * the nearest: a fighter by its position, a low prop by the middle of its base.
     *
     * @param stage The rules.
     * @param level The level, which lists the low props.
     * @param y The vertical coordinate of the place, in meters.
     */
    private void renderFarther(Stage stage, Level level, double y)
    {
        final List<Level.Low> lows = level.getLows();
        boolean more = true;
        while (more)
        {
            final boolean fighter = nextFighter < count && heights[nextFighter] > y;
            final boolean low = nextLow < lows.size() && lows.get(nextLow).getBase() > y;
            if (fighter && (!low || heights[nextFighter] > lows.get(nextLow).getBase()))
            {
                renderFighter(stage, sorted[nextFighter]);
                nextFighter++;
            }
            else if (low)
            {
                renderLow(level, lows.get(nextLow));
                nextLow++;
            }
            else
            {
                more = false;
            }
        }
    }

    /**
     * Draws the upright part of a low prop over what stands behind it, if it is in the frame.
     *
     * @param level The level, whose tileset holds the upright part.
     * @param low The low prop.
     */
    private void renderLow(Level level, Level.Low low)
    {
        if (brush.isNear(low.column() + HALF, low.row() + HALF, LOW_MARGIN))
        {
            brush.drawCorner(level.getThings().getTileset().getSheet(),
                             Tiles.getUpright(low.tile()),
                             low.column(),
                             low.row() + 1.0)
                 .layer(ACTOR_LAYER);
        }
    }

    /**
     * Tells whether a place of the frame shows a living monster, as of the last frame drawn: the cursor turns to a
     * sight there.
     *
     * @param stage The rules.
     * @param x The horizontal coordinate, in pixels of the frame.
     * @param y The vertical coordinate, in pixels of the frame, Y down.
     * @return {@code true} over the body of a living monster.
     */
    boolean isMonsterAt(Stage stage, double x, double y)
    {
        final double worldX = brush.toWorldX(x);
        final double worldY = brush.toWorldY(y);
        final Realm realm = stage.getRealm();
        final Query query = realm.getMonsterQuery();
        boolean found = false;
        for (int i = 0; i < query.getCount() && !found; i++)
        {
            final long id = query.getId(i);
            final Transformable position = realm.getPosition(id);
            final double rise = worldY - position.getY();
            found = !realm.getFighter(id).isDead()
                    && Math.abs(worldX - position.getX()) <= AIM_WIDTH
                    && rise >= -AIM_BELOW
                    && rise <= AIM_ABOVE;
        }
        return found;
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
            final double x = position.getX(brush.getAlpha());
            brush.draw(sheet,
                       assets.getMonsterImage(kind),
                       animation.getFrameAt(fighter.getPoseTime()),
                       x,
                       getFeet(position, brush.getAlpha()))
                 .scale(facing.isMirrored() ? -1.0F : 1.0F, 1.0F)
                 .layer(ACTOR_LAYER);
            final double left = Tuning.CORPSE_TIME - fighter.getPoseTime();
            if (fighter.isDead() && left < FADE)
            {
                ashes.setValue(GameShader.AMOUNT, (float) (1.0 - Math.max(0.0, left) / FADE));
                commands.material(ashes);
            }
            else if (fighter.isStruck())
            {
                commands.material(flash);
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
        final double glintTime = glint.getDuration();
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
            brush.drawCentered(sheet, definitions.indexOf(loot.getItem().getDefinition()), x, y).layer(ACTOR_LAYER);
            final double phase = (age + i * GLINT_SHIFT) % GLINT_PERIOD;
            if (phase < glintTime)
            {
                brush.drawCentered(effects, glint.getFrameAt(phase), x, y).layer(ACTOR_LAYER);
            }
        }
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
                brush.drawCentered(sheet, animation.getFrameAt(effects.getAge(i)), effects.getX(i), effects.getY(i))
                     .rotation((float) effects.getAngle(i))
                     .layer(EFFECT_LAYER);
            }
        }
    }
}
