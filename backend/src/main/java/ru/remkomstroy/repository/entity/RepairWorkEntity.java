package ru.remkomstroy.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(schema = "s466402", name = "c_repair_works")
public class RepairWorkEntity {
    @Id private Long id;

    @Column(name = "project_id")
    private long projectId;

    @Column(name = "version_no")
    private int versionNo;

    @Column(name = "work_code")
    private String workCode;

    private String status;

    @Column(name = "contractor_id")
    private Long contractorId;

    @Column(name = "work_type_id")
    private long workTypeId;

    private java.math.BigDecimal volume;

    protected RepairWorkEntity() {}

    public long id() {
        return id;
    }

    public Long contractorId() {
        return contractorId;
    }

    public long workTypeId() {
        return workTypeId;
    }

    public java.math.BigDecimal volume() {
        return volume;
    }

    public String status() {
        return status;
    }
}
