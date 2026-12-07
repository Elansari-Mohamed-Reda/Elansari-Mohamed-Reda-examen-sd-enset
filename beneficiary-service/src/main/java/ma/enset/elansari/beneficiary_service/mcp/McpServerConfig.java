package ma.enset.elansari.beneficiary_service.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfig {

    @Bean
    public ToolCallbackProvider beneficiaryToolCallbackProvider(BeneficiaryMcpTools beneficiaryMcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(beneficiaryMcpTools)
                .build();
    }
}
