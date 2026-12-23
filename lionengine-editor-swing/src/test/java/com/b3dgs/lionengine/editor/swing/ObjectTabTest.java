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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSplitPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ObjectPreview;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.runtime.Clock;
import com.b3dgs.lionengine.traits.Collidable;

/**
 * Test the tab of an object file without display (object-editors.md "The object definition editor", decisions 8, 13
 * and 14, ADR-0375): the inspector beside the list of the traits and the view of the preview, a trait added and
 * removed each as one group undone as one, a box widened in the inspector seen at the next frame, the sprite chosen
 * kept in the editor's state, the sheet of the sprite followed, the toggles and the view closed with its tab.
 */
final class ObjectTabTest
{
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** The key of the hero object below the folder of the examples. */
    private static final String HERO = "objects/hero.json";
    /** The key of the hero sheet below the folder of the examples. */
    private static final String SHEET = "hero.json";
    /** The transformable trait. */
    private static final String TRANSFORMABLE = "lionengine:transformable";
    /** The collidable trait. */
    private static final String COLLIDABLE = "lionengine:collidable";
    /** The depth trait. */
    private static final String DEPTH = "lionengine:depth";
    /** The walk animation of the hero sheet. */
    private static final String WALK = "walk";
    /** The attack animation of the hero sheet. */
    private static final String ATTACK = "attack";
    /** The pointer of the width of the box of the hero. */
    private static final String BOX_WIDTH = "/traits/" + COLLIDABLE + "/width";
    /** The width of the box after the change, in meters. */
    private static final double WIDER = 2.5;

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The editor's state. */
    private final EditorState state = new EditorState();
    /** The shell. */
    private EditorShell shell = new EditorShell(Projects.engine(), state, dialogs);
    /** Time of the clock of the views, in nanoseconds. */
    private long nanos;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens a copy of the examples in the shell, then a file of it.
     *
     * @param temp The folder of the copy.
     * @param key The key of the file below the folder.
     * @return The file.
     * @throws IOException If a file cannot be copied.
     */
    private File open(Path temp, String key) throws IOException
    {
        if (!Files.exists(temp.resolve(SHEET)))
        {
            Projects.copyExamples(temp);
        }
        final File file = Projects.getFile(temp, key);
        shell.setClock(() -> nanos);
        shell.setInspectorDialogs(component -> questions);
        if (shell.getWorkspace() == null)
        {
            shell.openProject(List.of(temp.toFile()));
        }
        shell.openFile(file);
        return file;
    }

    /**
     * Returns the object tab of a file.
     *
     * @param file The file.
     * @return The tab.
     */
    private ObjectTab tab(File file)
    {
        return ObjectTab.of(shell.getTabs().getContent(file));
    }

    /**
     * Returns the traits of the object file in the document.
     *
     * @param file The file.
     * @return The traits member.
     */
    private JsonObject traits(File file)
    {
        return shell.getWorkspace().getDocument(file).getRoot().get("traits").asObject();
    }

    /**
     * Runs frames of 60 Hz on a view.
     *
     * @param tab The tab.
     * @param frames The number of frames.
     */
    private void run(ObjectTab tab, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            tab.getView().iterate();
            nanos += FRAME_NANOS;
        }
    }

    /**
     * Returns the trait ids shown by the list of the traits.
     *
     * @param tab The tab.
     * @return The ids.
     */
    private static List<String> getIds(ObjectTab tab)
    {
        final List<String> ids = new ArrayList<>();
        for (int i = 0; i < tab.getTraits().getList().getModel().getSize(); i++)
        {
            ids.add(tab.getTraits().getList().getModel().getElementAt(i));
        }
        return ids;
    }

    /**
     * Returns the collidable of the object of a preview.
     *
     * @param preview The preview.
     * @return The collidable, {@code null} if the object has none.
     */
    private static Collidable collidable(ObjectPreview preview)
    {
        final TraitStorage<Collidable> storage = preview.getTraits().getStorage(Collidable.TYPE);
        return storage.has(preview.getObject()) ? storage.get(preview.getObject()) : null;
    }

    /**
     * Returns the pixels of the frame of a view.
     *
     * @param tab The tab.
     * @return A copy of the pixels.
     */
    private static int[] pixels(ObjectTab tab)
    {
        final BufferedImage frame = tab.getView().getFrame();
        return frame.getRGB(0, 0, frame.getWidth(), frame.getHeight(), null, 0, frame.getWidth());
    }

    /**
     * Finds a row of the inspector of a tab by its pointer.
     *
     * @param rows The rows.
     * @param pointer The pointer.
     * @return The row, {@code null} if none.
     */
    private static InspectorRow row(List<InspectorRow> rows, String pointer)
    {
        InspectorRow found = null;
        for (int i = 0; i < rows.size() && found == null; i++)
        {
            final InspectorRow row = rows.get(i);
            found = pointer.equals(row.getPointer()) ? row : row(row.getRows(), pointer);
        }
        return found;
    }

    /**
     * Test the tab: the inspector beside the list of the traits and the view, iterated by the timer of the shell; the
     * table of the tabs gives an object tab for the object format.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPreview(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        final JComponent content = shell.getTabs().getContent(hero);
        final ObjectTab tab = ObjectTab.of(content);

        assertNotNull(tab);
        assertSame(tab, TabContents.getTab(content));
        assertTrue(TabContents.hasPreview(shell.getWorkspace().getRegistry(), shell.getWorkspace().getDocument(hero)));
        assertNull(SheetTab.of(content));
        assertEquals(ObjectTab.NAME_OBJECT, content.getName());
        assertTrue(((JSplitPane) content).getDividerLocation() > 0, "The inspector must have a width");
        assertNotNull(TabContents.getInspector(content));
        assertNotNull(KindsFile.find(content, PreviewPane.NAME_VIEW));
        assertNotNull(KindsFile.find(content, ParticleTab.NAME_CONTROLS));
        assertEquals(1, shell.getViews().size());
        assertTrue(shell.getViews().isRunning());
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(List.of(TRANSFORMABLE, COLLIDABLE), getIds(tab));
        assertNull(tab.getSprite().getSprite());
        assertFalse(tab.getSprite().isGiven());
        assertTrue(KindsFile.find(content, ObjectControls.NAME_CHOOSE).isEnabled());

        final int[] before = pixels(tab);
        run(tab, 2);
        assertFalse(Arrays.equals(before, pixels(tab)), "The shapes must be drawn");
    }

    /**
     * Test a trait added from the trait ids the file does not name and removed, each one group undone as one, the
     * object of the preview following at once; a group the document refuses shown at the list, nothing changed.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTraits(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        final ObjectTab tab = tab(hero);
        final JComponent content = shell.getTabs().getContent(hero);

        questions.setAnswers(DEPTH);
        ((JButton) KindsFile.find(content, TraitList.NAME_ADD)).doClick();
        assertTrue(traits(hero).has(DEPTH));
        assertEquals(List.of(TRANSFORMABLE, COLLIDABLE, DEPTH), getIds(tab));
        assertEquals(DEPTH, tab.getTraits().getList().getSelectedValue());
        assertTrue(questions.getQuestions().get(0).startsWith("choose ["), questions.getQuestions().toString());
        assertFalse(questions.getQuestions().get(0).contains(COLLIDABLE));
        shell.undo();
        assertFalse(traits(hero).has(DEPTH));
        assertEquals(List.of(TRANSFORMABLE, COLLIDABLE), getIds(tab));

        tab.getTraits().getList().setSelectedValue(COLLIDABLE, false);
        ((JButton) KindsFile.find(content, TraitList.NAME_REMOVE)).doClick();
        assertFalse(traits(hero).has(COLLIDABLE));
        assertEquals(List.of(TRANSFORMABLE), getIds(tab));
        assertNull(collidable(tab.getPreview()));
        shell.undo();
        assertTrue(traits(hero).has(COLLIDABLE));
        assertNotNull(collidable(tab.getPreview()));
        assertFalse(tab.getTraits().remove("lionengine:none"));

        questions.setAnswers(TRANSFORMABLE);
        assertFalse(tab.getTraits().add());
        assertTrue(tab.getTraits().getRefusal().isVisible());
        assertTrue(tab.getTraits().getRefusal().getText().startsWith(RefusalLine.NOT_APPLIED));
        assertEquals(List.of(TRANSFORMABLE, COLLIDABLE), getIds(tab));
        questions.setAnswers((String) null);
        assertFalse(tab.getTraits().add());
        assertEquals(2, traits(hero).size());
    }

    /**
     * Test a box widened in the inspector: the object of the preview created again with it, seen at the next frame; a
     * group refused by the reader never reaches the preview.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testWiden(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        final ObjectTab tab = tab(hero);
        final InspectorPanel inspector = TabContents.getInspector(shell.getTabs().getContent(hero));
        run(tab, 1);
        final int[] before = pixels(tab);

        inspector.postValue(row(inspector.getModel().getRows(), BOX_WIDTH), Double.valueOf(WIDER));
        assertEquals(WIDER, traits(hero).get(COLLIDABLE).asObject().get("width").asDouble());
        assertEquals(WIDER, collidable(tab.getPreview()).getWidth());
        run(tab, 1);
        assertFalse(Arrays.equals(before, pixels(tab)), "The wider box must be drawn");

        assertTrue(tab.reload(shell.getWorkspace().getDocument(hero)));
        assertFalse(tab.getRefusal().isVisible());
    }

    /**
     * Test the sprite chosen: none at first, a sheet of the project and one of its animations asked, drawn and kept in
     * the editor's state, restored in a new tab and in the state written and read again; none chosen forgets it;
     * a cancel changes nothing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or the state written.
     */
    @Test
    void testSprite(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        final ObjectTab tab = tab(hero);
        assertEquals(List.of(SHEET), tab.getSprite().getSheets());

        questions.setAnswers(SHEET, ATTACK);
        ((JButton) KindsFile.find(shell.getTabs().getContent(hero), ObjectControls.NAME_CHOOSE)).doClick();
        final ObjectSprite attack = new ObjectSprite(new ResourceKey(SHEET), ATTACK);
        assertEquals(attack, tab.getPreview().getObjectSprite());
        assertEquals(attack, state.getObjectSprite(hero));
        final JComponent first = shell.getTabs().getContent(hero);
        final JLabel shown = (JLabel) KindsFile.find(first, ObjectControls.NAME_SPRITE_SHOWN);
        assertEquals(ObjectControls.SPRITE + "hero.json, attack", shown.getText());
        assertEquals(List.of("choose [None, hero.json]", "choose [walk, attack]"), questions.getQuestions());

        final File file = temp.resolve("state.json").toFile();
        state.write(file);
        shell.close(hero);
        shell.closeViews();
        shell = new EditorShell(Projects.engine(), EditorState.read(file), dialogs);
        open(temp, HERO);
        assertEquals(attack, tab(hero).getPreview().getObjectSprite());
        assertFalse(tab(hero).getRefusal().isVisible());

        questions.setAnswers((String) null);
        assertFalse(tab(hero).chooseSprite());
        questions.setAnswers(SHEET, null);
        assertFalse(tab(hero).chooseSprite());
        assertEquals(attack, tab(hero).getPreview().getObjectSprite());
        questions.setAnswers(SpriteChoice.NONE);
        assertTrue(tab(hero).chooseSprite());
        assertNull(tab(hero).getPreview().getObjectSprite());
        assertNull(shell.getState().getObjectSprite(hero));
        final JComponent content = shell.getTabs().getContent(hero);
        final JLabel none = (JLabel) KindsFile.find(content, ObjectControls.NAME_SPRITE_SHOWN);
        assertEquals(ObjectControls.NO_SPRITE, none.getText());
    }

    /**
     * Test the sprite refused: a sheet without animations, a sheet that cannot be read, an animation the sheet lacks,
     * each shown below the view, the sprite unchanged.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or written.
     */
    @Test
    void testSpriteRefused(@TempDir Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        Files.writeString(temp.resolve("still.json"), """
            {"format": "lionengine.sheet", "version": 1, "image": "hero.png", "cellWidth": 16, "cellHeight": 16}
            """, StandardCharsets.UTF_8);
        state.setObjectSprite(Projects.getFile(temp, HERO), new ObjectSprite(new ResourceKey(SHEET), "jump"));
        final File hero = open(temp, HERO);
        final ObjectTab tab = tab(hero);
        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(ObjectTab.SPRITE_REFUSED), tab.getRefusal().getText());
        assertNull(tab.getPreview().getObjectSprite());

        questions.setAnswers("still.json");
        assertFalse(tab.chooseSprite());
        assertEquals(ObjectTab.SPRITE_REFUSED + SpriteChoice.NO_ANIMATION + "still.json", tab.getRefusal().getText());

        Files.delete(temp.resolve(SHEET));
        questions.setAnswers(SHEET);
        assertFalse(tab.chooseSprite());
        assertTrue(tab.getRefusal().getText().contains(SpriteChoice.UNREADABLE), tab.getRefusal().getText());
        assertNull(tab.getPreview().getObjectSprite());
    }

    /**
     * Test the sheet of the sprite followed: a change of its open document read by the object tab, the sheet read from
     * its file again once closed; a change of another file ignored.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFollowSheet(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        questions.setAnswers(SHEET, WALK);
        assertTrue(tab(hero).chooseSprite());
        final File sheet = open(temp, SHEET);
        final ObjectPreview preview = tab(hero).getPreview();
        final Object before = preview.getSprite();

        shell.getWorkspace()
             .apply(sheet,
                    new OperationGroup(List.of(Operation.replace("/animations/walk/frameDuration", 0.2)), "walk"));
        assertNotSame(before, preview.getSprite());
        assertEquals(WALK, preview.getObjectSprite().animation());
        final Object changed = preview.getSprite();

        final Workspace workspace = shell.getWorkspace();
        assertFalse(TabContents.follow(shell.getTabs().getContent(hero), Projects.getFile(temp, "objects/ball.json"),
                                       null));
        assertSame(changed, preview.getSprite());
        dialogs.setSave(Answer.DISCARD);
        shell.close(sheet);
        assertNull(workspace.getDocument(sheet));
        assertNotSame(changed, preview.getSprite());
        assertFalse(TabContents.follow(new JButton(), sheet, null));
    }

    /**
     * Test the sprite given by the launcher: drawn without a choice, read from the open document of its sheet, the
     * button of the choice disabled.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testGivenSprite(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = Projects.engine();
        registry.addObjectSprite(new ResourceKey(HERO), new ResourceKey(SHEET), WALK);
        shell = new EditorShell(registry, state, dialogs);
        open(temp, SHEET);
        final File hero = open(temp, HERO);
        final ObjectTab tab = tab(hero);

        assertTrue(tab.getSprite().isGiven());
        assertEquals(new ObjectSprite(new ResourceKey(SHEET), WALK), tab.getPreview().getObjectSprite());
        assertFalse(KindsFile.find(shell.getTabs().getContent(hero), ObjectControls.NAME_CHOOSE).isEnabled());
        assertFalse(tab.chooseSprite());
        assertNull(state.getObjectSprite(hero));
    }

    /**
     * Test the controls: the toggles of the shapes and of the sprite, play and pause, one step, the background.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testControls(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        final JComponent content = shell.getTabs().getContent(hero);
        final ObjectTab tab = tab(hero);
        final EngineView view = tab.getView().getView();

        ((JCheckBox) KindsFile.find(content, ObjectControls.NAME_SHAPES)).doClick();
        assertFalse(tab.getPreview().isShapesVisible());
        ((JCheckBox) KindsFile.find(content, ObjectControls.NAME_SPRITE)).doClick();
        assertFalse(tab.getPreview().isSpriteVisible());
        ((JCheckBox) KindsFile.find(content, ObjectControls.NAME_SHAPES)).doClick();
        assertTrue(tab.getPreview().isShapesVisible());
        ((JButton) KindsFile.find(content, ViewControls.NAME_PLAY)).doClick();
        assertTrue(view.isPaused());
        ((JButton) KindsFile.find(content, ViewControls.NAME_STEP)).doClick();
        assertEquals(1L, view.getSteps());
        questions.setColor(Integer.valueOf(0xFF102030));
        ((JButton) KindsFile.find(content, ViewControls.NAME_BACKGROUND)).doClick();
        assertEquals(0x102030, tab.getPreview().getBackground());
        assertEquals(ViewControls.MAX_ZOOM, ObjectPreview.MAX_ZOOM);
        assertEquals(ViewControls.MIN_ZOOM, ObjectPreview.MIN_ZOOM);
    }

    /**
     * Test the view closed with its tab, the timer stopped; an object the reader refuses refused by the view.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testClose(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp, HERO);
        final ObjectTab tab = tab(hero);

        shell.close(hero);

        assertFalse(shell.getTabs().contains(hero));
        assertEquals(0, shell.getViews().size());
        assertFalse(shell.getViews().isRunning());
        assertFalse(tab.getView().getView().isActive());

        final Workspace workspace = new Workspace(Projects.engine(), List.of(temp.toFile()));
        workspace.open(hero);
        final Clock clock = () -> nanos;
        final ViewPanel view = PreviewViews.open(workspace, hero, clock);
        assertInstanceOf(ObjectPreview.class, view.getView().getScene());
        view.close();
        assertFalse(view.getView().isActive());
        final File folder = temp.toFile();
        final JButton inspector = new JButton();
        assertThrows(IllegalArgumentException.class,
                     () -> TabContents.createPreview(inspector, workspace, folder, questions, clock, state));
    }
}
