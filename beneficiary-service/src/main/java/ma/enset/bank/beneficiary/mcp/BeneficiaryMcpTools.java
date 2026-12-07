package ma.enset.bank.beneficiary.mcp;

import java.util.List;
import ma.enset.bank.common.dtos.BeneficiaryDTO;
import ma.enset.bank.common.dtos.BeneficiaryList;
import ma.enset.bank.common.queries.GetAllBeneficiariesQuery;
import ma.enset.bank.common.queries.GetBeneficiaryByIdQuery;
import ma.enset.bank.common.queries.SearchBeneficiariesQuery;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/** Outils MCP en lecture seule, adosses a la partie Query (bus de requetes Axon). */
@Component
public class BeneficiaryMcpTools {
  private final QueryGateway queryGateway;

  public BeneficiaryMcpTools(QueryGateway queryGateway) {
    this.queryGateway = queryGateway;
  }

  @Tool(description = "Liste tous les bénéficiaires de la banque (id, prénom, nom, RIB, type de personne PHYSICAL ou LEGAL)")
  public List<BeneficiaryDTO> listBeneficiaries() {
    return queryGateway
        .query(new GetAllBeneficiariesQuery(), ResponseTypes.instanceOf(BeneficiaryList.class))
        .join()
        .items();
  }

  @Tool(description = "Retourne un bénéficiaire à partir de son identifiant")
  public BeneficiaryDTO getBeneficiaryById(
      @ToolParam(description = "Identifiant (UUID) du bénéficiaire") String id) {
    return queryGateway
        .query(new GetBeneficiaryByIdQuery(id), ResponseTypes.instanceOf(BeneficiaryDTO.class))
        .join();
  }

  @Tool(description = "Recherche des bénéficiaires dont le nom, le prénom ou le RIB contient un mot-clé")
  public List<BeneficiaryDTO> searchBeneficiaries(
      @ToolParam(description = "Mot-clé : partie du nom, du prénom ou du RIB") String keyword) {
    return queryGateway
        .query(new SearchBeneficiariesQuery(keyword), ResponseTypes.instanceOf(BeneficiaryList.class))
        .join()
        .items();
  }
}
