package com.enterprise.scaffold.admin.domain.employee;

import java.util.List;
import java.util.Optional;

public interface CompanyEmployeeRepository {
    long countBy(EmployeeExportQuery query);
    List<CompanyEmployee> findPage(EmployeeExportQuery query, int pageNo, int pageSize);
    Optional<CompanyEmployee> findById(Long id);
}
