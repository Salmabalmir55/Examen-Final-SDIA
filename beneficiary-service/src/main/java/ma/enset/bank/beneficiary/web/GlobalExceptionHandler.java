package ma.enset.bank.beneficiary.web;

import java.util.Map;
import ma.enset.bank.common.exceptions.BusinessRuleException;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Traduit les refus metier (y compris ceux transportes par Axon Server) en reponses HTTP. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(BusinessRuleException.class)
  ResponseEntity<Map<String, String>> business(BusinessRuleException e) {
    return error(HttpStatus.BAD_REQUEST, e.getMessage());
  }

  @ExceptionHandler(CommandExecutionException.class)
  ResponseEntity<Map<String, String>> command(CommandExecutionException e) {
    Throwable cause = e;
    while (cause.getCause() != null) cause = cause.getCause();
    String message = cause.getMessage() == null ? e.getMessage() : cause.getMessage();
    // Axon Server prefixe le message metier d'un texte technique : on ne garde que le message metier.
    String prefix = "remote message handling component: ";
    if (message != null && message.contains(prefix))
      message = message.substring(message.indexOf(prefix) + prefix.length());
    if (message != null && message.contains("not found"))
      return error(HttpStatus.NOT_FOUND, "Bénéficiaire introuvable");
    return error(HttpStatus.BAD_REQUEST, message);
  }

  @ExceptionHandler(AggregateNotFoundException.class)
  ResponseEntity<Map<String, String>> notFound(AggregateNotFoundException e) {
    return error(HttpStatus.NOT_FOUND, "Bénéficiaire introuvable");
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e) {
    return error(HttpStatus.BAD_REQUEST, "Requête invalide : champs obligatoires manquants");
  }

  private ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("error", String.valueOf(message)));
  }
}
