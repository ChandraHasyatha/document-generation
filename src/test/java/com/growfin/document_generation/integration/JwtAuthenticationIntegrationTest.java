package com.growfin.document_generation.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertTrue;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import com.growfin.document_generation.entity.UserAccount;
import com.growfin.document_generation.entity.UserRole;
import com.growfin.document_generation.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:jwt_security_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.cors.allowed-origin=https://document-studio.example",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.health.rabbit.enabled=false"
})
@ActiveProfiles("local-storage")
@AutoConfigureMockMvc
class JwtAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void resetAccounts() {
        userRepository.deleteAll();
        userRepository.save(new UserAccount("test-user", passwordEncoder.encode("test-password"), UserRole.ADMIN));
    }

    @Test
    void loginReturnsSignedBearerTokenForValidCredentials() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-user\",\"password\":\"test-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
        org.junit.jupiter.api.Assertions.assertEquals(3, token.split("\\.").length);
    }

    @Test
    void localFrontendOriginCanPostLogin() throws Exception {
        String localFrontendOrigin = "http://localhost:5173";
        mockMvc.perform(post("/api/auth/login")
                        .header("Origin", localFrontendOrigin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-user\",\"password\":\"test-password\"}"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", localFrontendOrigin))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void invalidCredentialsReturnJsonUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"test-user\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }

    @Test
    void validTokenAllowsProtectedTemplateApi() throws Exception {
        String token = loginAndGetToken();
        mockMvc.perform(get("/api/templates").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/documents").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void expiredTokenReturnsJsonUnauthorized() throws Exception {
        Instant now = Instant.now();
        String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("document-generation").subject("test-user")
                        .issuedAt(now.minusSeconds(120)).expiresAt(now.minusSeconds(60))
                        .claim("scope", "documents").build())).getTokenValue();
        mockMvc.perform(get("/api/templates").header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Authentication is required or the access token is invalid or expired"));
    }

    @Test
    void protectedApiRejectsMissingTokenWithJsonAndHealthIsPublic() throws Exception {
        mockMvc.perform(get("/api/templates"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void corsAllowsConfiguredProductionOriginAndRejectsUnapprovedOrigin() throws Exception {
        String frontendOrigin = "https://document-studio.example";
        mockMvc.perform(options("/api/documents")
                        .header("Origin", frontendOrigin)
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", frontendOrigin));

        mockMvc.perform(options("/api/documents")
                        .header("Origin", "https://unapproved.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void corsAllowsLocalFrontendPreflightForLogin() throws Exception {
        String localFrontendOrigin = "http://localhost:5173";
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", localFrontendOrigin)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Origin", localFrontendOrigin))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("POST")));
    }

    @Test
    void adminCanCreateListAndDeleteViewerWithoutExposingPasswordHash() throws Exception {
        String adminToken = loginAndGetToken("test-user", "test-password");
        MvcResult created = mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"viewer-one\",\"password\":\"viewer-password-123\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("viewer-one"))
                .andExpect(jsonPath("$.role").value("VIEWER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();
        long viewerId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        assertTrue(passwordEncoder.matches("viewer-password-123",
                userRepository.findById(viewerId).orElseThrow().getPasswordHash()));

        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[1].username").value("viewer-one"))
                .andExpect(jsonPath("$[1].role").value("VIEWER"))
                .andExpect(jsonPath("$[1].passwordHash").doesNotExist());

        mockMvc.perform(delete("/api/admin/users/{id}", viewerId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void viewerCannotAccessAdminApiButCanUseDocumentApi() throws Exception {
        userRepository.save(new UserAccount("viewer-one", passwordEncoder.encode("viewer-password-123"), UserRole.VIEWER));
        String viewerToken = loginAndGetToken("viewer-one", "viewer-password-123");

        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mockMvc.perform(get("/api/templates").header("Authorization", "Bearer " + viewerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/users")
                        .header("Authorization", "Bearer " + viewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"blocked-user\",\"password\":\"viewer-password-123\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotDeleteSelfAndCanSafelyDeleteAnotherAdmin() throws Exception {
        String adminToken = loginAndGetToken("test-user", "test-password");
        long adminId = userRepository.findByUsername("test-user").orElseThrow().getId();

        mockMvc.perform(delete("/api/admin/users/{id}", adminId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You cannot delete the currently signed-in account"));

        userRepository.save(new UserAccount("second-admin", passwordEncoder.encode("another-password-123"), UserRole.ADMIN));
        long secondAdminId = userRepository.findByUsername("second-admin").orElseThrow().getId();
        mockMvc.perform(delete("/api/admin/users/{id}", secondAdminId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void userManagementValidatesDuplicateAndMissingAccounts() throws Exception {
        String adminToken = loginAndGetToken("test-user", "test-password");
        String request = "{\"username\":\"viewer-one\",\"password\":\"viewer-password-123\",\"role\":\"VIEWER\"}";
        mockMvc.perform(post("/api/admin/users").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/admin/users").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isConflict());
        mockMvc.perform(delete("/api/admin/users/99999").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/admin/users").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"short\",\"password\":\"short\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isBadRequest());
    }

    private String loginAndGetToken() throws Exception {
        return loginAndGetToken("test-user", "test-password");
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }
}
