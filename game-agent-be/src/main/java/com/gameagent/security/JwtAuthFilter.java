package com.gameagent.security;
import jakarta.servlet.*;import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;import java.util.Collections;
@Component @RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtUtil jwtUtil;
    @Override
    protected void doFilterInternal(HttpServletRequest r, HttpServletResponse rs, FilterChain c) throws ServletException,IOException {
        String t=extractToken(r);
        if(StringUtils.hasText(t)&&jwtUtil.validateToken(t)){
            String uname=jwtUtil.getUsernameFromToken(t);
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(uname,null,Collections.emptyList()));
        }
        c.doFilter(r,rs);
    }
    private String extractToken(HttpServletRequest r){String b=r.getHeader("Authorization");return (StringUtils.hasText(b)&&b.startsWith("Bearer "))?b.substring(7):null;}
}
