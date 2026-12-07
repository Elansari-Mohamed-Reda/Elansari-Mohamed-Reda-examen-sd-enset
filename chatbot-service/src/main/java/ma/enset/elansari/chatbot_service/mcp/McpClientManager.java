package ma.enset.elansari.chatbot_service.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class McpClientManager {

    public static final Set<String> ALLOWED_READ_ONLY_TOOLS = Set.of(
            "listBeneficiaries",
            "searchBeneficiaries",
            "getBeneficiaryDetails",
            "listTransfers",
            "getTransferDetails",
            "getTransferStatus",
            "getTransferHistory");

    private final String beneficiaryServerUrl;
    private final String transferServerUrl;
    private final ObjectMapper objectMapper;
    private final Map<String, List<McpSyncClient>> clientsByTokenHash = new ConcurrentHashMap<>();

    public McpClientManager(
            @Value("${banking.chatbot.mcp-servers.beneficiary-url:http://localhost:8081}") String beneficiaryServerUrl,
            @Value("${banking.chatbot.mcp-servers.transfer-url:http://localhost:8082}") String transferServerUrl,
            ObjectMapper objectMapper) {
        this.beneficiaryServerUrl = beneficiaryServerUrl;
        this.transferServerUrl = transferServerUrl;
        this.objectMapper = objectMapper;
    }

    public List<McpSyncClient> getClientsForUserToken(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) {
            throw new SecurityException("Jeton JWT utilisateur requis pour ouvrir une session MCP sécurisée");
        }
        String key = hashToken(bearerToken);
        return clientsByTokenHash.computeIfAbsent(key, k -> createAndInitializeClients(bearerToken));
    }

    public void evictUserSession(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) {
            return;
        }
        List<McpSyncClient> removed = clientsByTokenHash.remove(hashToken(bearerToken));
        if (removed != null) {
            removed.forEach(this::safeClose);
        }
    }

    private List<McpSyncClient> createAndInitializeClients(String bearerToken) {
        List<McpSyncClient> created = new ArrayList<>();
        try {
            created.add(connectServer("beneficiary-mcp-client", beneficiaryServerUrl, bearerToken));
            created.add(connectServer("transfer-mcp-client", transferServerUrl, bearerToken));
            return created;
        } catch (RuntimeException ex) {
            created.forEach(this::safeClose);
            throw ex;
        }
    }

    private McpSyncClient connectServer(String clientName, String baseUrl, String bearerToken) {
        log.info("Initializing MCP SSE connection to {} as {}", baseUrl, clientName);
        HttpClientSseClientTransport transport = HttpClientSseClientTransport.builder(baseUrl)
                .objectMapper(objectMapper)
                .customizeRequest(builder -> builder.header("Authorization", "Bearer " + bearerToken))
                .build();

        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(20))
                .initializationTimeout(Duration.ofSeconds(15))
                .clientInfo(new McpSchema.Implementation(clientName, "1.0.0"))
                .build();
        client.initialize();
        return client;
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return Integer.toHexString(token.hashCode());
        }
    }

    private void safeClose(McpSyncClient client) {
        try {
            client.closeGracefully();
        } catch (Exception ignored) {
        }
    }

    @PreDestroy
    public void shutdown() {
        clientsByTokenHash.values().forEach(list -> list.forEach(this::safeClose));
        clientsByTokenHash.clear();
    }
}
