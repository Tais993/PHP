package nl.tijsbeek.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;

@Configuration
public class SecurityConfig {

    static final String UNAUTHORIZED_DETAIL = "A valid bearer access token is required";

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, BearerAuthentication authentication, ObjectMapper objectMapper,
                                    UrlBasedCorsConfigurationSource corsConfigurationSource) {
        PathPatternRequestMatcher.Builder paths = PathPatternRequestMatcher.withDefaults();
        RequestMatcher publicRoutes = new OrRequestMatcher(
                paths.matcher(HttpMethod.POST, "/auth/register"),
                paths.matcher(HttpMethod.POST, "/auth/login"),
                paths.matcher(HttpMethod.POST, "/auth/github/exchange"),
                paths.matcher(HttpMethod.GET, "/swagger-ui.html"),
                paths.matcher(HttpMethod.GET, "/swagger-ui/**"),
                paths.matcher(HttpMethod.GET, "/v3/api-docs/**"),
                paths.matcher(HttpMethod.GET, "/v3/api-docs.yaml"));
        AuthenticationEntryPoint unauthorized = (request, response, exception) -> {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, UNAUTHORIZED_DETAIL);
            response.setStatus(problem.getStatus());
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            objectMapper.writeValue(response.getOutputStream(), problem);
        };

        return http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                // Protected requests require an explicit bearer header. Login and registration return tokens in JSON.
                // Revisit CSRF protection if this chain starts accepting credentials that browsers send automatically.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(publicRoutes).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new BearerFilter(authentication, publicRoutes, unauthorized),
                        AnonymousAuthenticationFilter.class)
                .build();
    }

    private static class BearerFilter extends OncePerRequestFilter {

        private final BearerAuthentication authentication;
        private final RequestMatcher publicRoutes;
        private final AuthenticationEntryPoint unauthorized;

        private BearerFilter(BearerAuthentication authentication, RequestMatcher publicRoutes,
                             AuthenticationEntryPoint unauthorized) {
            this.authentication = authentication;
            this.publicRoutes = publicRoutes;
            this.unauthorized = unauthorized;
        }

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            return publicRoutes.matches(request);
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            long accountId;
            try {
                accountId = authentication.requireAccountId(request.getHeader(HttpHeaders.AUTHORIZATION));
            } catch (BadCredentialsException exception) {
                unauthorized.commence(request, response, exception);
                return;
            }

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(accountId, null, List.of()));
            SecurityContextHolder.setContext(context);
            chain.doFilter(request, response);
        }
    }
}
