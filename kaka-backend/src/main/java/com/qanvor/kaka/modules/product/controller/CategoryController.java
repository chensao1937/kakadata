package com.qanvor.kaka.modules.product.controller;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.product.entity.Category;
import com.qanvor.kaka.modules.product.mapper.CategoryMapper;
import com.qanvor.kaka.security.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryMapper categoryMapper;

    @GetMapping("/public")
    public Result<List<Category>> publicList() {
        List<Category> list = categoryMapper.selectListByQuery(
                QueryWrapper.create().where(Category::getDeleted).eq(false)
                        .and(Category::getStatus).eq("ENABLE")
                        .orderBy(Category::getSort).asc());
        return Result.ok(list);
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/admin")
    public Result<List<Category>> adminList() {
        List<Category> list = categoryMapper.selectListByQuery(
                QueryWrapper.create().where(Category::getDeleted).eq(false)
                        .orderBy(Category::getSort).asc());
        return Result.ok(list);
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/admin")
    public Result<Category> create(@RequestBody Category category) {
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateTime(LocalDateTime.now());
        category.setDeleted(false);
        categoryMapper.insert(category);
        return Result.ok(category);
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/admin")
    public Result<Category> update(@RequestBody Category category) {
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.update(category);
        return Result.ok(category);
    }

    @RequireRole({"ADMIN"})
    @DeleteMapping("/admin/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        Category category = categoryMapper.selectOneById(id);
        if (category != null) {
            category.setDeleted(true);
            category.setUpdateTime(LocalDateTime.now());
            categoryMapper.update(category);
        }
        return Result.ok();
    }
}
