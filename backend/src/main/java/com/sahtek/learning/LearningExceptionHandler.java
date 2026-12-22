package com.sahtek.learning;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class LearningExceptionHandler {

    @ExceptionHandler(InvalidVoteException.class)
    ResponseEntity<Map<String, String>> invalid(InvalidVoteException e) {
        return ResponseEntity.status(e.rateLimited() ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_REQUEST)
                .body(Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(LexiconStateException.class)
    ResponseEntity<Map<String, String>> state(LexiconStateException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
    }
}
