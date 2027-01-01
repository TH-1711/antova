package vn.antova.forecast.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Một việc cần chuẩn bị trong gói lĩnh vực. */
@Entity
@Table(name = "field_pack_item")
public class FieldPackItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String category;
    private int sortOrder;
    private String task;
    private boolean sample;

    protected FieldPackItem() {}

    public String getCategory() {
        return category;
    }

    public String getTask() {
        return task;
    }

    public boolean isSample() {
        return sample;
    }
}
