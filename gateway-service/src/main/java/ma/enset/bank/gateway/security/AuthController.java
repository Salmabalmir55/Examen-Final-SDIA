package ma.enset.bank.gateway.security;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UserDetailsRepositoryReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.ReactiveUserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Connexion : verifie l'identifiant et le mot de passe puis delivre un jeton JWT. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  public record LoginRequest(String username, String password) {}

  public record LoginResponse(String token, String username, List<String> roles, Instant expiresAt) {}

  private final ReactiveAuthenticationManager authenticationManager;
  private final JwtEncoder jwtEncoder;
  private final SecurityProperties properties;

  public AuthController(ReactiveUserDetailsService users, PasswordEncoder passwordEncoder,
                        JwtEncoder jwtEncoder, SecurityProperties properties) {
    var manager = new UserDetailsRepositoryReactiveAuthenticationManager(users);
    manager.setPasswordEncoder(passwordEncoder);
    this.authenticationManager = manager;
    this.jwtEncoder = jwtEncoder;
    this.properties = properties;
  }

  @PostMapping("/login")
  public Mono<ResponseEntity<Object>> login(@RequestBody LoginRequest request) {
    if (request == null || isBlank(request.username()) || isBlank(request.password())) {
      return Mono.just(error(HttpStatus.BAD_REQUEST, "Identifiant et mot de passe obligatoires"));
    }
    return authenticationManager
        .authenticate(new UsernamePasswordAuthenticationToken(request.username().trim(), request.password()))
        .map(auth -> ResponseEntity.ok((Object) issueToken(auth)))
        .onErrorResume(AuthenticationException.class,
            e -> Mono.just(error(HttpStatus.UNAUTHORIZED, "Identifiant ou mot de passe incorrect")));
  }

  private LoginResponse issueToken(Authentication auth) {
    Instant now = Instant.now();
    Instant expiresAt = now.plus(properties.tokenTtl());
    List<String> roles = auth.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .map(a -> a.startsWith("ROLE_") ? a.substring(5) : a)
        .toList();
    JwtClaimsSet claims = JwtClaimsSet.builder()
        .issuer(SecurityConfig.ISSUER)
        .subject(auth.getName())
        .issuedAt(now)
        .expiresAt(expiresAt)
        .claim("roles", roles)
        .build();
    String token = jwtEncoder
        .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
        .getTokenValue();
    return new LoginResponse(token, auth.getName(), roles, expiresAt);
  }

  private static ResponseEntity<Object> error(HttpStatus status, String message) {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }

  private static boolean isBlank(String value) {
    return value == null || value.isBlank();
  }
}
