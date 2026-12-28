package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.entity.SysUser;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.SysUserMapper;
import com.movie.mapper.SysUserRoleMapper;
import com.movie.query.PageQuery;
import com.movie.service.SysUserService;
import com.movie.utils.SecurityUtils;
import com.movie.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 管理员用户管理服务实现
 */
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;

    @Override
    public PageResult<UserVO> pageUsers(PageQuery query, String keyword, Integer status) {
        IPage<SysUser> page = userMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<SysUser>lambdaQuery()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(SysUser::getUsername, keyword)
                                .or().like(SysUser::getPhone, keyword)
                                .or().like(SysUser::getNickname, keyword))
                        .eq(status != null, SysUser::getStatus, status)
                        .orderByDesc(SysUser::getCreateTime)
        );

        List<UserVO> records = page.getRecords().stream().map(user -> {
            UserVO vo = new UserVO();
            vo.setId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setPhone(user.getPhone());
            vo.setEmail(user.getEmail());
            vo.setNickname(user.getNickname());
            vo.setAvatar(user.getAvatar());
            vo.setGender(user.getGender());
            vo.setStatus(user.getStatus());
            vo.setRoles(userRoleMapper.selectRoleCodesByUserId(user.getId()));
            vo.setCreateTime(user.getCreateTime());
            return vo;
        }).toList();

        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long userId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "账号状态只能为 0-禁用 或 1-正常");
        }
        if (userId.equals(SecurityUtils.getUserId()) && status == 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能禁用当前登录账号");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        SysUser update = new SysUser();
        update.setId(userId);
        update.setStatus(status);
        userMapper.updateById(update);
    }
}
