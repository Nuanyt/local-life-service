package com.sky.service;

import com.sky.dto.EmployeeDTO;
import com.sky.dto.EmployeeLoginDTO;
import com.sky.dto.EmployeePageQueryDTO;
import com.sky.dto.PasswordEditDTO;
import com.sky.entity.Employee;
import com.sky.result.PageResult;

public interface EmployeeService {

    /**
     * 员工登录
     * @param employeeLoginDTO
     * @return
     */
    Employee login(EmployeeLoginDTO employeeLoginDTO);

    /**
     * 新增员工
     * @param employeeDTO
     */
    void save(EmployeeDTO employeeDTO);


    /**
     * 分页查询
     * @param employeePageQueryDTO
     * @return
     */
    PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO);

    /**
     * 启用禁用员工账号
     * @param status
     * @param id
     */
    void startOrStop(Integer status, Long id);

    /**
     * 根据id查询员工
     * @param id
     * @return
     */
    Employee getById(Long id);

    /**
     * 编辑员工信息
     * @param employeeDTO
     */
    void update(EmployeeDTO employeeDTO);

    /**
     * 把登录成功的员工会话写入 Redis，供拦截器读取与续期
     * @param token    登录令牌，同时作为会话 Key 的一部分
     * @param employee 登录成功的员工
     */
    void saveSession(String token, Employee employee);

    /**
     * 员工退出登录，让当前令牌对应的会话立即失效
     * @param token 登录令牌
     */
    void logout(String token);

    /**
     * 修改当前登录员工的密码，修改成功后该员工原有的令牌全部失效
     * @param passwordEditDTO 原密码与新密码
     */
    void editPassword(PasswordEditDTO passwordEditDTO);

}
