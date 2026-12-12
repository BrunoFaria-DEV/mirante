package br.com.mirante.shared.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:;"
            + " font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'self'; form-action 'self';"
            + " frame-ancestors 'none'";

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** API para máquinas: token por fonte, sem sessão e sem CSRF; erros em ProblemDetails. */
    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, AutenticacaoPorToken autenticacao) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new FiltroTokenApi(autenticacao), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasAuthority("INGESTAO"))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
                    res.setCharacterEncoding("UTF-8");
                    res.getWriter()
                            .write("{\"type\":\"about:blank\",\"title\":\"Não autenticado\",\"status\":401,"
                                    + "\"detail\":\"Envie o token da fonte em Authorization: Bearer <token>.\"}");
                }))
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives("default-src 'none'")));
        return http.build();
    }

    /** Telas: login por formulário, CSRF ligado, CSP sem inline. */
    @Bean
    @Order(2)
    SecurityFilterChain telas(
            HttpSecurity http, EstadoInstalacao estado, TentativasLogin tentativas, SucessoLogin sucesso)
            throws Exception {
        http.addFilterBefore(new FiltroPrimeiroAcesso(estado), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new FiltroBloqueioLogin(tentativas), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a.requestMatchers(
                                "/dist/**", "/favicon.svg", "/error/**", "/error", "/entrar", "/primeiro-acesso")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .formLogin(f -> f.loginPage("/entrar")
                        .usernameParameter("email")
                        .passwordParameter("senha")
                        .successHandler(sucesso)
                        .failureUrl("/entrar?erro")
                        .permitAll())
                .logout(l -> l.logoutUrl("/sair").logoutSuccessUrl("/entrar?saiu"))
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives(CSP))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)));
        return http.build();
    }
}
