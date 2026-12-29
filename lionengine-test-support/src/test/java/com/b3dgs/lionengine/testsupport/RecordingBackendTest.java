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
package com.b3dgs.lionengine.testsupport;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FilterKind;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.Occluder;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.render.RenderBackendContract;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.StageKind;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Test {@link RecordingBackend} against the {@link RenderBackend} contract of the {@code render-api} test JAR, and its
 * records (REQ-TEST-001, REQ-SPRITE-010, REQ-SPRITE-015).
 */
final class RecordingBackendTest extends RenderBackendContract
{
    @Override
    protected RenderBackend createBackend()
    {
        return new RecordingBackend();
    }

    @Override
    protected boolean isGpu()
    {
        return true;
    }

    /**
     * The recording backend draws no pixel: it keeps the default capture, which refuses (ADR-0199).
     */
    @Override
    protected boolean isCaptured()
    {
        return false;
    }

    /**
     * The recording backend draws nothing: it keeps the default draw calls, {@code -1} (ADR-0215).
     */
    @Override
    protected boolean isCounted()
    {
        return false;
    }

    /**
     * Each presentation records a frame with the commands in presentation order and every value.
     */
    @Test
    void testFrames()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        assertThrows(IllegalStateException.class, backend::getLastFrame);

        commands.add(1, 0, 0, 8, 8).layer(1);
        commands.setViewport(new Viewport(10, 20, 30, 40));
        commands.add(2, 1, 2, 3, 4)
                .position(5.0F, 6.0F)
                .scale(-1.0F, 2.0F)
                .rotation(90.0F)
                .pivot(1.5F, 2.5F)
                .tint(0x80FF00FF)
                .alpha(0.5F)
                .blend(BlendMode.ADDITIVE)
                .normalMap(3);
        backend.present(commands);
        commands.clear();
        backend.present(commands);

        assertEquals(2, backend.getFrameCount());
        assertTrue(backend.getLastFrame().isEmpty());
        final List<RecordedCommand> frame = backend.getFrame(0);
        assertEquals(2, frame.size());
        assertEquals(1, frame.get(1).getTexture());
        assertEquals(BlendMode.NORMAL, frame.get(1).getBlend());
        assertEquals(CommandBuffer.NO_NORMAL_MAP, frame.get(1).getNormalMap());
        assertEquals(new Viewport(0, 0, WIDTH, HEIGHT), frame.get(1).getViewport());

        final RecordedCommand command = frame.get(0);
        assertEquals(2, command.getTexture());
        assertEquals(List.of(1, 2, 3, 4),
                     List.of(command.getSourceX(),
                             command.getSourceY(),
                             command.getSourceWidth(),
                             command.getSourceHeight()));
        assertEquals(5.0F, command.getX());
        assertEquals(6.0F, command.getY());
        assertEquals(-1.0F, command.getScaleX());
        assertEquals(2.0F, command.getScaleY());
        assertEquals(90.0F, command.getRotation());
        assertEquals(1.5F, command.getPivotX());
        assertEquals(2.5F, command.getPivotY());
        assertEquals(0x80FF00FF, command.getTint());
        assertEquals(0.5F, command.getAlpha());
        assertEquals(0, command.getLayer());
        assertEquals(BlendMode.ADDITIVE, command.getBlend());
        assertEquals(3, command.getNormalMap());
        assertEquals(new Viewport(10, 20, 30, 40), command.getViewport());
        assertThrows(UnsupportedOperationException.class, () -> frame.add(command));
    }

    /**
     * Presents a frame of a number of entries, with one effect stage per entry.
     *
     * @param backend The backend.
     * @param entries The number of entries and of stages of the frame.
     */
    private static void present(RecordingBackend backend, int entries)
    {
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        for (int i = 0; i < entries; i++)
        {
            commands.add(1, 0, 0, 8, 8);
            commands.effect(i, new OutputFilter("game:blur", FilterKind.POST));
        }
        backend.present(commands);
    }

    /**
     * Without a bound, every frame presented is kept (ADR-0396).
     */
    @Test
    void testFramesKeptByDefault()
    {
        final RecordingBackend backend = new RecordingBackend();
        final int count = 300;
        for (int i = 0; i < count; i++)
        {
            present(backend, i % 3);
        }

        assertEquals(count, backend.getFrameCount());
        for (int i = 0; i < count; i++)
        {
            assertEquals(i % 3, backend.getFrame(i).size());
            assertEquals(i % 3, backend.getStages(i).size());
        }
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(count));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getStages(-1));
    }

    /**
     * A bound drops the frames before the last ones, at once and at each presentation: the frames keep their
     * indexes, the count stays the number of frames presented, and a dropped frame is refused (ADR-0396).
     */
    @Test
    void testKeepLastFrames()
    {
        final RecordingBackend backend = new RecordingBackend();
        present(backend, 0);
        present(backend, 1);
        present(backend, 2);

        backend.keepLastFrames(2);

        assertEquals(3, backend.getFrameCount());
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(0));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getStages(0));
        assertEquals(1, backend.getFrame(1).size());
        assertEquals(1, backend.getStages(1).size());
        assertEquals(2, backend.getFrame(2).size());
        assertEquals(2, backend.getLastFrame().size());

        present(backend, 3);
        present(backend, 4);

        assertEquals(5, backend.getFrameCount());
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(2));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getStages(2));
        assertEquals(3, backend.getFrame(3).size());
        assertEquals(3, backend.getStages(3).size());
        assertEquals(4, backend.getFrame(4).size());
        assertEquals(4, backend.getStages(4).size());
        assertEquals(4, backend.getLastFrame().size());
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(5));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getStages(5));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(-1));
    }

    /**
     * A bound of one frame keeps the last frame only, from the first presentation; the textures are not concerned
     * (ADR-0396).
     */
    @Test
    void testKeepLastFrame()
    {
        final RecordingBackend backend = new RecordingBackend();
        final int texture = backend.create(1, 1, new int[1]);
        backend.keepLastFrames(1);

        assertEquals(0, backend.getFrameCount());
        assertThrows(IllegalStateException.class, backend::getLastFrame);

        final int count = 1000;
        for (int i = 1; i <= count; i++)
        {
            present(backend, i % 5);
            assertEquals(i, backend.getFrameCount());
            assertEquals(i % 5, backend.getLastFrame().size());
            assertEquals(i % 5, backend.getFrame(i - 1).size());
            assertEquals(i % 5, backend.getStages(i - 1).size());
        }
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(count - 2));
        assertTrue(backend.isAlive(texture));
    }

    /**
     * A bound is at least one frame; a refused bound changes nothing, and a larger bound set later brings no dropped
     * frame back (ADR-0396).
     */
    @Test
    void testKeepLastFramesInvalid()
    {
        final RecordingBackend backend = new RecordingBackend();
        present(backend, 1);
        present(backend, 2);

        assertThrows(IllegalArgumentException.class, () -> backend.keepLastFrames(0));
        assertThrows(IllegalArgumentException.class, () -> backend.keepLastFrames(-1));
        assertEquals(1, backend.getFrame(0).size());

        backend.keepLastFrames(1);
        backend.keepLastFrames(3);

        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(0));
        assertEquals(2, backend.getFrame(1).size());

        present(backend, 3);
        present(backend, 4);

        assertEquals(4, backend.getFrameCount());
        assertEquals(2, backend.getFrame(1).size());
        assertEquals(3, backend.getFrame(2).size());
        assertEquals(4, backend.getFrame(3).size());

        present(backend, 0);

        assertThrows(IndexOutOfBoundsException.class, () -> backend.getFrame(1));
        assertEquals(3, backend.getFrame(2).size());
        assertEquals(0, backend.getLastFrame().size());
    }

    /**
     * An entry and a stage added under a zoomed viewport are recorded with its zoom, those added after the reset with
     * none (ADR-0351, REQ-SPRITE-018).
     */
    @Test
    void testZoomedViewport()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Viewport zoomed = new Viewport(0, 0, WIDTH, HEIGHT, 1.5F);
        commands.setViewport(zoomed);
        commands.add(1, 0, 0, 8, 8).position(4.0F, 2.0F);
        commands.lighting(0, 0xFFFFFF);
        commands.resetViewport();
        commands.add(2, 0, 0, 8, 8).layer(1);

        backend.present(commands);

        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(zoomed, frame.get(0).getViewport());
        assertEquals(1.5F, frame.get(0).getViewport().zoom());
        assertEquals(new Viewport(0, 0, WIDTH, HEIGHT), frame.get(1).getViewport());
        assertEquals(Viewport.NO_ZOOM, frame.get(1).getViewport().zoom());
        assertEquals(zoomed, backend.getStages(0).get(0).viewport());
    }

    /**
     * The guard band of the buffer changes no recorded viewport, neither of an entry nor of a stage: both are as set, up
     * to the largest coordinate (ADR-0452, ADR-0460).
     */
    @Test
    void testGuardedViewport()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Viewport largest = new Viewport(4, 0, Integer.MAX_VALUE - 4, HEIGHT);
        commands.setGuard(2);
        commands.setViewport(largest);
        commands.add(1, 0, 0, 8, 8);
        commands.lighting(0, 0xFFFFFF);

        backend.present(commands);

        assertEquals(largest, backend.getLastFrame().get(0).getViewport());
        assertEquals(largest, backend.getStages(0).get(0).viewport());
    }

    /**
     * Textures keep their pixels and size until released; preparation is recorded.
     */
    @Test
    void testTextureRecords()
    {
        final RecordingBackend backend = new RecordingBackend();
        final int[] pixels =
        {
            1, 2, 3, 4, 5, 6
        };
        final int texture = backend.create(3, 2, pixels);

        assertTrue(backend.isAlive(texture));
        assertFalse(backend.isPrepared(texture));
        assertArrayEquals(pixels, backend.getPixels(texture));
        assertEquals(3, backend.getTextureWidth(texture));
        assertEquals(2, backend.getTextureHeight(texture));

        backend.prepare(texture);
        assertTrue(backend.isPrepared(texture));

        backend.release(texture);
        assertFalse(backend.isAlive(texture));
        assertFalse(backend.isPrepared(texture));
        assertNull(backend.getPixels(texture));
        assertThrows(IllegalArgumentException.class, () -> backend.getTextureWidth(texture));
    }

    /**
     * Drawn primitives are recorded as the entries of the white pixel of their {@link Shapes}, with their color, layer
     * and blend mode; the pixel lives until the shapes are closed (ADR-0197).
     */
    @Test
    void testShapes()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Shapes shapes = new Shapes(backend);
        shapes.color(0xFFFF0000).layer(3).blend(BlendMode.ADDITIVE);
        shapes.rectangle(commands, 2.0F, 2.0F, 10.0F, 6.0F);

        backend.present(commands);

        final List<RecordedCommand> frame = backend.getLastFrame();
        assertEquals(4, frame.size());
        for (final RecordedCommand command : frame)
        {
            assertEquals(shapes.getTexture(), command.getTexture());
            assertEquals(0xFFFF0000, command.getTint());
            assertEquals(3, command.getLayer());
            assertEquals(BlendMode.ADDITIVE, command.getBlend());
        }
        assertArrayEquals(new int[]
        {
            Shapes.WHITE
        }, backend.getPixels(shapes.getTexture()));
        shapes.close();
        assertFalse(backend.isAlive(shapes.getTexture()));
    }

    /**
     * Each frame records its stages in running order, with their layers, filters and viewports; a frame without
     * stage records none (ADR-0209).
     */
    @Test
    void testStages()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final OutputFilter blur = new OutputFilter("game:blur", FilterKind.POST);
        final OutputFilter wave = new OutputFilter("game:wave", FilterKind.POST);
        commands.effect(2, blur);
        commands.setViewport(new Viewport(1, 2, 3, 4));
        commands.effect(-1, wave);

        backend.present(commands);
        commands.clear();
        backend.present(commands);

        assertEquals(List.of(new RecordedStage(-1, StageKind.EFFECT, wave, new Viewport(1, 2, 3, 4), 0, List.of()),
                             new RecordedStage(2,
                                               StageKind.EFFECT,
                                               blur,
                                               new Viewport(0, 0, WIDTH, HEIGHT),
                                               0,
                                               List.of())),
                     backend.getStages(0));
        assertEquals(List.of(), backend.getStages(1));
        assertThrows(IndexOutOfBoundsException.class, () -> backend.getStages(2));
    }

    /**
     * Each lighting stage records its ambient color, its viewport and its lights in the order added, mixed with the
     * effects of its layer in the order added, with their heights, half their radius by default; the alpha bytes of the
     * colors are dropped (ADR-0209, REQ-SPRITE-016, REQ-SPRITE-017).
     */
    @Test
    void testLightings()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final OutputFilter blur = new OutputFilter("game:blur", FilterKind.POST);
        commands.setViewport(new Viewport(1, 2, 3, 4));
        commands.lighting(1, 0xFF203040);
        commands.light(1.5F, 2.5F, 8.0F, 0x80FFC080, 1.5F);
        commands.light(-3.0F, 4.0F, 2.0F, 0x00FF00, 0.0F).lightHeight(5.0F);
        commands.resetViewport();
        commands.effect(1, blur);
        commands.lighting(0, 0xFFFFFF);

        backend.present(commands);

        final Viewport frame = new Viewport(0, 0, WIDTH, HEIGHT);
        assertEquals(List.of(new RecordedStage(0, StageKind.LIGHTING, null, frame, 0xFFFFFF, List.of()),
                             new RecordedStage(1,
                                               StageKind.LIGHTING,
                                               null,
                                               new Viewport(1, 2, 3, 4),
                                               0x203040,
                                               List.of(new RecordedLight(1.5F, 2.5F, 8.0F, 0xFFC080, 1.5F, 4.0F),
                                                       new RecordedLight(-3.0F, 4.0F, 2.0F, 0x00FF00, 0.0F, 5.0F))),
                             new RecordedStage(1, StageKind.EFFECT, blur, frame, 0, List.of())),
                     backend.getStages(0));
    }

    /**
     * Each lighting stage records its occluders in the order added, with the edges their shape has at the present, and
     * its lights with the size of their source and whether they cast shadows (ADR-0603, REQ-SPRITE-023).
     */
    @Test
    void testOccluders()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final Occluder wall = new Occluder();
        wall.addLine(1.0, 2.0, 3.0, 4.0);
        commands.lighting(0, 0);
        commands.light(1.0F, 2.0F, 8.0F, 0xFFFFFF, 1.0F).lightSize(3.0F);
        commands.light(1.0F, 2.0F, 8.0F, 0xFFFFFF, 1.0F).lightShadows(false);
        commands.occluder(wall, 5.0F, 6.0F, 90.0F);
        commands.occluder(wall, 7.0F, 8.0F);

        backend.present(commands);
        wall.clear();

        final RecordedStage stage = backend.getStages(0).get(0);
        final List<Float> edges = List.of(1.0F, 2.0F, 3.0F, 4.0F);
        assertEquals(List.of(new RecordedOccluder(5.0F, 6.0F, 90.0F, edges),
                             new RecordedOccluder(7.0F, 8.0F, 0.0F, edges)),
                     stage.occluders());
        assertEquals(3.0F, stage.lights().get(0).size());
        assertTrue(stage.lights().get(0).shadowed());
        assertEquals(0.0F, stage.lights().get(1).size());
        assertFalse(stage.lights().get(1).shadowed());
    }

    /**
     * The test chooses the filters implemented besides {@code NONE}.
     */
    @Test
    void testSupportedFilters()
    {
        final RecordingBackend backend = new RecordingBackend(OutputFilter.BILINEAR);

        assertTrue(backend.isSupported(OutputFilter.NONE));
        assertTrue(backend.isSupported(OutputFilter.BILINEAR));
        assertFalse(backend.isSupported(OutputFilter.CRT));
        assertThrows(IllegalArgumentException.class, () -> new RecordingBackend((OutputFilter[]) null));
        assertThrows(IllegalArgumentException.class, () -> new RecordingBackend(OutputFilter.CRT, null));
    }

    /**
     * A filter implemented is accepted at its preparation until the test refuses it, which leaves it supported; a
     * filter not implemented is never accepted (ADR-0479).
     */
    @Test
    void testRefuse()
    {
        final RecordingBackend backend = new RecordingBackend(OutputFilter.HQ2X, OutputFilter.CRT);

        assertTrue(backend.prepare(OutputFilter.CRT));
        assertFalse(backend.prepare(OutputFilter.BILINEAR));

        backend.refuse(OutputFilter.CRT);

        assertFalse(backend.prepare(OutputFilter.CRT));
        assertTrue(backend.isSupported(OutputFilter.CRT));
        assertTrue(backend.prepare(OutputFilter.HQ2X));
        assertThrows(IllegalArgumentException.class, () -> backend.refuse(null));
        assertThrows(IllegalArgumentException.class, () -> backend.prepare(null));
    }

    /**
     * The line table of an entry and of a line scroll is recorded as it is when the frame is presented: writing the
     * table afterwards changes nothing recorded; an entry drawn as a quad and another stage have none; two copies of
     * the same values are equal (ADR-0256).
     */
    @Test
    void testLineTables()
    {
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);
        final LineTable table = new LineTable(HEIGHT);
        table.set(1, 2, 5 * LineTable.ONE, LineTable.ONE / 2);
        final RecordedLineTable expected = RecordedLineTable.of(table);
        commands.add(1, 0, 0, 8, 3).lines(table, 40, WrapMode.CLAMP);
        commands.add(2, 0, 0, 8, 3);
        commands.lineScroll(4, table);
        commands.lighting(5, 0x101010);

        backend.present(commands);
        table.set(1, 0, 0, LineTable.ONE);

        final RecordedCommand lined = backend.getFrame(0).get(0);
        assertEquals(expected, lined.getLineTable());
        assertEquals(expected.hashCode(), lined.getLineTable().hashCode());
        assertEquals(HEIGHT, lined.getLineTable().getLineCount());
        assertEquals(2, lined.getLineTable().getSourceRow(1));
        assertEquals(5 * LineTable.ONE, lined.getLineTable().getStart(1));
        assertEquals(LineTable.ONE / 2, lined.getLineTable().getStep(1));
        assertEquals(40, lined.getLineWidth());
        assertEquals(WrapMode.CLAMP, lined.getLineWrap());
        assertNull(backend.getFrame(0).get(1).getLineTable());
        assertEquals(0, backend.getFrame(0).get(1).getLineWidth());
        final RecordedStage scroll = backend.getStages(0).get(0);
        assertEquals(StageKind.LINE_SCROLL, scroll.kind());
        assertEquals(4, scroll.layer());
        assertEquals(expected, scroll.lineTable());
        assertNull(scroll.filter());
        assertNull(backend.getStages(0).get(1).lineTable());
        assertNotEquals(expected, RecordedLineTable.of(table));
        assertNotEquals(expected, RecordedLineTable.of(new LineTable(2)));
        table.set(1, 2, 5 * LineTable.ONE, LineTable.ONE / 2);
        assertEquals(expected, RecordedLineTable.of(table));
        table.set(1, 3, 5 * LineTable.ONE, LineTable.ONE / 2);
        assertNotEquals(expected, RecordedLineTable.of(table), "Another row");
        table.set(1, 2, 6 * LineTable.ONE, LineTable.ONE / 2);
        assertNotEquals(expected, RecordedLineTable.of(table), "Another start");
        table.set(1, 2, 5 * LineTable.ONE, LineTable.ONE);
        assertNotEquals(expected, RecordedLineTable.of(table), "Another step");
        assertTrue(expected.toString().contains(String.valueOf(HEIGHT)));
        assertThrows(IllegalArgumentException.class, () -> RecordedLineTable.of(null));
    }
}
