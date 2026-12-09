package com.tab5a.backend.security

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.tab5a.backend.identity.repository.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Instant

@Component
class FirebaseTokenFilter(
    private val firebaseAuth: FirebaseAuth,
    private val userRepository: UserRepository
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authHeader = request.getHeader(HttpHeaders.AUTHORIZATION)
        println(">>> REQ: ${request.method} ${request.requestURI} | AuthHeader present: ${!authHeader.isNullOrBlank()}")

        if (authHeader.isNullOrBlank()) {
            filterChain.doFilter(request, response)
            return
        }

        val trimmedHeader = authHeader.trim()

        if (!trimmedHeader.regionMatches(0, "Bearer", 0, 6, ignoreCase = true)) {
            sendErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Malformed Authorization header")
            return
        }

        if (trimmedHeader.length == 6) {
            sendErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Missing Firebase ID token")
            return
        }

        if (!trimmedHeader[6].isWhitespace()) {
            sendErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Malformed Authorization header")
            return
        }

        val idToken = trimmedHeader.substring(6).trim()
        if (idToken.isEmpty()) {
            sendErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Missing Firebase ID token")
            return
        }

        val decodedToken = try {
            firebaseAuth.verifyIdToken(idToken)
        } catch (ex: FirebaseAuthException) {
            logger.warn("Firebase token verification failed: ${ex.message}")
            sendErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or expired Firebase token")
            return
        } catch (ex: IllegalArgumentException) {
            logger.warn("Malformed Firebase token format: ${ex.message}")
            sendErrorJson(response, HttpServletResponse.SC_UNAUTHORIZED, "Malformed Firebase token")
            return
        }

        val existingUser = userRepository.findByFirebaseUid(decodedToken.uid).orElse(null)
        println(">>> UID=${decodedToken.uid} | existingUser=${existingUser?.email} | role=${existingUser?.role}")

        if (existingUser != null) {
            if (existingUser.isBanned) {
                sendErrorJson(response, HttpServletResponse.SC_FORBIDDEN, "Account has been permanently banned")
                return
            }

            val isRestoreEndpoint = request.requestURI == "/api/users/me/restore" && request.method == "POST"
            if (existingUser.isDeleted && !isRestoreEndpoint) {
                sendErrorJson(response, HttpServletResponse.SC_FORBIDDEN, "Account has been deleted")
                return
            }

            val lockUntil = existingUser.lockUntil
            if (lockUntil != null && lockUntil.isAfter(Instant.now())) {
                sendErrorJson(response, HttpServletResponse.SC_FORBIDDEN, "Account is temporarily locked until $lockUntil")
                return
            }

            val principal = AuthenticatedUser(
                uid = existingUser.firebaseUid,
                email = existingUser.email,
                userId = existingUser.id,
                role = existingUser.role,
                user = existingUser,
                emailVerified = decodedToken.isEmailVerified,
                name = decodedToken.name
            )
            val authorities = listOf(SimpleGrantedAuthority("ROLE_${existingUser.role.name}"))
            val authentication = UsernamePasswordAuthenticationToken(principal, null, authorities).apply {
                details = WebAuthenticationDetailsSource().buildDetails(request)
            }
            SecurityContextHolder.getContext().authentication = authentication
        } else {
            // First-time authenticated Firebase user not yet synced to MySQL
            val principal = AuthenticatedUser(
                uid = decodedToken.uid,
                email = decodedToken.email,
                emailVerified = decodedToken.isEmailVerified,
                name = decodedToken.name
            )
            val authentication = UsernamePasswordAuthenticationToken(principal, null, emptyList()).apply {
                details = WebAuthenticationDetailsSource().buildDetails(request)
            }
            SecurityContextHolder.getContext().authentication = authentication
        }

        println(">>> AUTH SET: ${SecurityContextHolder.getContext().authentication?.authorities}")
        filterChain.doFilter(request, response)
    }

    private fun sendErrorJson(response: HttpServletResponse, status: Int, message: String) {
        response.status = status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = Charsets.UTF_8.name()
        response.writer.write("""{"status":$status,"error":"$message"}""")
    }
}