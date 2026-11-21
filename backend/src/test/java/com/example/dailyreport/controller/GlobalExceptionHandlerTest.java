package com.example.dailyreport.controller;

import com.example.dailyreport.api.ApiError;
import com.example.dailyreport.exception.ApiException;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void preservesApiStatusCodeAndFieldErrors() {
        ResponseEntity<ApiError> clientError = handler.handleApiException(
                new ApiException(
                        HttpStatus.CONFLICT,
                        "CONFLICT_CODE",
                        "conflict",
                        Map.of("field", "invalid")
                )
        );
        assertThat(clientError.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(clientError.getBody().code()).isEqualTo("CONFLICT_CODE");
        assertThat(clientError.getBody().fieldErrors())
                .containsEntry("field", "invalid");

        ResponseEntity<ApiError> serverError = handler.handleApiException(
                new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "SERVER", "failed")
        );
        assertThat(serverError.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(serverError.getBody().code()).isEqualTo("SERVER");
    }

    @Test
    void translatesBeanAndConstraintValidationErrors() {
        MethodArgumentNotValidException exception =
                mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);
        when(exception.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(
                new FieldError("request", "name", "first"),
                new FieldError("request", "name", "duplicate"),
                new FieldError("request", "password", "required")
        ));

        ResponseEntity<ApiError> beanError =
                handler.handleMethodArgumentNotValid(exception);
        assertThat(beanError.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(beanError.getBody().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(beanError.getBody().fieldErrors())
                .containsOnly(
                        Map.entry("name", "first"),
                        Map.entry("password", "required")
                );

        ResponseEntity<ApiError> constraint =
                handler.handleConstraintViolation(
                        mock(ConstraintViolationException.class)
                );
        assertThat(constraint.getBody().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(constraint.getBody().fieldErrors()).isEmpty();
    }

    @Test
    void translatesMalformedShapeAndUnsupportedMethodErrors() {
        ResponseEntity<ApiError> unreadable = handler.handleUnreadable(
                mock(HttpMessageNotReadableException.class)
        );
        assertThat(unreadable.getBody().code()).isEqualTo("INVALID_REQUEST");
        assertThat(unreadable.getBody().message()).contains("JSON");

        ResponseEntity<ApiError> typeMismatch = handler.handleRequestShape(
                mock(MethodArgumentTypeMismatchException.class)
        );
        ResponseEntity<ApiError> missing = handler.handleRequestShape(
                mock(MissingServletRequestParameterException.class)
        );
        assertThat(typeMismatch.getBody().code()).isEqualTo("INVALID_REQUEST");
        assertThat(missing.getBody().message()).contains("パラメーター");

        ResponseEntity<ApiError> method = handler.handleMethod(
                mock(HttpRequestMethodNotSupportedException.class)
        );
        assertThat(method.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(method.getBody().code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void translatesDatabaseAndUnexpectedErrorsWithoutLeakingDetails() {
        ResponseEntity<ApiError> conflict = handler.handleDataIntegrity(
                new DataIntegrityViolationException("database detail")
        );
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflict.getBody().code()).isEqualTo("CONFLICT");
        assertThat(conflict.getBody().fieldErrors()).isEmpty();

        ResponseEntity<ApiError> unexpected =
                handler.handleUnexpected(new IllegalStateException("secret detail"));
        assertThat(unexpected.getStatusCode())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(unexpected.getBody().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(unexpected.getBody().message()).doesNotContain("secret detail");
    }
}
