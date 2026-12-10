package com.enterprise.scaffold.admin.application;

import com.enterprise.scaffold.admin.domain.employee.CompanyEmployee;
import com.enterprise.scaffold.admin.domain.employee.CompanyEmployeeRepository;
import com.enterprise.scaffold.admin.domain.employee.EmployeeExportQuery;
import com.enterprise.scaffold.common.api.BizException;
import com.enterprise.scaffold.common.api.ErrorCode;
import com.enterprise.scaffold.common.api.PageResponse;
import com.enterprise.scaffold.common.vertical.VerticalFieldService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class EmployeeApplicationService {
    public static final String BIZ_TYPE = "COMPANY_EMPLOYEE";
    public static final String FIELD_REMARK = "remark";

    private final CompanyEmployeeRepository employeeRepository;
    private final VerticalFieldService verticalFieldService;

    public EmployeeApplicationService(CompanyEmployeeRepository employeeRepository,
                                      VerticalFieldService verticalFieldService) {
        this.employeeRepository = employeeRepository;
        this.verticalFieldService = verticalFieldService;
    }

    public PageResponse<EmployeeView> page(EmployeeExportQuery query, int pageNo, int pageSize) {
        long total = employeeRepository.countBy(query);
        List<CompanyEmployee> employees = employeeRepository.findPage(query, pageNo, pageSize);
        List<EmployeeView> records = new ArrayList<EmployeeView>();
        for (CompanyEmployee employee : employees) {
            records.add(toView(employee));
        }
        return PageResponse.of(total, pageNo, pageSize, records);
    }

    public EmployeeView detail(Long id) {
        CompanyEmployee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "员工不存在"));
        return toView(employee);
    }

    @Transactional
    public void saveRemark(Long employeeId, String remark) {
        if (!employeeRepository.findById(employeeId).isPresent()) {
            throw new BizException(ErrorCode.NOT_FOUND, "员工不存在");
        }
        verticalFieldService.saveField(BIZ_TYPE, String.valueOf(employeeId), FIELD_REMARK, remark);
    }

    private EmployeeView toView(CompanyEmployee employee) {
        EmployeeView view = new EmployeeView();
        view.setId(employee.getId());
        view.setEmployeeNo(employee.getEmployeeNo());
        view.setName(employee.getName());
        view.setDepartment(employee.getDepartment());
        view.setPosition(employee.getPosition());
        view.setPhone(employee.getPhone());
        view.setEmail(employee.getEmail());
        view.setStatus(employee.getStatus());
        String vertical = verticalFieldService.loadField(BIZ_TYPE, String.valueOf(employee.getId()), FIELD_REMARK);
        view.setRemark(vertical != null && !vertical.isEmpty() ? vertical : employee.getRemark());
        return view;
    }

    public static class EmployeeView {
        private Long id;
        private String employeeNo;
        private String name;
        private String department;
        private String position;
        private String phone;
        private String email;
        private Integer status;
        private String remark;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getEmployeeNo() { return employeeNo; }
        public void setEmployeeNo(String employeeNo) { this.employeeNo = employeeNo; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDepartment() { return department; }
        public void setDepartment(String department) { this.department = department; }
        public String getPosition() { return position; }
        public void setPosition(String position) { this.position = position; }
        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }
        public String getRemark() { return remark; }
        public void setRemark(String remark) { this.remark = remark; }
    }
}
