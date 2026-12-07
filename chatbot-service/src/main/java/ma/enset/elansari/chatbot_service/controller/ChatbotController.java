package ma.enset.elansari.chatbot_service.controller;

import java.util.List;
import ma.enset.elansari.chatbot_service.dto.ChatRequestDTO;
import ma.enset.elansari.chatbot_service.dto.ChatResponseDTO;
import ma.enset.elansari.chatbot_service.dto.McpToolSummaryDTO;
import ma.enset.elansari.chatbot_service.service.BankingChatbotService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/chatbot")
@PreAuthorize("hasAnyAuthority('CLIENT','ADMIN')")
public class ChatbotController {

    private final BankingChatbotService chatbotService;

    public ChatbotController(BankingChatbotService chatbotService) {
        this.chatbotService = chatbotService;
    }

    @PostMapping("/ask")
    public ChatResponseDTO ask(@RequestBody ChatRequestDTO request, Authentication authentication) {
        String tokenValue = extractBearerToken(authentication);
        return chatbotService.ask(request.message(), tokenValue, authentication.getName());
    }

    @GetMapping("/tools")
    public List<McpToolSummaryDTO> listTools(Authentication authentication) {
        String tokenValue = extractBearerToken(authentication);
        return chatbotService.discoverReadOnlyTools(tokenValue);
    }

    private String extractBearerToken(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            return jwtAuth.getToken().getTokenValue();
        }
        throw new SecurityException("Jeton JWT requis");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleBadRequest(IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
    }

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<String> handleSecurity(SecurityException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleError(Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body("Erreur de communication MCP / assistant : " + e.getMessage());
    }
}
