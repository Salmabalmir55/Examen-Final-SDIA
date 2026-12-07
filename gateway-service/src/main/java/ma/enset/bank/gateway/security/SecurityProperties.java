package ma.enset.bank.gateway.security;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametres de securite de la passerelle (fournis par config-service).
 *
 * @param jwtSecret cle HMAC de signature des jetons (32 octets minimum)
 * @param tokenTtl  duree de validite d'un jeton
 * @param users     comptes autorises (mots de passe encodes en BCrypt)
 */
@ConfigurationProperties(prefix = "bank.security")
public record SecurityProperties(String jwtSecret, Duration tokenTtl, List<UserAccount> users) {

  public SecurityProperties {
    tokenTtl = tokenTtl == null ? Duration.ofHours(8) : tokenTtl;
    users = users == null ? List.of() : List.copyOf(users);
  }

  public record UserAccount(String username, String password, List<String> roles) {}
}
