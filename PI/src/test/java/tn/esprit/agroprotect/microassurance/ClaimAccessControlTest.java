package tn.esprit.agroprotect.microassurance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tn.esprit.agroprotect.AgroProtectApplication;
import tn.esprit.agroprotect.identity.entity.Role;
import tn.esprit.agroprotect.identity.entity.User;
import tn.esprit.agroprotect.identity.entity.UserStatus;
import tn.esprit.agroprotect.identity.repository.RoleRepository;
import tn.esprit.agroprotect.identity.repository.UserRepository;
import tn.esprit.agroprotect.identity.security.CustomUserDetailsService;
import tn.esprit.agroprotect.identity.security.JwtTokenProvider;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks who can create, read and process claims, using real JWTs and an in-memory database.
 */
@SpringBootTest(classes = AgroProtectApplication.class, properties = {
        "jwt.secret-key=test-only-signing-key-with-at-least-32-bytes",
        "jwt.access-token-ttl=900000",
        "jwt.refresh-token-ttl=604800000",
        "security.aes-secret-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "logging.level.root=WARN",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClaimAccessControlTest {

    private static final String CLAIMS = "/v1/microassurance/sinistres";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private CustomUserDetailsService userDetails;
    @Autowired private JwtTokenProvider tokens;

    @MockBean private StringRedisTemplate redis;

    private User farmerA;
    private User farmerB;
    private User expert;

    @BeforeEach
    void createUsers() {
        farmerA = user("USER");
        farmerB = user("USER");
        expert = user("EXPERT");
    }

    @Test
    void anonymousCannotCreateOrReadClaims() throws Exception {
        mvc.perform(claimBody(post(CLAIMS))).andExpect(status().is4xxClientError());
        mvc.perform(get(CLAIMS)).andExpect(status().is4xxClientError());
    }

    @Test
    void invalidTokenIsRejected() throws Exception {
        mvc.perform(claimBody(post(CLAIMS)).header("Authorization", "Bearer not-a-token"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void roleWithoutClaimAccessCannotCreate() throws Exception {
        mvc.perform(as(user("WORKER"), claimBody(post(CLAIMS)))).andExpect(status().isForbidden());
    }

    @Test
    void claimBelongsToItsCreator() throws Exception {
        JsonNode claim = createClaim(farmerB);
        assertThat(farmerB.getId()).isNotEqualTo(1L);
        assertThat(claim.get("createdByUserId").asLong()).isEqualTo(farmerB.getId());
    }

    @Test
    void userCannotReadSomeoneElsesClaim() throws Exception {
        long id = createClaim(farmerA).get("id").asLong();

        mvc.perform(as(farmerA, get(CLAIMS + "/" + id))).andExpect(status().isOk());
        mvc.perform(as(farmerB, get(CLAIMS + "/" + id))).andExpect(status().isForbidden());
        mvc.perform(as(farmerB, get(CLAIMS))).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void onlyExpertOrAdminCanProcessAClaim() throws Exception {
        long id = createClaim(farmerA).get("id").asLong();

        mvc.perform(as(farmerA, patch(CLAIMS + "/" + id + "/start-evaluation"))).andExpect(status().isForbidden());
        mvc.perform(as(expert, patch(CLAIMS + "/" + id + "/start-evaluation"))).andExpect(status().isOk());
        mvc.perform(as(expert, patch(CLAIMS + "/" + id + "/validate"))).andExpect(status().isOk());
        mvc.perform(as(expert, post("/v1/microassurance/sinistres/" + id + "/indemnisations")))
                .andExpect(status().isForbidden());
    }

    private JsonNode createClaim(User owner) throws Exception {
        String body = mvc.perform(as(owner, claimBody(post(CLAIMS))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    private MockHttpServletRequestBuilder claimBody(MockHttpServletRequestBuilder request) {
        return request.contentType(MediaType.APPLICATION_JSON)
                .content("{\"typeSinistre\":\"SECHERESSE\",\"description\":\"Test claim\",\"estimationPerte\":1000}");
    }

    private MockHttpServletRequestBuilder as(User user, MockHttpServletRequestBuilder request) {
        Set<String> names = new HashSet<>();
        user.getRoles().forEach(role -> names.add(role.getName()));
        String token = tokens.generateAccessToken(
                userDetails.loadUserByUsername(user.getUuid()), user.getUuid(), "test-device", names, Set.of());
        return request.header("Authorization", "Bearer " + token);
    }

    private User user(String roleName) {
        Role role = roles.findByName(roleName).orElseThrow();
        return users.save(User.builder()
                .email(UUID.randomUUID() + "@example.test")
                .firstName("Test").lastName(roleName)
                .status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(role)))
                .build());
    }
}
