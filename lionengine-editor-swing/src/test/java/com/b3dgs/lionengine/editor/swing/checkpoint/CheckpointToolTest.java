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
package com.b3dgs.lionengine.editor.swing.checkpoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.swing.ToolBench;
import com.b3dgs.lionengine.level.LevelCheckpoint;

/**
 * Test the checkpoints on a small level, without a window.
 */
final class CheckpointToolTest
{
    /** The tiles: the first one is solid. */
    private static final String TILES = """
        {"format": "lionengine.tileset", "version": 1, "image": "tiles.png", "cellWidth": 16, "cellHeight": 16,
         "columns": 2, "rows": 1, "tiles": [{"tile": 0, "collision": "solid"}]}
        """;
    /** The level, its first row the lowest: a ground two rows high. */
    private static final String LEVEL = """
        {"format": "lionengine.level", "version": 1, "width": 40, "height": 20, "layers": [
          {"name": "ground", "tileset": "tiles.json", "rows": [%s]},
          {"name": "places", "objects": [], "entries": [{"name": "start", "point": [3.5, 2.0]}]}]}
        """;

    /** The data folder. */
    @TempDir
    private Path folder;
    /** The tab. */
    private ToolBench bench;
    /** The tool. */
    private CheckpointTool tool;

    /**
     * Open the level.
     * 
     * @throws IOException If it cannot be read.
     */
    @BeforeEach
    void open() throws IOException
    {
        ImageIO.write(new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB), "png", folder.resolve("tiles.png").toFile());
        final String solid = '"' + "0 ".repeat(40).trim() + '"';
        final String empty = '"' + ". ".repeat(40).trim() + '"';
        final List<String> rows = new ArrayList<>(List.of(solid, solid));
        rows.addAll(Collections.nCopies(18, empty));
        write("tiles.json", TILES);
        write("level.json", LEVEL.formatted(String.join(",", rows)));
        bench = ToolBench.open(folder, "level.json", 16.0);
        tool = new CheckpointTool(bench, CheckpointRules.of("start"));
        bench.show(tool);
    }

    /**
     * Write a file.
     * 
     * @param name Its name.
     * @param text Its text.
     * @throws IOException If it cannot be written.
     */
    private void write(String name, String text) throws IOException
    {
        Files.write(folder.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Get the checkpoints of the level.
     * 
     * @return The checkpoints.
     */
    private List<LevelCheckpoint> getCheckpoints()
    {
        return tool.getPlaces().getCheckpoints();
    }

    /**
     * Test that a checkpoint is added by a click, moved by a drag, put on the ground, ordered, then removed.
     */
    @Test
    void testEdit()
    {
        final int count = getCheckpoints().size();
        assertTrue(tool.getPlaces().isUsable());
        assertNotNull(tool.getPlaces().getStart());

        tool.getList().setAdding(true);
        bench.click(20.0, 9.0);
        tool.getList().setAdding(false);

        assertEquals(count + 1, getCheckpoints().size());
        final LevelCheckpoint added = tool.getSelected();
        assertNotNull(added);
        assertEquals(2.0, added.restartY(), "On the ground, not in it");
        assertFalse(bench.draw().isEmpty());

        bench.drag(false, added.restartX(), added.restartY(), added.restartX() + 2.0, added.restartY());
        assertEquals(added.restartX() + 2.0, tool.getSelected().restartX(), 0.51);

        tool.land();
        assertTrue(tool.getSelected().restartY() <= added.restartY() + 2.0);

        tool.sort();
        final List<LevelCheckpoint> sorted = getCheckpoints();
        for (int i = 1; i < sorted.size(); i++)
        {
            assertTrue(sorted.get(i - 1).restartX() <= sorted.get(i).restartX());
        }

        tool.select(0);
        tool.remove();
        assertEquals(count, getCheckpoints().size());
        bench.undo();
        assertEquals(count + 1, getCheckpoints().size());
    }

    /**
     * Test that the start is moved by a drag.
     */
    @Test
    void testStart()
    {
        final double x = tool.getPlaces().getStart().x();
        tool.select(CheckpointTool.START_INDEX);
        assertTrue(tool.isStartSelected());
        assertFalse(ToolBench.findAll(tool.getProperties(), JButton.class).isEmpty());
        final double y = tool.getPlaces().getStart().y();

        bench.drag(false, x, y, x + 1.0, y, x + 3.0, y);

        assertEquals(x + 3.0, tool.getPlaces().getStart().x(), 0.51);
    }

    /**
     * Test that the sizes of an area stay above 0, and that the numbers stay in the level.
     */
    @Test
    void testLimits()
    {
        tool.getList().setAdding(true);
        bench.click(20.0, 9.0);
        final List<JSpinner> numbers = ToolBench.findAll(tool.getProperties(), JSpinner.class);
        assertEquals(6, numbers.size());

        for (final JSpinner number : numbers)
        {
            final SpinnerNumberModel model = (SpinnerNumberModel) number.getModel();
            number.setValue(model.getMaximum());
            number.setValue(model.getMinimum());
        }

        assertEquals(List.of(), bench.getRefusals());
        assertTrue(tool.getSelected().area().width() > 0.0);
        assertTrue(tool.getSelected().area().height() > 0.0);
        assertEquals(0.0, tool.getSelected().restartX());
    }

    /**
     * Test that what changes nothing changes nothing: a list already sorted, the first one earlier, the start already
     * on the ground.
     */
    @Test
    void testNothing()
    {
        tool.sort();
        tool.select(CheckpointTool.START_INDEX);
        tool.land();
        final int changes = bench.getChanges();

        tool.sort();
        tool.land();
        tool.select(0);
        tool.reorder(0);
        tool.reorder(-1);

        assertEquals(changes, bench.getChanges());
        assertEquals(List.of(), bench.getRefusals());
    }

    /**
     * Test that a place stays in the level: a click out of it adds nothing, a drag stops at its side.
     */
    @Test
    void testOutside()
    {
        final int count = getCheckpoints().size();
        tool.getList().setAdding(true);
        bench.click(-3.0, 5.0);
        bench.click(5.0, 10_000.0);
        tool.getList().setAdding(false);
        assertEquals(count, getCheckpoints().size());

        final double x = tool.getPlaces().getStart().x();
        final double y = tool.getPlaces().getStart().y();
        bench.drag(false, x, y, x - 1_000.0, y);
        assertEquals(0.0, tool.getPlaces().getStart().x());
    }
}
