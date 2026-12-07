package ma.enset.bank.transfer.mcp;

import java.util.List;
import ma.enset.bank.common.dtos.TransferDTO;
import ma.enset.bank.common.dtos.TransferList;
import ma.enset.bank.common.enums.TransferStatus;
import ma.enset.bank.common.queries.GetAllTransfersQuery;
import ma.enset.bank.common.queries.GetTransferByIdQuery;
import ma.enset.bank.common.queries.GetTransfersByBeneficiaryQuery;
import ma.enset.bank.common.queries.GetTransfersByStatusQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/** Outils MCP en lecture seule sur les virements. */
@Component
public class TransferMcpTools {
  private final QueryGateway queryGateway;

  public TransferMcpTools(QueryGateway queryGateway) {
    this.queryGateway = queryGateway;
  }

  @Tool(description = "Liste tous les virements, du plus récent au plus ancien (montant en DH, type NORMAL ou INSTANT, état PENDING, EXECUTED, REJECTED ou CANCELED)")
  public List<TransferDTO> listTransfers() {
    return list(new GetAllTransfersQuery());
  }

  @Tool(description = "Retourne un virement à partir de son identifiant")
  public TransferDTO getTransferById(@ToolParam(description = "Identifiant (UUID) du virement") String id) {
    return queryGateway
        .query(new GetTransferByIdQuery(id), ResponseTypes.instanceOf(TransferDTO.class))
        .join();
  }

  @Tool(description = "Liste les virements envoyés à un bénéficiaire donné")
  public List<TransferDTO> getTransfersByBeneficiary(
      @ToolParam(description = "Identifiant (UUID) du bénéficiaire") String beneficiaryId) {
    return list(new GetTransfersByBeneficiaryQuery(beneficiaryId));
  }

  @Tool(description = "Liste les virements dans un état donné")
  public List<TransferDTO> getTransfersByStatus(
      @ToolParam(description = "État : PENDING, EXECUTED, REJECTED ou CANCELED") TransferStatus status) {
    return list(new GetTransfersByStatusQuery(status));
  }

  private List<TransferDTO> list(Object query) {
    return queryGateway.query(query, ResponseTypes.instanceOf(TransferList.class)).join().items();
  }
}
