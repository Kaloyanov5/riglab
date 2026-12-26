package github.kaloyanov5.riglab.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.LinkedHashMap;
import java.util.Map;

@Schema(description = "A message as a code with values; the client turns it into text in the user's language")
public record Message(MessageCode code, Map<String, Object> params) {

    /** @param params alternating names and values: "max", 320, "length", 330 */
    public static Message of(MessageCode code, Object... params) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < params.length; i += 2) map.put((String) params[i], params[i + 1]);
        return new Message(code, map);
    }
}
