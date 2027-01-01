package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;

/** Dữ liệu mẫu báo sớm. Chạy trên database riêng nên không phụ thuộc test khác đã xóa gì. */
class EarlyAlertDemoDataTest {

    @Test
    void contextDemoNapKeHoachVaViecChuanBiDeuGhiLaMau() throws Exception {
        try (var connection = migrated("demo019", "demo")) {
            assertThat(count(connection, "procurement_plan")).isPositive();
            assertThat(count(connection, "field_pack_item")).isPositive();
            assertThat(count(connection, "procurement_plan where sample = false")).isZero();
            assertThat(count(connection, "field_pack_item where sample = false")).isZero();
        }
    }

    @Test
    void contextProdKhongNapDuLieuMau() throws Exception {
        try (var connection = migrated("prod019", "prod")) {
            assertThat(count(connection, "procurement_plan")).isZero();
            assertThat(count(connection, "field_pack_item")).isZero();
        }
    }

    /** Database H2 mất khi đóng kết nối cuối, nên mỗi test nhận một database mới. */
    private static Connection migrated(String name, String context) throws Exception {
        var url = "jdbc:h2:mem:" + name + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE";
        var connection = DriverManager.getConnection(url, "sa", "");
        var database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connection));
        new Liquibase("db/changelog.yaml", new ClassLoaderResourceAccessor(), database).update(context);
        return connection;
    }

    private static int count(Connection connection, String from) throws SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery("select count(*) from " + from)) {
            rows.next();
            return rows.getInt(1);
        }
    }
}
