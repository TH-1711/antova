package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "department")
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private String code;
    private String name;
    private boolean active;
    private int positionNo;

    protected Department() {}

    public Department(UUID companyId, String code, String name, int positionNo) {
        this.companyId = companyId;
        this.code = code;
        this.name = name;
        this.positionNo = positionNo;
        this.active = true;
    }

    public void update(String name, boolean active) {
        this.name = name;
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public int getPositionNo() {
        return positionNo;
    }
}
