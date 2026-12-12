package nl.tijsbeek.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WebConfigTest {
    @ParameterizedTest
    @CsvSource({
            "https://frontend.example, https://frontend.example, 200",
            "https://frontend.example, https://unknown.example, 403",
            "'', https://frontend.example, 403",
            "'', '', 200"
    })
    void checksOrigins(String configured, String origin, int expectedStatus) throws Exception {
        try (var context = context(configured)) {
            var request = get("/api/boards").contextPath("/api");
            if (!origin.isEmpty()) request.header("Origin", origin);
            var result = mockMvc(context)
                    .perform(request).andExpect(status().is(expectedStatus));
            if (expectedStatus == 200 && !origin.isEmpty()) {
                result.andExpect(header().string("Access-Control-Allow-Origin", origin));
            } else {
                result.andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /api/boards",
            "PUT, /api/views/1/sorting",
            "PATCH, /api/tasks/1"
    })
    void allowsJsonPreflightAndTrimsMultipleOrigins(String method, String path) throws Exception {
        try (var context = context("https://frontend.example, https://preview.example ")) {
            var response = mockMvc(context)
                    .perform(options(path).contextPath("/api")
                            .header("Origin", "https://preview.example")
                            .header("Access-Control-Request-Method", method)
                            .header("Access-Control-Request-Headers", "content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", "https://preview.example"))
                    .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"))
                    .andReturn().getResponse();

            assertThat(response.getHeader("Access-Control-Allow-Methods"))
                    .isNotNull()
                    .satisfies(methods -> assertThat(headerTokens(methods)).contains(method));
            assertThat(response.getHeader("Access-Control-Allow-Headers"))
                    .isNotNull()
                    .satisfies(headers -> assertThat(headerTokens(headers))
                            .usingElementComparator(String.CASE_INSENSITIVE_ORDER)
                            .contains("content-type"));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "https://frontend.example, 200",
            "https://unknown.example, 403"
    })
    void allowsAuthorizationPreflightOnlyForConfiguredOrigins(String origin, int expectedStatus) throws Exception {
        try (AnnotationConfigWebApplicationContext context = context("https://frontend.example")) {
            ResultActions result = mockMvc(context)
                    .perform(options("/api/auth/login").contextPath("/api")
                            .header("Origin", origin)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "authorization, content-type"))
                    .andExpect(status().is(expectedStatus));
            if (expectedStatus == 200) {
                result.andExpect(header().string("Access-Control-Allow-Origin", origin));
                assertThat(headerTokens(result.andReturn().getResponse().getHeader("Access-Control-Allow-Headers")))
                        .usingElementComparator(String.CASE_INSENSITIVE_ORDER)
                        .containsExactlyInAnyOrder("authorization", "content-type");
            } else {
                result.andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                        .andExpect(header().doesNotExist("Access-Control-Allow-Headers"));
            }
        }
    }

    private static List<String> headerTokens(String headerValue) {
        return Arrays.stream(headerValue.split(","))
                .map(String::trim)
                .toList();
    }

    private MockMvc mockMvc(AnnotationConfigWebApplicationContext context) {
        var source = context.getBean(UrlBasedCorsConfigurationSource.class);
        return MockMvcBuilders.webAppContextSetup(context).addFilters(new CorsFilter(source)).build();
    }

    private AnnotationConfigWebApplicationContext context(String origins) {
        var context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                "app.cors.allowed-origins=" + origins);
        context.register(WebConfig.class, TestMvcConfig.class, TestController.class);
        context.refresh();
        return context;
    }

    @Configuration
    @EnableWebMvc
    static class TestMvcConfig {}

    @RestController
    static class TestController {
        @PostMapping("/auth/login")
        void login() {
            // Registers the route for the CORS preflight test.
        }

        @GetMapping("/boards")
        String boards() {
            return "[]";
        }

        @PostMapping("/boards")
        void createBoard() {
            // Registers the route for the CORS preflight test.
        }

        @PutMapping("/views/{id}/sorting")
        void updateSorting() {
            // Registers the route for the CORS preflight test.
        }

        @PatchMapping("/tasks/{id}")
        void updateTask() {
            // Registers the route for the CORS preflight test.
        }
    }
}
