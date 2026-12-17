package com.campushub.modules.{{module}}.controller;

import com.campushub.common.result.Result;
import com.campushub.modules.{{module}}.entity.{{Entity}};
import com.campushub.modules.{{module}}.service.{{Entity}}Service;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * {{Entity}} 接口（前缀 /{{module}}）
 */
@RestController
@RequestMapping("/{{module}}")
@RequiredArgsConstructor
public class {{Entity}}Controller {

    private final {{Entity}}Service {{entity}}Service;

    @PostMapping
    public Result<{{Entity}}> create(@RequestBody {{Entity}} entity) {
        return Result.success({{entity}}Service.create(entity));
    }

    @GetMapping("/{id}")
    public Result<{{Entity}}> detail(@PathVariable Long id) {
        return Result.success({{entity}}Service.getById(id));
    }
}
