package github.kaloyanov5.riglab.exception;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** A request that fails with a message meant for the user. */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Message userMessage;

    public ApiException(HttpStatus status, MessageCode code, Object... params) {
        super(code.name());
        this.status = status;
        this.userMessage = Message.of(code, params);
    }
}
