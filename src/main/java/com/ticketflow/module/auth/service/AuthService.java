package com.ticketflow.module.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ticketflow.common.BizException;
import com.ticketflow.common.ErrorCode;
import com.ticketflow.module.auth.dto.LoginRequest;
import com.ticketflow.module.auth.dto.RegisterRequest;
import com.ticketflow.module.auth.entity.User;
import com.ticketflow.module.auth.mapper.UserMapper;
import com.ticketflow.module.auth.vo.LoginResponse;
import com.ticketflow.security.JwtUtil;
import com.ticketflow.security.LoginUser;
import com.ticketflow.security.LoginUserContext;
import com.ticketflow.security.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public void register(RegisterRequest req) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, req.getUsername()));
        if (count > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名已存在");
        }

        User user = new User();
        user.setUsername(req.getUsername());
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname());
        user.setRole(UserRole.USER);
        user.setMaxLoad(20);
        user.setStatus(1);
        userMapper.insert(user);
    }

    public LoginResponse login(LoginRequest req) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, req.getUsername()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }

        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRole(), user.getGroupId());
        String token = jwtUtil.generateToken(loginUser);
        return new LoginResponse(token, user.getId(), user.getUsername(), user.getNickname(), user.getRole());
    }

    public LoginUser currentUser() {
        LoginUser user = LoginUserContext.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    /**
     * 批量返回 userId -> nickname 脱敏映射，供前端展示处理人/操作人昵称，避免工单列表大表 JOIN 或 N+1 查询
     */
    public Map<Long, String> userNicknameMap() {
        return userMapper.selectList(new LambdaQueryWrapper<User>()
                        .select(User::getId, User::getNickname, User::getUsername))
                .stream()
                .collect(Collectors.toMap(
                        User::getId,
                        u -> (u.getNickname() != null && !u.getNickname().isBlank()) ? u.getNickname() : u.getUsername(),
                        (a, b) -> a
                ));
    }
}
