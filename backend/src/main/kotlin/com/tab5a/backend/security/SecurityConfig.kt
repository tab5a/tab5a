package com.tab5a.backend.security

import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig(
    private val firebaseTokenFilter: FirebaseTokenFilter,
    @Value("\${cors.allowed-origins:http://localhost:5173}") private val allowedOriginsValue: String
) {

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val configuration = CorsConfiguration().apply {
            allowedOrigins = allowedOriginsValue
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf("Authorization", "Content-Type", "Accept")
            allowCredentials = false
            maxAge = 3600
        }

        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", configuration)
        }
    }

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() }
            .cors { it.configurationSource(corsConfigurationSource()) }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling { exceptions ->
                exceptions.authenticationEntryPoint { _, response, _ ->
                    response.status = HttpServletResponse.SC_UNAUTHORIZED
                    response.contentType = MediaType.APPLICATION_JSON_VALUE
                    response.writer.write("""{"status":401,"error":"Authentication required"}""")
                }
                exceptions.accessDeniedHandler { _, response, _ ->
                    response.status = HttpServletResponse.SC_FORBIDDEN
                    response.contentType = MediaType.APPLICATION_JSON_VALUE
                    response.writer.write("""{"status":403,"error":"Access denied"}""")
                }
            }
            .authorizeHttpRequests { auth ->
                auth
                    // Health & public endpoints
                    .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                    // Spring forwards errors (e.g. a 404 from a public endpoint) to /error; without this
                    // the forward is blocked and the client gets 401 instead of the real status.
                    .requestMatchers("/error").permitAll()
                    .requestMatchers("/actuator/health", "/actuator/info", "/error").permitAll()
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/webhooks/paymob").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/webhooks/paymob/return").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/webhooks/whatsapp").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/webhooks/whatsapp").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/recipes/**", "/api/kitchens/**", "/api/media/**").permitAll()
                    // Unified idempotent auth sync (accessible to both unsynced and synced Firebase users)
                    .requestMatchers(HttpMethod.POST, "/api/auth/sync").authenticated()
                    // Admin-only routes
                    .requestMatchers("/api/admin/**").hasRole("ADMIN")
                    .requestMatchers("/api/vendor/applications/**", "/api/vendor/application/**").hasAnyRole("CUSTOMER", "VENDOR", "ADMIN")
                    .requestMatchers("/api/vendor/support-requests", "/api/vendor/support-requests/**").hasAnyRole("CUSTOMER", "VENDOR")
                    .requestMatchers("/api/vendor/**").hasRole("VENDOR")
                    // All other domain endpoints require an active synced role
                    .anyRequest().hasAnyRole("CUSTOMER", "VENDOR", "ADMIN")
            }
            .addFilterBefore(firebaseTokenFilter, UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }

    @Bean
    fun firebaseTokenFilterRegistration(filter: FirebaseTokenFilter): FilterRegistrationBean<FirebaseTokenFilter> {
        return FilterRegistrationBean(filter).apply {
            isEnabled = false
        }
    }
}