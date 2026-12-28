package com.movie.service;

import com.movie.common.PageResult;
import com.movie.dto.MemberLevelSaveDTO;
import com.movie.dto.PointAdjustDTO;
import com.movie.entity.PointRecord;
import com.movie.vo.MemberLevelVO;
import com.movie.vo.MemberOverviewVO;
import com.movie.vo.MemberUserVO;

import java.util.List;
import java.util.Map;

/**
 * 管理端会员与积分服务（B1）
 */
public interface AdminMemberService {

    MemberOverviewVO getOverview();

    List<MemberLevelVO> listLevels();

    MemberLevelVO createLevel(MemberLevelSaveDTO dto);

    MemberLevelVO updateLevel(Long id, MemberLevelSaveDTO dto);

    MemberLevelVO updateLevelStatus(Long id, Integer status);

    PageResult<MemberUserVO> pageMemberUsers(String keyword, Long levelId, Integer pageNum, Integer pageSize);

    Map<String, Object> getMemberDetail(Long userId);

    Map<String, Object> adjustPoints(PointAdjustDTO dto);

    PageResult<PointRecord> pagePointRecords(Long userId, Integer changeType, Integer pageNum, Integer pageSize);

    MemberUserVO updateUserLevel(Long userId, Long levelId);
}
