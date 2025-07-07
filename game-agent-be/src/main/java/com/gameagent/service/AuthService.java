package com.gameagent.service;
import com.gameagent.dto.RegisterRequest; import com.gameagent.entity.User;
import com.gameagent.repository.UserRepository; import com.gameagent.security.JwtUtil;
import lombok.RequiredArgsConstructor; import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime; import java.util.*;
@Slf4j @Service @RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository; private final PasswordEncoder passwordEncoder; private final JwtUtil jwtUtil;
    @Transactional
    public Map<String,Object> register(RegisterRequest r){
        if(userRepository.existsByUsername(r.getUsername())) throw new IllegalArgumentException("用户名已存在");
        if(userRepository.existsByEmail(r.getEmail())) throw new IllegalArgumentException("邮箱已被注册");
        User u=User.builder().username(r.getUsername()).email(r.getEmail())
            .password(passwordEncoder.encode(r.getPassword()))
            .nickname(r.getNickname()!=null?r.getNickname():r.getUsername())
            .role(User.UserRole.USER).createdAt(LocalDateTime.now()).build();
        userRepository.save(u);log.info("新用户注册:{}",u.getUsername());
        return generateTokenResponse(u);
    }
    public Map<String,Object> login(String uname,String pwd){
        User u=userRepository.findByUsername(uname).orElseThrow(()->new BadCredentialsException("用户名或密码错误"));
        if(!passwordEncoder.matches(pwd,u.getPassword())) throw new BadCredentialsException("用户名或密码错误");
        u.setLastLoginAt(LocalDateTime.now());userRepository.save(u);
        return generateTokenResponse(u);
    }
    public Map<String,Object> refreshToken(String rt){
        if(!jwtUtil.validateToken(rt)) throw new BadCredentialsException("无效的刷新Token");
        User u=userRepository.findById(jwtUtil.getUserIdFromToken(rt)).orElseThrow(()->new BadCredentialsException("用户不存在"));
        return generateTokenResponse(u);
    }
    private Map<String,Object> generateTokenResponse(User u){
        Map<String,Object> r=new HashMap<>();
        r.put("accessToken",jwtUtil.generateAccessToken(u.getId(),u.getUsername()));
        r.put("refreshToken",jwtUtil.generateRefreshToken(u.getId(),u.getUsername()));
        r.put("tokenType","Bearer");r.put("expiresIn",86400000L);
        r.put("user",Map.of("id",u.getId(),"username",u.getUsername(),"nickname",u.getNickname(),"role",u.getRole().name()));
        return r;
    }
}
