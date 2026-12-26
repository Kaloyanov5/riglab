package github.kaloyanov5.riglab.security;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** Writes the API's usual error format from filters, which run before the exception handler. */
@Component
@RequiredArgsConstructor
public class ErrorWriter {

    private final ObjectMapper json;

    public void write(HttpServletResponse response, HttpStatus status, Message message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json.writeValueAsString(ErrorResponse.of(status.value(), message)));
    }
}
