package vn.antova.account.entity;

public enum Role {
    /** Bid Manager, là người lập công ty: xem mã mời, sửa năng lực, quản lý phòng ban và agent. */
    ADMIN,
    /** Trưởng phòng: giao và duyệt việc của phòng mình. */
    LEAD,
    /** Người vào bằng mã mời, làm việc trong một phòng. */
    STAFF
}
