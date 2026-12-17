package com.qanvor.kaka.modules.template.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.template.entity.NoticeTemplate;
import com.qanvor.kaka.modules.template.mapper.NoticeTemplateMapper;
import com.qanvor.kaka.security.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/templates")
@RequiredArgsConstructor
public class TemplateController {

    private final NoticeTemplateMapper templateMapper;

    @RequireRole({"ADMIN"})
    @GetMapping
    public Result<PageResult<NoticeTemplate>> list(@RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "20") long size) {
        Page<NoticeTemplate> p = templateMapper.paginate(Page.of(page, size),
                QueryWrapper.create().where(NoticeTemplate::getDeleted).eq(false)
                        .orderBy(NoticeTemplate::getCreateTime).desc());
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN"})
    @PostMapping
    public Result<NoticeTemplate> create(@RequestBody NoticeTemplate template) {
        template.setCreateTime(LocalDateTime.now());
        template.setUpdateTime(LocalDateTime.now());
        template.setDeleted(false);
        templateMapper.insert(template);
        return Result.ok(template);
    }

    @RequireRole({"ADMIN"})
    @PutMapping
    public Result<NoticeTemplate> update(@RequestBody NoticeTemplate template) {
        template.setUpdateTime(LocalDateTime.now());
        templateMapper.update(template);
        return Result.ok(template);
    }

    @RequireRole({"ADMIN"})
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        NoticeTemplate template = templateMapper.selectOneById(id);
        if (template != null) {
            template.setDeleted(true);
            template.setUpdateTime(LocalDateTime.now());
            templateMapper.update(template);
        }
        return Result.ok();
    }
}
