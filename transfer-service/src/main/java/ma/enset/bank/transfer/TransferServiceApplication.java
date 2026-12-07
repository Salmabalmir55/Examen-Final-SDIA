package ma.enset.bank.transfer;

import ma.enset.bank.transfer.mcp.TransferMcpTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class TransferServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(TransferServiceApplication.class, args);
  }

  /** Expose les outils de lecture (partie Query) au protocole MCP. */
  @Bean
  ToolCallbackProvider transferTools(TransferMcpTools tools) {
    return MethodToolCallbackProvider.builder().toolObjects(tools).build();
  }
}
