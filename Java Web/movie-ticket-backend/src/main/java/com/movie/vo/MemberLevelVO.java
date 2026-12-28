package com.movie.vo;

import com.movie.entity.MemberLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 会员等级视图（含该等级用户数）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MemberLevelVO extends MemberLevel implements Serializable {

    private Long userCount = 0L;
}
