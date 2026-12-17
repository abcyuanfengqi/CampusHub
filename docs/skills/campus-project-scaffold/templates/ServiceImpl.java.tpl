package com.campushub.modules.{{module}}.service.impl;

import com.campushub.modules.{{module}}.entity.{{Entity}};
import com.campushub.modules.{{module}}.mapper.{{Entity}}Mapper;
import com.campushub.modules.{{module}}.service.{{Entity}}Service;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class {{Entity}}ServiceImpl implements {{Entity}}Service {

    private final {{Entity}}Mapper {{entity}}Mapper;

    @Override
    @Transactional
    public {{Entity}} create({{Entity}} entity) {
        {{entity}}Mapper.insert(entity);
        return entity;
    }

    @Override
    public {{Entity}} getById(Long id) {
        return {{entity}}Mapper.selectById(id);
    }

    @Override
    public List<{{Entity}}> list(int page, int size) {
        return {{entity}}Mapper.selectList(null);
    }
}
