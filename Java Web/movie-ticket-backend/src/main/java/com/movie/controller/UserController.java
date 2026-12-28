package com.movie.controller;

import com.movie.common.Result;
import com.movie.dto.ChangePasswordDTO;
import com.movie.dto.UpdateProfileDTO;
import com.movie.service.AuthService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人中心接口（需登录，仅操作当前用户）
 */
@Tag(name = "个人中心")
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final AuthService authService;

    @Operation(summary = "查询当前登录用户信息")
    @GetMapping("/profile")
    public Result<UserVO> getProfile() {
        return Result.success(authService.getProfile(SecurityUtils.getUserId()));
    }

    @Operation(summary = "修改个人信息")
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@Valid @RequestBody UpdateProfileDTO dto) {
        return Result.success(authService.updateProfile(SecurityUtils.getUserId(), dto));
    }

    @Operation(summary = "修改密码")
    @PutMapping("/password")
    public Result<Object> changePassword(@Valid @RequestBody ChangePasswordDTO dto) {
        authService.changePassword(SecurityUtils.getUserId(), dto);
        return Result.success("密码修改成功", java.util.Collections.emptyMap());
    }
}
