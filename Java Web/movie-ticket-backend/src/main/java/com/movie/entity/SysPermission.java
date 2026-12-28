package com.movie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 权限表 sys_permission
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_permission")
public class SysPermission extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId = 0L;

    private String code;

    private String name;

    /** 权限类型：1-菜单，2-按钮，3-接口 */
    private Integer type = 1;

    private String path;

    private Integer sort = 0;

    private Integer status = 1;
}
