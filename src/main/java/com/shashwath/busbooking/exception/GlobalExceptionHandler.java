package com.shashwath.busbooking.exception;

import com.shashwath.busbooking.dto.ApiError;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String SERVER_ERROR_MESSAGE = "Something went wrong on our side";
    private static final String INVALID_FIELDS_MESSAGE = "Some fields are not valid";
    private static final String LOCKED_MESSAGE =
            "Another request is changing this right now. Please try again.";

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Object> handleNotFound(NotFoundException ex, WebRequest request) {
        return respond(ex, ex.getMessage(), List.of(), new HttpHeaders(), HttpStatus.NOT_FOUND, request);
    }

    @ExceptionHandler(InvalidFieldException.class)
    public ResponseEntity<Object> handleInvalidField(InvalidFieldException ex, WebRequest request) {
        List<ApiError.FieldError> fieldErrors = List.of(new ApiError.FieldError(ex.getField(), ex.getMessage()));
        return respond(ex, INVALID_FIELDS_MESSAGE, fieldErrors, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Object> handleConflict(ConflictException ex, WebRequest request) {
        return respond(ex, ex.getMessage(), List.of(), new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    // The exception's own message contains SQL, so it is not used.
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Object> handleLockFailure(PessimisticLockingFailureException ex, WebRequest request) {
        return respond(ex, LOCKED_MESSAGE, List.of(), new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    // The details stay in the log, because they can reveal table names or personal data.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        logger.error("Unexpected error", ex);
        return respond(ex, SERVER_ERROR_MESSAGE, List.of(), new HttpHeaders(),
                HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            logger.error("Request failed with status " + status.value(), ex);
        }
        return respond(ex, messageFor(ex, status), fieldErrorsOf(ex), headers, status, request);
    }

    private ResponseEntity<Object> respond(Exception ex, String message, List<ApiError.FieldError> fieldErrors,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.putAll(headers);
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        ApiError error = new ApiError(
                Instant.now(),
                status.value(),
                reasonOf(status),
                message,
                ((ServletWebRequest) request).getRequest().getRequestURI(),
                fieldErrors);
        return super.handleExceptionInternal(ex, error, jsonHeaders, status, request);
    }

    private static String messageFor(Exception ex, HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return SERVER_ERROR_MESSAGE;
        }
        if (ex instanceof MethodArgumentNotValidException) {
            return INVALID_FIELDS_MESSAGE;
        }
        if (ex instanceof HttpMessageNotReadableException) {
            return "The request body is missing, is not valid JSON, or has a value of the wrong type";
        }
        if (ex instanceof NoResourceFoundException || ex instanceof NoHandlerFoundException) {
            return "There is no endpoint at this address";
        }
        // Spring's own text for this case repeats the rejected value.
        if (ex instanceof TypeMismatchException) {
            return "A value in the request has the wrong type";
        }
        if (ex instanceof ErrorResponse response && response.getBody().getDetail() != null) {
            return response.getBody().getDetail();
        }
        return reasonOf(status);
    }

    private static List<ApiError.FieldError> fieldErrorsOf(Exception ex) {
        if (ex instanceof MethodArgumentNotValidException invalid) {
            return invalid.getBindingResult().getFieldErrors().stream()
                    .map(error -> new ApiError.FieldError(error.getField(), messageOf(error)))
                    .sorted(Comparator.comparing(ApiError.FieldError::field)
                            .thenComparing(ApiError.FieldError::message))
                    .toList();
        }
        return List.of();
    }

    private static String messageOf(FieldError error) {
        // Spring's own text for this case repeats the rejected value.
        return error.isBindingFailure() ? "has the wrong format" : error.getDefaultMessage();
    }

    private static String reasonOf(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        return known != null ? known.getReasonPhrase() : "Error";
    }
}
