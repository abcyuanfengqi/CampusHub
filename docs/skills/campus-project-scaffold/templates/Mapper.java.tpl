package com.campushub.modules.{{module}}.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campushub.modules.{{module}}.entity.{{Entity}};
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface {{Entity}}Mapper extends BaseMapper<{{Entity}}> {
}
