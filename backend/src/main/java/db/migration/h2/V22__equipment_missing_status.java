package db.migration.h2;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * گام ۱۲: وضعیت دستگاه «پیدا نشد» (MISSING) و UTL یعنی
 * Unable To Locate (UNABLE_TO_LOCATE) به وضعیت‌های دستگاه و سابقه
 * وضعیت اضافه می‌شود. قید CHECK قدیمی در V1 بدون نام ساخته شده و
 * H2 نام خودکار نامشخصی به آن می‌دهد، پس نامش از
 * information_schema خوانده و قید تازه با نام روشن گذاشته می‌شود.
 * بقیه گام ۱۲ در V23 است؛ در PostgreSQL همه در V18 انجام شده است.
 */
public class V22__equipment_missing_status extends BaseJavaMigration {

    private static final String[] TABLES = {
            "equipment", "equipment_status_history"};

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        for (String table : TABLES) {
            List<String> oldConstraints = new ArrayList<>();
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery(
                         "SELECT tc.constraint_name FROM "
                                 + "information_schema.table_constraints tc "
                                 + "JOIN information_schema.check_constraints cc "
                                 + "ON tc.constraint_name = cc.constraint_name "
                                 + "WHERE LOWER(tc.table_name) = '" + table
                                 + "' AND cc.check_clause LIKE '%SCRAPPED%'")) {
                while (rs.next()) {
                    oldConstraints.add(rs.getString(1));
                }
            }
            try (Statement statement = connection.createStatement()) {
                for (String constraint : oldConstraints) {
                    statement.execute("ALTER TABLE " + table
                            + " DROP CONSTRAINT \""
                            + constraint.replace("\"", "\"\"") + "\"");
                }
                statement.execute("ALTER TABLE " + table
                        + " ALTER COLUMN status VARCHAR(20)");
                statement.execute("ALTER TABLE " + table
                        + " ADD CONSTRAINT " + table + "_status_check "
                        + "CHECK (status IN ('ACTIVE', 'IN_REPAIR', "
                        + "'STOPPED', 'RESERVED', 'MISSING', "
                        + "'UNABLE_TO_LOCATE', 'SCRAPPED'))");
            }
        }
    }
}
