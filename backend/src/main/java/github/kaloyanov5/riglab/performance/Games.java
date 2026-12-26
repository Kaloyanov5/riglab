package github.kaloyanov5.riglab.performance;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/** The games we can estimate, read from performance/games.json, which also explains the numbers. */
@Component
public class Games {

    private record Data(List<String> about, List<Game> games) {}

    private final List<Game> games;

    public Games() throws IOException {
        try (InputStream file = new ClassPathResource("performance/games.json").getInputStream()) {
            games = List.copyOf(JsonMapper.builder().build().readValue(file, Data.class).games());
        }
    }

    public List<Game> all() {
        return games;
    }
}
