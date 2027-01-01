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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JPanel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.FileIcon;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests the icons of the editor and the pictures of the files and of the objects ({@link EditorIcon},
 * {@link PictureIcon}, {@link IconCells}, {@link Thumbnails}, {@link DefinitionPictures}).
 */
final class EditorIconTest
{
    /** The sheet of the hero. */
    private static final ResourceKey HERO = new ResourceKey("hero.json");

    /**
     * Draws an icon.
     *
     * @param icon The icon.
     * @return Its image.
     */
    private static BufferedImage draw(Icon icon)
    {
        final BufferedImage image = new BufferedImage(icon.getIconWidth(),
                                                      icon.getIconHeight(),
                                                      BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        icon.paintIcon(new JPanel(), graphics, 0, 0);
        graphics.dispose();
        return image;
    }

    /**
     * Counts the pixels drawn.
     *
     * @param image The image.
     * @return The number of pixels that are not transparent.
     */
    private static int count(BufferedImage image)
    {
        int count = 0;
        for (final int pixel : image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()))
        {
            count += pixel >>> 24 == 0 ? 0 : 1;
        }
        return count;
    }

    /**
     * Waits for the pictures given on the event thread.
     *
     * @throws InterruptedException If interrupted.
     * @throws InvocationTargetException If the event thread failed.
     */
    private static void flush() throws InterruptedException, InvocationTargetException
    {
        EventQueue.invokeAndWait(() ->
        {
            // The pictures read were given before
        });
    }

    /**
     * Test every icon: drawn, its color read on both themes; the kinds and the tools have theirs.
     */
    @Test
    void testIcons()
    {
        for (final EditorIcon icon : EditorIcon.values())
        {
            assertTrue(count(draw(icon)) > 0, icon.name());
            assertNotEquals(icon.getColor(true), icon.getColor(false), icon.name());
        }
        for (final FormatKind kind : FormatKind.values())
        {
            assertNotNull(TreeCells.getIcon(kind));
        }
        for (final LevelTool tool : LevelTool.values())
        {
            assertNotNull(EditorIcon.valueOf(tool.name()));
        }
        assertThrows(IllegalArgumentException.class, () -> IconShape.read("M1 1 X2 2"));
        assertTrue(new ColorIcon(0xFF102030).getIconWidth() >= EditorIcon.OPEN.getIconWidth());
        assertEquals(0xFF102030, draw(new ColorIcon(0xFF102030)).getRGB(8, 8));
    }

    /**
     * Test a picture: its transparent sides cut, reduced or enlarged to its size, none for an empty one.
     */
    @Test
    void testPicture()
    {
        final BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        assertNull(PictureIcon.of(image, 16));
        for (int i = 20; i < 40; i++)
        {
            image.setRGB(i, 30, 0xFFFF0000);
        }

        final PictureIcon icon = PictureIcon.of(image, 16);

        assertEquals(16, icon.size());
        assertTrue(count(draw(icon)) > 0);
        assertEquals(40, icon.resize(40).size());
        assertEquals(40, icon.resize(40).getIconWidth());
    }

    /**
     * Test the cell of a picture: the one of an animation, the one given, or the animation of rest.
     */
    @Test
    void testCells()
    {
        final SpriteSheet sheet = PenSheet.read(new Resources(
                new FileProvider(Projects.EXAMPLES)), HERO).getSheet();
        final String walk = sheet.getAnimationNames().get(0);
        final int first = sheet.getAnimation(walk).getFrame(0);

        assertEquals(first, IconCells.find(sheet, new FileIcon(HERO, walk, FileIcon.CHOSEN)));
        assertEquals(-1, IconCells.find(sheet, new FileIcon(HERO, "none", FileIcon.CHOSEN)));
        assertEquals(1, IconCells.find(sheet, new FileIcon(HERO, null, 1)));
        assertEquals(-1, IconCells.find(sheet, new FileIcon(HERO, null, sheet.getCellCount())));
        assertTrue(IconCells.find(sheet, FileIcon.of(HERO)) >= 0);
    }

    /**
     * Test the pictures of the files: read once, those of a sheet, of an object with a sprite and of a format the game
     * draws; none for a broken one.
     *
     * @param temp The copy of the project.
     * @throws Exception If a file cannot be copied or the event thread failed.
     */
    @Test
    void testThumbnails(@TempDir Path temp) throws Exception
    {
        Projects.copyExamples(temp);
        Files.writeString(temp.resolve("scores.json"), "{\"format\": \"game.scores\", \"version\": 1}");
        Files.writeString(temp.resolve("wrong.json"), "{\"format\": \"game.wrong\", \"version\": 1}");
        final var registry = Projects.engine();
        registry.addFormat("game.scores", file ->
        {
            // Accepted
        });
        registry.addFormat("game.wrong", file ->
        {
            // Accepted
        });
        registry.getFormatData().setIcon("game.scores", root -> new FileIcon(HERO, null, 0));
        registry.getFormatData().setIcon("game.wrong", root -> FileIcon.of(new ResourceKey("missing.json")));
        registry.addObjectSprite(new ResourceKey("objects/hero.json"), HERO, "walk");
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));
        final Thumbnails thumbnails = new Thumbnails(new EditorState());
        final int[] told = new int[1];
        final List<Runnable> waiting = new ArrayList<>();
        thumbnails.setExecutor(waiting::add);
        thumbnails.setListener(() -> told[0]++);

        for (int i = 0; i < 2; i++)
        {
            for (final ProjectFile file : workspace.getFiles())
            {
                thumbnails.get(workspace, file);
            }
            read(waiting);
        }

        assertEquals(3, told[0]);
        assertNotNull(get(thumbnails, workspace, temp, "hero.json"));
        assertNotNull(get(thumbnails, workspace, temp, "objects/hero.json"));
        assertNotNull(get(thumbnails, workspace, temp, "scores.json"));
        assertNull(get(thumbnails, workspace, temp, "wrong.json"));
        assertNull(get(thumbnails, workspace, temp, "objects/ball.json"));
        assertNull(get(thumbnails, workspace, temp, Projects.BROKEN));
        final ObjectSprite sprite = new ObjectSprite(HERO, "walk");
        assertNull(thumbnails.get(workspace.getResources(Projects.getFile(temp, "hero.json")), null));
        assertNull(thumbnails.get(workspace.getResources(Projects.getFile(temp, "hero.json")), sprite));
        read(waiting);
        assertNotNull(thumbnails.get(workspace.getResources(Projects.getFile(temp, "hero.json")), sprite));
        thumbnails.clear();
        assertNull(get(thumbnails, workspace, temp, "hero.json"));
    }

    /**
     * Reads the pictures asked, which are shown only then, whatever the speed of the event thread.
     *
     * @param waiting The readings waiting, emptied.
     * @throws Exception If the event thread failed.
     */
    private static void read(List<Runnable> waiting) throws Exception
    {
        waiting.forEach(Runnable::run);
        waiting.clear();
        flush();
    }

    /**
     * Returns the picture of a file.
     *
     * @param thumbnails The pictures.
     * @param workspace The workspace.
     * @param temp The folder.
     * @param key The key of the file.
     * @return The picture, {@code null} for none.
     */
    private static PictureIcon get(Thumbnails thumbnails, Workspace workspace, Path temp, String key)
    {
        final File file = Projects.getFile(temp, key);
        return thumbnails.get(workspace, workspace.getFile(file));
    }

    /**
     * Test the pictures of the definitions of a level: the sprite of an object file, the icon of the others.
     *
     * @param temp The copy of the project.
     * @throws Exception If a file cannot be copied or the event thread failed.
     */
    @Test
    void testDefinitions(@TempDir Path temp) throws Exception
    {
        Projects.copyExamples(temp);
        final var registry = Projects.engine();
        registry.addObjectSprite(new ResourceKey("objects/hero.json"), HERO, "walk");
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));
        final Thumbnails thumbnails = new Thumbnails(new EditorState());
        final List<Runnable> waiting = new ArrayList<>();
        thumbnails.setExecutor(waiting::add);
        final DefinitionPictures pictures = new DefinitionPictures(workspace, thumbnails);
        final LevelObject hero = new LevelObject(new ResourceKey("objects/hero.json"), null, null, 0.0, 0.0, null);
        final LevelObject other = new LevelObject(new ResourceKey("objects/other.json"), null, null, 0.0, 0.0, null);
        final LevelObject coin = new LevelObject(null, "game:coin", null, 0.0, 0.0, null);

        assertEquals(EditorIcon.OBJECT, pictures.get(hero));
        read(waiting);
        assertEquals(DefinitionPictures.SIZE, ((PictureIcon) pictures.get(hero)).size());
        assertEquals(EditorIcon.OBJECT, pictures.get(other));
        assertEquals(EditorIcon.OBJECT, pictures.get(coin));
        assertFalse(workspace.getFiles().isEmpty());
        assertEquals("coin", DefinitionCells.getName("game:coin"));
        assertEquals("hero", DefinitionCells.getName("objects/hero.json"));
    }
}
