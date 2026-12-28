package com.movie.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.movie.config.JwtProperties;
import com.movie.dto.ChangePasswordDTO;
import com.movie.dto.LoginDTO;
import com.movie.dto.RegisterDTO;
import com.movie.dto.UpdateProfileDTO;
import com.movie.entity.SysRole;
import com.movie.entity.SysUser;
import com.movie.entity.SysUserRole;
import com.movie.enums.ResultCode;
import com.movie.enums.RoleEnum;
import com.movie.exception.BusinessException;
import com.movie.mapper.SysRoleMapper;
import com.movie.mapper.SysUserMapper;
import com.movie.mapper.SysUserRoleMapper;
import com.movie.security.LoginGuard;
import com.movie.service.AuthService;
import com.movie.utils.JwtUtils;
import com.movie.vo.LoginVO;
import com.movie.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

/**
 * 用户认证与个人中心服务实现
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final JwtProperties jwtProperties;
    private final LoginGuard loginGuard;

    @Override
    public LoginVO login(LoginDTO dto) {
        String clientIp = clientIp();
        // 防爆破：先校验是否处于锁定期，再执行 BCrypt 比对，避免锁定后仍被无限速枚举
        loginGuard.checkAllowed(dto.getUsername(), clientIp);
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername())
                .last("LIMIT 1"));
        // 不区分"用户不存在"与"密码错误"，避免用户名枚举
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            loginGuard.recordFailure(dto.getUsername(), clientIp);
            throw new BusinessException(ResultCode.PASSWORD_ERROR);
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }
        loginGuard.clear(dto.getUsername(), clientIp);

        List<String> roles = userRoleMapper.selectRoleCodesByUserId(user.getId());
        String token = jwtUtils.generateToken(user.getId(), user.getUsername(), roles);
        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setExpiresIn(jwtProperties.getExpirationSeconds());
        vo.setUser(toUserVO(user, roles));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginVO register(RegisterDTO dto) {
        Long usernameCount = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (usernameCount > 0) {
            throw new BusinessException(ResultCode.USERNAME_EXISTS);
        }
        Long phoneCount = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getPhone, dto.getPhone()));
        if (phoneCount > 0) {
            throw new BusinessException(ResultCode.PHONE_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setPhone(dto.getPhone());
        user.setEmail(dto.getEmail());
        user.setNickname(dto.getNickname() == null || dto.getNickname().isBlank()
                ? dto.getUsername() : dto.getNickname());
        user.setGender(0);
        user.setStatus(1);
        userMapper.insert(user);

        // 新注册用户统一分配 USER 角色
        SysRole userRole = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getCode, RoleEnum.USER.getCode())
                .last("LIMIT 1"));
        if (userRole == null) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "系统角色配置缺失");
        }
        SysUserRole relation = new SysUserRole();
        relation.setUserId(user.getId());
        relation.setRoleId(userRole.getId());
        userRoleMapper.insert(relation);

        LoginDTO loginDTO = new LoginDTO();
        loginDTO.setUsername(dto.getUsername());
        loginDTO.setPassword(dto.getPassword());
        return login(loginDTO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, ChangePasswordDTO dto) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "原密码不正确");
        }
        if (passwordEncoder.matches(dto.getNewPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新密码不能与原密码相同");
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        userMapper.updateById(update);
    }

    @Override
    public UserVO getProfile(Long userId) {
        SysUser user = requireUser(userId);
        return toUserVO(user, userRoleMapper.selectRoleCodesByUserId(userId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(Long userId, UpdateProfileDTO dto) {
        requireUser(userId);
        if (dto.getPhone() != null && !dto.getPhone().isBlank()) {
            Long count = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                    .eq(SysUser::getPhone, dto.getPhone())
                    .ne(SysUser::getId, userId));
            if (count > 0) {
                throw new BusinessException(ResultCode.PHONE_EXISTS);
            }
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setNickname(dto.getNickname());
        update.setPhone(dto.getPhone());
        update.setEmail(dto.getEmail());
        update.setAvatar(dto.getAvatar());
        update.setGender(dto.getGender());
        userMapper.updateById(update);
        return getProfile(userId);
    }

    /** 取客户端 IP：Nginx 反向代理时优先读 X-Forwarded-For 首段 */
    private String clientIp() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            String forwarded = sra.getRequest().getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return sra.getRequest().getRemoteAddr();
        }
        return "unknown";
    }

    private SysUser requireUser(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    private UserVO toUserVO(SysUser user, List<String> roles) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setNickname(user.getNickname());
        vo.setAvatar(user.getAvatar());
        vo.setGender(user.getGender());
        vo.setStatus(user.getStatus());
        vo.setRoles(roles);
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }
}
