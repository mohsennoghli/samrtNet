package db.migration.h2;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * گام ۱۴: نوع حرکت «تعدیل موجودی» (ADJUST) به گردش انبار اضافه
 * می‌شود. قید CHECK قدیمی نوع حرکت در V1 بدون نام ساخته شده و H2 نام
 * خودکار نامشخصی به آن می‌دهد، پس نامش از information_schema خوانده
 * و قید تازه با نام روشن گذاشته می‌شود. بقیه گام ۱۴ در V26 است؛ در
 * PostgreSQL همه در V20 با بلوک DO انجام شده است.
 */
public class V25__inventory_adjust_type extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        List<String> oldConstraints = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT tc.constraint_name FROM information_schema.table_constraints tc "
                             + "JOIN information_schema.check_constraints cc "
                             + "ON tc.constraint_name = cc.constraint_name "
                             + "WHERE LOWER(tc.table_name) = 'inventory_transactions' "
                             + "AND cc.check_clause LIKE '%PURCHASE%'")) {
            while (rs.next()) {
                oldConstraints.add(rs.getString(1));
            }
        }
        try (Statement statement = connection.createStatement()) {
            for (String constraint : oldConstraints) {
                statement.execute(
                        "ALTER TABLE inventory_transactions DROP CONSTRAINT \""
                                + constraint.replace("\"", "\"\"") + "\"");
            }
            statement.execute("ALTER TABLE inventory_transactions "
                    + "ADD CONSTRAINT inventory_transactions_type_check "
                    + "CHECK (type IN ('PURCHASE', 'CONSUME', 'RETURN', "
                    + "'ADJUST'))");
        }
    }
}
