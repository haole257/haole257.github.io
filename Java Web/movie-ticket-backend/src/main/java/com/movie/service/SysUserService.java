package com.movie.service;

import com.movie.common.PageResult;
import com.movie.query.PageQuery;
import com.movie.vo.UserVO;

/**
 * 管理员用户管理服务
 */
public interface SysUserService {

    PageResult<UserVO> pageUsers(PageQuery query, String keyword, Integer status);

    void updateStatus(Long userId, Integer status);
}
