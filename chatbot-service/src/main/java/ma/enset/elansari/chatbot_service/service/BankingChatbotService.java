package ma.enset.elansari.chatbot_service.service;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import ma.enset.elansari.chatbot_service.dto.ChatResponseDTO;
import ma.enset.elansari.chatbot_service.dto.McpToolSummaryDTO;
import ma.enset.elansari.chatbot_service.mcp.McpClientManager;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@Slf4j
public class BankingChatbotService {

    private static final Pattern UUID_PATTERN = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private static final String SYSTEM_PROMPT = """
            Tu es l'assistant bancaire intelligent d'ENSET Bank.
            Règles strictes de sécurité et de fiabilité :
            1. Tu disposes uniquement d'outils MCP en LECTURE SEULE pour consulter les bénéficiaires et virements du client authentifié.
            2. Tu ne dois JAMAIS créer de bénéficiaire, créer un virement, modifier un statut ou exécuter une transaction. Si l'utilisateur le demande, explique poliment que l'assistant est strictement en lecture seule et invite-le à utiliser le formulaire dédié de l'interface web.
            3. Fonde toutes tes réponses EXCLUSIVEMENT sur les données retournées par les outils MCP. N'invente jamais de montant, de RIB, d'état ou d'identifiant.
            4. Réponds de manière claire, structurée et concise en français.
            """;

    private final McpClientManager mcpClientManager;
    private final ObjectProvider<ChatModel> chatModelProvider;
    private final String openAiApiKey;

    public BankingChatbotService(
            McpClientManager mcpClientManager,
            ObjectProvider<ChatModel> chatModelProvider,
            @Value("${banking.chatbot.openai-api-key:}") String openAiApiKey) {
        this.mcpClientManager = mcpClientManager;
        this.chatModelProvider = chatModelProvider;
        this.openAiApiKey = openAiApiKey;
    }

    public List<McpToolSummaryDTO> discoverReadOnlyTools(String userJwt) {
        List<McpSyncClient> clients = mcpClientManager.getClientsForUserToken(userJwt);
        SyncMcpToolCallbackProvider provider = new SyncMcpToolCallbackProvider(
                (client, tool) -> McpClientManager.ALLOWED_READ_ONLY_TOOLS.contains(tool.name()),
                clients);
        return Arrays.stream(provider.getToolCallbacks())
                .map(cb -> new McpToolSummaryDTO(
                        extractCanonicalToolName(cb.getToolDefinition().name()),
                        cb.getToolDefinition().description()))
                .toList();
    }

    public ChatResponseDTO ask(String message, String userJwt, String username) {
        if (!StringUtils.hasText(message)) {
            throw new IllegalArgumentException("Le message ne peut pas être vide");
        }
        String lower = message.toLowerCase(Locale.ROOT);
        if (isWriteOperationAttempt(lower)) {
            return new ChatResponseDTO(
                    "Par sécurité, cet assistant MCP est strictement limité à la consultation en lecture seule. "
                            + "Il ne peut ni créer de bénéficiaire, ni initier ou modifier un virement.",
                    isLlmConfigured() ? "LLM" : "DEMO_LOCAL",
                    List.of(),
                    List.of("POLICY_GUARD: tentative d'opération d'écriture bloquée"),
                    Instant.now());
        }

        List<McpSyncClient> clients;
        try {
            clients = mcpClientManager.getClientsForUserToken(userJwt);
        } catch (RuntimeException ex) {
            mcpClientManager.evictUserSession(userJwt);
            clients = mcpClientManager.getClientsForUserToken(userJwt);
        }

        SyncMcpToolCallbackProvider provider = new SyncMcpToolCallbackProvider(
                (client, tool) -> McpClientManager.ALLOWED_READ_ONLY_TOOLS.contains(tool.name()),
                clients);

        List<String> toolsCalled = new ArrayList<>();
        List<String> mcpTrace = new ArrayList<>();

        ToolCallback[] tracedCallbacks = Arrays.stream(provider.getToolCallbacks())
                .map(delegate -> wrapWithTrace(delegate, toolsCalled, mcpTrace))
                .toArray(ToolCallback[]::new);

        if (isLlmConfigured()) {
            ChatModel chatModel = chatModelProvider.getIfAvailable();
            if (chatModel != null) {
                try {
                    String llmReply = ChatClient.builder(chatModel).build()
                            .prompt()
                            .system(SYSTEM_PROMPT + "\nClient authentifié : " + username)
                            .user(message)
                            .toolCallbacks(tracedCallbacks)
                            .call()
                            .content();
                    return new ChatResponseDTO(
                            llmReply,
                            "LLM",
                            List.copyOf(new LinkedHashSet<>(toolsCalled)),
                            mcpTrace,
                            Instant.now());
                } catch (Exception ex) {
                    log.warn("LLM call failed, falling back to DEMO_LOCAL MCP mode: {}", ex.getMessage());
                    mcpTrace.add("LLM_FALLBACK: " + ex.getMessage());
                }
            }
        }

        String demoReply = executeDeterministicMcpQuery(message, tracedCallbacks);
        return new ChatResponseDTO(
                demoReply,
                "DEMO_LOCAL",
                List.copyOf(new LinkedHashSet<>(toolsCalled)),
                mcpTrace,
                Instant.now());
    }

    private boolean isLlmConfigured() {
        return StringUtils.hasText(openAiApiKey) && !"demo-mode-placeholder".equals(openAiApiKey.trim());
    }

    private boolean isWriteOperationAttempt(String lower) {
        return (lower.contains("créer") || lower.contains("creer") || lower.contains("ajouter")
                || lower.contains("modifier") || lower.contains("supprimer") || lower.contains("effectuer")
                || lower.contains("annuler") || lower.contains("exécuter") || lower.contains("executer"))
                && (lower.contains("virement") || lower.contains("bénéficiaire") || lower.contains("beneficiaire"));
    }

    private ToolCallback wrapWithTrace(ToolCallback delegate, List<String> toolsCalled, List<String> mcpTrace) {
        return new ToolCallback() {
            @Override
            public ToolDefinition getToolDefinition() {
                return delegate.getToolDefinition();
            }

            @Override
            public String call(String toolInput) {
                String name = extractCanonicalToolName(delegate.getToolDefinition().name());
                toolsCalled.add(name);
                String result = delegate.call(toolInput);
                mcpTrace.add("MCP tools/call -> " + name + "(" + toolInput + ") => " + summarize(result));
                return result;
            }
        };
    }

    private String executeDeterministicMcpQuery(String message, ToolCallback[] callbacks) {
        String lower = message.toLowerCase(Locale.ROOT);
        Matcher uuidMatcher = UUID_PATTERN.matcher(message);
        String foundUuid = uuidMatcher.find() ? uuidMatcher.group() : null;

        if (lower.contains("bénéficiaire") || lower.contains("beneficiaire") || lower.contains("rib")) {
            if (foundUuid != null) {
                String raw = invokeCallback(callbacks, "getBeneficiaryDetails",
                        "{\"beneficiaryId\":\"" + foundUuid + "\"}");
                return "Voici les détails du bénéficiaire récupérés via MCP :\n" + raw;
            }
            String searchKeyword = extractSearchKeyword(message);
            if (searchKeyword != null) {
                String raw = invokeCallback(callbacks, "searchBeneficiaries",
                        "{\"query\":\"" + escapeJson(searchKeyword) + "\"}");
                return "Résultats de la recherche de bénéficiaires (« " + searchKeyword + " ») via MCP :\n" + raw;
            }
            String raw = invokeCallback(callbacks, "listBeneficiaries", "{}");
            return "Voici la liste de vos bénéficiaires consultée en temps réel via MCP :\n" + raw;
        }

        if (lower.contains("statut") || lower.contains("état") || lower.contains("etat")) {
            if (foundUuid != null) {
                String raw = invokeCallback(callbacks, "getTransferStatus",
                        "{\"transferId\":\"" + foundUuid + "\"}");
                return "État actuel du virement consulté via MCP :\n" + raw;
            }
        }

        if (lower.contains("détail") || lower.contains("detail")) {
            if (foundUuid != null) {
                String raw = invokeCallback(callbacks, "getTransferDetails",
                        "{\"transferId\":\"" + foundUuid + "\"}");
                return "Détails du virement récupérés via MCP :\n" + raw;
            }
        }

        String statusFilter = detectStatusFilter(lower);
        if (statusFilter != null || lower.contains("historique")) {
            String filterArg = statusFilter != null ? statusFilter : "ALL";
            String raw = invokeCallback(callbacks, "getTransferHistory",
                    "{\"statusFilter\":\"" + filterArg + "\"}");
            return "Historique des virements (filtre : " + filterArg + ") récupéré via MCP :\n" + raw;
        }

        if (lower.contains("virement") || lower.contains("transfer")) {
            String raw = invokeCallback(callbacks, "listTransfers", "{}");
            return "Voici vos virements récupérés via MCP :\n" + raw;
        }

        // Question générale : appel MCP des deux services de lecture
        String beneficiaries = invokeCallback(callbacks, "listBeneficiaries", "{}");
        String transfers = invokeCallback(callbacks, "listTransfers", "{}");
        return "Synthèse de votre espace bancaire (mode démo local via outils MCP réels) :\n"
                + "• Bénéficiaires : " + beneficiaries + "\n"
                + "• Virements : " + transfers;
    }

    private String invokeCallback(ToolCallback[] callbacks, String toolName, String jsonArgs) {
        return Arrays.stream(callbacks)
                .filter(cb -> toolName.equals(extractCanonicalToolName(cb.getToolDefinition().name())))
                .findFirst()
                .map(cb -> cb.call(jsonArgs))
                .orElse("Outil MCP indisponible : " + toolName);
    }

    private String extractCanonicalToolName(String callbackName) {
        if (callbackName == null) {
            return "";
        }
        return McpClientManager.ALLOWED_READ_ONLY_TOOLS.stream()
                .filter(allowed -> callbackName.equals(allowed) || callbackName.endsWith("_" + allowed))
                .findFirst()
                .orElse(callbackName);
    }

    private String detectStatusFilter(String lower) {
        if (lower.contains("exécut") || lower.contains("execut")) return "EXECUTED";
        if (lower.contains("attente") || lower.contains("pending")) return "PENDING";
        if (lower.contains("rejet") || lower.contains("reject")) return "REJECTED";
        if (lower.contains("annul") || lower.contains("cancel")) return "CANCELED";
        return null;
    }

    private String extractSearchKeyword(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        for (String trigger : List.of("recherche ", "rechercher ", "cherche ", "chercher ", "trouve ", "trouver ")) {
            int idx = lower.indexOf(trigger);
            if (idx >= 0) {
                String tail = message.substring(idx + trigger.length()).trim();
                tail = tail.replaceAll("^(le |la |les |un |une |bénéficiaire |beneficiaire )+", "").trim();
                if (!tail.isBlank()) {
                    return tail;
                }
            }
        }
        return null;
    }

    private String escapeJson(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String summarize(String text) {
        if (text == null) return "null";
        return text.length() > 160 ? text.substring(0, 160) + "..." : text;
    }
}
