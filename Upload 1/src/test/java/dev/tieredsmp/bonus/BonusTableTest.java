package dev.tieredsmp.bonus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BonusTableTest {

    @Test
    void valuesInBetweenAreOnAStraightLine() {
        RankCurve curve = new RankCurve(Map.of(40, 5.0, 30, 10.0, 20, 20.0, 1, 100.0));
        assertEquals(5.0, curve.valueAt(40).orElseThrow());
        assertEquals(7.5, curve.valueAt(35).orElseThrow(), 1e-9);
        assertEquals(15.0, curve.valueAt(25).orElseThrow(), 1e-9);
        assertEquals(100.0, curve.valueAt(1).orElseThrow());
        assertTrue(curve.valueAt(41).isEmpty());
    }

    @Test
    void ranksBetterThanTheBestEntryGetItsValue() {
        RankCurve curve = new RankCurve(Map.of(20, 8.0, 5, 42.0));
        assertEquals(42.0, curve.valueAt(1).orElseThrow());
        assertTrue(new RankCurve(Map.of()).valueAt(1).isEmpty());
    }
}
