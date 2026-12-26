package github.kaloyanov5.riglab.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

@Schema(description = "Error response returned by the API")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(
        @Schema(description = "HTTP status code", example = "400") int status,
        @Schema(description = "Message code", example = "BUILD_NAME_TAKEN") MessageCode code,
        @Schema(description = "Values for the message") Map<String, Object> params,
        @Schema(description = "Compatibility problems, when the build was refused") List<Message> errors,
        @Schema(description = "Problems per input field") Map<String, Message> fields
) {
    public static ErrorResponse of(int status, Message message) {
        return new ErrorResponse(status, message.code(), message.params(), null, null);
    }
}
