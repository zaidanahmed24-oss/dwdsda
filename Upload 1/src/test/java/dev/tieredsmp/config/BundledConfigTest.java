package dev.tieredsmp.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.TestFiles;
import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.effect.ParticleCue;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.rank.RankTier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

/** Checks that the default config is complete and says what the plugin promises. */
class BundledConfigTest {

    private YamlConfiguration yaml;

    @BeforeEach
    void setUp() throws Exception {
        // Items, sounds and particles are looked up in the server's registries.
        MockBukkit.mock();
        yaml = new YamlConfiguration();
        yaml.loadFromString(TestFiles.bundledConfig());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private PluginConfig read(List<String> problems) {
        return PluginConfig.read(yaml, new YamlConfiguration(), problems);
    }

    @Test
    void hasNoInvalidValues() {
        List<String> problems = new ArrayList<>();
        read(problems);
        assertEquals(List.of(), problems);
    }

    @Test
    void hasTheExpectedVersion() {
        assertEquals(ConfigManager.CURRENT_VERSION, yaml.getInt(ConfigUpgrader.VERSION_KEY));
    }

    @Test
    void hasEveryMessageAndNoUnusedOnes() {
        Set<String> used = Arrays.stream(Message.values()).map(Message::path).collect(Collectors.toSet());
        ConfigurationSection section = yaml.getConfigurationSection("messages");
        assertNotNull(section);
        Set<String> written = section.getKeys(true).stream().filter(key -> !section.isConfigurationSection(key))
                .collect(Collectors.toSet());
        assertEquals(used, written);
    }

    @Test
    void hasEverySoundAndParticle() {
        PluginConfig config = read(new ArrayList<>());
        for (SoundCue cue : SoundCue.values()) {
            assertFalse(config.sounds().get(cue).notes().isEmpty(), cue.configKey());
        }
        for (ParticleCue cue : ParticleCue.values()) {
            assertTrue(config.particles().get(cue).count() > 0, cue.configKey());
        }
        assertEquals(SoundCue.values().length, yaml.getConfigurationSection("sounds").getKeys(false).size());
        assertEquals(ParticleCue.values().length, yaml.getConfigurationSection("particles").getKeys(false).size());
    }

    @Test
    void tiersCoverEveryRankOnce() {
        PluginConfig config = read(new ArrayList<>());
        for (int rank = 1; rank <= config.ranks().maxRank(); rank++) {
            int current = rank;
            List<RankTier> matching = config.ranks().tiers().stream().filter(tier -> tier.contains(current)).toList();
            assertEquals(1, matching.size(), "rank " + rank);
        }
    }

    @Test
    void givesThePromisedHearts() {
        PluginConfig config = read(new ArrayList<>());
        assertEquals(20.0, config.bonusTable().of(1).hearts());
        assertEquals(19.75, config.bonusTable().of(2).hearts());
        assertEquals(11.0, config.bonusTable().of(38).hearts());
        assertEquals(10.75, config.bonusTable().of(39).hearts());
        assertEquals(10.5, config.bonusTable().of(40).hearts());
        assertEquals(RankBonus.NONE, config.bonusTable().of(41));
        assertEquals(RankBonus.NONE, config.bonusTable().of(1000));
        assertEquals(RankBonus.NONE, config.bonusTable().of(0));
    }

    @Test
    void givesThePromisedPotionTimeXpAndSlots() {
        PluginConfig config = read(new ArrayList<>());
        int[][] expected = {
            // rank, potion %, xp %, slots
            {40, 105, 5, 0}, {30, 115, 10, 0}, {20, 130, 20, 8}, {10, 160, 40, 30}, {5, 180, 75, 42},
            {1, 200, 100, 54},
        };
        for (int[] row : expected) {
            RankBonus bonus = config.bonusTable().of(row[0]);
            assertEquals(row[1], bonus.potionPercent(), 1e-9, "potion time of rank " + row[0]);
            assertEquals(row[2], bonus.experiencePercent(), 1e-9, "XP of rank " + row[0]);
            assertEquals(row[3], bonus.inventorySlots(), "slots of rank " + row[0]);
        }
        assertEquals(10, config.bonusTable().of(19).inventorySlots());
        assertEquals(12, config.bonusTable().of(18).inventorySlots());
        assertEquals(0, config.bonusTable().of(21).inventorySlots());
    }

    @Test
    void betterRanksNeverGetLess() {
        PluginConfig config = read(new ArrayList<>());
        for (int rank = 1; rank < 40; rank++) {
            RankBonus better = config.bonusTable().of(rank);
            RankBonus worse = config.bonusTable().of(rank + 1);
            assertTrue(better.hearts() > worse.hearts(), "hearts of rank " + rank);
            assertTrue(better.potionMultiplier() > worse.potionMultiplier(), "potion time of rank " + rank);
            assertTrue(better.experienceMultiplier() > worse.experienceMultiplier(), "XP of rank " + rank);
            assertTrue(better.inventorySlots() >= worse.inventorySlots(), "slots of rank " + rank);
        }
    }

    @Test
    void replacesInvalidValuesAndNamesThem() throws Exception {
        YamlConfiguration user = new YamlConfiguration();
        user.loadFromString("""
                ranks:
                  max-rank: lots
                bonuses:
                  hearts:
                    values:
                      3: many
                sounds:
                  finale: "minecraft:does.not.exist 1 1"
                gui:
                  main:
                    items:
                      start:
                        material: NOT_AN_ITEM
                """);
        List<String> problems = new ArrayList<>();
        PluginConfig config = PluginConfig.read(user, yaml, problems);
        assertEquals(1000, config.ranks().maxRank());
        assertEquals("NETHER_STAR", config.gui().menu("main").icon("start").material().name());
        assertEquals(4, problems.size(), problems.toString());
        assertTrue(problems.get(0).startsWith("ranks.max-rank: \"lots\""), problems.toString());
    }
}
