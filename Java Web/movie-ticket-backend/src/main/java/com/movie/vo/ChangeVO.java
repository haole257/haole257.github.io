package com.movie.vo;

import com.movie.entity.ScheduleChange;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 改签记录视图（含场次、电影与用户信息）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ChangeVO extends ScheduleChange implements Serializable {

    private String movieTitle;

    private String cinemaName;

    private LocalDateTime oldStartTime;

    private LocalDateTime newStartTime;

    private String username;

    private String nickname;
}
