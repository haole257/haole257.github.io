package com.movie.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.movie.common.PageResult;
import com.movie.dto.CouponSaveDTO;
import com.movie.entity.Coupon;
import com.movie.entity.Schedule;
import com.movie.entity.UserCoupon;
import com.movie.enums.ResultCode;
import com.movie.exception.BusinessException;
import com.movie.mapper.CouponMapper;
import com.movie.mapper.UserCouponMapper;
import com.movie.query.PageQuery;
import com.movie.service.CouponService;
import com.movie.service.ShowtimeService;
import com.movie.utils.BusinessNoGenerator;
import com.movie.utils.CouponCalculator;
import com.movie.vo.AvailableCouponsVO;
import com.movie.vo.CouponCheckResult;
import com.movie.vo.CouponStatsVO;
import com.movie.vo.CouponVO;
import com.movie.vo.UserCouponVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 优惠券服务实现
 * 关键点：领券用 coupon.received_count 条件更新防并发超发；下单用 user_coupon CAS 核销；
 * 金额判定统一委托 CouponCalculator 纯函数，保证前后端口径一致
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final ShowtimeService showtimeService;

    // ======================== 用户端 ========================

    @Override
    public PageResult<CouponVO> pageCouponCenter(Long userId, PageQuery query) {
        LocalDateTime now = LocalDateTime.now();
        IPage<Coupon> page = couponMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<Coupon>lambdaQuery()
                        .eq(Coupon::getStatus, 1)
                        .and(w -> w.isNull(Coupon::getStartTime).or().le(Coupon::getStartTime, now))
                        .and(w -> w.isNull(Coupon::getEndTime).or().ge(Coupon::getEndTime, now))
                        .orderByAsc(Coupon::getEndTime)
                        .orderByDesc(Coupon::getId));
        List<CouponVO> records = toCouponVOs(page.getRecords(), userId, now);
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserCouponVO claim(Long userId, Long couponId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStatus() == null || coupon.getStatus() != 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "优惠券活动未发放或已停发");
        }
        if (coupon.getStartTime() != null && now.isBefore(coupon.getStartTime())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "优惠券领取尚未开始");
        }
        if (coupon.getEndTime() != null && now.isAfter(coupon.getEndTime())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "优惠券领取已结束");
        }
        int perUserLimit = coupon.getPerUserLimit() == null ? 1 : coupon.getPerUserLimit();
        int claimed = userCouponMapper.countClaimed(userId, couponId);
        if (claimed >= perUserLimit) {
            throw new BusinessException(ResultCode.CONFLICT, "已达每人限领上限（" + perUserLimit + " 张）");
        }
        // 条件更新防并发超发：未达总量才 +1
        int updated = couponMapper.incrReceivedCount(couponId);
        if (updated != 1) {
            throw new BusinessException(ResultCode.CONFLICT, "优惠券已领完或活动已结束");
        }

        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setUserId(userId);
        userCoupon.setCouponId(couponId);
        userCoupon.setCouponNo(BusinessNoGenerator.generate("UC"));
        userCoupon.setStatus(0);
        userCoupon.setReceiveTime(now);
        userCoupon.setExpireTime(CouponCalculator.calcExpireTime(coupon, now));
        userCouponMapper.insert(userCoupon);
        log.info("领券成功: userId={}, couponId={}, couponNo={}", userId, couponId, userCoupon.getCouponNo());
        return toUserCouponVO(userCoupon, coupon);
    }

    @Override
    public List<UserCouponVO> listMyCoupons(Long userId, Integer status) {
        // 懒过期：把当前用户已过期的未使用券置为已过期
        userCouponMapper.expireForUser(userId);
        return userCouponMapper.selectMyCoupons(userId, status);
    }

    @Override
    public AvailableCouponsVO listAvailable(Long userId, Long scheduleId, Integer seatCount) {
        Schedule schedule = showtimeService.getSellableSchedule(scheduleId);
        int count = seatCount == null || seatCount < 1 ? 1 : Math.min(seatCount, 6);
        BigDecimal originalAmount = schedule.getPrice()
                .multiply(BigDecimal.valueOf(count))
                .setScale(2, RoundingMode.HALF_UP);
        LocalDateTime now = LocalDateTime.now();
        userCouponMapper.expireForUser(userId);

        AvailableCouponsVO vo = new AvailableCouponsVO();
        vo.setScheduleId(scheduleId);
        vo.setSeatCount(count);
        vo.setOriginalAmount(originalAmount);

        List<UserCouponVO> coupons = userCouponMapper.selectUsableCoupons(userId);
        for (UserCouponVO item : coupons) {
            CouponCheckResult result = CouponCalculator.check(toCoupon(item), toUserCoupon(item, userId),
                    originalAmount, schedule.getMovieId(), schedule.getCinemaId(), schedule.getId(), now);
            item.setAvailable(result.isAvailable());
            if (result.isAvailable()) {
                item.setDiscount(result.getDiscount());
                item.setPayAmount(result.getPayAmount());
                vo.getUsable().add(item);
            } else {
                item.setUnavailableReason(result.getReason());
                vo.getUnusable().add(item);
            }
        }
        vo.getUsable().sort(Comparator.comparing(UserCouponVO::getDiscount).reversed());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppliedCoupon applyForOrder(Long userId, Long userCouponId, Schedule schedule, int seatCount,
                                       BigDecimal originalAmount, String orderNo, LocalDateTime now) {
        if (userCouponId == null) {
            return null;
        }
        UserCoupon userCoupon = userCouponMapper.selectById(userCouponId);
        if (userCoupon == null || !Objects.equals(userId, userCoupon.getUserId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        Coupon coupon = couponMapper.selectById(userCoupon.getCouponId());
        CouponCheckResult check = CouponCalculator.check(coupon, userCoupon, originalAmount,
                schedule.getMovieId(), schedule.getCinemaId(), schedule.getId(), now);
        if (!check.isAvailable()) {
            throw new BusinessException(ResultCode.CONFLICT, "优惠券不可用：" + check.getReason());
        }
        // CAS 核销：只有未使用状态的券才能绑定订单号，失败即回滚整单
        int consumed = userCouponMapper.consumeById(userCouponId, userId, orderNo);
        if (consumed != 1) {
            throw new BusinessException(ResultCode.CONFLICT, "优惠券已被使用或状态已变化，请重新选择");
        }
        log.info("下单核销优惠券: userId={}, userCouponId={}, orderNo={}, discount={}",
                userId, userCouponId, orderNo, check.getDiscount());
        return new AppliedCoupon(userCoupon.getCouponId(), userCouponId, check.getDiscount(), check.getPayAmount());
    }

    @Override
    public int releaseByOrderNo(String orderNo) {
        int released = userCouponMapper.releaseByOrderNo(orderNo);
        if (released > 0) {
            log.info("订单取消退回优惠券: orderNo={}, count={}", orderNo, released);
        }
        return released;
    }

    // ======================== 管理端 ========================

    @Override
    public PageResult<CouponVO> pageAdminCoupons(PageQuery query, Integer couponType, Integer status, String keyword) {
        IPage<Coupon> page = couponMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<Coupon>lambdaQuery()
                        .eq(couponType != null, Coupon::getCouponType, couponType)
                        .eq(status != null, Coupon::getStatus, status)
                        .like(StringUtils.hasText(keyword), Coupon::getName, keyword)
                        .orderByDesc(Coupon::getId));
        List<CouponVO> records = toCouponVOs(page.getRecords(), null, LocalDateTime.now());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponVO createCoupon(CouponSaveDTO dto) {
        Coupon coupon = new Coupon();
        applySaveDTO(coupon, dto);
        validateCouponSave(coupon);
        coupon.setReceivedCount(0);
        if (coupon.getStatus() == null) {
            coupon.setStatus(1);
        }
        couponMapper.insert(coupon);
        log.info("新增优惠券: id={}, name={}", coupon.getId(), coupon.getName());
        return toCouponVO(coupon, 0, LocalDateTime.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponVO updateCoupon(Long id, CouponSaveDTO dto) {
        Coupon existing = couponMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        Coupon incoming = new Coupon();
        applySaveDTO(incoming, dto);
        if (dto.getStatus() == null) {
            // 未传状态时保留原状态
            incoming.setStatus(existing.getStatus());
        }
        validateCouponSave(incoming);
        int received = existing.getReceivedCount() == null ? 0 : existing.getReceivedCount();
        if (received > 0 && coreChanged(existing, incoming)) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该券已产生领取记录，仅可修改名称、说明、发放总量与状态");
        }
        if (received > 0 && incoming.getTotalCount() != null
                && incoming.getTotalCount() > 0 && incoming.getTotalCount() < received) {
            throw new BusinessException(ResultCode.CONFLICT, "发放总量不能小于已领取数量（" + received + "）");
        }
        if (received > 0) {
            // 已有领取记录时核心字段保持原值
            incoming.setCouponType(existing.getCouponType());
            incoming.setFaceValue(existing.getFaceValue());
            incoming.setDiscountRate(existing.getDiscountRate());
            incoming.setMinAmount(existing.getMinAmount());
            incoming.setMaxDiscount(existing.getMaxDiscount());
            incoming.setScopeType(existing.getScopeType());
            incoming.setScopeIds(existing.getScopeIds());
            incoming.setValidType(existing.getValidType());
            incoming.setStartTime(existing.getStartTime());
            incoming.setEndTime(existing.getEndTime());
            incoming.setValidDays(existing.getValidDays());
        }
        // 显式 set：支持把可空字段（如折扣率、范围 ID）更新为 NULL
        couponMapper.update(null, Wrappers.<Coupon>lambdaUpdate()
                .eq(Coupon::getId, id)
                .set(Coupon::getName, incoming.getName())
                .set(Coupon::getCouponType, incoming.getCouponType())
                .set(Coupon::getFaceValue, incoming.getFaceValue())
                .set(Coupon::getDiscountRate, incoming.getDiscountRate())
                .set(Coupon::getMinAmount, incoming.getMinAmount())
                .set(Coupon::getMaxDiscount, incoming.getMaxDiscount())
                .set(Coupon::getScopeType, incoming.getScopeType())
                .set(Coupon::getScopeIds, incoming.getScopeIds())
                .set(Coupon::getTotalCount, incoming.getTotalCount())
                .set(Coupon::getPerUserLimit, incoming.getPerUserLimit())
                .set(Coupon::getValidType, incoming.getValidType())
                .set(Coupon::getStartTime, incoming.getStartTime())
                .set(Coupon::getEndTime, incoming.getEndTime())
                .set(Coupon::getValidDays, incoming.getValidDays())
                .set(Coupon::getStatus, incoming.getStatus())
                .set(Coupon::getDescription, incoming.getDescription()));
        log.info("编辑优惠券: id={}, name={}", id, incoming.getName());
        return toCouponVO(couponMapper.selectById(id), 0, LocalDateTime.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        if (status == null || (status != 1 && status != 2 && status != 3)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态仅支持 1-发放中、2-已停发、3-已结束");
        }
        Coupon existing = couponMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        if (status == 1 && existing.getTotalCount() != null && existing.getTotalCount() > 0
                && existing.getReceivedCount() != null && existing.getReceivedCount() >= existing.getTotalCount()) {
            throw new BusinessException(ResultCode.CONFLICT, "发放总量已领完，请先增加发放总量再恢复发放");
        }
        Coupon update = new Coupon();
        update.setId(id);
        update.setStatus(status);
        couponMapper.updateById(update);
        log.info("变更优惠券状态: id={}, status={}", id, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCoupon(Long id) {
        Coupon existing = couponMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        if (existing.getReceivedCount() != null && existing.getReceivedCount() > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "已产生领取记录的券不能删除，请改为停发或结束");
        }
        couponMapper.deleteById(id);
        log.info("删除优惠券: id={}", id);
    }

    @Override
    public CouponStatsVO getStats(Long id) {
        Coupon existing = couponMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        CouponStatsVO stats = userCouponMapper.selectStats(id);
        if (stats == null) {
            stats = new CouponStatsVO();
            stats.setCouponId(id);
            stats.setName(existing.getName());
            stats.setTotalCount(existing.getTotalCount());
            stats.setReceivedCount(existing.getReceivedCount());
            stats.setUsedCount(0L);
            stats.setUnusedCount(0L);
            stats.setExpiredCount(0L);
        }
        return stats;
    }

    // ======================== 内部辅助 ========================

    private List<CouponVO> toCouponVOs(List<Coupon> coupons, Long userId, LocalDateTime now) {
        if (coupons == null || coupons.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> claimedMap = Map.of();
        if (userId != null) {
            List<Long> couponIds = coupons.stream().map(Coupon::getId).toList();
            List<UserCoupon> claims = userCouponMapper.selectList(Wrappers.<UserCoupon>lambdaQuery()
                    .eq(UserCoupon::getUserId, userId)
                    .in(UserCoupon::getCouponId, couponIds));
            claimedMap = claims.stream()
                    .collect(Collectors.groupingBy(UserCoupon::getCouponId, Collectors.counting()));
        }
        Map<Long, Long> finalClaimedMap = claimedMap;
        return coupons.stream()
                .map(c -> toCouponVO(c, finalClaimedMap.getOrDefault(c.getId(), 0L).intValue(), now))
                .toList();
    }

    private CouponVO toCouponVO(Coupon coupon, int claimed, LocalDateTime now) {
        CouponVO vo = new CouponVO();
        BeanUtils.copyProperties(coupon, vo);
        int received = coupon.getReceivedCount() == null ? 0 : coupon.getReceivedCount();
        int total = coupon.getTotalCount() == null ? 0 : coupon.getTotalCount();
        boolean unlimited = total <= 0;
        int perUserLimit = coupon.getPerUserLimit() == null ? 1 : coupon.getPerUserLimit();

        vo.setClaimedCount(claimed);
        vo.setRemainingCount(unlimited ? null : Math.max(0, total - received));

        boolean canClaim = true;
        String hint = null;
        Integer status = coupon.getStatus();
        if (status == null || status != 1) {
            canClaim = false;
            hint = status != null && status == 3 ? "活动已结束" : (status != null && status == 0 ? "尚未发放" : "活动已停发");
        } else if (coupon.getStartTime() != null && now.isBefore(coupon.getStartTime())) {
            canClaim = false;
            hint = "领取尚未开始";
        } else if (coupon.getEndTime() != null && now.isAfter(coupon.getEndTime())) {
            canClaim = false;
            hint = "领取已结束";
        } else if (!unlimited && received >= total) {
            canClaim = false;
            hint = "已领完";
        } else if (claimed >= perUserLimit) {
            canClaim = false;
            hint = "已达领取上限";
        }
        vo.setCanClaim(canClaim);
        vo.setClaimHint(hint);
        return vo;
    }

    private UserCouponVO toUserCouponVO(UserCoupon userCoupon, Coupon coupon) {
        UserCouponVO vo = new UserCouponVO();
        vo.setId(userCoupon.getId());
        vo.setCouponId(userCoupon.getCouponId());
        vo.setCouponNo(userCoupon.getCouponNo());
        vo.setStatus(userCoupon.getStatus());
        vo.setOrderNo(userCoupon.getOrderNo());
        vo.setReceiveTime(userCoupon.getReceiveTime());
        vo.setUseTime(userCoupon.getUseTime());
        vo.setExpireTime(userCoupon.getExpireTime());
        if (coupon != null) {
            vo.setName(coupon.getName());
            vo.setCouponType(coupon.getCouponType());
            vo.setFaceValue(coupon.getFaceValue());
            vo.setDiscountRate(coupon.getDiscountRate());
            vo.setMinAmount(coupon.getMinAmount());
            vo.setMaxDiscount(coupon.getMaxDiscount());
            vo.setScopeType(coupon.getScopeType());
            vo.setScopeIds(coupon.getScopeIds());
            vo.setDescription(coupon.getDescription());
            vo.setValidType(coupon.getValidType());
            vo.setStartTime(coupon.getStartTime());
            vo.setEndTime(coupon.getEndTime());
            vo.setCouponStatus(coupon.getStatus());
            vo.setValidDays(coupon.getValidDays());
        }
        return vo;
    }

    /** 由券包视图还原券定义对象，供 CouponCalculator 试算 */
    private Coupon toCoupon(UserCouponVO vo) {
        Coupon c = new Coupon();
        c.setId(vo.getCouponId());
        c.setName(vo.getName());
        c.setCouponType(vo.getCouponType());
        c.setFaceValue(vo.getFaceValue());
        c.setDiscountRate(vo.getDiscountRate());
        c.setMinAmount(vo.getMinAmount());
        c.setMaxDiscount(vo.getMaxDiscount());
        c.setScopeType(vo.getScopeType());
        c.setScopeIds(vo.getScopeIds());
        c.setValidType(vo.getValidType());
        c.setStartTime(vo.getStartTime());
        c.setEndTime(vo.getEndTime());
        c.setValidDays(vo.getValidDays());
        c.setStatus(vo.getCouponStatus());
        return c;
    }

    /** 由券包视图还原用户券对象，供 CouponCalculator 试算 */
    private UserCoupon toUserCoupon(UserCouponVO vo, Long userId) {
        UserCoupon uc = new UserCoupon();
        uc.setId(vo.getId());
        uc.setUserId(userId);
        uc.setCouponId(vo.getCouponId());
        uc.setCouponNo(vo.getCouponNo());
        uc.setStatus(vo.getStatus());
        uc.setOrderNo(vo.getOrderNo());
        uc.setReceiveTime(vo.getReceiveTime());
        uc.setUseTime(vo.getUseTime());
        uc.setExpireTime(vo.getExpireTime());
        return uc;
    }

    private void applySaveDTO(Coupon coupon, CouponSaveDTO dto) {
        Integer type = dto.getCouponType();
        coupon.setName(dto.getName() == null ? null : dto.getName().trim());
        coupon.setCouponType(type);
        coupon.setFaceValue(type != null && type == 2 ? BigDecimal.ZERO : nonNull(dto.getFaceValue()));
        coupon.setDiscountRate(type != null && type == 2 ? dto.getDiscountRate() : null);
        coupon.setMinAmount(nonNull(dto.getMinAmount()));
        coupon.setMaxDiscount(type != null && type == 2 ? dto.getMaxDiscount() : null);
        Integer scopeType = dto.getScopeType();
        coupon.setScopeType(scopeType);
        coupon.setScopeIds(scopeType != null && scopeType != 1 ? normalizeIds(dto.getScopeIds()) : null);
        coupon.setTotalCount(dto.getTotalCount() == null ? 0 : dto.getTotalCount());
        coupon.setPerUserLimit(dto.getPerUserLimit() == null ? 1 : dto.getPerUserLimit());
        Integer validType = dto.getValidType();
        coupon.setValidType(validType);
        coupon.setStartTime(dto.getStartTime());
        coupon.setEndTime(dto.getEndTime());
        coupon.setValidDays(validType != null && validType == 2 ? dto.getValidDays() : null);
        coupon.setStatus(dto.getStatus());
        coupon.setDescription(dto.getDescription());
    }

    private void validateCouponSave(Coupon coupon) {
        if (coupon.getName() == null || coupon.getName().isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "优惠券名称不能为空");
        }
        Integer type = coupon.getCouponType();
        if (type == null || type < 1 || type > 4) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "券类型仅支持 1-满减、2-折扣、3-代金、4-限时");
        }
        if (type == 2) {
            BigDecimal rate = coupon.getDiscountRate();
            if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(BigDecimal.TEN) >= 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "折扣券的折扣率须大于 0 且小于 10");
            }
        } else if (coupon.getFaceValue() == null || coupon.getFaceValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "券面值须大于 0");
        }
        if (coupon.getMinAmount() == null || coupon.getMinAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "使用门槛不能为负数");
        }
        Integer scopeType = coupon.getScopeType();
        if (scopeType == null || scopeType < 1 || scopeType > 4) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "适用范围仅支持 1-全场、2-指定电影、3-指定影院、4-指定场次");
        }
        if (scopeType != 1 && (coupon.getScopeIds() == null || coupon.getScopeIds().isBlank())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "指定范围时须填写范围 ID 列表");
        }
        if (coupon.getTotalCount() == null || coupon.getTotalCount() < 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "发放总量不能为负数");
        }
        if (coupon.getPerUserLimit() == null || coupon.getPerUserLimit() < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "每人限领数量不能小于 1");
        }
        Integer validType = coupon.getValidType();
        if (validType == null || (validType != 1 && validType != 2)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "有效期类型仅支持 1-固定起止时间、2-领取后 N 天");
        }
        if (validType == 1) {
            if (coupon.getEndTime() == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "固定有效期须填写结束时间");
            }
            if (coupon.getStartTime() != null && coupon.getStartTime().isAfter(coupon.getEndTime())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "开始时间不能晚于结束时间");
            }
        } else if (coupon.getValidDays() == null || coupon.getValidDays() < 1) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "领取后有效天数须大于等于 1");
        }
        Integer status = coupon.getStatus();
        if (status == null) {
            coupon.setStatus(1);
        } else if (status < 0 || status > 3) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "券状态仅支持 0-草稿、1-发放中、2-已停发、3-已结束");
        }
    }

    /** 已产生领取记录时，判断核心字段（类型/面值/折扣/门槛/上限/范围/有效期）是否被修改 */
    private boolean coreChanged(Coupon existing, Coupon incoming) {
        return !Objects.equals(existing.getCouponType(), incoming.getCouponType())
                || !amountEquals(existing.getFaceValue(), incoming.getFaceValue())
                || !amountEquals(existing.getDiscountRate(), incoming.getDiscountRate())
                || !amountEquals(existing.getMinAmount(), incoming.getMinAmount())
                || !amountEquals(existing.getMaxDiscount(), incoming.getMaxDiscount())
                || !Objects.equals(existing.getScopeType(), incoming.getScopeType())
                || !Objects.equals(existing.getScopeIds(), incoming.getScopeIds())
                || !Objects.equals(existing.getValidType(), incoming.getValidType())
                || !Objects.equals(existing.getStartTime(), incoming.getStartTime())
                || !Objects.equals(existing.getEndTime(), incoming.getEndTime())
                || !Objects.equals(existing.getValidDays(), incoming.getValidDays());
    }

    private boolean amountEquals(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
    }

    private BigDecimal nonNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String normalizeIds(String ids) {
        if (ids == null) {
            return null;
        }
        String normalized = Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.joining(","));
        return normalized.isEmpty() ? null : normalized;
    }
}
