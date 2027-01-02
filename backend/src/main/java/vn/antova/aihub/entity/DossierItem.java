package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một mục trong danh mục hồ sơ của gói. Bỏ mục thì giữ dòng, ghi lý do. */
@Entity
@Table(name = "dossier_item")
public class DossierItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID companyId;
    private UUID bidId;
    private int position;
    private String name;

    @Enumerated(EnumType.STRING)
    private DossierItemKind kind;

    @Enumerated(EnumType.STRING)
    private DraftKind draftKind;

    private String departmentCode;
    private boolean required;
    private String removedReason;

    protected DossierItem() {}

    public DossierItem(UUID companyId, UUID bidId, int position, String name, DossierItemKind kind) {
        this.companyId = companyId;
        this.bidId = bidId;
        this.position = position;
        this.name = name;
        this.kind = kind;
    }

    public void assign(DraftKind draftKind, String departmentCode, boolean required) {
        this.draftKind = draftKind;
        this.departmentCode = departmentCode;
        this.required = required;
    }

    public void rename(String name) {
        this.name = name;
    }

    /** reason trống là đưa mục trở lại. */
    public void remove(String reason) {
        this.removedReason = reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBidId() {
        return bidId;
    }

    public int getPosition() {
        return position;
    }

    public String getName() {
        return name;
    }

    public DossierItemKind getKind() {
        return kind;
    }

    public DraftKind getDraftKind() {
        return draftKind;
    }

    public String getDepartmentCode() {
        return departmentCode;
    }

    public boolean isRequired() {
        return required;
    }

    public String getRemovedReason() {
        return removedReason;
    }

    public boolean isRemoved() {
        return removedReason != null;
    }
}
