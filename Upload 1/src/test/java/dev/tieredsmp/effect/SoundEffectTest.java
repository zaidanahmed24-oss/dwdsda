package dev.tieredsmp.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SoundEffectTest {

    @Test
    void readsAllParts() {
        SoundEffect.Note note = SoundEffect.parse("minecraft:block.note_block.pling 0.8 1.5 +4").orElseThrow();
        assertEquals("minecraft:block.note_block.pling", note.key().asString());
        assertEquals(0.8f, note.volume());
        assertEquals(1.5f, note.pitch());
        assertEquals(4, note.delayTicks());
    }

    @Test
    void volumePitchAndDelayAreOptional() {
        SoundEffect.Note note = SoundEffect.parse("block.lever.click").orElseThrow();
        assertEquals("minecraft:block.lever.click", note.key().asString());
        assertEquals(1.0f, note.volume());
        assertEquals(1.0f, note.pitch());
        assertEquals(0, note.delayTicks());
        assertEquals(6, SoundEffect.parse("block.lever.click +6").orElseThrow().delayTicks());
    }

    @Test
    void thePitchStaysInTheRangeMinecraftCanPlay() {
        SoundEffect.Note note = SoundEffect.parse("block.lever.click 1 1.8").orElseThrow();
        assertEquals(2.0f, note.toSound(1.5f).pitch());
        assertEquals(0.5f, note.toSound(0.1f).pitch());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "Block.Lever Click", "block.lever.click loud", "block.lever.click 1 1 1",
        "block.lever.click -1", "block.lever.click 1 0", "block.lever.click NaN", "block.lever.click 1 1 +x"})
    void rejectsWhatItCannotUnderstand(String line) {
        assertTrue(SoundEffect.parse(line).isEmpty());
    }
}
