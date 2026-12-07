package com.projectlense.api.security;

import com.projectlense.api.entity.UserEntity;
import com.projectlense.api.service.StudentGroupApprovalService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class StudentApprovalFilter extends OncePerRequestFilter {
    private final StudentGroupApprovalService approvals;
    public StudentApprovalFilter(StudentGroupApprovalService approvals) { this.approvals = approvals; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getRequestURI();
        if (auth != null && auth.getPrincipal() instanceof UserEntity user && "student".equalsIgnoreCase(user.getRole())
                && path.startsWith("/api/") && !path.equals("/api/auth/me") && !path.equals("/api/auth/logout")
                && !path.equals("/api/student/approval-status") && !approvals.canAccessPortal(user)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getOutputStream().write("{\"detail\":\"Faculty guide approval is required before using the student portal\"}"
                    .getBytes(StandardCharsets.UTF_8));
            return;
        }
        chain.doFilter(request, response);
    }
}
