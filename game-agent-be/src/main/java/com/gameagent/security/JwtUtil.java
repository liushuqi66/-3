package com.gameagent.security;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
@Slf4j @Component
public class JwtUtil {
    private final SecretKey secretKey;
    private final long expiration;
    private final long refreshExpiration;
    public JwtUtil(@Value("${jwt.secret}") String s, @Value("${jwt.expiration}") long exp, @Value("${jwt.refresh-expiration}") long rexp) {
        secretKey=Keys.hmacShaKeyFor(s.getBytes(StandardCharsets.UTF_8)); expiration=exp; refreshExpiration=rexp;
    }
    public String generateAccessToken(Long uid, String uname) {
        return Jwts.builder().subject(uname).claim("userId",uid).issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis()+expiration)).signWith(secretKey).compact();
    }
    public String generateRefreshToken(Long uid, String uname) {
        return Jwts.builder().subject(uname).claim("userId",uid).claim("type","refresh")
            .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis()+refreshExpiration)).signWith(secretKey).compact();
    }
    public String getUsernameFromToken(String token) { return parseClaims(token).getSubject(); }
    public Long getUserIdFromToken(String token) { return parseClaims(token).get("userId",Long.class); }
    public boolean validateToken(String token) { try{parseClaims(token);return true;}catch(Exception e){return false;} }
    private Claims parseClaims(String t){return Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(t).getPayload();}
}
