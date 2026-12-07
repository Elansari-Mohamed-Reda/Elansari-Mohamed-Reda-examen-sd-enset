package ma.enset.elansari.transfer_service.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider transferToolCallbackProvider(TransferMcpTools transferMcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(transferMcpTools)
                .build();
    }
}
