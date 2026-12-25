package dev.tieredsmp.config.yaml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.tieredsmp.TestFiles;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class YamlDocumentTest {

    private static final String SAMPLE = """
            # Header

            general:
              # Comment above
              debug: false  # comment behind
              prefix: "a: b # not a comment"
              text: |
                # looks like a comment
                key: value

                last line
              list:
                - one
                # inside the list
                - "two: three"
              same-depth-list:
              - a
              - b: c
                d: e
            values:
              40: 10.5
              "quoted key": 1
            # Footer
            """;

    @Test
    void rendersExactlyWhatItRead() {
        assertEquals(SAMPLE, YamlDocument.parse(SAMPLE).render());
    }

    @Test
    void keepsLinesBeforeTheFirstKey() {
        String text = "%YAML 1.1\n---\n# Header\na: 1\nb: 2\n";
        YamlDocument document = YamlDocument.parse("\uFEFF" + text);
        document.set("b", 3);
        assertEquals(text.replace("b: 2", "b: 3"), document.render());
    }

    @Test
    void rendersTheBundledConfigUnchanged() {
        String config = TestFiles.bundledConfig();
        assertEquals(config, YamlDocument.parse(config).render());
    }

    @Test
    void changesOneValueAndKeepsItsComment() {
        YamlDocument document = YamlDocument.parse(SAMPLE);
        document.set("general.debug", true);
        assertEquals(SAMPLE.replace("debug: false  # comment behind", "debug: true # comment behind"),
                document.render());
    }

    @Test
    void replacesListsAndLongTexts() {
        YamlDocument document = YamlDocument.parse(SAMPLE);
        document.set("general.list", "x");
        document.set("general.text", 5);
        String result = document.render();
        assertTrue(result.contains("  list: \"x\"\n  same-depth-list:"), result);
        assertTrue(result.contains("  text: 5\n  list:"), result);
        assertFalse(result.contains("last line"), result);
    }

    @Test
    void addsNewKeysAtTheRightDepth() {
        YamlDocument document = YamlDocument.parse(SAMPLE);
        document.set("values.7", 18.25);
        document.set("new.section.mode", "UPGRADE_ONLY");
        String result = document.render();
        assertTrue(result.contains("  \"quoted key\": 1\n  7: 18.25\n"), result);
        assertTrue(result.contains("new:\n  section:\n    mode: UPGRADE_ONLY\n"), result);
    }

    @Test
    void escapesTexts() {
        YamlDocument document = YamlDocument.parse("a: 1\n");
        document.set("a", "say \"hi\" \\ bye");
        assertEquals("a: \"say \\\"hi\\\" \\\\ bye\"\n", document.render());
    }

    @Test
    void writesListsAndQuotesWordsThatYamlWouldReadAsBooleans() {
        YamlDocument document = YamlDocument.parse("a: 1\nb: 2\nc: 3\n");
        document.set("a", List.of("world", "NO", 7, "UPGRADE_ONLY"));
        document.set("b", "OFF");
        document.set("c", List.of());
        assertEquals("a: [\"world\", \"NO\", 7, UPGRADE_ONLY]\nb: \"OFF\"\nc: []\n", document.render());
    }

    @Test
    void removesAKeyWithItsComment() {
        YamlDocument document = YamlDocument.parse(SAMPLE);
        assertTrue(document.remove("general.debug"));
        assertFalse(document.remove("general.debug"));
        assertFalse(document.render().contains("Comment above"));
        assertFalse(document.contains("general.debug"));
        assertTrue(document.contains("general.prefix"));
    }

    @Test
    void copiesMissingSectionsWithCommentsButLeavesUserSectionsAlone() {
        YamlDocument user = YamlDocument.parse("""
                a: 1
                own:
                  mine: 1
                deep:
                    x: 1
                """);
        YamlDocument template = YamlDocument.parse("""
                a: 99
                # About b
                b:
                  - 1
                own:
                  theirs: 2
                deep:
                  x: 5
                  # About y
                  y: 6
                """);
        List<String> added = user.addMissing(template, Set.of("own"));
        assertEquals(List.of("b", "deep.y"), added);
        assertEquals("""
                a: 1
                # About b
                b:
                  - 1
                own:
                  mine: 1
                deep:
                    x: 1
                    # About y
                    y: 6
                """, user.render());
    }
}
