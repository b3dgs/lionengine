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
package com.b3dgs.lionengine.showcase.fell.app.audio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.audio.Audio;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.showcase.fell.ArmorGrade;
import com.b3dgs.lionengine.showcase.fell.Combo;
import com.b3dgs.lionengine.showcase.fell.Duel;
import com.b3dgs.lionengine.showcase.fell.DuelEvent;
import com.b3dgs.lionengine.showcase.fell.EventKind;
import com.b3dgs.lionengine.showcase.fell.FeatKind;
import com.b3dgs.lionengine.showcase.fell.Fights;
import com.b3dgs.lionengine.showcase.fell.Intent;
import com.b3dgs.lionengine.showcase.fell.Loadout;
import com.b3dgs.lionengine.showcase.fell.MatchSettings;
import com.b3dgs.lionengine.showcase.fell.Move;
import com.b3dgs.lionengine.showcase.fell.Side;
import com.b3dgs.lionengine.showcase.fell.Tuning;
import com.b3dgs.lionengine.showcase.fell.Weapon;
import com.b3dgs.lionengine.showcase.fell.Zone;
import com.b3dgs.lionengine.showcase.fell.app.audio.SoundRig.Heard;

/**
 * Tests the sounds of Crimson Fell on scripted duels, over the fake audio backend: the sound of each event, its place
 * and its strength, the blood, the match, the music, the weather, the volumes and the silence (REQ-DOC-001, ADR-0504).
 */
final class SoundsTest
{
    /** Distance of a fight, within the reach of every weapon. */
    private static final double NEAR = 1.2;
    /** Distance no weapon reaches from. */
    private static final double FAR = 5.0;
    /** Precision of a value. */
    private static final double PRECISION = 1.0e-9;

    /** Loops: the music, the wind, the rain, the gale and the battle. */
    private static final int LOOPS = 5;
    /** Rank of the loop of the rain. */
    private static final int RAIN = 2;
    /** Rank of the loop of the gale. */
    private static final int GALE = 3;
    /** Rank of the loop of the battle. */
    private static final int BATTLE = 4;
    /** Steps from silence to the strongest weather, and back. */
    private static final int RISE = 60;

    /** Sounds. */
    private final SoundRig rig = new SoundRig();

    /**
     * Creates the test.
     */
    SoundsTest()
    {
        super();
    }

    /**
     * Returns a loadout without a shield.
     *
     * @param weapon The weapon.
     * @param armor The grade of the armor.
     * @return The loadout.
     */
    private static Loadout with(Weapon weapon, ArmorGrade armor)
    {
        return Loadout.of(weapon, false, armor);
    }

    /**
     * Starts a fight whose soldiers are within reach.
     *
     * @param left The loadout of the left soldier.
     * @param right The loadout of the right soldier.
     * @return The fight.
     */
    private static Fights fight(Loadout left, Loadout right)
    {
        final Fights fight = new Fights(left, right, 2);
        fight.face(NEAR);
        return fight;
    }

    /**
     * Plays a fight until something happens, and the sounds of that step alone. A strike that lands at once is heard
     * with its swing, left out here unless it is what is waited for.
     *
     * @param fight The fight.
     * @param kind What happens.
     * @param blood {@code true} for the sounds of blood.
     * @param cuts {@code true} for the sound of a cut.
     * @return What is heard in that step.
     */
    private List<Heard> hear(Fights fight, EventKind kind, boolean blood, boolean cuts)
    {
        fight.until(kind);
        rig.listen();
        rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, blood, cuts);
        final List<Heard> heard = rig.listen();
        return kind == EventKind.SWING ? heard : withoutSwings(heard);
    }

    /**
     * Leaves the swings out.
     *
     * @param heard What is heard.
     * @return The rest.
     */
    private static List<Heard> withoutSwings(List<Heard> heard)
    {
        return heard.stream().filter(sound -> !sound.file().startsWith("swing")).toList();
    }

    /**
     * Returns the names of the files heard.
     *
     * @param heard What is heard.
     * @return The names.
     */
    private static List<String> files(List<Heard> heard)
    {
        return heard.stream().map(Heard::file).toList();
    }

    /**
     * The swing of a two-hand weapon is heavier.
     *
     * @param weapon The weapon.
     * @param file The file.
     */
    @ParameterizedTest
    @CsvSource({"SWORD, swing-light", "AXE, swing-light", "GREATSWORD, swing-heavy", "GREATAXE, swing-heavy"})
    void testSwing(Weapon weapon, String file)
    {
        final Fights fight = fight(with(weapon, ArmorGrade.NONE), Loadout.DEFAULT);
        fight.face(FAR);
        fight.attack(Side.LEFT, Zone.MID);

        assertEquals(List.of(file), files(hear(fight, EventKind.SWING, true, true)));
    }

    /**
     * A hit sounds as the armor of its zone.
     *
     * @param armor The armor of the soldier hit.
     * @param kind The event.
     * @param file The first file of the armor.
     */
    @ParameterizedTest
    @CsvSource({"NONE, HIT_FLESH, flesh-1", "LEATHER, HIT_LEATHER, leather", "PLATE, HIT_PLATE, plate-1"})
    void testHit(ArmorGrade armor, EventKind kind, String file)
    {
        final Fights fight = fight(with(Weapon.SWORD, ArmorGrade.NONE), with(Weapon.SWORD, armor));
        fight.attack(Side.LEFT, Zone.MID);

        assertTrue(files(hear(fight, kind, true, true)).contains(file));
    }

    /**
     * A guard sounds as what stops the strike, and an axe bites the wood of a shield.
     *
     * @param weapon The weapon of the attacker.
     * @param shield {@code true} for a guard with a shield.
     * @param file The first file of the guard.
     */
    @ParameterizedTest
    @CsvSource({"SWORD, true, shield-1", "AXE, true, chop", "GREATAXE, true, chop", "AXE, false, clang-1"})
    void testBlock(Weapon weapon, boolean shield, String file)
    {
        final Fights fight = fight(with(weapon, ArmorGrade.NONE),
                                   Loadout.of(Weapon.SWORD, shield, ArmorGrade.LEATHER));
        fight.guard(Side.RIGHT, Zone.LOW);
        fight.steps(30);
        fight.attack(Side.LEFT, Zone.LOW);

        final EventKind kind = shield ? EventKind.BLOCK_SHIELD : EventKind.BLOCK_WEAPON;
        assertTrue(files(hear(fight, kind, true, true)).contains(file));
    }

    /**
     * A guard raised at the last moment rings at its own pitch.
     */
    @Test
    void testParry()
    {
        final Fights fight = fight(with(Weapon.GREATAXE, ArmorGrade.NONE), Loadout.DEFAULT);
        fight.attack(Side.LEFT, Zone.MID);
        fight.steps(Fights.count(fight.getLeft().getLoadout().getWindup(Zone.MID)) - 2);
        fight.guard(Side.RIGHT, Zone.MID);

        final Heard parry = hear(fight, EventKind.PARRY, true, true).getLast();
        assertEquals("parry", parry.file());
        assertEquals(1.0, parry.pitch(), 0.0);
        assertEquals(1.0, parry.gain(), PRECISION);
    }

    /**
     * Two strikes of the same zone clash, heard between the soldiers.
     */
    @Test
    void testClash()
    {
        final Fights fight = fight(with(Weapon.SWORD, ArmorGrade.NONE), with(Weapon.SWORD, ArmorGrade.NONE));
        fight.attack(Side.LEFT, Zone.MID);
        fight.attack(Side.RIGHT, Zone.MID);

        final Heard clash = hear(fight, EventKind.CLASH, true, true).getLast();
        assertEquals("clash", clash.file());
        assertEquals(0.0, clash.pan(), 0.01);
    }

    /**
     * The shield that splinters and the guard that breaks are heard after the blow.
     */
    @Test
    void testBroken()
    {
        final Fights shield = fight(with(Weapon.GREATAXE, ArmorGrade.NONE), Loadout.DEFAULT);
        shield.guard(Side.RIGHT, Zone.LOW);
        shield.steps(30);
        shield.attack(Side.LEFT, Zone.LOW);
        final List<String> broken = files(hear(shield, EventKind.SHIELD_BROKEN, true, true));
        assertEquals(List.of("chop", "shield-break"), broken.subList(0, 2));

        final Fights guard = fight(with(Weapon.GREATAXE, ArmorGrade.NONE), with(Weapon.SWORD, ArmorGrade.PLATE));
        guard.guard(Side.RIGHT, Zone.LOW);
        for (int i = 0; i < 600 && guard.count(EventKind.GUARD_BROKEN) == 0; i++)
        {
            guard.face(NEAR);
            guard.attack(Side.LEFT, Zone.LOW);
            guard.step();
        }
        rig.getSounds().play(guard.getDuel(), 0.0, SoundRig.HALF, true);
        final List<String> gasp = rig.listenFiles();
        assertTrue(gasp.indexOf("exhausted") > gasp.indexOf("clang-1"), gasp.toString());
    }

    /**
     * A hop, its landing and the steps of a walk are heard, the steps quieter than anything.
     */
    @Test
    void testMotion()
    {
        final Fights fight = fight(with(Weapon.SWORD, ArmorGrade.NONE), Loadout.DEFAULT);
        fight.face(FAR);
        fight.getIntent(Side.LEFT).setJump(true);
        assertEquals("jump", hear(fight, EventKind.JUMP, true, true).getFirst().file());
        final Heard land = hear(fight, EventKind.LAND, true, true).getFirst();
        assertEquals("land", land.file());

        fight.getIntent(Side.LEFT).setWalk(1.0);
        final Heard step = hear(fight, EventKind.STEP, true, true).getFirst();
        assertEquals("step-1", step.file());
        assertEquals("step-2", hear(fight, EventKind.STEP, true, true).getFirst().file());
        assertTrue(step.gain() <= 0.5 && step.gain() < land.gain());
    }

    /**
     * A soldier without the endurance of an attack breathes out, once for the keys pressed while it is heard.
     */
    @Test
    void testTired()
    {
        final Fights fight = fight(with(Weapon.GREATAXE, ArmorGrade.PLATE), Loadout.DEFAULT);
        fight.face(FAR);
        final List<String> heard = new ArrayList<>();
        for (int i = 0; i < 600 && fight.count(EventKind.TIRED) < 5; i++)
        {
            fight.attack(Side.LEFT, Zone.HIGH);
            rig.steps(fight, 1);
            heard.addAll(rig.listenFiles());
        }

        assertEquals(5, fight.count(EventKind.TIRED));
        assertEquals(1, heard.stream().filter("exhausted"::equals).count());
    }

    /**
     * An event is heard from its place in the frame, fully on a side at its edge and beyond.
     */
    @Test
    void testPan()
    {
        final Fights fight = fight(with(Weapon.SWORD, ArmorGrade.NONE), with(Weapon.SWORD, ArmorGrade.NONE));
        fight.attack(Side.LEFT, Zone.MID);
        final DuelEvent hit = fight.until(EventKind.HIT_FLESH);
        final double[][] frames =
        {
            {hit.getX(), 5.0, 0.0}, {hit.getX() - 2.0, 4.0, 0.5}, {hit.getX() + 5.0, 5.0, -1.0},
            {hit.getX() - 9.0, 5.0, 1.0}
        };
        for (final double[] frame : frames)
        {
            rig.getSounds().play(fight.getDuel(), frame[0], frame[1], true);
            assertEquals(frame[2], rig.listen().getLast().pan(), PRECISION);
        }
    }

    /**
     * A stronger blow is louder and lower, and a voice keeps the gain and the pan it started with.
     */
    @Test
    void testStrength()
    {
        final Loadout sword = with(Weapon.SWORD, ArmorGrade.LEATHER);
        final Fights weak = fight(sword, sword);
        weak.attack(Side.LEFT, Zone.LOW);
        final Heard soft = hear(weak, EventKind.HIT_LEATHER, true, true).getLast();
        final Fights strong = fight(with(Weapon.GREATAXE, ArmorGrade.NONE), sword);
        strong.attack(Side.LEFT, Zone.HIGH);
        final Heard hard = hear(strong, EventKind.HIT_LEATHER, true, true).getLast();

        assertEquals(soft.file(), hard.file());
        assertTrue(hard.gain() > soft.gain());
        assertTrue(hard.pitch() < soft.pitch());
        assertTrue(hard.gain() <= 1.0);
        final int first = rig.getBackend().getPlayingVoices().get(1).intValue();
        assertEquals(soft.gain(), rig.getBackend().getGain(first), PRECISION);
        assertEquals(soft.pitch(), rig.getBackend().getPitch(first), PRECISION);
    }

    /**
     * The files of a family are played in turn, never the same twice in a row, and the same match sounds the same.
     */
    @Test
    void testVariants()
    {
        final List<Heard> once = playClangs(rig);
        final List<Heard> again = playClangs(new SoundRig());
        assertEquals(once, again);
        assertEquals(List.of("clang-1", "clang-2", "clang-3", "clang-1", "clang-2", "clang-3", "clang-1"), files(once));
        assertNotEquals(once.get(0).pitch(), once.get(3).pitch());
    }

    /**
     * Plays the same guard several times.
     *
     * @param sounds The sounds.
     * @return What is heard.
     */
    private static List<Heard> playClangs(SoundRig sounds)
    {
        final Loadout sword = with(Weapon.SWORD, ArmorGrade.NONE);
        final Fights fight = fight(sword, sword);
        fight.guard(Side.RIGHT, Zone.LOW);
        fight.steps(30);
        fight.attack(Side.LEFT, Zone.LOW);
        fight.until(EventKind.BLOCK_WEAPON);
        for (int i = 0; i < 7; i++)
        {
            sounds.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, true);
        }
        return withoutSwings(sounds.listen());
    }

    /**
     * The blow that kills cuts, or only hits, and the blood follows a moment after, if they are shown.
     *
     * @param blood {@code true} for blood.
     * @param cuts {@code true} for cuts.
     * @param file The file of the blow.
     * @param delay The steps to the blood, {@code 0} for none.
     */
    @ParameterizedTest
    @CsvSource({"true, true, sever, 18", "true, false, flesh-1, 6", "false, false, flesh-1, 0"})
    void testDeath(boolean blood, boolean cuts, String file, int delay)
    {
        final Fights fight = new Fights(with(Weapon.GREATAXE, ArmorGrade.NONE),
                                        with(Weapon.SWORD, ArmorGrade.LEATHER),
                                        2);
        for (int i = 0; i < 2000 && fight.count(EventKind.DEATH) == 0; i++)
        {
            fight.face(NEAR);
            fight.attack(Side.LEFT, Zone.HIGH);
            fight.step();
        }
        rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, blood, cuts);
        assertEquals(List.of("leather", file, "bell"), files(withoutSwings(rig.listen())));

        int spurt = 0;
        for (int i = 1; i <= Sounds.CUT_DELAY + 1; i++)
        {
            fight.step();
            rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, blood, cuts);
            if (rig.listenFiles().contains("spurt"))
            {
                spurt = i;
            }
        }
        assertEquals(delay, spurt);

        final List<String> fall = files(hear(fight, EventKind.FALL, blood, cuts));
        assertEquals(List.of("body-fall"), fall);
    }

    /**
     * The short form plays both the blood and the cut with gore, and neither without.
     */
    @Test
    void testGore()
    {
        for (final boolean gore : new boolean[] {true, false})
        {
            final Fights fight = new Fights(with(Weapon.GREATAXE, ArmorGrade.NONE), Loadout.DEFAULT, 1);
            for (int i = 0; i < 2000 && fight.count(EventKind.DEATH) == 0; i++)
            {
                fight.face(NEAR);
                fight.attack(Side.LEFT, Zone.MID);
                fight.step();
            }
            final List<String> heard = new ArrayList<>();
            for (int i = 0; i < 100; i++)
            {
                rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, gore);
                heard.addAll(rig.listenFiles());
                fight.step();
                rig.advance();
            }
            assertEquals(gore, heard.contains("sever"));
            assertEquals(gore, heard.contains("spurt"));
        }
    }

    /**
     * A round opens with the horn and starts with its signal; its last seconds are told by a warning, then by a drum
     * louder and louder; its end rings the bell once, although its clock is at zero in the same step.
     */
    @Test
    void testRound()
    {
        final Duel duel = new Duel();
        duel.start(new MatchSettings(Loadout.DEFAULT, Loadout.DEFAULT, null, null, 1, 0L));
        final Intent none = new Intent();
        final List<Heard> heard = new ArrayList<>();
        while (heard.stream().noneMatch(sound -> "bell".equals(sound.file())))
        {
            duel.update(none, none, Fights.STEP);
            rig.advance();
            rig.getSounds().play(duel, 0.0, SoundRig.HALF, true);
            heard.addAll(rig.listen());
        }

        final List<Heard> told = heard.stream().filter(sound -> !sound.file().startsWith("step")).toList();
        assertEquals(List.of("horn", "fight", "warning"), files(told.subList(0, 3)));
        final List<Heard> drums = told.subList(3, told.size() - 1);
        assertEquals(Tuning.WARNING_SECONDS - 1, drums.size());
        for (int i = 0; i < drums.size(); i++)
        {
            assertEquals("drum", drums.get(i).file());
            assertTrue(i == 0 || drums.get(i).gain() > drums.get(i - 1).gain());
        }
        assertTrue(told.stream().allMatch(sound -> Double.compare(sound.pan(), 0.0) == 0
                                                   && Double.compare(sound.pitch(), 1.0) == 0));
    }

    /**
     * The fanfare of a match follows its last blow and its bell; a match that starts before it silences it.
     */
    @Test
    void testVictory()
    {
        final Fights fight = new Fights(with(Weapon.GREATAXE, ArmorGrade.NONE), Loadout.DEFAULT, 1);
        for (int i = 0; i < 2000 && fight.count(EventKind.MATCH_WON) == 0; i++)
        {
            fight.face(NEAR);
            fight.attack(Side.LEFT, Zone.MID);
            fight.step();
        }
        rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, true);
        assertFalse(rig.listenFiles().contains("victory"));
        rig.steps(fight, Sounds.VICTORY_DELAY - 1);
        assertFalse(rig.listenFiles().contains("victory"));
        rig.steps(fight, 1);
        assertTrue(rig.listenFiles().contains("victory"));

        fight.getDuel().start(fight.getDuel().getSettings());
        rig.steps(fight, 5);
        assertEquals(List.of("horn"), rig.listenFiles().subList(0, 1));
    }

    /**
     * What a match put off is forgotten by the round that opens.
     */
    @Test
    void testForget()
    {
        final Fights fight = new Fights(with(Weapon.GREATAXE, ArmorGrade.NONE), Loadout.DEFAULT, 1);
        for (int i = 0; i < 2000 && fight.count(EventKind.MATCH_WON) == 0; i++)
        {
            fight.face(NEAR);
            fight.attack(Side.LEFT, Zone.MID);
            fight.step();
        }
        rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, true);
        fight.getDuel().start(fight.getDuel().getSettings());
        rig.listen();
        rig.steps(fight, 2 * Sounds.VICTORY_DELAY);

        final List<String> heard = rig.listenFiles();
        assertFalse(heard.contains("victory"));
        assertFalse(heard.contains("spurt"));
    }

    /**
     * Plays a fight until a feat, and the sounds of that step alone.
     *
     * @param fight The fight.
     * @param kind The feat.
     * @return The names of what is heard in that step.
     */
    private List<String> hear(Fights fight, FeatKind kind)
    {
        fight.step();
        fight.until(duel -> has(duel, kind));
        rig.listen();
        rig.getSounds().play(fight.getDuel(), 0.0, SoundRig.HALF, true);
        return rig.listenFiles();
    }

    /**
     * Tells whether the last step has a feat.
     *
     * @param duel The duel.
     * @param kind The feat.
     * @return {@code true} if it has.
     */
    private static boolean has(Duel duel, FeatKind kind)
    {
        boolean found = false;
        for (int i = 0; i < duel.getFeatCount(); i++)
        {
            found |= duel.getFeat(i).getKind() == kind;
        }
        return found;
    }

    /**
     * A combination is heard as it is ready, as its special attack starts and as it lands, each with a sound of its
     * own over those of the blow; its end is not heard.
     *
     * @param combo The combination.
     * @param file The file of its special attack.
     */
    @ParameterizedTest
    @CsvSource({"SCYTHE, scythe", "SPLITTER, splitter", "LUNGE, lunge", "CRUSHER, crusher"})
    void testCombo(Combo combo, String file)
    {
        final Fights fight = fight(with(Weapon.SWORD, ArmorGrade.NONE), with(Weapon.SWORD, ArmorGrade.PLATE));
        fight.attack(Side.LEFT, combo.getZone(0));
        fight.until(EventKind.SWING);
        fight.until(duel -> fight.getLeft().getMove() == Move.STAND);
        fight.face(NEAR);
        fight.attack(Side.LEFT, combo.getZone(1));
        assertEquals(1, Collections.frequency(hear(fight, FeatKind.COMBO_READY), "combo-ready"));

        fight.until(duel -> fight.getLeft().getMove() == Move.RECOVER);
        fight.face(NEAR);
        fight.attack(Side.LEFT, combo.getZone(2));
        assertEquals(List.of("special-start"), hear(fight, FeatKind.SPECIAL_START));
        final List<String> blow = hear(fight, FeatKind.SPECIAL_LANDED);
        assertEquals(1, Collections.frequency(blow, file));
        assertTrue(blow.stream().anyMatch(sound -> sound.startsWith("plate")), "Over the blow");
        assertTrue(hear(fight, FeatKind.SPECIAL_END).stream().allMatch(sound -> sound.startsWith("step")));
    }

    /**
     * A counterattack is heard as it starts and as it lands.
     */
    @Test
    void testCounter()
    {
        final Fights fight = fight(Loadout.DEFAULT, Loadout.DEFAULT);
        fight.guard(Side.RIGHT, Zone.MID);
        fight.steps(20);
        fight.attack(Side.LEFT, Zone.MID);
        fight.until(EventKind.BLOCK_SHIELD);
        fight.getIntent(Side.RIGHT).setBlock(false);
        fight.face(NEAR);
        fight.steps(10);
        fight.attack(Side.RIGHT, Zone.MID);

        assertEquals(List.of("counter-start"), hear(fight, FeatKind.COUNTER_START));
        assertEquals(1, Collections.frequency(hear(fight, FeatKind.COUNTER_LANDED), "counter-hit"));
    }

    /**
     * The sounds of the menu are in the middle; a cut head and a crow are heard from their place, as loud as asked.
     */
    @Test
    void testAsked()
    {
        final Sounds sounds = rig.getSounds();
        sounds.playMenu();
        sounds.playSelect();
        sounds.playHeadBounce(-0.5, 0.5);
        sounds.playCrow(3.0, 1.0);

        final List<Heard> heard = rig.listen();
        assertEquals(List.of("menu", "select", "head-bounce", "crow"), files(heard));
        assertEquals(0.0, heard.get(0).pan(), 0.0);
        assertEquals(-0.5, heard.get(2).pan(), PRECISION);
        assertEquals(0.5, heard.get(2).gain(), PRECISION);
        assertEquals(1.0, heard.get(3).pan(), PRECISION);
    }

    /**
     * The music and the wind loop from their start, once, under the effects; a pause muffles both, and the volume of
     * the music is that of both.
     */
    @Test
    void testMusic()
    {
        final Sounds sounds = rig.getSounds();
        final FakeAudioBackend backend = rig.getBackend();
        assertTrue(backend.getStreamVoices().isEmpty());
        sounds.startMusic();
        sounds.startMusic();

        final List<Integer> loops = backend.getStreamVoices();
        assertEquals(LOOPS, loops.size());
        final int music = loops.get(0).intValue();
        final int wind = loops.get(1).intValue();
        assertEquals(Ambience.MUSIC_GAIN, backend.getGain(music), PRECISION);
        assertEquals(Ambience.WIND_GAIN, backend.getGain(wind), PRECISION);

        sounds.setMuffled(true);
        assertEquals(Sounds.MUFFLED, backend.getLowPass(music), 0.0);
        assertEquals(Sounds.MUFFLED, backend.getLowPass(wind), 0.0);
        sounds.setMuffled(false);
        assertEquals(Audio.NO_LOW_PASS, backend.getLowPass(music), 0.0);

        sounds.setVolumes(5, 2, 10);
        assertEquals(Ambience.MUSIC_GAIN / 2.0, backend.getGain(music), PRECISION);
        sounds.playHeadBounce(0.0, 1.0);
        assertEquals(0.2, rig.listenOne().gain(), PRECISION);
    }

    /**
     * Gives the same weather for several steps.
     *
     * @param sounds The sounds.
     * @param rain The strength of the rain.
     * @param wind The strength of the wind.
     * @param steps The number of steps.
     */
    private static void blow(Sounds sounds, double rain, double wind, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            sounds.setWeather(rain, wind);
        }
    }

    /**
     * The loops of the weather wait in silence, paused, rise to the strengths given without a jump, and are paused
     * again once they faded; the music and the wind go on.
     */
    @Test
    void testWeather()
    {
        final Sounds sounds = rig.getSounds();
        final FakeAudioBackend backend = rig.getBackend();
        sounds.startMusic();
        final int rain = backend.getStreamVoices().get(RAIN).intValue();
        final int gale = backend.getStreamVoices().get(GALE).intValue();
        assertTrue(backend.isPaused(rain) && backend.isPaused(gale));
        blow(sounds, 0.0, Ambience.CALM, RISE);
        assertTrue(backend.isPaused(rain) && backend.isPaused(gale), "A calm day");

        double last = 0.0;
        for (int i = 0; i < RISE; i++)
        {
            sounds.setWeather(1.0, 1.0);
            assertTrue(backend.getGain(rain) > last && backend.getGain(rain) - last < 0.01, "No jump");
            last = backend.getGain(rain);
        }
        assertFalse(backend.isPaused(rain) || backend.isPaused(gale));
        assertEquals(Ambience.RAIN_GAIN, backend.getGain(rain), PRECISION);
        assertEquals(Ambience.GALE_GAIN, backend.getGain(gale), PRECISION);

        blow(sounds, 0.25, 1.0, RISE);
        final double drizzle = backend.getGain(rain);
        assertTrue(drizzle > Ambience.RAIN_GAIN * 0.25 && drizzle < Ambience.RAIN_GAIN * 0.5);
        assertFalse(backend.isPaused(gale));
        blow(sounds, 0.0, 0.0, RISE);
        assertTrue(backend.isPaused(rain) && backend.isPaused(gale));
        assertEquals(0.0, backend.getGain(rain), 0.0);
        final int music = backend.getStreamVoices().getFirst().intValue();
        assertFalse(backend.isPaused(music));
        assertEquals(Ambience.MUSIC_GAIN, backend.getGain(music), PRECISION);
    }

    /**
     * The weather follows the volume of the music and is muffled with it; strengths out of their range are brought
     * back; a weather that began without an output, or on another one, is heard at once on the new one.
     */
    @Test
    void testWeatherGroup()
    {
        final Sounds sounds = new Sounds(PackagedResources.create(Duel.class));
        blow(sounds, 5.0, 5.0, RISE);
        sounds.startMusic();
        blow(sounds, 5.0, 5.0, 1);
        final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
        sounds.attach(backend);
        final int rain = backend.getStreamVoices().get(RAIN).intValue();
        assertFalse(backend.isPaused(rain));
        assertEquals(Ambience.RAIN_GAIN, backend.getGain(rain), PRECISION);

        sounds.setVolumes(1, 2, 2);
        assertEquals(Ambience.RAIN_GAIN / 2.0, backend.getGain(rain), PRECISION);
        sounds.setMuffled(true);
        assertEquals(Sounds.MUFFLED, backend.getLowPass(rain), 0.0);

        sounds.release();
        assertDoesNotThrow(() -> sounds.setWeather(0.0, 0.0));
        assertEquals(0, backend.getPlayingCount());
    }

    /**
     * Gives the same battle for several steps.
     *
     * @param sounds The sounds.
     * @param strength The strength.
     * @param steps The number of steps.
     */
    private static void fightFar(Sounds sounds, double strength, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            sounds.setBattle(strength);
        }
    }

    /**
     * The battle waits in silence, paused, follows its strength without a jump, and is paused again once it faded; it
     * is asked for once.
     */
    @Test
    void testBattle()
    {
        final Sounds sounds = rig.getSounds();
        final FakeAudioBackend backend = rig.getBackend();
        sounds.startMusic();
        final int battle = backend.getStreamVoices().get(BATTLE).intValue();
        fightFar(sounds, 0.0, RISE);
        assertTrue(backend.isPaused(battle));

        double last = 0.0;
        for (int i = 0; i < 2 * RISE; i++)
        {
            sounds.setBattle(1.0);
            final double gain = backend.getGain(battle);
            assertTrue(gain > last && gain - last < 0.002, "No jump");
            last = gain;
        }
        assertFalse(backend.isPaused(battle));
        assertEquals(Ambience.BATTLE_GAIN, last, PRECISION);
        assertTrue(last < Ambience.MUSIC_GAIN / 2.0, "Under the music");

        fightFar(sounds, 0.4, 2 * RISE);
        assertEquals(Ambience.BATTLE_GAIN * 0.4, backend.getGain(battle), PRECISION);
        fightFar(sounds, 0.0, 2 * RISE);
        assertEquals(0.0, backend.getGain(battle), 0.0);
        assertTrue(backend.isPaused(battle));
        assertEquals(LOOPS, backend.getStreams().size(), "Each loop started once");
    }

    /**
     * A storm covers a part of the battle as it rises, whether the battle changes or not, and gives it back.
     */
    @Test
    void testBattleInStorm()
    {
        final Sounds sounds = rig.getSounds();
        final FakeAudioBackend backend = rig.getBackend();
        sounds.startMusic();
        final int battle = backend.getStreamVoices().get(BATTLE).intValue();
        fightFar(sounds, 1.0, 2 * RISE);
        blow(sounds, 1.0, 1.0, 1);
        final double first = backend.getGain(battle);
        assertTrue(first < Ambience.BATTLE_GAIN && first > Ambience.BATTLE_GAIN * 0.95);
        blow(sounds, 1.0, 1.0, RISE);
        assertEquals(Ambience.BATTLE_GAIN * (1.0 - Ambience.COVER), backend.getGain(battle), PRECISION);
        blow(sounds, 0.0, 0.0, RISE);
        assertEquals(Ambience.BATTLE_GAIN, backend.getGain(battle), PRECISION);
    }

    /**
     * The battle follows the volume of the music and is muffled with it; one that began without an output is heard at
     * once on the new one, and nothing is heard after the release.
     */
    @Test
    void testBattleGroup()
    {
        final Sounds sounds = new Sounds(PackagedResources.create(Duel.class));
        fightFar(sounds, 7.0, 2 * RISE);
        sounds.playCheer(0, 1.0);
        sounds.playHorn(1.0);
        sounds.startMusic();
        final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
        sounds.attach(backend);
        final int battle = backend.getStreamVoices().get(BATTLE).intValue();
        assertFalse(backend.isPaused(battle));
        assertEquals(Ambience.BATTLE_GAIN, backend.getGain(battle), PRECISION);

        sounds.setVolumes(1, 2, 2);
        assertEquals(Ambience.BATTLE_GAIN / 2.0, backend.getGain(battle), PRECISION);
        sounds.setMuffled(true);
        assertEquals(Sounds.MUFFLED, backend.getLowPass(battle), 0.0);

        sounds.release();
        fightFar(sounds, 0.0, 1);
        sounds.playCheer(1, 1.0);
        assertEquals(0, backend.getPlayingCount());
        assertTrue(backend.getPlayed().isEmpty());
    }

    /**
     * An army cheers a little on its side, not twice alike; the horn of a charge is in the middle, at its own pitch.
     */
    @Test
    void testFarCalls()
    {
        final Sounds sounds = rig.getSounds();
        sounds.playCheer(Side.LEFT.ordinal(), 1.0);
        sounds.playCheer(Side.RIGHT.ordinal(), 0.2);
        sounds.playHorn(1.0);

        final List<Heard> heard = rig.listen();
        assertEquals(List.of("cheer-1", "cheer-2", "far-horn"), files(heard));
        final Heard left = heard.get(0);
        final Heard right = heard.get(1);
        assertTrue(left.pan() < 0.0 && left.pan() > -0.6);
        assertEquals(-left.pan(), right.pan(), PRECISION);
        assertTrue(right.gain() < left.gain() && left.gain() <= 0.8);
        assertEquals(0.0, heard.get(2).pan(), 0.0);
        assertEquals(1.0, heard.get(2).pitch(), 0.0);
    }

    /**
     * A thunder is near, over the hills or far away by its strength.
     *
     * @param strength The strength.
     * @param file The file.
     */
    @ParameterizedTest
    @CsvSource({"1.0, thunder-1", "0.7, thunder-1", "0.69, thunder-2", "0.35, thunder-2", "0.34, thunder-3",
                "0.05, thunder-3"})
    void testThunder(double strength, String file)
    {
        rig.getSounds().playThunder(strength);
        final Heard clap = rig.listenOne();
        assertEquals(file, clap.file());
        assertTrue(clap.gain() >= 0.6 && clap.gain() <= 0.95);
    }

    /**
     * Two claps of the same strength are not the same: they come from another side at another pitch, always in the
     * same order; a stronger one is louder.
     */
    @Test
    void testClaps()
    {
        final SoundRig other = new SoundRig();
        for (int i = 0; i < 10; i++)
        {
            rig.getSounds().playThunder(1.0);
            other.getSounds().playThunder(1.0);
        }
        final List<Heard> claps = rig.listen();
        assertEquals(claps, other.listen());
        for (int i = 1; i < claps.size(); i++)
        {
            assertNotEquals(claps.get(i - 1).pan(), claps.get(i).pan());
            assertNotEquals(claps.get(i - 1).pitch(), claps.get(i).pitch());
            assertTrue(Math.abs(claps.get(i).pan()) <= 0.5);
        }
        rig.getSounds().playThunder(0.8);
        assertTrue(rig.listenOne().gain() < claps.getFirst().gain());
    }

    /**
     * An output attached later takes the volumes, the pause and the music already asked for; without an output every
     * call is silent.
     */
    @Test
    void testAttachLater()
    {
        final Sounds sounds = new Sounds(PackagedResources.create(Duel.class));
        final Fights fight = fight(Loadout.DEFAULT, Loadout.DEFAULT);
        fight.attack(Side.LEFT, Zone.MID);
        fight.until(EventKind.SWING);
        sounds.setVolumes(1, 1, 2);
        sounds.setMuffled(true);
        sounds.startMusic();
        sounds.playMenu();
        sounds.play(fight.getDuel(), 0.0, SoundRig.HALF, true);

        final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
        sounds.attach(backend);
        final int music = backend.getStreamVoices().getFirst().intValue();
        assertEquals(LOOPS, backend.getPlayingCount(), "Nothing of before");
        assertEquals(Ambience.MUSIC_GAIN / 2.0, backend.getGain(music), PRECISION);
        assertEquals(Sounds.MUFFLED, backend.getLowPass(music), 0.0);

        final FakeAudioBackend other = new FakeAudioBackend(new InboxSpy());
        sounds.attach(other);
        assertEquals(0, backend.getPlayingCount());
        assertEquals(LOOPS, other.getStreamVoices().size());
        sounds.release();
        assertEquals(0, other.getPlayingCount());
    }

    /**
     * Files missing or broken are not heard, and the game goes on with the others.
     */
    @Test
    void testBrokenFiles()
    {
        final Resources whole = PackagedResources.create(Duel.class);
        final ResourceProvider damaged = new ResourceProvider()
        {
            @Override
            public boolean has(ResourceKey key)
            {
                return !key.toString().contains("menu") && !key.toString().contains("rain");
            }

            @Override
            public InputStream open(ResourceKey key)
            {
                final boolean broken = key.toString().contains("clang-2") || key.toString().contains("music");
                return broken ? new ByteArrayInputStream(new byte[64]) : whole.open(key);
            }
        };
        final SoundRig sounds = new SoundRig(new Resources(damaged));

        assertDoesNotThrow(sounds.getSounds()::startMusic);
        sounds.getSounds().startMusic();
        assertEquals(LOOPS - 2, sounds.getBackend().getStreamVoices().size(), "Without the music and the rain");
        blow(sounds.getSounds(), 1.0, 1.0, RISE);
        final int gale = sounds.getBackend().getStreamVoices().get(1).intValue();
        assertEquals(Ambience.GALE_GAIN, sounds.getBackend().getGain(gale), PRECISION);
        sounds.getSounds().playMenu();
        assertTrue(sounds.listen().isEmpty());
        final List<String> clangs = files(playClangs(sounds));
        assertEquals(List.of("clang-1", "clang-3", "clang-1", "clang-3", "clang-1", "clang-3", "clang-1"), clangs);
    }

    /**
     * The release silences everything; nothing plays after it, and a second one does nothing.
     */
    @Test
    void testRelease()
    {
        final Sounds sounds = rig.getSounds();
        sounds.startMusic();
        sounds.playSelect();
        assertEquals(LOOPS + 1, rig.getBackend().getPlayingCount());

        sounds.release();
        sounds.release();
        sounds.startMusic();
        sounds.playSelect();

        assertEquals(0, rig.getBackend().getPlayingCount());
    }
}
