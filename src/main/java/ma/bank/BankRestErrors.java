package ma.bank;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import java.util.List;

@RestControllerAdvice(assignableTypes = {CustomerRestController.class, BankAccountRestController.class,
        TransactionRestController.class})
class BankRestErrors {
    record ErrorResponse(String message, List<String> details) {}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse invalid(MethodArgumentNotValidException ex) {
        return new ErrorResponse("Données invalides", ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + " : " + e.getDefaultMessage()).toList());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse rejected(IllegalArgumentException ex) {
        return new ErrorResponse(ex.getMessage(), List.of());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorResponse malformed() {
        return new ErrorResponse("Corps JSON invalide ou paramètre manquant", List.of());
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    ErrorResponse conflict() {
        return new ErrorResponse("Conflit de mise à jour", List.of());
    }
}
