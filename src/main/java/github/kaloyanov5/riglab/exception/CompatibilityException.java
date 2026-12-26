package github.kaloyanov5.riglab.exception;

import github.kaloyanov5.riglab.dto.Message;
import lombok.Getter;

import java.util.List;

@Getter
public class CompatibilityException extends RuntimeException {

    private final List<Message> errors;

    public CompatibilityException(List<Message> errors) {
        super(errors.toString());
        this.errors = errors;
    }
}
