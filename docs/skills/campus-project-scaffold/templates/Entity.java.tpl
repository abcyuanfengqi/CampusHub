package com.campushub.modules.{{module}}.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * {{Entity}} 实体（对应表 {{table}}）
 */
@Data
@TableName("{{table}}")
public class {{Entity}} {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String status;

    private LocalDateTime createTime;
}
