package com.campushub.modules.{{module}}.service;

import com.campushub.modules.{{module}}.entity.{{Entity}};

import java.util.List;

public interface {{Entity}}Service {

    {{Entity}} create({{Entity}} entity);

    {{Entity}} getById(Long id);

    List<{{Entity}}> list(int page, int size);
}
