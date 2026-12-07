package ma.enset.bank.chatbot.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Assistant bancaire. Le LLM n'accede aux donnees qu'au travers des outils MCP exposes par la
 * partie lecture de beneficiary-service et transfer-service (aucun outil d'ecriture).
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {
  private static final String SYSTEM_PROMPT =
      """
      Tu es l'assistant conversationnel d'une banque marocaine. Tu aides le client à consulter
      ses bénéficiaires et ses virements. Utilise toujours les outils disponibles pour obtenir
      les données ; n'invente jamais un bénéficiaire, un virement, un montant ou un état.
      Tu es en lecture seule : tu ne peux ni créer, ni modifier, ni annuler un virement ;
      indique alors au client d'utiliser l'interface web. Les montants sont en dirhams (DH).
      Désigne toujours un bénéficiaire par son prénom et son nom (outil getBeneficiaryById),
      jamais par son identifiant technique. Réponds en français, en texte simple sans Markdown,
      de façon concise et claire.
      """;

  private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ChatController.class);
  private final ChatClient chatClient;
  private final List<ToolCallback> tools;

  public ChatController(ChatClient.Builder builder, List<ToolCallbackProvider> providers) {
    this.tools =
        providers.stream().flatMap(p -> Arrays.stream(p.getToolCallbacks())).toList();
    this.chatClient =
        builder.defaultSystem(SYSTEM_PROMPT).defaultToolCallbacks(tools).build();
  }

  public record ChatRequest(@NotBlank @Size(max = 2000) String message) {}

  public record ChatResponse(String answer) {}

  @PostMapping
  public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
    return new ChatResponse(chatClient.prompt().user(request.message()).call().content());
  }

  /** Liste des outils MCP decouverts aupres des services metier. */
  @GetMapping("/tools")
  public List<Map<String, String>> tools() {
    return tools.stream()
        .map(
            t ->
                Map.of(
                    "name", t.getToolDefinition().name(),
                    "description", t.getToolDefinition().description()))
        .toList();
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Map<String, String>> error(Exception e) {
    LOG.warn("Echec de l'appel a l'assistant : {}", e.toString());
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(Map.of("error", "L'assistant est momentanément indisponible. Réessayez plus tard."));
  }
}
