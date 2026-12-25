package dev.tieredsmp.animation.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.config.settings.RankSettings;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlotMachineTest {

    private static RankSettings ranks(int max, int special) {
        return new RankSettings(max, special, RankSettings.Distribution.RANDOM, true, List.of());
    }

    private static AnimationSettings animation(double speed) {
        return new AnimationSettings(true, AnimationSettings.Screen.GUI, speed, AnimationSettings.OnClose.HUD, true,
                true, 25, true, 6, new AnimationSettings.Timing(70, 24, 50, 18, 28, 90, 100), null, null, Map.of(),
                10);
    }

    private static int shownRank(SlotMachine machine, int tick) {
        int shown = 0;
        for (int i = 0; i < machine.reelCount(); i++) {
            shown = shown * 10 + machine.reel(i).digitAt(tick);
        }
        return shown;
    }

    @Test
    void everyRankLandsExactlyOnItsDigitsAtAnySpeed() {
        for (double speed : new double[] {0.1, 0.5, 1.0, 1.7, 3.0, 10.0}) {
            for (int rank = 1; rank <= 1000; rank++) {
                SlotMachine machine = new SlotMachine(rank, ranks(1000, 40), animation(speed));
                assertEquals(rank, shownRank(machine, machine.duration()), "rank " + rank + " at speed " + speed);
                assertEquals(rank, shownRank(machine, machine.duration() + 500));
                assertEquals(machine.reelCount(), machine.stoppedReels(machine.duration()));
            }
        }
    }

    @Test
    void allReelsShowSevenBeforeTheStart() {
        SlotMachine machine = new SlotMachine(12, ranks(1000, 40), animation(1.0));
        assertEquals(7777, shownRank(machine, 0));
    }

    @Test
    void reelsOnlyMoveForwardAndNeverJumpWhenTheyStop() {
        for (int rank = 1; rank <= 1000; rank += 7) {
            SlotMachine machine = new SlotMachine(rank, ranks(1000, 40), animation(1.0));
            for (int i = 0; i < machine.reelCount(); i++) {
                Reel reel = machine.reel(i);
                for (int tick = 1; tick <= reel.stopTick() + 5; tick++) {
                    int step = reel.passedDigits(tick) - reel.passedDigits(tick - 1);
                    assertTrue(step >= 0 && step <= 2, "step " + step + " at tick " + tick);
                    if (tick > reel.stopTick() - 5 && tick <= reel.stopTick()) {
                        assertTrue(step <= 1, "the reel jumps at the end");
                    }
                }
            }
        }
    }

    @Test
    void reelsSlowDownWhileBraking() {
        SlotMachine machine = new SlotMachine(999, ranks(1000, 40), animation(1.0));
        for (int i = 0; i < machine.reelCount(); i++) {
            Reel reel = machine.reel(i);
            double last = Double.MAX_VALUE;
            for (int tick = i * 3; tick <= reel.stopTick(); tick++) {
                double speed = reel.speedAt(tick);
                assertTrue(speed <= last + 1e-9, "faster at tick " + tick);
                last = speed;
            }
            assertEquals(0.0, last);
        }
    }

    @Test
    void reelsStopFromLeftToRight() {
        for (int rank : new int[] {1, 12, 40, 41, 49, 50, 352, 1000}) {
            SlotMachine machine = new SlotMachine(rank, ranks(1000, 40), animation(1.0));
            for (int i = 1; i < machine.reelCount(); i++) {
                assertTrue(machine.reel(i).stopTick() > machine.reel(i - 1).stopTick());
            }
        }
    }

    @Test
    void moodFollowsTheRemainingRanks() {
        SlotMachine twelve = new SlotMachine(12, ranks(1000, 40), animation(1.0));
        assertEquals(new SlotMachine.Range(1, 1000), twelve.possibleRanks(0));
        assertEquals(new SlotMachine.Range(1, 999), twelve.possibleRanks(1));
        assertEquals(new SlotMachine.Range(1, 99), twelve.possibleRanks(2));
        assertEquals(new SlotMachine.Range(10, 19), twelve.possibleRanks(3));
        assertEquals(new SlotMachine.Range(12, 12), twelve.possibleRanks(4));
        assertEquals(List.of(Mood.SPINNING, Mood.SPINNING, Mood.SUSPENSE, Mood.HOT, Mood.HOT), moods(twelve));

        // 40 is special, 41 to 49 are not: suspense until the last reel.
        SlotMachine forty = new SlotMachine(40, ranks(1000, 40), animation(1.0));
        assertEquals(List.of(Mood.SPINNING, Mood.SPINNING, Mood.SUSPENSE, Mood.SUSPENSE, Mood.HOT), moods(forty));
        SlotMachine fortyOne = new SlotMachine(41, ranks(1000, 40), animation(1.0));
        assertEquals(List.of(Mood.SPINNING, Mood.SPINNING, Mood.SUSPENSE, Mood.SUSPENSE, Mood.COLD), moods(fortyOne));

        SlotMachine vanilla = new SlotMachine(352, ranks(1000, 40), animation(1.0));
        assertEquals(List.of(Mood.SPINNING, Mood.SPINNING, Mood.COLD, Mood.COLD, Mood.COLD), moods(vanilla));
        SlotMachine last = new SlotMachine(1000, ranks(1000, 40), animation(1.0));
        assertEquals(new SlotMachine.Range(1000, 1000), last.possibleRanks(1));
    }

    private static List<Mood> moods(SlotMachine machine) {
        return java.util.stream.IntStream.rangeClosed(0, machine.reelCount()).mapToObj(machine::mood).toList();
    }

    @Test
    void suspenseKeepsTheReelSpinningLonger() {
        SlotMachine special = new SlotMachine(12, ranks(1000, 40), animation(1.0));
        SlotMachine vanilla = new SlotMachine(352, ranks(1000, 40), animation(1.0));
        assertEquals(50 + 18 + 18 + 28 + 18 + 14, special.duration());
        assertEquals(50 + 18 + 18 + 18, vanilla.duration());
    }

    @Test
    void worksWithOtherRankNumbers() {
        for (int max : new int[] {5, 50, 100, 2500, 99_999}) {
            int special = Math.min(40, max - 1);
            for (int rank : new int[] {1, special, special + 1, max}) {
                SlotMachine machine = new SlotMachine(rank, ranks(max, special), animation(1.0));
                assertEquals(rank, shownRank(machine, machine.duration()));
                new MachineLayout(machine.reelCount());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> new SlotMachine(1001, ranks(1000, 40), animation(1.0)));
        assertThrows(IllegalArgumentException.class, () -> new SlotMachine(0, ranks(1000, 40), animation(1.0)));
    }

    @Test
    void layoutUsesEverySlotOnce() {
        for (int reels = 1; reels <= MachineLayout.MAX_REELS; reels++) {
            MachineLayout layout = new MachineLayout(reels);
            Set<Integer> used = new HashSet<>();
            MachineLayout.LIGHTS.forEach(slot -> assertTrue(used.add(slot)));
            MachineLayout.LEVER.forEach(slot -> assertTrue(used.add(slot)));
            MachineLayout.METER.forEach(slot -> assertTrue(used.add(slot)));
            layout.separatorSlots().forEach(slot -> assertTrue(used.add(slot)));
            for (int reel = 0; reel < reels; reel++) {
                for (int row = 0; row < layout.visibleRows(); row++) {
                    assertTrue(used.add(layout.reelSlot(reel, row)));
                }
            }
            for (int slot : new int[] {MachineLayout.LOGO, MachineLayout.PAYLINE_ARROW, MachineLayout.PLAYER,
                MachineLayout.BUTTON, MachineLayout.PAYTABLE}) {
                assertTrue(used.add(slot));
            }
            assertEquals(MachineLayout.SIZE, used.size(), reels + " reels");
        }
    }

    @Test
    void lightPatternsStayInsideThePalette() {
        for (LightPattern pattern : LightPattern.values()) {
            for (int colors = 1; colors <= 6; colors++) {
                for (long step = 0; step < 200; step++) {
                    for (int light = 0; light < MachineLayout.LIGHTS.size(); light++) {
                        int index = pattern.colorIndex(light, MachineLayout.LIGHTS.size(), step, colors);
                        assertTrue(index >= 0 && index < colors, pattern + " " + index);
                    }
                }
            }
        }
    }
}
