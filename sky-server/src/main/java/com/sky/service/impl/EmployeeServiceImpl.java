package com.sky.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.constant.PasswordConstant;
import com.sky.constant.RedisConstant;
import com.sky.constant.StatusConstant;
import com.sky.context.BaseContext;
import com.sky.dto.EmployeeDTO;
import com.sky.dto.EmployeeLoginDTO;
import com.sky.dto.EmployeePageQueryDTO;
import com.sky.dto.PasswordEditDTO;
import com.sky.entity.Employee;
import com.sky.exception.AccountLockedException;
import com.sky.exception.AccountNotFoundException;
import com.sky.exception.PasswordEditFailedException;
import com.sky.exception.PasswordErrorException;
import com.sky.mapper.EmployeeMapper;
import com.sky.result.PageResult;
import com.sky.service.EmployeeService;
import com.sky.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class EmployeeServiceImpl implements EmployeeService {

    @Autowired
    private EmployeeMapper employeeMapper;
    @Autowired
    private SessionService sessionService;

    /**
     * 员工登录
     *
     * @param employeeLoginDTO
     * @return
     */
    public Employee login(EmployeeLoginDTO employeeLoginDTO) {
        String username = employeeLoginDTO.getUsername();
        String password = employeeLoginDTO.getPassword();

        //1、根据用户名查询数据库中的数据
        Employee employee = employeeMapper.getByUsername(username);

        //2、处理各种异常情况（用户名不存在、密码不对、账号被锁定）
        if (employee == null) {
            //账号不存在
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        //密码比对
        // 对前端传过来的明文密码进行md5加密处理
        password = DigestUtils.md5DigestAsHex(password.getBytes());
        if (!password.equals(employee.getPassword())) {
            //密码错误
            throw new PasswordErrorException(MessageConstant.PASSWORD_ERROR);
        }

        if (employee.getStatus() == StatusConstant.DISABLE) {
            //账号被锁定
            throw new AccountLockedException(MessageConstant.ACCOUNT_LOCKED);
        }

        //3、返回实体对象
        return employee;
    }

    /**
     * 新增员工
     * @param employeeDTO
     */
    public void save(EmployeeDTO employeeDTO) {
        System.out.println("当前线程的id:" + Thread.currentThread().getId());

        Employee employee = new Employee();

        //对象属性拷贝
        BeanUtils.copyProperties(employeeDTO, employee);

        //设置账号的状态,默认正常状态,1表示正常,0表示锁定
        employee.setStatus(StatusConstant.ENABLE);

        //设置密码,默认密码change_me_db_password(md5加密后的默认password)
        employee.setPassword(DigestUtils.md5DigestAsHex(PasswordConstant.DEFAULT_PASSWORD.getBytes()));

//        //设置当前记录的创建时间和修改时间
//        employee.setCreateTime(LocalDateTime.now());
//        employee.setUpdateTime(LocalDateTime.now());

        //设置当前记录创建人id和修改人id
        //通过EmployeeDTO暂时获取不到id的范围,只能先用固定值写死范围

//        employee.setCreateUser(BaseContext.getCurrentId());
//        employee.setUpdateUser(BaseContext.getCurrentId());

        employeeMapper.insert(employee);

    }

    /**
     * 分页查询
     * @param employeePageQueryDTO
     * @return
     */
    public PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO) {
        // select * from employee limit 0,10
        //开始分页查询 ,PageHeper插件 动态拼接字符串
        PageHelper.startPage(employeePageQueryDTO.getPage(),employeePageQueryDTO.getPageSize());

        Page<Employee> page = employeeMapper.pageQuery(employeePageQueryDTO);

        long total = page.getTotal();
        List<Employee> records = page.getResult();

        return new PageResult(total,records);
    }


    /**
     * 启用禁用员工账号
     *
     * @param status
     * @param id
     */
    public void startOrStop(Integer status, Long id) {
        // update employee set status = ? where id = ? 静态处理
        Employee employee = Employee.builder()//使用构造器风格编写
                .status(status)
                .id(id)
                .build();

        //动态处理
        employeeMapper.updateById(employee);
    }


    /**
     * 根据id查询员工
     *
     * @param id
     * @return
     */
    public Employee getById(Long id) {
        Employee employee = employeeMapper.selectById(id);
        //虽然后端传过来的密码是加密过的,但还可以用****掩盖传给前端,增强安全性
        employee.setPassword("****");
        return employee;
    }

    /**
     * 编辑员工信息
     *
     * @param employeeDTO
     */
    public void update(EmployeeDTO employeeDTO) {
        //通过对对象属性拷贝,将原employ类型转为employeeDTO类型
        Employee employee = new Employee();
        BeanUtils.copyProperties(employeeDTO, employee);

        //对employee中employeeDTO没有的属性进行设置
//        employee.setUpdateTime(LocalDateTime.now());
//        employee.setUpdateUser(BaseContext.getCurrentId());

        employeeMapper.updateById(employee);
    }

    /**
     * 把登录成功的员工会话写入 Redis
     * <p>
     * 会话里只放登录态需要的基础信息，密码这类敏感数据不写进缓存
     *
     * @param token    登录令牌，同时作为会话 Key 的一部分
     * @param employee 登录成功的员工
     */
    @Override
    public void saveSession(String token, Employee employee) {
        Map<String, Object> session = new HashMap<>();
        session.put(RedisConstant.LOGIN_FIELD_ID, employee.getId());
        session.put(RedisConstant.EMP_LOGIN_FIELD_USERNAME, employee.getUsername());
        session.put(RedisConstant.EMP_LOGIN_FIELD_NAME, employee.getName() == null ? "" : employee.getName());

        sessionService.save(RedisConstant.EMP_LOGIN_TOKEN_PREFIX, token, session, RedisConstant.EMP_LOGIN_TOKEN_TTL);
        //登记该员工名下的令牌索引，修改密码时要靠它一次性让所有令牌失效
        sessionService.addTokenToOwner(RedisConstant.EMP_TOKEN_INDEX_PREFIX, employee.getId(), token,
                RedisConstant.EMP_LOGIN_TOKEN_TTL);
        log.info("员工{}的登录会话已写入Redis", employee.getId());
    }

    /**
     * 员工退出登录
     *
     * @param token 登录令牌
     */
    @Override
    public void logout(String token) {
        if (token == null || token.isEmpty()) {
            //没带令牌说明本来就没有会话，直接返回成功，避免退出操作本身就报错
            return;
        }

        //先按令牌取出会话拿到员工id，退出时把令牌从「员工 -> 令牌」索引里一并摘掉，
        //否则索引里会留下一个指向已删除会话的无效令牌
        Map<Object, Object> session = sessionService.get(RedisConstant.EMP_LOGIN_TOKEN_PREFIX, token);
        if (!session.isEmpty()) {
            Object empId = session.get(RedisConstant.LOGIN_FIELD_ID);
            if (empId != null) {
                sessionService.removeTokenFromOwner(RedisConstant.EMP_TOKEN_INDEX_PREFIX,
                        Long.valueOf(empId.toString()), token);
            }
        }

        sessionService.delete(RedisConstant.EMP_LOGIN_TOKEN_PREFIX, token);
        log.info("员工退出登录，对应会话与令牌索引均已清理");
    }

    /**
     * 修改当前登录员工的密码
     * <p>
     * 密码变更后原令牌必须立即失效，否则旧令牌在有效期内仍然能操作后台
     *
     * @param passwordEditDTO 原密码与新密码
     */
    @Override
    public void editPassword(PasswordEditDTO passwordEditDTO) {
        //从当前线程上下文取登录员工，不能用请求里传的 empId，否则可以改别人的密码
        Long empId = BaseContext.getCurrentId();
        Employee employee = employeeMapper.selectById(empId);
        if (employee == null) {
            throw new AccountNotFoundException(MessageConstant.ACCOUNT_NOT_FOUND);
        }

        //1、校验原密码
        String oldPassword = DigestUtils.md5DigestAsHex(
                passwordEditDTO.getOldPassword().getBytes(StandardCharsets.UTF_8));
        if (!oldPassword.equals(employee.getPassword())) {
            throw new PasswordEditFailedException(MessageConstant.PASSWORD_EDIT_FAILED);
        }

        //2、更新为新密码
        Employee updateEmployee = Employee.builder()
                .id(empId)
                .password(DigestUtils.md5DigestAsHex(
                        passwordEditDTO.getNewPassword().getBytes(StandardCharsets.UTF_8)))
                .build();
        employeeMapper.updateById(updateEmployee);

        //3、密码已经变了，该员工原有的令牌全部作废，需要重新登录
        sessionService.deleteOwnerSessions(RedisConstant.EMP_LOGIN_TOKEN_PREFIX,
                RedisConstant.EMP_TOKEN_INDEX_PREFIX, empId);
        log.info("员工{}修改密码成功，其原有登录会话已全部失效", empId);
    }

}
