package ma.enset.elansari.chatbot_service.dto;

import java.time.Instant;
import java.util.List;

public record ChatResponseDTO(
        String reply,
        String mode,
        List<String> toolsCalled,
        List<String> mcpTrace,
        Instant timestamp
) {
}
