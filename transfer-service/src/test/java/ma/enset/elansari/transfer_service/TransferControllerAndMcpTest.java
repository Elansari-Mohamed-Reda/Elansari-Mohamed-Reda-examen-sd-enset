package ma.enset.elansari.transfer_service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import ma.enset.elansari.common_api.dtos.BeneficiaryDTO;
import ma.enset.elansari.common_api.dtos.TransferDTO;
import ma.enset.elansari.common_api.enums.TransferStatus;
import ma.enset.elansari.common_api.enums.TransferType;
import ma.enset.elansari.common_api.enums.TypePersonne;
import ma.enset.elansari.common_api.queries.GetBeneficiaryByIdQuery;
import ma.enset.elansari.transfer_service.command.commands.ChangeTransferStatusCommand;
import ma.enset.elansari.transfer_service.command.commands.CreateTransferCommand;
import ma.enset.elansari.transfer_service.command.controllers.TransferCommandController;
import ma.enset.elansari.transfer_service.mcp.TransferMcpTools;
import ma.enset.elansari.transfer_service.query.controllers.TransferQueryController;
import ma.enset.elansari.transfer_service.security.JwtAuthConverter;
import ma.enset.elansari.transfer_service.security.SecurityConfig;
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

@WebMvcTest(controllers = {TransferCommandController.class, TransferQueryController.class})
@Import({SecurityConfig.class, JwtAuthConverter.class, TransferMcpTools.class})
class TransferControllerAndMcpTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TransferMcpTools mcpTools;

    @MockitoBean
    private CommandGateway commandGateway;

    @MockitoBean
    private QueryGateway queryGateway;

    @MockitoBean
    private EventStore eventStore;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectUnauthenticatedRequest() throws Exception {
        mockMvc.perform(get("/query/transfers/all"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectTransferWhenBeneficiaryDoesNotExist() throws Exception {
        when(queryGateway.query(any(GetBeneficiaryByIdQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalArgumentException("Bénéficiaire introuvable")));

        mockMvc.perform(post("/commands/transfers/create")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CLIENT"))
                                .jwt(j -> j.subject("client1").claim("preferred_username", "client1")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "beneficiaryId": "missing-id",
                                  "ribCompteDebite": "011780000012345678901234",
                                  "montant": 350.00,
                                  "description": "Test",
                                  "type": "NORMAL"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldAutoExecuteInstantTransferWhenBeneficiaryExists() throws Exception {
        BeneficiaryDTO beneficiary = new BeneficiaryDTO(
                "ben-1", "Alami", "Youssef", "011780000012345678901234", TypePersonne.PHYSIQUE, "client1");
        when(queryGateway.query(any(GetBeneficiaryByIdQuery.class), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(beneficiary));
        when(commandGateway.send(any())).thenReturn(CompletableFuture.completedFuture("tr-id"));

        mockMvc.perform(post("/commands/transfers/create")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CLIENT"))
                                .jwt(j -> j.subject("client1").claim("preferred_username", "client1")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "beneficiaryId": "ben-1",
                                  "ribCompteDebite": "011780000012345678901234",
                                  "montant": 500.00,
                                  "description": "Virement instantané",
                                  "type": "INSTANTANE"
                                }
                                """))
                .andExpect(status().isOk());

        verify(commandGateway).send(any(CreateTransferCommand.class));
        verify(commandGateway).send(any(ChangeTransferStatusCommand.class));
    }

    @Test
    void shouldForbidClientAccessingAnotherClientTransferViaMcp() {
        TransferDTO foreign = new TransferDTO(
                "tr-99", "ben-2", "011780000012345678901234", new BigDecimal("250.00"),
                "Secret", LocalDateTime.now(), TransferType.NORMAL, TransferStatus.PENDING, "En attente", "client2");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("client1", "n/a", List.of(new SimpleGrantedAuthority("CLIENT"))));
        when(queryGateway.query(any(), any(ResponseType.class)))
                .thenReturn(CompletableFuture.completedFuture(foreign));

        assertThatThrownBy(() -> mcpTools.getTransferDetails("tr-99"))
                .isInstanceOf(SecurityException.class);
    }
}
