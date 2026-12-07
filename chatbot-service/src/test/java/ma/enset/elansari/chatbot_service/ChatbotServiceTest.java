package ma.enset.elansari.chatbot_service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import ma.enset.elansari.chatbot_service.controller.ChatbotController;
import ma.enset.elansari.chatbot_service.dto.McpToolSummaryDTO;
import ma.enset.elansari.chatbot_service.mcp.McpClientManager;
import ma.enset.elansari.chatbot_service.security.JwtAuthConverter;
import ma.enset.elansari.chatbot_service.security.SecurityConfig;
import ma.enset.elansari.chatbot_service.service.BankingChatbotService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ChatbotController.class)
@Import({SecurityConfig.class, JwtAuthConverter.class, BankingChatbotService.class})
class ChatbotServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BankingChatbotService chatbotService;

    @MockitoBean
    private McpClientManager mcpClientManager;

    @MockitoBean
    private ObjectProvider<ChatModel> chatModelProvider;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldRejectUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/chatbot/tools"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldBlockWriteRequestsWithoutCallingMcp() throws Exception {
        mockMvc.perform(post("/chatbot/ask")
                        .with(jwt().authorities(new SimpleGrantedAuthority("CLIENT"))
                                .jwt(j -> j.subject("client1").tokenValue("jwt-client1")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "Peux-tu créer un virement de 500 DH ?", "conversationId": "c1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.toolsCalled").isEmpty())
                .andExpect(jsonPath("$.mcpTrace[0]").value("POLICY_GUARD: tentative d'opération d'écriture bloquée"));

        verify(mcpClientManager, never()).getClientsForUserToken(any());
    }

    @Test
    void shouldDiscoverOnlyReadOnlyMcpToolsAndExecuteDemoQuery() {
        McpSyncClient mockClient = mock(McpSyncClient.class);
        McpSchema.Tool listBen = new McpSchema.Tool(
                "listBeneficiaries", "Liste les bénéficiaires", "{\"type\":\"object\",\"properties\":{}}");
        McpSchema.Tool forbiddenWrite = new McpSchema.Tool(
                "createTransfer", "Interdit", "{\"type\":\"object\",\"properties\":{}}");

        when(mockClient.getClientInfo()).thenReturn(new McpSchema.Implementation("test-mcp-client", "1.0.0"));
        when(mockClient.listTools()).thenReturn(new McpSchema.ListToolsResult(List.of(listBen, forbiddenWrite), null));
        when(mockClient.callTool(any(McpSchema.CallToolRequest.class)))
                .thenReturn(new McpSchema.CallToolResult("[{\"nom\":\"Alami\",\"prenom\":\"Youssef\"}]", false));
        when(mcpClientManager.getClientsForUserToken("jwt-client1")).thenReturn(List.of(mockClient));

        List<McpToolSummaryDTO> discovered = chatbotService.discoverReadOnlyTools("jwt-client1");
        assertThat(discovered).extracting(McpToolSummaryDTO::name).containsExactly("listBeneficiaries");

        var response = chatbotService.ask("Lister mes bénéficiaires", "jwt-client1", "client1");
        assertThat(response.mode()).isEqualTo("DEMO_LOCAL");
        assertThat(response.toolsCalled()).containsExactly("listBeneficiaries");
        assertThat(response.reply()).contains("Alami");
    }
}
