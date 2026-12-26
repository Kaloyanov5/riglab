package github.kaloyanov5.riglab.exception;

import github.kaloyanov5.riglab.dto.MessageCode;
import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(MessageCode code) {
        super(HttpStatus.NOT_FOUND, code);
    }
}
