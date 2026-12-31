package vn.antova.aihub.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/** Số lượt AI thật một công ty đã dùng trong một ngày. Chỉ ghi bằng câu lệnh trong AiUsageRepo. */
@Entity
@Table(name = "ai_usage")
public class AiUsage {

    @Id
    private UUID id;

    private UUID companyId;
    private LocalDate usedOn;
    private int used;

    protected AiUsage() {}
}
