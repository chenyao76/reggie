package com.itheima.reggie.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.itheima.reggie.entity.Employee;
import org.apache.ibatis.annotations.Mapper;

/**
 * 员工 Mapper 接口
 * 继承 BaseMapper 后即可使用 MyBatis-Plus 提供的通用增删改查方法
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {
}
