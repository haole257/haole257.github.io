package com.movie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.movie.entity.SysMessage;
import com.movie.vo.MessageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户消息通知表 Mapper
 */
@Mapper
public interface SysMessageMapper extends BaseMapper<SysMessage> {

    List<MessageVO> pageAdminMessages(@Param("keyword") String keyword,
                                      @Param("msgType") Integer msgType,
                                      @Param("isRead") Integer isRead,
                                      @Param("userId") Long userId,
                                      @Param("offset") Integer offset,
                                      @Param("size") Integer size);

    Long countAdminMessages(@Param("keyword") String keyword,
                            @Param("msgType") Integer msgType,
                            @Param("isRead") Integer isRead,
                            @Param("userId") Long userId);

    List<SysMessage> pageUserMessages(@Param("userId") Long userId,
                                      @Param("msgType") Integer msgType,
                                      @Param("isRead") Integer isRead,
                                      @Param("offset") Integer offset,
                                      @Param("size") Integer size);

    Long countUserMessages(@Param("userId") Long userId,
                           @Param("msgType") Integer msgType,
                           @Param("isRead") Integer isRead);

    Long countUnread(@Param("userId") Long userId);

    int markReadByIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    int markAllRead(@Param("userId") Long userId);
}
