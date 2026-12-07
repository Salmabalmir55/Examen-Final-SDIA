package ma.enset.bank.common.exceptions;

/** Violation d'une regle metier, traduite en HTTP 400. */
public class BusinessRuleException extends RuntimeException {
  public BusinessRuleException(String message) {
    super(message);
  }
}
