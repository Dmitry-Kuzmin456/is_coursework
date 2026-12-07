package ru.remkomstroy.repository.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(schema = "s466402", name = "c_repair_projects")
public class RepairProjectEntity {
    @Id private Long id;

    @Column(name = "current_version")
    private int currentVersion;

    private String status;

    @Column(name = "element_id")
    private long elementId;

    @Column(name = "author_id")
    private long authorId;

    protected RepairProjectEntity() {}

    public int currentVersion() {
        return currentVersion;
    }

    public long elementId() {
        return elementId;
    }

    public long authorId() {
        return authorId;
    }

    public String status() {
        return status;
    }
}
