package com.itheima.reggie.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 批量启用/停用员工请求。
 *
 * <p>status 走路径变量 {@code /employee/status/{status}}，请求体只携带员工 id 列表。
 * ids 用 {@code @NotEmpty} 校验：为空返回 code=400（必填项没填）。</p>
 */
@Data
public class BatchStatusRequest {

    /** 要操作的员工 id 列表，不能为空 */
    @NotEmpty(message = "请选择要操作的员工")
    private List<Long> ids;
}
