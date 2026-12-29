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
package com.b3dgs.lionengine.graphics.skeleton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.CustomShader;
import com.b3dgs.lionengine.render.Material;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link Skeleton}: the places of the bones against values computed by hand, the place of the figure, the
 * bones the game turns, the slots, and the render commands (REQ-SKEL-004, REQ-SKEL-005, REQ-SKEL-006).
 */
final class SkeletonTest
{
    /** Precision of a value given as {@code float}. */
    private static final double FLOAT = 1.0e-4;

    /**
     * Returns where a point of a frame is drawn, horizontally, as a backend composes an entry.
     *
     * @param command The entry.
     * @param frameX The horizontal place of the point in its frame, in pixels.
     * @param frameY The vertical place of the point in its frame, in pixels.
     * @return The horizontal position on the logical frame.
     */
    private static double drawnX(RecordedCommand command, double frameX, double frameY)
    {
        final double scaledX = (frameX - command.getPivotX()) * command.getScaleX();
        final double scaledY = (frameY - command.getPivotY()) * command.getScaleY();
        final double radians = Math.toRadians(command.getRotation());
        return command.getX() + scaledX * Math.cos(radians) + scaledY * Math.sin(radians);
    }

    /**
     * Returns where a point of a frame is drawn, vertically, as a backend composes an entry.
     *
     * @param command The entry.
     * @param frameX The horizontal place of the point in its frame, in pixels.
     * @param frameY The vertical place of the point in its frame, in pixels.
     * @return The vertical position on the logical frame, Y down.
     */
    private static double drawnY(RecordedCommand command, double frameX, double frameY)
    {
        final double scaledX = (frameX - command.getPivotX()) * command.getScaleX();
        final double scaledY = (frameY - command.getPivotY()) * command.getScaleY();
        final double radians = Math.toRadians(command.getRotation());
        return command.getY() - scaledX * Math.sin(radians) + scaledY * Math.cos(radians);
    }

    /** What the figures are drawn with. */
    private SkeletonFixture fixture;

    /**
     * Loads the sheets.
     */
    @BeforeEach
    void prepare()
    {
        fixture = new SkeletonFixture();
    }

    /**
     * Checks where a bone is.
     *
     * @param figure The figure.
     * @param bone The bone.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @param rotation The rotation, in degrees.
     */
    private static void assertBone(Skeleton figure, String bone, double x, double y, double rotation)
    {
        assertEquals(x, figure.getBoneX(bone), SkeletonFixture.EPSILON);
        assertEquals(y, figure.getBoneY(bone), SkeletonFixture.EPSILON);
        assertEquals(rotation, figure.getBoneRotation(bone), SkeletonFixture.EPSILON);
    }

    /**
     * Returns an animation of a bone held at one key.
     *
     * @param bone The bone.
     * @return The builder, its key open.
     */
    private static SkeletonAnimationBuilder still(String bone)
    {
        return new SkeletonAnimationBuilder(1.0, AnimationLoop.ONCE).bone(bone).key(0.0);
    }

    /**
     * The chain of three bones at rest, then moved, scaled, mirrored and turned as a whole, each place computed by
     * hand.
     */
    @Test
    void testChain()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.chain());
        assertBone(figure, "a", 10.0, 0.0, 90.0);
        assertBone(figure, "b", 10.0, -20.0, 0.0);
        assertBone(figure, "c", 10.0, 10.0, 45.0);

        figure.setPosition(100.0, 50.0);
        figure.setScale(2.0);
        assertBone(figure, "a", 120.0, 50.0, 90.0);
        assertBone(figure, "b", 120.0, 10.0, 0.0);
        assertBone(figure, "c", 120.0, 70.0, 45.0);

        figure.setMirrored(true);
        assertTrue(figure.isMirrored());
        assertBone(figure, "a", 80.0, 50.0, -90.0);
        assertBone(figure, "b", 80.0, 10.0, 0.0);
        assertBone(figure, "c", 80.0, 70.0, -45.0);
        assertEquals(-2.0, figure.getBoneScaleX("c"));
        assertEquals(2.0, figure.getBoneScaleY("c"));

        figure.setRotation(90.0);
        assertBone(figure, "a", 100.0, 70.0, 0.0);
        assertBone(figure, "b", 60.0, 70.0, 90.0);
        assertBone(figure, "c", 120.0, 70.0, 45.0);

        figure.setMirrored(false);
        assertBone(figure, "c", 120.0, 30.0, 135.0);
        assertEquals(2.0, figure.getBoneScaleX("c"));
        assertEquals(100.0, figure.getX());
        assertEquals(50.0, figure.getY());
        assertEquals(2.0, figure.getScale());
        assertEquals(90.0, figure.getRotation());
        assertFalse(figure.isMirrored());
    }

    /**
     * An animation adds to the rest: a bone turned carries those under it, one moved goes along the axes of its parent.
     */
    @Test
    void testAnimated()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.chain()
                                                              .animation("turn", still("b").rotation(90.0).build())
                                                              .animation("move", still("b").move(5.0, 3.0).build()));
        figure.getBase().play("turn");
        assertBone(figure, "b", 10.0, -20.0, 90.0);
        assertBone(figure, "c", 40.0, -20.0, 135.0);

        figure.getBase().play("move");
        assertBone(figure, "b", 13.0, -25.0, 0.0);
        assertBone(figure, "c", 13.0, 5.0, 45.0);
    }

    /**
     * The scale of a bone stretches its own pictures and moves the joints of its children along its axes; they keep
     * their own scale.
     */
    @Test
    void testBoneScale()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.chain()
                                                              .animation("long", still("a").scale(1.5, 0.5).build()));
        figure.setScale(2.0);
        figure.getBase().play("long");

        assertBone(figure, "a", 20.0, 0.0, 90.0);
        assertBone(figure, "b", 20.0, -60.0, 0.0);
        assertBone(figure, "c", 20.0, 0.0, 45.0);
        assertEquals(3.0, figure.getBoneScaleX("a"));
        assertEquals(1.0, figure.getBoneScaleY("a"));
        assertEquals(2.0, figure.getBoneScaleX("b"));
        assertEquals(2.0, figure.getBoneScaleY("b"));
    }

    /**
     * An offset adds to the animation and carries what is under the bone; an aim imposes the angle whatever the bones
     * above and the offset, until it is cleared.
     */
    @Test
    void testOffsetAndAim()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.chain()
                                                              .animation("turn", still("b").rotation(30.0).build()));
        figure.getBase().play("turn");
        figure.setBoneOffset("b", 60.0);
        assertBone(figure, "b", 10.0, -20.0, 90.0);
        assertBone(figure, "c", 40.0, -20.0, 135.0);

        figure.setBoneAim("b", -90.0);
        assertBone(figure, "b", 10.0, -20.0, -90.0);
        assertBone(figure, "c", -20.0, -20.0, -45.0);

        figure.setBoneOffset("a", 45.0);
        assertEquals(-90.0, figure.getBoneRotation("b"), SkeletonFixture.EPSILON);
        figure.setMirrored(true);
        assertEquals(90.0, figure.getBoneRotation("b"), SkeletonFixture.EPSILON);
        figure.setMirrored(false);
        figure.setBoneOffset("a", 0.0);

        figure.clearBoneAim("b");
        assertBone(figure, "b", 10.0, -20.0, 90.0);
        assertThrows(IllegalArgumentException.class, () -> figure.setBoneOffset("b", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> figure.setBoneAim("b", Double.NaN));
        assertBone(figure, "b", 10.0, -20.0, 90.0);
    }

    /**
     * Each slot adds one entry, in the order of the slots: the cell of its attachment, its pivot, and the place of its
     * bone, with the tint, the alpha and the layer of the figure.
     */
    @Test
    void testRender()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure());
        figure.setPosition(100.0, 50.0);
        figure.setScale(2.0);
        figure.setMirrored(true);
        figure.setTint(0xFF8040C0);
        figure.setAlpha(0.5);
        figure.setLayer(7);
        figure.render(fixture.commands);
        final List<RecordedCommand> frame = fixture.present();
        final RecordedCommand back = frame.get(0);
        final RecordedCommand middle = frame.get(1);
        final RecordedCommand front = frame.get(2);

        assertEquals(3, frame.size());
        assertEquals(0, back.getSourceX());
        assertEquals(0, back.getSourceY());
        assertEquals(80.0, back.getX(), FLOAT);
        assertEquals(70.0, back.getY(), FLOAT);
        assertEquals(-45.0, back.getRotation(), FLOAT);
        assertEquals(-2.0F, back.getScaleX());
        assertEquals(2.0F, back.getScaleY());
        assertEquals(3.0F, back.getPivotX());
        assertEquals(5.0F, back.getPivotY());
        assertEquals(16, middle.getSourceX());
        assertEquals(50.0, middle.getY(), FLOAT);
        assertEquals(32, front.getSourceX());
        assertEquals(16, front.getSourceY());
        assertEquals(16, front.getSourceWidth());
        assertEquals(16, front.getSourceHeight());
        assertEquals(8.0F, front.getPivotX());
        assertEquals(0.0F, front.getPivotY());
        for (final RecordedCommand command : frame)
        {
            assertEquals(0xFF8040C0, command.getTint());
            assertEquals(0.5F, command.getAlpha());
            assertEquals(7, command.getLayer());
        }
        assertEquals(0xFF8040C0, figure.getTint());
        assertEquals(0.5, figure.getAlpha());
        assertEquals(7, figure.getLayer());
    }

    /**
     * A position and a scale given for the frame are used in place of those of the figure, which keeps its own.
     */
    @Test
    void testRenderAt()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure());
        figure.setPosition(100.0, 50.0);
        figure.setScale(2.0);
        figure.render(fixture.commands, 10.0, 20.0);
        figure.render(fixture.commands, 10.0, 20.0, 0.5);
        final List<RecordedCommand> frame = fixture.present();

        assertEquals(30.0, frame.get(0).getX(), FLOAT);
        assertEquals(40.0, frame.get(0).getY(), FLOAT);
        assertEquals(2.0F, frame.get(0).getScaleX());
        assertEquals(15.0, frame.get(3).getX(), FLOAT);
        assertEquals(25.0, frame.get(3).getY(), FLOAT);
        assertEquals(0.5F, frame.get(3).getScaleX());
        assertEquals(0.5F, frame.get(3).getScaleY());
        assertBone(figure, "c", 120.0, 70.0, 45.0);
    }

    /**
     * Whatever the mirror, the rotation and the stretch of the bone, the pixel of the picture of a bone that lies on
     * the joint of its child is drawn where the child is: no part comes apart.
     *
     * @param mirrored Whether the figure is mirrored.
     * @param rotation The rotation of the figure, in degrees.
     * @param scaleX The scale of the bone along X.
     * @param scaleY The scale of the bone along Y.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, 0, 1, 1", "true, 0, 1, 1", "false, 37, 1, 1", "true, 37, 1, 1", "false, -120, 1.5, 0.25",
        "true, 200, 0.75, 2"
    })
    void testPartsHold(boolean mirrored, double rotation, double scaleX, double scaleY)
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure()
                                                              .animation("pose",
                                                                         still("b").rotation(25.0)
                                                                                   .scale(scaleX, scaleY)
                                                                                   .build()));
        figure.setPosition(160.0, 120.0);
        figure.setScale(1.75);
        figure.setMirrored(mirrored);
        figure.setRotation(rotation);
        figure.getBase().play("pose");
        figure.render(fixture.commands);
        final RecordedCommand front = fixture.present().get(2);

        // The pivot of the front is at (8, 0), the joint of its child 30 pixels under it.
        assertEquals(figure.getBoneX("b"), drawnX(front, 8.0, 0.0), FLOAT);
        assertEquals(figure.getBoneY("b"), drawnY(front, 8.0, 0.0), FLOAT);
        assertEquals(figure.getBoneX("c"), drawnX(front, 8.0, 30.0), FLOAT);
        assertEquals(figure.getBoneY("c"), drawnY(front, 8.0, 30.0), FLOAT);
    }

    /**
     * A trimmed frame is drawn where it lies in its full frame, one without pixel adds no entry, and a slot declared
     * empty shows nothing until the game gives it an attachment.
     */
    @Test
    void testAttachments()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.chain().slot(SkeletonFixture.gear("b", true)));
        assertNull(figure.getAttachment("gear"));
        assertFalse(figure.isSlotVisible("gear"));
        figure.render(fixture.commands);
        assertEquals(0, fixture.present().size());

        figure.setAttachment("gear", "leather");
        figure.render(fixture.commands);
        final RecordedCommand leather = fixture.present().get(0);
        assertEquals("leather", figure.getAttachment("gear"));
        assertTrue(figure.isSlotVisible("gear"));
        assertEquals(12, leather.getSourceWidth());
        assertEquals(10, leather.getSourceHeight());
        assertEquals(8.0F, leather.getPivotX());
        assertEquals(3.0F, leather.getPivotY());

        figure.setAttachment("gear", "plate");
        figure.render(fixture.commands);
        final RecordedCommand plate = fixture.present().get(0);
        assertEquals(12, plate.getSourceX());
        assertEquals(3.0F, plate.getPivotX());
        assertEquals(3.0F, plate.getPivotY());

        figure.setAttachment("gear", "nothing");
        figure.render(fixture.commands);
        assertEquals(0, fixture.present().size());

        assertEquals("Attachment not in the slot gear: chain",
                     assertThrows(IllegalStateException.class, () -> figure.setAttachment("gear", "chain"))
                             .getMessage());
        assertEquals("nothing", figure.getAttachment("gear"));
        figure.setAttachment("gear", null);
        assertNull(figure.getAttachment("gear"));
        assertEquals("leather", fixture.create(SkeletonFixture.chain().slot(SkeletonFixture.gear("b", false)))
                                       .getAttachment("gear"));
    }

    /**
     * A hidden bone takes the slots of the bones under it, and gives them back but for those hidden on their own; its
     * place can still be asked.
     */
    @Test
    void testHidden()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure());
        figure.setBoneVisible("b", false);
        figure.render(fixture.commands);
        final List<RecordedCommand> cut = fixture.present();

        assertEquals(1, cut.size());
        assertEquals(16, cut.get(0).getSourceX());
        assertTrue(figure.isBoneVisible("a"));
        assertFalse(figure.isBoneVisible("b"));
        assertFalse(figure.isBoneVisible("c"));
        assertFalse(figure.isSlotVisible("back"));
        assertBone(figure, "c", 10.0, 10.0, 45.0);

        figure.setBoneVisible("c", false);
        figure.setBoneVisible("b", true);
        assertTrue(figure.isSlotVisible("front"));
        assertFalse(figure.isSlotVisible("back"));
        figure.setBoneVisible("c", true);
        assertTrue(figure.isSlotVisible("back"));

        figure.setSlotVisible("back", false);
        assertFalse(figure.isSlotVisible("back"));
        assertTrue(figure.isBoneVisible("c"));
        figure.render(fixture.commands);
        assertEquals(2, fixture.present().size());
        figure.setSlotVisible("back", true);
        assertTrue(figure.isSlotVisible("back"));
    }

    /**
     * Every attachment and the sprite of a slot have the material of the figure, until it is taken back.
     */
    @Test
    void testMaterial()
    {
        final CustomShader shader = new CustomShader()
        {
            // Recorded, never run.
        };
        final Material material = new Material(shader);
        final Skeleton figure = fixture.create(SkeletonFixture.figure());

        assertNull(figure.getMaterial());
        figure.setMaterial(material);
        assertSame(material, figure.getMaterial());
        assertSame(material, figure.createSprite("front").getMaterial());
        figure.render(fixture.commands);
        for (final RecordedCommand entry : fixture.present())
        {
            assertSame(shader, entry.getMaterial().shader());
        }
        figure.setMaterial(null);
        figure.render(fixture.commands);
        assertNull(fixture.present().get(0).getMaterial());
    }

    /**
     * A sprite made from a slot adds the entry the slot added, hidden or not; a slot without attachment gives none.
     */
    @Test
    void testCreateSprite()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure().slot(SkeletonFixture.gear("c", true)));
        figure.setPosition(100.0, 50.0);
        figure.setScale(1.5);
        figure.setMirrored(true);
        figure.setRotation(20.0);
        figure.setTint(0xFF102030);
        figure.setAlpha(0.25);
        figure.setLayer(3);
        figure.setBoneOffset("b", 10.0);
        figure.render(fixture.commands);
        final RecordedCommand part = fixture.present().get(2);
        figure.setBoneVisible("b", false);
        final Sprite sprite = figure.createSprite("front");
        sprite.render(fixture.commands);
        final RecordedCommand alone = fixture.present().get(0);

        assertEquals(part.getTexture(), alone.getTexture());
        assertEquals(part.getSourceX(), alone.getSourceX());
        assertEquals(part.getSourceY(), alone.getSourceY());
        assertEquals(part.getX(), alone.getX());
        assertEquals(part.getY(), alone.getY());
        assertEquals(part.getScaleX(), alone.getScaleX());
        assertEquals(part.getScaleY(), alone.getScaleY());
        assertEquals(part.getRotation(), alone.getRotation());
        assertEquals(part.getPivotX(), alone.getPivotX());
        assertEquals(part.getPivotY(), alone.getPivotY());
        assertEquals(part.getTint(), alone.getTint());
        assertEquals(part.getAlpha(), alone.getAlpha());
        assertEquals(part.getLayer(), alone.getLayer());
        assertEquals("Slot without attachment: gear",
                     assertThrows(IllegalStateException.class, () -> figure.createSprite("gear")).getMessage());
    }

    /**
     * The pictures of a sheet are drawn from a variant of its image, and from its image again; a variant of another
     * size, a released one and a sheet the skeleton does not use are refused and change nothing.
     */
    @Test
    void testVariant()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure().slot(SkeletonFixture.gear("c", false)));
        final Image own = fixture.sheets.get(SkeletonFixture.PARTS).getImage();
        final Image other = fixture.sheets.get(SkeletonFixture.GEAR).getImage();
        final Image red = fixture.cache.bake(own, ColorTransform.NONE.withMask(0xFF0000, 1.0));
        final ResourceKey unknown = new ResourceKey("sheets/other.json");
        figure.setVariant(SkeletonFixture.PARTS, red);
        figure.render(fixture.commands);
        final List<RecordedCommand> frame = fixture.present();

        assertEquals(red.getTexture(), frame.get(0).getTexture());
        assertEquals(red.getTexture(), frame.get(2).getTexture());
        assertEquals(other.getTexture(), frame.get(3).getTexture());
        assertSame(red, figure.createSprite("back").getImage());
        assertThrows(IllegalArgumentException.class, () -> figure.setVariant(SkeletonFixture.PARTS, other));
        assertThrows(IllegalArgumentException.class, () -> figure.setVariant(null, red));
        assertEquals("Sheet not in the skeleton: sheets/other.json",
                     assertThrows(IllegalStateException.class, () -> figure.setVariant(unknown, red)).getMessage());
        assertSame(red, figure.createSprite("back").getImage());

        red.release();
        final CommandBuffer commands = fixture.commands;
        assertThrows(IllegalStateException.class, () -> figure.render(commands));
        assertEquals(0, fixture.present().size());
        assertThrows(IllegalStateException.class, () -> figure.setVariant(SkeletonFixture.PARTS, red));
        figure.setVariant(SkeletonFixture.PARTS, null);
        figure.render(commands);
        assertEquals(own.getTexture(), fixture.present().get(0).getTexture());
    }

    /**
     * Rendering changes nothing: neither the time nor the pose, whatever the number of frames between two steps.
     */
    @Test
    void testRenderChangesNothing()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure()
                                                              .animation("turn",
                                                                         still("b").key(1.0).rotation(90.0).build()));
        figure.getBase().play("turn", 0.5);
        figure.update(0.25);
        final double time = figure.getBase().getTime();
        figure.render(fixture.commands);
        figure.render(fixture.commands);
        final List<RecordedCommand> frame = fixture.present();

        assertEquals(time, figure.getBase().getTime());
        assertEquals(frame.get(0).getX(), frame.get(3).getX());
        assertEquals(frame.get(0).getRotation(), frame.get(3).getRotation());
    }

    /**
     * Once the group of the sheets is released the figure is no longer drawn, and nothing is added; its bones can be
     * asked.
     */
    @Test
    void testReleased()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure());
        final CommandBuffer commands = fixture.commands;
        fixture.sheets.release();

        assertEquals("Image released: images/parts.png",
                     assertThrows(IllegalStateException.class, () -> figure.render(commands)).getMessage());
        assertEquals(0, fixture.present().size());
        assertBone(figure, "c", 10.0, 10.0, 45.0);
        figure.setBoneVisible("a", false);
        figure.render(commands);
        assertEquals(0, fixture.present().size());
    }

    /**
     * A figure is refused without definition or sheets, with a sheet that is not in the group or a frame outside its
     * sheet.
     */
    @Test
    void testRefusedCreation()
    {
        final SkeletonDefinition definition = SkeletonFixture.figure().build();
        final ResourceKey unknown = new ResourceKey("sheets/other.json");
        final SkeletonSlot unloaded = new SkeletonSlot("s", "a", new SkeletonPicture(unknown, 0));
        final SkeletonSlot beyond = new SkeletonSlot("s", "a", new SkeletonPicture(SkeletonFixture.PARTS, 8));
        final SkeletonDefinition lost = SkeletonFixture.chain().slot(unloaded).build();
        final SkeletonDefinition outside = SkeletonFixture.chain().slot(beyond).build();

        assertThrows(IllegalArgumentException.class, () -> new Skeleton(null, fixture.sheets));
        assertThrows(IllegalArgumentException.class, () -> new Skeleton(definition, null));
        assertThrows(IllegalStateException.class, () -> new Skeleton(lost, fixture.sheets));
        assertEquals("Frame of the attachment s outside the sheet sheets/parts.json: 8 of 8",
                     assertThrows(IllegalArgumentException.class, () -> new Skeleton(outside, fixture.sheets))
                             .getMessage());
        assertSame(definition, new Skeleton(definition, fixture.sheets).getDefinition());
    }

    /**
     * A value that is not one is refused and changes nothing.
     */
    @Test
    void testRefusedValues()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure());
        final CommandBuffer commands = fixture.commands;

        assertThrows(IllegalArgumentException.class, () -> figure.update(-0.1));
        assertThrows(IllegalArgumentException.class, () -> figure.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> figure.setPosition(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> figure.setRotation(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> figure.setScale(0.0));
        assertThrows(IllegalArgumentException.class, () -> figure.setAlpha(1.5));
        assertThrows(IllegalArgumentException.class, () -> figure.render(null));
        assertThrows(IllegalArgumentException.class, () -> figure.render(commands, 0.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> figure.render(commands, 0.0, 0.0, -1.0));
        assertBone(figure, "c", 10.0, 10.0, 45.0);
        assertEquals(1.0, figure.getAlpha());
        assertEquals(0, fixture.present().size());
    }

    /**
     * A name the skeleton does not have is named in the message.
     */
    @Test
    void testUnknownNames()
    {
        final Skeleton figure = fixture.create(SkeletonFixture.figure());
        final SkeletonPlayer base = figure.getBase();

        assertEquals("Bone not in the skeleton: d",
                     assertThrows(IllegalStateException.class, () -> figure.getBoneX("d")).getMessage());
        assertEquals("Slot not in the skeleton: d",
                     assertThrows(IllegalStateException.class, () -> figure.getAttachment("d")).getMessage());
        assertEquals("Animation not in the skeleton: d",
                     assertThrows(IllegalStateException.class, () -> base.play("d")).getMessage());
        assertThrows(IllegalStateException.class, () -> figure.setBoneVisible("d", false));
        assertThrows(IllegalStateException.class, () -> figure.setBoneOffset("d", 1.0));
        assertThrows(IllegalStateException.class, () -> figure.setSlotVisible(null, false));
    }
}
