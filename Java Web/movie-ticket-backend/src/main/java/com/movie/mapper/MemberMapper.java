package com.movie.mapper;

import com.movie.entity.MemberLevel;
import com.movie.entity.PointRecord;
import com.movie.entity.UserPoint;
import com.movie.vo.MemberLevelVO;
import com.movie.vo.MemberOverviewVO;
import com.movie.vo.MemberUserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 会员等级、积分账户与流水聚合 Mapper（B1）
 */
@Mapper
public interface MemberMapper {

    MemberOverviewVO selectOverview();

    List<MemberLevelVO> selectLevels();

    MemberLevelVO selectLevelById(@Param("id") Long id);

    MemberLevel selectLevelByCode(@Param("code") String code, @Param("excludeId") Long excludeId);

    int insertLevel(MemberLevel level);

    int updateLevel(MemberLevel level);

    List<MemberUserVO> pageMemberUsers(@Param("keyword") String keyword,
                                       @Param("levelId") Long levelId,
                                       @Param("offset") Integer offset,
                                       @Param("size") Integer size);

    Long countMemberUsers(@Param("keyword") String keyword, @Param("levelId") Long levelId);

    MemberUserVO selectMemberUser(@Param("userId") Long userId);

    UserPoint selectPointAccount(@Param("userId") Long userId);

    int insertPointAccount(UserPoint account);

    /** CAS 更新积分账户：仅当 version 匹配时生效，返回受影响行数 */
    int adjustPointBalance(@Param("userId") Long userId,
                           @Param("delta") Integer delta,
                           @Param("earned") Integer earned,
                           @Param("used") Integer used,
                           @Param("expectedVersion") Integer expectedVersion);

    int insertPointRecord(PointRecord record);

    List<PointRecord> selectPointRecords(@Param("userId") Long userId,
                                         @Param("changeType") Integer changeType,
                                         @Param("offset") Integer offset,
                                         @Param("size") Integer size);

    Long countPointRecords(@Param("userId") Long userId, @Param("changeType") Integer changeType);

    /** 同步积分到 sys_user.points 冗余字段 */
    int syncUserPoints(@Param("userId") Long userId, @Param("balance") Integer balance);

    /** 管理端手工设置用户会员等级 */
    int updateUserLevel(@Param("userId") Long userId, @Param("levelId") Long levelId);
}
