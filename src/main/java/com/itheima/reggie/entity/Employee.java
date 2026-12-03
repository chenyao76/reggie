package com.itheima.reggie.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 员工实体类，对应 employee 表
 */
@Data
@TableName("employee")
public class Employee implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 姓名 */
    private String name;

    /** 用户名 */
    private String username;

    /** 密码（MD5 加密后的密文）：只允许前端提交，不允许序列化返回给前端 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /** 手机号 */
    private String phone;

    /** 性别：1 男，0 女 */
    private String sex;

    /** 身份证号 */
    private String idNumber;

    /** 状态：0 禁用，1 正常 */
    private Integer status;

    /** 连续登录失败次数 */
    private Integer failedAttempts;

    /** 本轮首次登录失败时间（用于判断 15 分钟失败窗口） */
    private LocalDateTime firstFailTime;

    /** 账号锁定截止时间（为空表示未锁定） */
    private LocalDateTime lockUntil;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 创建人 */
    private Long createUser;

    /** 修改人 */
    private Long updateUser;
}
