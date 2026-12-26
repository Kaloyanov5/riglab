package github.kaloyanov5.riglab;

import github.kaloyanov5.riglab.dto.MessageCode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** The interface texts live in two files that must stay complete. */
class TranslationsTest {

    private final Map<?, ?> bg = read("bg");
    private final Map<?, ?> en = read("en");

    private static Map<?, ?> read(String language) {
        return JsonMapper.builder().build()
                .readValue(Path.of("../frontend/src/i18n/" + language + ".json").toFile(), Map.class);
    }

    @Test
    void bothLanguagesHaveTheSameKeysAndValues() {
        assertThat(bg.keySet()).isEqualTo(en.keySet());
        for (Object key : bg.keySet()) {
            assertThat((String) bg.get(key)).as("bg " + key).isNotBlank();
            assertThat((String) en.get(key)).as("en " + key).isNotBlank();
            assertThat(placeholders(bg.get(key))).as(key.toString()).isEqualTo(placeholders(en.get(key)));
        }
    }

    private static TreeSet<String> placeholders(Object text) {
        var found = new TreeSet<String>();
        Pattern.compile("\\{(\\w+)}").matcher((String) text).results().forEach(m -> found.add(m.group(1)));
        return found;
    }

    @Test
    void everyMessageFromTheServerHasText() {
        for (MessageCode code : MessageCode.values()) {
            assertThat(bg.containsKey("msg." + code)).as("msg." + code).isTrue();
        }
    }
}
