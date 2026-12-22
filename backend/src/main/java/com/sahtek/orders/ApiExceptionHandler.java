package com.sahtek.orders;

import com.sahtek.catalogstock.UnknownPortionException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    /** Le message ne contient ni quantité ni « plus que N » (CLAUDE.md règle 8). */
    @ExceptionHandler(PortionUnavailableException.class)
    ResponseEntity<Map<String, String>> unavailable(PortionUnavailableException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("portionId", e.portionId(), "message", "Bientôt de retour"));
    }

    @ExceptionHandler(OrdersClosedException.class)
    ResponseEntity<Map<String, String>> closed(OrdersClosedException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(InvalidOrderException.class)
    ResponseEntity<Map<String, String>> invalid(InvalidOrderException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
    }

    @ExceptionHandler(UnknownPortionException.class)
    ResponseEntity<Map<String, String>> unknown(UnknownPortionException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
    }

    /** Trop de messages à Sami pour cette session : le front affiche la phrase, la vitrine reste utilisable (FR-40). */
    @ExceptionHandler(SamiBusyException.class)
    ResponseEntity<Map<String, String>> busy(SamiBusyException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", e.getMessage()));
    }
}
