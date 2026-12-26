package github.kaloyanov5.riglab.exception;

import github.kaloyanov5.riglab.dto.Message;
import github.kaloyanov5.riglab.dto.MessageCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return respond(ex.getStatus(), ex.getUserMessage());
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleCompatibility(CompatibilityException ex) {
        return ResponseEntity.badRequest().body(
                new ErrorResponse(400, MessageCode.BUILD_INCOMPATIBLE, null, ex.getErrors(), null));
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleBadLogin(AuthenticationException ex) {
        return respond(HttpStatus.UNAUTHORIZED, Message.of(MessageCode.BAD_CREDENTIALS));
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return respond(HttpStatus.FORBIDDEN, Message.of(MessageCode.FORBIDDEN));
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleInvalidFields(MethodArgumentNotValidException ex) {
        Map<String, Message> fields = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            Message message = fieldMessage(error);
            // An empty field breaks several rules at once; "required" is the useful one
            fields.merge(error.getField(), message,
                    (old, now) -> now.code() == MessageCode.FIELD_REQUIRED ? now : old);
        }
        return ResponseEntity.badRequest().body(
                new ErrorResponse(400, MessageCode.INVALID_FIELDS, null, null, fields));
    }

    private static Message fieldMessage(FieldError error) {
        return switch (error.getCode() == null ? "" : error.getCode()) {
            case "NotBlank", "NotNull" -> Message.of(MessageCode.FIELD_REQUIRED);
            case "Size" -> {
                Map<String, Object> limits = error.unwrap(ConstraintViolation.class)
                        .getConstraintDescriptor().getAttributes();
                yield Message.of(MessageCode.FIELD_SIZE, "min", limits.get("min"), "max", limits.get("max"));
            }
            case "Positive", "PositiveOrZero" -> Message.of(MessageCode.FIELD_POSITIVE);
            case "Pattern" -> Message.of(MessageCode.FIELD_USERNAME);
            default -> Message.of(MessageCode.FIELD_INVALID);
        };
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex) {
        log.debug("Bad request", ex);
        return respond(HttpStatus.BAD_REQUEST, Message.of(MessageCode.INVALID_REQUEST));
    }

    @ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeException.class,
            ErrorResponseException.class})
    public ResponseEntity<ErrorResponse> handleSpring(Exception ex) {
        var status = HttpStatus.valueOf(((org.springframework.web.ErrorResponse) ex).getStatusCode().value());
        return respond(status, Message.of(MessageCode.INVALID_REQUEST));
    }

    /** An unknown page shows the React app's "not found" page; an unknown API address gets JSON. */
    @ExceptionHandler
    public Object handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        if (!request.getRequestURI().startsWith("/api/") && accept != null && accept.contains("text/html")
                && !"/index.html".equals(request.getAttribute("jakarta.servlet.forward.servlet_path"))
                && !request.getRequestURI().equals("/index.html")) {
            return new ModelAndView("forward:/index.html", HttpStatus.NOT_FOUND);
        }
        return respond(HttpStatus.NOT_FOUND, Message.of(MessageCode.NOT_FOUND));
    }

    @ExceptionHandler
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, Message.of(MessageCode.SERVER_ERROR));
    }

    private static ResponseEntity<ErrorResponse> respond(HttpStatus status, Message message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(ErrorResponse.of(status.value(), message));
    }
}
