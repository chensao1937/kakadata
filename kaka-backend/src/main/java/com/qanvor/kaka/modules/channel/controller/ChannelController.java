package com.qanvor.kaka.modules.channel.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.channel.entity.PaymentChannel;
import com.qanvor.kaka.modules.channel.mapper.PaymentChannelMapper;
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
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/channels")
@RequiredArgsConstructor
public class ChannelController {

    private final PaymentChannelMapper channelMapper;

    /** 前台可用支付通道（公开） */
    @GetMapping("/public")
    public Result<List<PaymentChannel>> publicList() {
        List<PaymentChannel> list = channelMapper.selectListByQuery(
                QueryWrapper.create().where(PaymentChannel::getDeleted).eq(false)
                        .and(PaymentChannel::getStatus).eq("ENABLE")
                        .orderBy(PaymentChannel::getSort).asc());
        list.forEach(c -> c.setAppKey(null));
        return Result.ok(list);
    }

    /** 管理端渠道字典：仅编码与名称，供订单等页面回显 */
    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/dictionary")
    public Result<List<Map<String, Object>>> dictionary() {
        List<Map<String, Object>> list = channelMapper.selectListByQuery(
                QueryWrapper.create().where(PaymentChannel::getDeleted).eq(false)
                        .orderBy(PaymentChannel::getSort).asc())
                .stream()
                .map(c -> Map.<String, Object>of("code", c.getCode(), "name", c.getName()))
                .toList();
        return Result.ok(list);
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/admin")
    public Result<PageResult<PaymentChannel>> adminList(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "20") long size) {
        Page<PaymentChannel> p = channelMapper.paginate(Page.of(page, size),
                QueryWrapper.create().where(PaymentChannel::getDeleted).eq(false)
                        .orderBy(PaymentChannel::getSort).asc());
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/admin")
    public Result<PaymentChannel> create(@RequestBody PaymentChannel channel) {
        channel.setCreateTime(LocalDateTime.now());
        channel.setUpdateTime(LocalDateTime.now());
        channel.setDeleted(false);
        channelMapper.insert(channel);
        return Result.ok(channel);
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/admin")
    public Result<PaymentChannel> update(@RequestBody PaymentChannel channel) {
        channel.setUpdateTime(LocalDateTime.now());
        channelMapper.update(channel);
        return Result.ok(channel);
    }

    @RequireRole({"ADMIN"})
    @DeleteMapping("/admin/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        PaymentChannel channel = channelMapper.selectOneById(id);
        if (channel != null) {
            channel.setDeleted(true);
            channel.setUpdateTime(LocalDateTime.now());
            channelMapper.update(channel);
        }
        return Result.ok();
    }
}
