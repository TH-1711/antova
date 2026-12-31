package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import liquibase.Contexts;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;

/** Migration 015 trên database đã có công ty và tài khoản. */
class InviteMigrationTest {

    private static final String URL =
            "jdbc:h2:mem:migration015;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";

    @Test
    void taiKhoanCuThanhAdminVaCongTyCuDuocCapMa() throws Exception {
        try (var connection = DriverManager.getConnection(URL, "sa", "")) {
            var database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            var liquibase = new Liquibase("db/changelog.yaml", new ClassLoaderResourceAccessor(), database);
            var pending = liquibase.listUnrunChangeSets(new Contexts("prod"), null);
            var before = (int) pending.stream().takeWhile(c -> !c.getId().startsWith("015-")).count();

            liquibase.update(before, "prod");
            insertOldData(connection);
            liquibase.update("prod");

            assertThat(column(connection, "select role from app_user")).containsExactly("ADMIN", "ADMIN");
            assertThat(column(connection, "select invite_code from company"))
                    .hasSize(2)
                    .doesNotHaveDuplicates()
                    .allSatisfy(code -> assertThat(code).matches("[0-9A-F]{20}"));
        }
    }

    private static void insertOldData(Connection connection) throws SQLException {
        try (var statement = connection.createStatement()) {
            for (int i = 1; i <= 2; i++) {
                var id = "00000000-0000-4000-8000-00000000090" + i;
                statement.execute("insert into company (id, name) values ('%s', 'Cũ %d')".formatted(id, i));
                statement.execute(("insert into app_user (id, company_id, full_name, email, password_hash)"
                        + " values ('%s', '%s', 'Đức', 'cu%d@example.com', 'x')").formatted(id, id, i));
            }
        }
    }

    private static List<String> column(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            var values = new ArrayList<String>();
            while (rows.next()) {
                values.add(rows.getString(1));
            }
            return values;
        }
    }
}
