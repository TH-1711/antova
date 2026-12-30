package vn.antova.common.persistence;

import java.util.Optional;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gốc của mọi repo. Không dùng JpaRepository: các hàm có sẵn của nó tự mở transaction,
 * nên MANDATORY gắn ở repo con sẽ không có tác dụng với save() hay findById().
 * Cần thêm hàm chung thì khai báo lại ở đây.
 */
@NoRepositoryBean
@Transactional(propagation = Propagation.MANDATORY)
public interface BaseRepo<T, ID> extends Repository<T, ID> {

    <S extends T> S save(S entity);

    /** Ghi ngay thay vì chờ commit, để logic bắt được lỗi vi phạm ràng buộc. */
    <S extends T> S saveAndFlush(S entity);

    <S extends T> Iterable<S> saveAll(Iterable<S> entities);

    Optional<T> findById(ID id);

    void delete(T entity);
}
