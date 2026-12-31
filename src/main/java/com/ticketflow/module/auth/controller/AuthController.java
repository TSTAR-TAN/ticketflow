package com.ticketflow.module.auth.controller;

import com.ticketflow.common.Result;
import com.ticketflow.module.auth.dto.LoginRequest;
import com.ticketflow.module.auth.dto.RegisterRequest;
import com.ticketflow.module.auth.service.AuthService;
import com.ticketflow.module.auth.vo.LoginResponse;
import com.ticketflow.security.LoginUser;
import com.ticketflow.security.RequireRole;
import com.ticketflow.security.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "认证与鉴权")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "用户注册（默认角色 USER）")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody RegisterRequest req) {
        authService.register(req);
        return Result.ok();
    }

    @Operation(summary = "用户登录（返回 JWT）")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/me")
    public Result<LoginUser> me() {
        return Result.ok(authService.currentUser());
    }

    @Operation(summary = "获取用户 ID 到昵称的脱敏映射（供前端展示操作人/处理人）")
    @GetMapping("/users/summary")
    public Result<Map<Long, String>> userSummary() {
        return Result.ok(authService.userNicknameMap());
    }

    @Operation(summary = "RBAC 权限测试接口（仅 ADMIN 可访问）")
    @RequireRole(UserRole.ADMIN)
    @GetMapping("/admin-check")
    public Result<String> adminCheck() {
        return Result.ok("ADMIN 权限校验通过");
    }
}
