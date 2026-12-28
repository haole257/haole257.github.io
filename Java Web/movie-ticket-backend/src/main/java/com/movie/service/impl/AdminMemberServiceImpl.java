package com.movie.service.impl;

import com.movie.common.PageResult;
import com.movie.dto.MemberLevelSaveDTO;
import com.movie.dto.PointAdjustDTO;
import com.movie.entity.MemberLevel;
import com.movie.entity.PointRecord;
import com.movie.entity.UserPoint;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.MemberMapper;
import com.movie.service.AdminMemberService;
import com.movie.vo.MemberLevelVO;
import com.movie.vo.MemberOverviewVO;
import com.movie.vo.MemberUserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端会员与积分服务实现（B1）
 * 积分调整走 user_point.version 乐观锁 CAS，并同步 sys_user.points 冗余字段与积分流水。
 */
@Service
@RequiredArgsConstructor
public class AdminMemberServiceImpl implements AdminMemberService {

    /** 单次手工调分上限，防止误操作 */
    private static final int MAX_ADJUST = 100000;

    private final MemberMapper memberMapper;

    @Override
    public MemberOverviewVO getOverview() {
        MemberOverviewVO vo = memberMapper.selectOverview();
        return vo == null ? new MemberOverviewVO() : vo;
    }

    @Override
    public List<MemberLevelVO> listLevels() {
        return memberMapper.selectLevels();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberLevelVO createLevel(MemberLevelSaveDTO dto) {
        validateLevel(dto, null);
        MemberLevel level = new MemberLevel();
        applyLevel(level, dto);
        memberMapper.insertLevel(level);
        return memberMapper.selectLevelById(level.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberLevelVO updateLevel(Long id, MemberLevelSaveDTO dto) {
        requireLevel(id);
        validateLevel(dto, id);
        MemberLevel level = new MemberLevel();
        level.setId(id);
        applyLevel(level, dto);
        memberMapper.updateLevel(level);
        return memberMapper.selectLevelById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberLevelVO updateLevelStatus(Long id, Integer status) {
        MemberLevelVO existing = requireLevel(id);
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(1).equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "等级状态不合法（0-禁用，1-启用）");
        }
        MemberLevel level = new MemberLevel();
        org.springframework.beans.BeanUtils.copyProperties(existing, level);
        level.setStatus(status);
        memberMapper.updateLevel(level);
        return memberMapper.selectLevelById(id);
    }

    @Override
    public PageResult<MemberUserVO> pageMemberUsers(String keyword, Long levelId, Integer pageNum, Integer pageSize) {
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        List<MemberUserVO> rows = memberMapper.pageMemberUsers(blankToNull(keyword), levelId, offset, size);
        long total = nvl(memberMapper.countMemberUsers(blankToNull(keyword), levelId));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    public Map<String, Object> getMemberDetail(Long userId) {
        MemberUserVO user = requireMemberUser(userId);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("user", user);
        detail.put("pointRecords", memberMapper.selectPointRecords(userId, null, 0, 50));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> adjustPoints(PointAdjustDTO dto) {
        requireMemberUser(dto.getUserId());
        Integer delta = dto.getChangeValue();
        if (delta == null || delta == 0 || Math.abs(delta) > MAX_ADJUST) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "积分变动值不能为 0，且单次不得超过 " + MAX_ADJUST);
        }
        ensurePointAccount(dto.getUserId());

        int earned = delta > 0 ? delta : 0;
        int used = delta < 0 ? -delta : 0;
        boolean adjusted = false;
        UserPoint account = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            account = memberMapper.selectPointAccount(dto.getUserId());
            if (account == null) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "积分账户初始化失败");
            }
            if (used > account.getBalance()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "扣减积分不能超过当前可用余额");
            }
            int rows = memberMapper.adjustPointBalance(
                    dto.getUserId(), delta, earned, used, account.getVersion());
            if (rows > 0) {
                adjusted = true;
                break;
            }
        }
        if (!adjusted) {
            throw new BusinessException(ResultCode.CONFLICT, "积分账户并发变更频繁，请稍后重试");
        }
        UserPoint latest = memberMapper.selectPointAccount(dto.getUserId());
        int balanceAfter = latest.getBalance();

        PointRecord record = new PointRecord();
        record.setUserId(dto.getUserId());
        record.setChangeType(delta > 0 ? 1 : 2);
        record.setChangeValue(delta);
        record.setBalanceAfter(balanceAfter);
        record.setBizType("ADMIN_ADJUST");
        record.setBizNo("ADJ_" + dto.getUserId() + "_" + System.currentTimeMillis());
        record.setRemark(dto.getRemark());
        memberMapper.insertPointRecord(record);
        memberMapper.syncUserPoints(dto.getUserId(), balanceAfter);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("balance", balanceAfter);
        result.put("changeValue", delta);
        result.put("record", record);
        return result;
    }

    @Override
    public PageResult<PointRecord> pagePointRecords(Long userId, Integer changeType, Integer pageNum, Integer pageSize) {
        if (changeType != null && !List.of(1, 2, 3, 4).contains(changeType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "积分变动类型不合法");
        }
        int page = Math.max(1, pageNum == null ? 1 : pageNum);
        int size = Math.min(100, Math.max(1, pageSize == null ? 10 : pageSize));
        int offset = (page - 1) * size;
        List<PointRecord> rows = memberMapper.selectPointRecords(userId, changeType, offset, size);
        long total = nvl(memberMapper.countPointRecords(userId, changeType));
        return PageResult.of(rows, total, page, size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberUserVO updateUserLevel(Long userId, Long levelId) {
        requireMemberUser(userId);
        MemberLevelVO level = memberMapper.selectLevelById(levelId);
        if (level == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "会员等级不存在");
        }
        if (!Integer.valueOf(1).equals(level.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能将用户设置为已禁用的会员等级");
        }
        memberMapper.updateUserLevel(userId, levelId);
        return memberMapper.selectMemberUser(userId);
    }

    // ------------------------------------------------------------------ 私有方法

    private void ensurePointAccount(Long userId) {
        if (memberMapper.selectPointAccount(userId) == null) {
            UserPoint account = new UserPoint();
            account.setUserId(userId);
            account.setBalance(0);
            account.setTotalEarned(0);
            account.setTotalUsed(0);
            account.setTotalExpired(0);
            account.setVersion(0);
            memberMapper.insertPointAccount(account);
        }
    }

    private void validateLevel(MemberLevelSaveDTO dto, Long excludeId) {
        if (memberMapper.selectLevelByCode(dto.getCode(), excludeId) != null) {
            throw new BusinessException(ResultCode.CONFLICT, "等级编码已存在");
        }
        if (dto.getDiscountRate() == null
                || dto.getDiscountRate().compareTo(new BigDecimal("0.10")) < 0
                || dto.getDiscountRate().compareTo(BigDecimal.TEN) > 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "购票折扣须在 0.10 ~ 10.00 之间");
        }
    }

    private void applyLevel(MemberLevel level, MemberLevelSaveDTO dto) {
        level.setCode(dto.getCode());
        level.setName(dto.getName());
        level.setLevelValue(dto.getLevelValue());
        level.setMinGrowth(nvlInt(dto.getMinGrowth()));
        level.setMinAmount(dto.getMinAmount() == null ? BigDecimal.ZERO : dto.getMinAmount());
        level.setMinOrders(nvlInt(dto.getMinOrders()));
        level.setDiscountRate(dto.getDiscountRate());
        level.setPointRate(dto.getPointRate() == null ? BigDecimal.ONE : dto.getPointRate());
        level.setRefundFeeWaive(nvlInt(dto.getRefundFeeWaive()));
        level.setPriorityBooking(nvlInt(dto.getPriorityBooking()));
        level.setBenefits(dto.getBenefits());
        level.setSort(nvlInt(dto.getSort()));
        level.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
    }

    private MemberLevelVO requireLevel(Long id) {
        MemberLevelVO level = memberMapper.selectLevelById(id);
        if (level == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "会员等级不存在");
        }
        return level;
    }

    private MemberUserVO requireMemberUser(Long userId) {
        MemberUserVO user = memberMapper.selectMemberUser(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private int nvlInt(Integer v) {
        return v == null ? 0 : v;
    }

    private long nvl(Long v) {
        return v == null ? 0 : v;
    }
}
