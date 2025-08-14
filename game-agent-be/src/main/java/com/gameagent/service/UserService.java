package com.gameagent.service;
import com.gameagent.entity.User;import com.gameagent.repository.UserRepository;
import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;import org.springframework.stereotype.Service;
@Slf4j @Service @RequiredArgsConstructor
public class UserService {
    private final UserRepository ur;private final PasswordEncoder pe;
    public User getById(Long id){return ur.findById(id).orElseThrow(()->new IllegalArgumentException("用户不存在"));}
    public User updateProfile(Long id,String nick,String avatar){User u=getById(id);if(nick!=null)u.setNickname(nick);if(avatar!=null)u.setAvatarUrl(avatar);return ur.save(u);}
}
