package ma.enset.elansari.beneficiary_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import ma.enset.elansari.beneficiary_service.command.controllers.BeneficiaryCommandController;
import ma.enset.elansari.beneficiary_service.mcp.BeneficiaryMcpTools;
import ma.enset.elansari.beneficiary_service.query.controllers.BeneficiaryQueryController;
import ma.enset.elansari.beneficiary_service.security.JwtAuthConverter;
import ma.enset.elansari.beneficiary_service.security.SecurityConfig;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.enums.TypePersonne;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.messaging.responsetypes.ResponseType;
import org.axonframework.queryhandling.QueryGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {BeneficiaryCommandController.class, BeneficiaryQueryController.class})
@Import({SecurityConfig.class, JwtAuthConverter.class, BeneficiaryMcpTools.class})
class BeneficiarySecurityAndMcpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BeneficiaryMcpTools mcpTools;

    @MockitoBean
    private CommandGateway commandGateway;

    @MockitoBean
    private QueryGateway queryGateway;

    @MockitoBean
    private EventStore eventStore;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectUnauthenticatedRequestWith401() throws Exception {
        mockMvc.perform(get("/query/beneficiaries/all"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowClientToCreateBeneficiaryAndRejectInvalidRole() throws Exception {
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture("ben-123"));

        mockMvc.perform(post("/commands/beneficiaries/create")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CLIENT"))
                                .jwt(j -> j.claim("preferred_username", "client1")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "Alami",
                                  "prenom": "Youssef",
                                  "rib": "011780000012345678901234",
                                  "typePersonne": "PHYSIQUE"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/commands/beneficiaries/create")
                        .with(jwt().authorities(new SimpleGrantedAuthority("MCP_SERVICE")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldEnforceClientIsolationOnMcpTools() {
        BeneficiaryDTO owned = new BeneficiaryDTO(
                "ben-1", "Alami", "Youssef", "011780000012345678901234", TypePersonne.PHYSIQUE, "client1");
        BeneficiaryDTO foreign = new BeneficiaryDTO(
                "ben-2", "Bennani", "Sara", "007780000098765432109876", TypePersonne.PHYSIQUE, "client2");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("client1", "n/a", List.of(new SimpleGrantedAuthority("CLIENT"))));

        when(queryGateway.query(any(), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(new BeneficiaryDTO[]{owned}));
        assertThat(mcpTools.listBeneficiaries()).containsExactly(owned);

        when(queryGateway.query(any(), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(foreign));
        assertThatThrownBy(() -> mcpTools.getBeneficiaryDetails("ben-2"))
                .isInstanceOf(SecurityException.class);
    }
}
