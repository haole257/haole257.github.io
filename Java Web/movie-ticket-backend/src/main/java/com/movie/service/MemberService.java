package com.movie.service;

import com.movie.vo.MyMemberVO;

/**
 * 用户端会员与积分服务（B1）
 */
public interface MemberService {

    /** 当前登录用户的会员等级、积分余额与最近流水 */
    MyMemberVO getMyMember(Long userId);
}
