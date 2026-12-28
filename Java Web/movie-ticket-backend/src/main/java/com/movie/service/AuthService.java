package com.movie.service;

import com.movie.dto.ChangePasswordDTO;
import com.movie.dto.LoginDTO;
import com.movie.dto.RegisterDTO;
import com.movie.dto.UpdateProfileDTO;
import com.movie.vo.LoginVO;
import com.movie.vo.UserVO;

/**
 * 用户认证与个人中心服务
 */
public interface AuthService {

    LoginVO login(LoginDTO dto);

    LoginVO register(RegisterDTO dto);

    void changePassword(Long userId, ChangePasswordDTO dto);

    UserVO getProfile(Long userId);

    UserVO updateProfile(Long userId, UpdateProfileDTO dto);
}
