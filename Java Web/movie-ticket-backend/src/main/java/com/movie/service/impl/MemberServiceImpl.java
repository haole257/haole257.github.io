package com.movie.service.impl;

import com.movie.entity.PointRecord;
import com.movie.entity.UserPoint;
import com.movie.mapper.MemberMapper;
import com.movie.service.MemberService;
import com.movie.vo.MemberLevelVO;
import com.movie.vo.MemberUserVO;
import com.movie.vo.MyMemberVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户端会员与积分服务实现（B1）
 */
@Service
@RequiredArgsConstructor
public class MemberServiceImpl implements MemberService {

    private final MemberMapper memberMapper;

    @Override
    public MyMemberVO getMyMember(Long userId) {
        MemberUserVO user = memberMapper.selectMemberUser(userId);
        MyMemberVO vo = new MyMemberVO();
        if (user == null) {
            return vo;
        }
        vo.setLevelId(user.getMemberLevelId());
        vo.setLevelCode(user.getLevelCode());
        vo.setLevelName(user.getLevelName());
        vo.setDiscountRate(user.getDiscountRate());
        vo.setGrowthValue(user.getGrowthValue() == null ? 0L : user.getGrowthValue());
        vo.setBalance(user.getBalance() == null ? 0 : user.getBalance());
        vo.setTotalEarned(user.getTotalEarned() == null ? 0 : user.getTotalEarned());
        vo.setTotalUsed(user.getTotalUsed() == null ? 0 : user.getTotalUsed());
        MemberLevelVO level = user.getMemberLevelId() == null
                ? null : memberMapper.selectLevelById(user.getMemberLevelId());
        if (level != null) {
            vo.setBenefits(level.getBenefits());
        }
        UserPoint account = memberMapper.selectPointAccount(userId);
        if (account != null) {
            vo.setBalance(account.getBalance() == null ? 0 : account.getBalance());
            vo.setTotalEarned(account.getTotalEarned() == null ? 0 : account.getTotalEarned());
            vo.setTotalUsed(account.getTotalUsed() == null ? 0 : account.getTotalUsed());
        }
        List<PointRecord> records = memberMapper.selectPointRecords(userId, null, 0, 10);
        vo.setRecentRecords(records);
        return vo;
    }
}
